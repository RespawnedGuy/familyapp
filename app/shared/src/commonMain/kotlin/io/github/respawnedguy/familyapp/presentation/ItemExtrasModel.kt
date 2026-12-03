package io.github.respawnedguy.familyapp.presentation

import io.github.respawnedguy.familyapp.data.ExtraRefusal
import io.github.respawnedguy.familyapp.data.ExtraResult
import io.github.respawnedguy.familyapp.data.FamilyRepository
import io.github.respawnedguy.familyapp.data.Undo
import io.github.respawnedguy.familyapp.domain.ExtraKind
import io.github.respawnedguy.familyapp.domain.ExtraLimits
import io.github.respawnedguy.familyapp.domain.ExtraViews
import io.github.respawnedguy.familyapp.domain.ItemExtra
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A voice recording for [itemId]; [started] once the microphone really records. */
data class Recording(val itemId: String, val startedAtMs: Long, val started: Boolean = false)

/**
 * Presentation logic of task additions: note, place, photos, voice recordings, links
 * (03.12.2026). Nothing here is part of capturing ("schnell rein"): additions are made later in the
 * task's details ("komplett später"). Every change goes through the feedback bar with undo,
 * nothing asks a question first. Camera, microphone and location are asked for only on the tap
 * that needs them.
 */
class ItemExtrasModel internal constructor(
    private val repo: FamilyRepository,
    private val platform: ExtraSources,
    /** Opening links and addresses in other apps, the same way as for contacts (TE-8). */
    private val actions: ContactActions,
    private val elapsedMs: () -> Long,
    private val show: (String, Undo?) -> Unit,
) {
    private val store get() = repo.extraStore

    /** Voice recordings: record, stop, play. */
    val voice = VoiceNotesModel(repo, platform, elapsedMs, show)

    private val _busy = MutableStateFlow<Busy?>(null)

    /** Waiting for the camera, the picture picker or the location, for the task in [Busy.itemId]. */
    val busy: StateFlow<Busy?> = _busy.asStateFlow()

    data class Busy(val itemId: String, val what: ExtraKind)

    val canAttachPhotos: Boolean get() = platform.canAttachPhotos
    val canLocate: Boolean get() = platform.canLocate

    // ---- Text: note, address, links --------------------------------------------------------------

    /** Saved together with the title ("Speichern" in the details); quiet, the dialog closes anyway. */
    fun setNote(itemId: String, text: String): Undo? = (store.setNote(itemId, text) as? ExtraResult.Done)?.undo

    fun setAddress(itemId: String, text: String): Undo? = (store.setAddress(itemId, text) as? ExtraResult.Done)?.undo

    /** False if [text] is no web link, so the field stays open with the text for correcting. */
    fun addLink(itemId: String, text: String): Boolean = when (val r = store.addLink(itemId, text)) {
        is ExtraResult.Done -> {
            show("Link hinzugefügt.", r.undo)
            true
        }
        is ExtraResult.Refused -> {
            show(ExtraMessages.refusal(ExtraKind.LINK, r.why), null)
            r.why != ExtraRefusal.INVALID
        }
    }

    // ---- Place from GPS ----------------------------------------------------------------------------

    /** One position, only now, only on this tap (no tracking, no background location). */
    fun locate(itemId: String) {
        if (_busy.value != null) return
        _busy.value = Busy(itemId, ExtraKind.PLACE)
        platform.currentLocation { result ->
            _busy.value = null
            when (result) {
                is LocationResult.Found -> {
                    val r = store.setGps(itemId, result.lat, result.lon, result.accuracyM)
                    when (r) {
                        is ExtraResult.Done -> show("Standort gespeichert.", r.undo)
                        is ExtraResult.Refused -> show(ExtraMessages.refusal(ExtraKind.PLACE, r.why), null)
                    }
                }
                is LocationResult.Problem -> show(result.message, null)
            }
        }
    }

    // ---- Photos ------------------------------------------------------------------------------------

    fun attachPhoto(itemId: String, fromCamera: Boolean) {
        if (_busy.value != null) return
        if (!ExtraLimits.roomFor(ExtraKind.PHOTO, ExtraViews.of(repo.current, itemId))) {
            show(ExtraMessages.refusal(ExtraKind.PHOTO, ExtraRefusal.FULL), null)
            return
        }
        _busy.value = Busy(itemId, ExtraKind.PHOTO)
        platform.attachPhoto(itemId, fromCamera) { result ->
            _busy.value = null
            when (result) {
                is PhotoResult.Taken -> photoAfterRestart(itemId, result.path)
                PhotoResult.Cancelled -> Unit
                is PhotoResult.Problem -> show(result.message, null)
            }
        }
    }

    /** A photo whose camera outlived the app (Android ended it meanwhile): still added to its task. */
    fun photoAfterRestart(itemId: String, path: String) {
        when (val r = store.addPhoto(itemId, path)) {
            is ExtraResult.Done -> show("Foto hinzugefügt.", r.undo)
            is ExtraResult.Refused -> show(ExtraMessages.refusal(ExtraKind.PHOTO, r.why), null)
        }
    }

    // ---- Remove, open --------------------------------------------------------------------------------

    /** Only http(s) links are passed on; stored links were checked already (ExtraRules.cleanLink). */
    fun openLink(url: String): Boolean = actions.openWebLink(url)

    fun showAddress(address: String): Boolean = actions.showAddress(address)

    fun showCoordinates(lat: Double, lon: Double): Boolean = platform.showCoordinates(lat, lon, "Ort der Aufgabe")

    fun remove(extra: ItemExtra) {
        voice.stopIf(extra.id)
        val what = when (extra.kind) {
            ExtraKind.NOTE -> "Notiz"
            ExtraKind.PLACE -> "Ort"
            ExtraKind.PHOTO -> "Foto"
            ExtraKind.VOICE -> "Sprachnotiz"
            ExtraKind.LINK -> "Link"
        }
        show("$what entfernt.", store.remove(extra.id))
    }
}

/** What the feedback bar says when an addition is refused. */
internal object ExtraMessages {
    fun refusal(kind: ExtraKind, why: ExtraRefusal): String = when (why) {
        ExtraRefusal.NO_TASK -> "Die Aufgabe gibt es nicht mehr."
        ExtraRefusal.INVALID -> when (kind) {
            ExtraKind.LINK -> "Das ist kein Weblink. Erlaubt sind Adressen mit http:// oder https://."
            ExtraKind.VOICE -> "Zu kurz, nichts gespeichert."
            else -> "Ungültig, nichts gespeichert."
        }
        ExtraRefusal.FULL -> when (kind) {
            ExtraKind.PHOTO -> "Höchstens ${ExtraLimits.MAX_PHOTOS} Fotos pro Aufgabe."
            ExtraKind.VOICE -> "Höchstens ${ExtraLimits.MAX_VOICE} Sprachnotizen pro Aufgabe."
            ExtraKind.LINK -> "Höchstens ${ExtraLimits.MAX_LINKS} Links pro Aufgabe."
            else -> "Kein Platz mehr."
        }
    }
}
