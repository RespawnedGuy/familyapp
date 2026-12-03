package io.github.respawnedguy.familyapp.domain

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/** What a task can carry besides its title: all optional, added later ("schnell rein, komplett später"). */
@Serializable
enum class ExtraKind { NOTE, PLACE, PHOTO, VOICE, LINK }

/**
 * One addition to a task (note, place, photo, voice recording or link), 03.12.2026.
 *
 * Its own record instead of fields on [Item], for three reasons:
 * - Sync merges per record (last writer wins, ADR 0006). A photo added on one phone and the
 *   status changed on another at the same time both survive; as fields on the item one would be lost.
 * - Older app versions skip the unknown list (ignoreUnknownKeys) and never touch the item's
 *   additions, so an old phone that edits the item cannot erase them.
 * - Files (photo, voice) travel like capture photos: named by a random id, sent once, never changed.
 *
 * Note and place exist at most once per task: their id comes from the task id ([noteId], [placeId]),
 * so two phones writing a note at the same time end with one note, not two.
 * Removing sets [deleted] and empties the content: deleted means the text is gone (like tombstones).
 */
@Serializable
data class ItemExtra(
    val id: String,
    val itemId: String,
    val kind: ExtraKind,
    /** Note text, link address, typed address of a place; empty for photo and voice. */
    val text: String = "",
    /** Photo or voice file in the private photo folder (same folder, sync and backup as capture photos). */
    val filePath: String? = null,
    /** Place from GPS: coordinates in degrees (WGS 84) and how exact they are in metres. */
    val lat: Double? = null,
    val lon: Double? = null,
    val accuracyM: Int? = null,
    /** Length of a voice recording. */
    val durationMs: Long? = null,
    val createdMs: Long,
    val createdBy: String,
    val changedBy: String? = null,
    val deleted: Boolean = false,
    val stamp: Stamp,
) {
    val hasGps: Boolean get() = lat != null && lon != null

    companion object {
        fun noteId(itemId: String) = "note-$itemId"
        fun placeId(itemId: String) = "place-$itemId"
    }
}

/** A recording that ended: where the file is and how long it is. */
data class VoiceClip(val path: String, val durationMs: Long)

/**
 * Limits for task additions. They keep a family's sync small (every phone holds every file, and
 * direct sync sends all missing files in one go) and refuse what nobody types by hand.
 *
 * Size per task at the limits: 10 photos × ~0.5 MB + 5 recordings × 3 min × 4 KB/s ≈ 8.6 MB;
 * a usual task with one photo and a short recording stays below 1 MB.
 */
object ExtraLimits {
    const val MAX_NOTE_CHARS = 4_000
    const val MAX_ADDRESS_CHARS = 300
    const val MAX_LINK_CHARS = 2_000
    const val MAX_PHOTOS = 10
    const val MAX_VOICE = 5
    const val MAX_LINKS = 10

    /** Voice recordings stop by themselves after 3 minutes: a task note, not a podcast. */
    const val MAX_VOICE_MS = 3 * 60 * 1000L

    /** Shorter than this is a slip of the finger, not a recording. */
    const val MIN_VOICE_MS = 700L

    /** AAC mono at 32 kbit/s, 16 kHz: clear speech at about 4 KB per second (0.7 MB for 3 minutes). */
    const val VOICE_BITRATE = 32_000
    const val VOICE_SAMPLE_RATE = 16_000

    /**
     * Task photos (a school letter, a receipt, a broken part) must stay readable: long side at most
     * 2048 px, JPEG quality 82, about 0.3 to 0.7 MB instead of 3 to 8 MB from the camera. Re-encoding
     * also drops the original's metadata, including where it was taken (threat model ZU-2).
     */
    const val PHOTO_MAX_LONG_PX = 2_048
    const val PHOTO_JPEG_QUALITY = 82

    /** A picture larger than this (either side) is refused before decoding (decompression bomb, ZU-1). */
    const val PHOTO_MAX_SOURCE_PX = 12_000

    /** Target size for a photo of [width] × [height], never enlarged; null for nonsense sizes. */
    fun photoTarget(width: Int, height: Int): Pair<Int, Int>? {
        if (minOf(width, height) <= 0 || maxOf(width, height) > PHOTO_MAX_SOURCE_PX) return null
        val factor = minOf(1.0, PHOTO_MAX_LONG_PX.toDouble() / maxOf(width, height))
        return maxOf(1, (width * factor).roundToInt()) to maxOf(1, (height * factor).roundToInt())
    }

    /** True if [kind] may be added once more to a task that already has [existing] live additions. */
    fun roomFor(kind: ExtraKind, existing: List<ItemExtra>): Boolean {
        val count = existing.count { it.kind == kind && !it.deleted }
        return when (kind) {
            ExtraKind.PHOTO -> count < MAX_PHOTOS
            ExtraKind.VOICE -> count < MAX_VOICE
            ExtraKind.LINK -> count < MAX_LINKS
            ExtraKind.NOTE, ExtraKind.PLACE -> true
        }
    }
}

/** Cleaning and checking what a person types or pastes into a task addition. */
object ExtraRules {
    private const val LABEL_CHARS = 48
    private const val MAX_LAT = 90.0
    private const val MAX_LON = 180.0
    private const val SCALE_5 = 100_000L
    private const val DECIMALS = 5
    private const val MS_PER_S = 1000L
    private const val S_PER_MIN = 60L
    private val HOST = Regex("^[A-Za-z0-9.-]+\\.[A-Za-z]{2,}(:\\d{1,5})?([/?#].*)?$")

    /**
     * A link as it will be stored: trimmed, "https://" added to a bare "www.schule.de/elternbrief",
     * only http and https accepted (threat model ZU-3: no "javascript:", "intent:", "file:" or
     * "content:" that could open something inside the phone). Null if it is not a web link.
     */
    fun cleanLink(raw: String): String? {
        val text = raw.trim()
        val lower = text.lowercase()
        val url = when {
            !plausibleLink(text) -> null
            lower.startsWith("https://") || lower.startsWith("http://") -> text
            HOST.matches(text) -> "https://$text"
            else -> null // another scheme ("javascript:", "tel:") or no link at all
        }
        return url?.takeIf { hostOf(it).contains('.') }
    }

    private fun plausibleLink(text: String): Boolean =
        text.isNotEmpty() && text.length <= ExtraLimits.MAX_LINK_CHARS &&
            text.none { it.isWhitespace() || it.isISOControl() }

    private fun hostOf(url: String): String =
        url.substringAfter("://").substringBefore('/').substringBefore('?').substringBefore('#')
            .substringAfterLast('@').substringBefore(':')

    /** What a link shows: the host without "www.", so a long tracking link stays one short line. */
    fun linkLabel(url: String): String {
        val rest = url.substringAfter("://")
        val host = rest.substringBefore('/').substringBefore('?').substringBefore('#').substringAfterLast('@')
            .removePrefix("www.")
        val pathStart = rest.indexOfFirst { it == '/' || it == '?' || it == '#' }.takeIf { it >= 0 } ?: rest.length
        val label = host + rest.substring(pathStart).trimEnd('/')
        return if (label.length > LABEL_CHARS) label.take(LABEL_CHARS - 1) + "…" else label
    }

    /** Note as stored: trailing blanks off, at most [ExtraLimits.MAX_NOTE_CHARS]; empty means no note. */
    fun cleanNote(raw: String): String = raw.trimEnd().trimStart('\n', '\r').take(ExtraLimits.MAX_NOTE_CHARS)

    fun cleanAddress(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").filterNot { it.isISOControl() }.take(ExtraLimits.MAX_ADDRESS_CHARS)

    /** Only real coordinates; a phone without fix sometimes reports 0,0 (threat model ZU-4). */
    fun validCoordinates(lat: Double, lon: Double): Boolean {
        val inRange = lat in -MAX_LAT..MAX_LAT && lon in -MAX_LON..MAX_LON
        return inRange && !(lat == 0.0 && lon == 0.0)
    }

    /** "52.52012, 13.40495" with five decimals (about 1 m), the same in every language. */
    fun coordinates(lat: Double, lon: Double): String = "${fixed5(lat)}, ${fixed5(lon)}"

    private fun fixed5(value: Double): String {
        val scaled = kotlin.math.round(kotlin.math.abs(value) * SCALE_5).toLong()
        val sign = if (value < 0 && scaled != 0L) "-" else ""
        return "$sign${scaled / SCALE_5}.${(scaled % SCALE_5).toString().padStart(DECIMALS, '0')}"
    }

    /** "0:42", "2:05": length of a voice recording. */
    fun duration(ms: Long): String {
        val seconds = (ms.coerceAtLeast(0) + MS_PER_S / 2) / MS_PER_S
        return "${seconds / S_PER_MIN}:${(seconds % S_PER_MIN).toString().padStart(2, '0')}"
    }
}

/** Read access to the additions of tasks, for screens, search and file lists. */
object ExtraViews {
    /** Live additions of one task, in the order they were added; note and place first. */
    fun of(data: FamilyData, itemId: String): List<ItemExtra> =
        data.extras.filter { it.itemId == itemId && !it.deleted }
            .sortedWith(compareBy({ it.kind.ordinal }, { it.createdMs }))

    fun note(data: FamilyData, itemId: String): ItemExtra? =
        data.extras.firstOrNull { it.id == ItemExtra.noteId(itemId) && !it.deleted && it.text.isNotEmpty() }

    fun place(data: FamilyData, itemId: String): ItemExtra? =
        data.extras.firstOrNull { it.id == ItemExtra.placeId(itemId) && it.isPlace }

    private val ItemExtra.isPlace: Boolean get() = kind == ExtraKind.PLACE && !deleted && (text.isNotEmpty() || hasGps)

    /** Short line for a task row: "Notiz · 2 Fotos · Ort", empty when the task has nothing. */
    fun summary(extras: List<ItemExtra>): String {
        val live = extras.filter { !it.deleted }
        fun count(kind: ExtraKind) = live.count { it.kind == kind }
        return buildList {
            if (live.any { it.kind == ExtraKind.NOTE && it.text.isNotEmpty() }) add("Notiz")
            if (live.any { it.isPlace }) add("Ort")
            count(ExtraKind.PHOTO).takeIf { it > 0 }?.let { add(if (it == 1) "1 Foto" else "$it Fotos") }
            count(ExtraKind.VOICE).takeIf { it > 0 }?.let { add(if (it == 1) "1 Sprachnotiz" else "$it Sprachnotizen") }
            count(ExtraKind.LINK).takeIf { it > 0 }?.let { add(if (it == 1) "1 Link" else "$it Links") }
        }.joinToString(" · ")
    }

    /** Text the search looks at per task: note, address and links, grouped once for all tasks. */
    fun searchTexts(data: FamilyData): Map<String, String> =
        data.extras.filter { !it.deleted && it.text.isNotEmpty() }
            .groupBy({ it.itemId }, { it.text })
            .mapValues { (_, texts) -> texts.joinToString(" ") }
}
