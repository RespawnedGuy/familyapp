package io.github.respawnedguy.familyapp.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Rules and limits of task additions (note, place, photo, voice, link), 03.12.2026. */
class ItemExtrasTest {

    @Test
    fun webLinksAreKeptAndBareHostsGetHttps() {
        assertEquals("https://schule.de/elternbrief", ExtraRules.cleanLink("  https://schule.de/elternbrief "))
        assertEquals("http://intranet.example.org", ExtraRules.cleanLink("http://intranet.example.org"))
        assertEquals("https://www.schule.de/termine?klasse=1", ExtraRules.cleanLink("www.schule.de/termine?klasse=1"))
        assertEquals("https://kita.example.de", ExtraRules.cleanLink("kita.example.de"))
        assertEquals("HTTPS://Schule.de", ExtraRules.cleanLink("HTTPS://Schule.de"))
    }

    @Test
    fun zu3_otherSchemesAndNonLinksAreRefused() {
        listOf(
            "javascript:alert(1)",
            "intent://scan/#Intent;scheme=zxing;end",
            "file:///data/data/io.github.respawnedguy.familyapp/files/sync.json",
            "content://io.github.respawnedguy.familyapp.files/photos/x.jpg",
            "tel:0351123456",
            "mailto:lehrerin@schule.de",
            "data:text/html,<b>x</b>",
            "https://",
            "https://localhost",
            "Elternabend am Dienstag",
            "schule .de",
            "",
            "https://schule.de/" + "a".repeat(ExtraLimits.MAX_LINK_CHARS),
            "https://schule.de/\u0000",
        ).forEach { assertNull(ExtraRules.cleanLink(it), it) }
    }

    @Test
    fun linkLabelIsShortAndWithoutScheme() {
        assertEquals("schule.de/elternbrief", ExtraRules.linkLabel("https://www.schule.de/elternbrief/"))
        assertEquals("kita.example.de", ExtraRules.linkLabel("https://kita.example.de"))
        val long = ExtraRules.linkLabel("https://shop.example.com/" + "x".repeat(100))
        assertEquals(48, long.length)
        assertTrue(long.endsWith("…"))
    }

    @Test
    fun zu1_photoTargetShrinksNeverEnlargesAndRefusesNonsense() {
        assertEquals(2048 to 1536, ExtraLimits.photoTarget(4000, 3000))
        assertEquals(1536 to 2048, ExtraLimits.photoTarget(3000, 4000))
        assertEquals(800 to 600, ExtraLimits.photoTarget(800, 600))
        assertEquals(2048 to 1, ExtraLimits.photoTarget(9000, 2))
        assertNull(ExtraLimits.photoTarget(0, 100))
        assertNull(ExtraLimits.photoTarget(-1, 100))
        assertNull(ExtraLimits.photoTarget(ExtraLimits.PHOTO_MAX_SOURCE_PX + 1, 100))
    }

    @Test
    fun zu5_voiceStaysSmall() {
        // 3 minutes at 32 kbit/s: under 1 MB, far below the 20 MB a file may have in sync.
        val bytes = ExtraLimits.MAX_VOICE_MS / 1000 * ExtraLimits.VOICE_BITRATE / 8
        assertTrue(bytes < 1_000_000, "$bytes")
    }

    @Test
    fun coordinatesAndDurationsReadTheSameEverywhere() {
        assertEquals("52.52012, 13.40495", ExtraRules.coordinates(52.520123, 13.404949))
        assertEquals("-33.86880, 151.20930", ExtraRules.coordinates(-33.8688, 151.2093))
        assertEquals("0.00000, -0.50000", ExtraRules.coordinates(-0.000001, -0.5))
        assertEquals("0:00", ExtraRules.duration(0))
        assertEquals("0:42", ExtraRules.duration(41_600))
        assertEquals("3:00", ExtraRules.duration(ExtraLimits.MAX_VOICE_MS))
    }

    @Test
    fun zu4_onlyRealCoordinates() {
        assertTrue(ExtraRules.validCoordinates(51.05, 13.74))
        assertFalse(ExtraRules.validCoordinates(0.0, 0.0))
        assertFalse(ExtraRules.validCoordinates(91.0, 13.0))
        assertFalse(ExtraRules.validCoordinates(51.0, -181.0))
        assertFalse(ExtraRules.validCoordinates(Double.NaN, 13.0))
        assertFalse(ExtraRules.validCoordinates(51.0, Double.POSITIVE_INFINITY))
    }

    @Test
    fun notesAndAddressesAreCleanedAndCapped() {
        assertEquals("Turnbeutel mitgeben", ExtraRules.cleanNote("\nTurnbeutel mitgeben  \n"))
        assertEquals("  eingerückt", ExtraRules.cleanNote("  eingerückt"))
        assertEquals(ExtraLimits.MAX_NOTE_CHARS, ExtraRules.cleanNote("x".repeat(10_000)).length)
        assertEquals("Hauptstraße 1, Dresden", ExtraRules.cleanAddress("  Hauptstraße 1,\n  Dresden "))
        assertEquals(ExtraLimits.MAX_ADDRESS_CHARS, ExtraRules.cleanAddress("y".repeat(1_000)).length)
    }

    @Test
    fun summaryNamesWhatATaskCarries() {
        val stamp = Stamp(1, 0, "d")
        fun extra(kind: ExtraKind, n: Int, text: String = "", deleted: Boolean = false) =
            ItemExtra("$kind$n", "i", kind, text = text, createdMs = 1, createdBy = "m", deleted = deleted, stamp = stamp)
        assertEquals("", ExtraViews.summary(emptyList()))
        assertEquals(
            "Notiz · Ort · 2 Fotos · 1 Sprachnotiz · 1 Link",
            ExtraViews.summary(
                listOf(
                    extra(ExtraKind.NOTE, 0, "x"),
                    extra(ExtraKind.PLACE, 0, "Schule"),
                    extra(ExtraKind.PHOTO, 0),
                    extra(ExtraKind.PHOTO, 1),
                    extra(ExtraKind.PHOTO, 2, deleted = true),
                    extra(ExtraKind.VOICE, 0),
                    extra(ExtraKind.LINK, 0, "https://a.de"),
                ),
            ),
        )
    }

    @Test
    fun zu5_limitsPerTask() {
        val stamp = Stamp(1, 0, "d")
        val photos = (0 until ExtraLimits.MAX_PHOTOS).map {
            ItemExtra("p$it", "i", ExtraKind.PHOTO, createdMs = 1, createdBy = "m", stamp = stamp)
        }
        assertFalse(ExtraLimits.roomFor(ExtraKind.PHOTO, photos))
        assertTrue(ExtraLimits.roomFor(ExtraKind.PHOTO, photos.drop(1)))
        assertTrue(ExtraLimits.roomFor(ExtraKind.PHOTO, photos.mapIndexed { i, p -> if (i == 0) p.copy(deleted = true) else p }))
        assertTrue(ExtraLimits.roomFor(ExtraKind.LINK, photos))
        assertTrue(ExtraLimits.roomFor(ExtraKind.NOTE, photos))
    }
}
