package io.github.respawnedguy.familyapp.data

import io.github.respawnedguy.familyapp.domain.ExtraKind
import io.github.respawnedguy.familyapp.domain.ExtraLimits
import io.github.respawnedguy.familyapp.domain.ExtraRules
import io.github.respawnedguy.familyapp.domain.ExtraViews
import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.domain.ItemExtra
import io.github.respawnedguy.familyapp.domain.Stamp
import io.github.respawnedguy.familyapp.domain.VoiceClip

/** Why an addition was not stored; the presentation turns it into a sentence. */
enum class ExtraRefusal { NO_TASK, FULL, INVALID }

/** Outcome of adding something to a task: the undo handle, or why nothing was stored. */
sealed interface ExtraResult {
    data class Done(val undo: Undo) : ExtraResult
    data class Refused(val why: ExtraRefusal) : ExtraResult

    companion object {
        /** Nothing to do (same text again, the same link twice): no new stamp, nothing to undo. */
        val UNCHANGED = Done(Undo(emptyMap()))
    }
}

/**
 * Notes, places, photos, voice recordings and links of tasks ([ItemExtra]). Same state, clock and
 * storage as [FamilyRepository]; every change gets a new stamp and who made it, so sync merges per
 * record. Removing empties the record instead of dropping it, so sync passes the removal on.
 */
class ItemExtrasRepository internal constructor(private val repo: FamilyRepository) {

    private val self: String? get() = repo.current.selfId

    /** Writes the note; an empty text removes it. Unchanged text changes nothing (no new stamp). */
    fun setNote(itemId: String, raw: String): ExtraResult = forTask(itemId) {
        val text = ExtraRules.cleanNote(raw)
        val id = ItemExtra.noteId(itemId)
        val before = repo.current.extra(id)
        if ((before?.takeIf { !it.deleted }?.text ?: "") == text) {
            ExtraResult.UNCHANGED
        } else {
            put(before, id, itemId, ExtraKind.NOTE) { it.copy(text = text, deleted = text.isEmpty()) }
        }
    }

    /** A typed address replaces GPS coordinates; the place is either one or the other. */
    fun setAddress(itemId: String, raw: String): ExtraResult = forTask(itemId) {
        val text = ExtraRules.cleanAddress(raw)
        val id = ItemExtra.placeId(itemId)
        val before = repo.current.extra(id)
        val live = before?.takeIf { !it.deleted }
        val unchanged = if (live == null) text.isEmpty() else !live.hasGps && live.text == text
        if (unchanged) {
            ExtraResult.UNCHANGED
        } else {
            put(before, id, itemId, ExtraKind.PLACE) {
                it.copy(text = text, lat = null, lon = null, accuracyM = null, deleted = text.isEmpty())
            }
        }
    }

    /** The phone's position at the time of the tap. Only on the person's tap, never in the background. */
    fun setGps(itemId: String, lat: Double, lon: Double, accuracyM: Int?): ExtraResult = forTask(itemId) {
        if (!ExtraRules.validCoordinates(lat, lon)) {
            ExtraResult.Refused(ExtraRefusal.INVALID)
        } else {
            val id = ItemExtra.placeId(itemId)
            val accuracy = accuracyM?.coerceIn(0, MAX_ACCURACY_M)
            put(repo.current.extra(id), id, itemId, ExtraKind.PLACE) {
                it.copy(text = "", lat = lat, lon = lon, accuracyM = accuracy, deleted = false)
            }
        }
    }

    fun addLink(itemId: String, raw: String): ExtraResult = forTask(itemId) {
        val url = ExtraRules.cleanLink(raw)
        val existing = ExtraViews.of(repo.current, itemId)
        when {
            url == null -> ExtraResult.Refused(ExtraRefusal.INVALID)
            // The same link twice is one link: nothing new, nothing refused.
            existing.any { it.kind == ExtraKind.LINK && it.text == url } -> ExtraResult.UNCHANGED
            else -> addNew(itemId, ExtraKind.LINK) { it.copy(text = url) }
        }
    }

    /** A photo already shrunk and stored in the private photo folder. */
    fun addPhoto(itemId: String, path: String): ExtraResult =
        addNew(itemId, ExtraKind.PHOTO) { it.copy(filePath = path) }

    fun addVoice(itemId: String, clip: VoiceClip): ExtraResult =
        if (clip.durationMs < ExtraLimits.MIN_VOICE_MS) {
            ExtraResult.Refused(ExtraRefusal.INVALID)
        } else {
            val duration = clip.durationMs.coerceAtMost(ExtraLimits.MAX_VOICE_MS)
            addNew(itemId, ExtraKind.VOICE) { it.copy(filePath = clip.path, durationMs = duration) }
        }

    /** Removes one addition (emptied, its file is cleaned up at a later app start). */
    fun remove(id: String): Undo {
        val before = repo.current.extra(id)?.takeIf { !it.deleted } ?: return Undo(emptyMap())
        repo.edit { d -> d.copy(extras = d.extras.map { if (it.id == id) emptied(it, self, repo.tick()) else it }) }
        return undoFor(id, before)
    }

    private fun forTask(itemId: String, block: () -> ExtraResult): ExtraResult =
        if (repo.current.items.none { it.id == itemId }) ExtraResult.Refused(ExtraRefusal.NO_TASK) else block()

    /** A new photo, recording or link, if the task has room for one more ([ExtraLimits]). */
    private fun addNew(itemId: String, kind: ExtraKind, fill: (ItemExtra) -> ItemExtra): ExtraResult = forTask(itemId) {
        if (ExtraLimits.roomFor(kind, ExtraViews.of(repo.current, itemId))) {
            put(null, repo.nextId(), itemId, kind, fill)
        } else {
            ExtraResult.Refused(ExtraRefusal.FULL)
        }
    }

    /** Creates or replaces the record [id]; who and when are always set here. */
    private fun put(
        before: ItemExtra?,
        id: String,
        itemId: String,
        kind: ExtraKind,
        fill: (ItemExtra) -> ItemExtra,
    ): ExtraResult {
        val base = before ?: ItemExtra(
            id = id,
            itemId = itemId,
            kind = kind,
            createdMs = repo.now(),
            createdBy = self.orEmpty(),
            stamp = repo.tick(),
        )
        val record = fill(base).copy(changedBy = self, stamp = repo.tick())
        repo.edit { d -> d.copy(extras = d.extras.filterNot { it.id == id } + record) }
        return ExtraResult.Done(undoFor(id, before))
    }

    companion object {
        /** Accuracy above 10 km is no place any more; stored capped. */
        private const val MAX_ACCURACY_M = 10_000

        private fun FamilyData.extra(id: String): ItemExtra? = extras.firstOrNull { it.id == id }

        private fun undoFor(id: String, before: ItemExtra?) = Undo(emptyMap(), extrasBefore = mapOf(id to before))

        /** The record as it stays after removing: who removed it and when, no content, no file. */
        internal fun emptied(e: ItemExtra, by: String?, stamp: Stamp): ItemExtra = e.copy(
            text = "",
            filePath = null,
            lat = null,
            lon = null,
            accuracyM = null,
            durationMs = null,
            deleted = true,
            changedBy = by,
            stamp = stamp,
        )
    }
}
