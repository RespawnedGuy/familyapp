package io.github.respawnedguy.familyapp.domain

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TimeParserTest {
    private val p = TimeParser()

    private fun times(text: String) = p.find(text).map { it.time }

    @Test
    fun commonSpokenAndWrittenForms() {
        assertEquals(listOf(LocalTime(14, 30)), times("Zahnarzt 14:30"))
        assertEquals(listOf(LocalTime(9, 0)), times("um 9 Uhr Elternabend"))
        assertEquals(listOf(LocalTime(16, 45)), times("Training 16.45 Uhr"))
        assertEquals(listOf(LocalTime(8, 15)), times("8 Uhr 15 Abfahrt"))
        assertEquals(listOf(LocalTime(7, 5)), times("Bus 7:05"))
        assertEquals(listOf(LocalTime(18, 0)), times("18 UHR"))
    }

    @Test
    fun phraseIsKeptForTheReasonLine() = assertEquals("9 Uhr", p.find("um 9 Uhr Elternabend").single().phrase)

    @Test
    fun datesPricesAndCountsAreNoTimes() {
        assertTrue(times("Rechnung vom 14.12. über 14,30 €").isEmpty())
        assertTrue(times("Elternabend am 3.12.2026").isEmpty())
        assertTrue(times("14.30 überweisen").isEmpty())
        assertTrue(times("25:00 und 12:75").isEmpty())
        assertTrue(times("2 Uhren kaufen").isEmpty())
    }

    @Test
    fun rangeGivesItsStart() {
        assertEquals(listOf(LocalTime(14, 0)), times("Elternsprechtag von 14 bis 18 Uhr"))
        assertEquals(listOf(LocalTime(14, 0)), times("Basar 14-16 Uhr"))
        assertEquals(listOf(LocalTime(16, 30)), times("Chor 16:30–17:30"))
        assertEquals(listOf(LocalTime(7, 30)), times("Kita 7.30 bis 16 Uhr"))
        assertEquals("14 bis 18 Uhr", p.find("von 14 bis 18 Uhr").single().phrase)
    }

    @Test
    fun umWithADotAndEveningWords() {
        assertEquals(listOf(LocalTime(15, 30)), times("Basteln am Donnerstag um 15.30"))
        assertEquals(listOf(LocalTime(20, 0)), times("Kino 8 Uhr abends"))
        assertEquals(listOf(LocalTime(15, 0)), times("3 Uhr nachmittags Kaffee"))
        assertTrue(times("um 12.50 € erhöht").isEmpty())
        assertTrue(times("Kita vom 23.12. bis 2.1.").isEmpty())
        assertTrue(times("halb 8").isEmpty(), "morning or evening is a guess")
    }

    @Test
    fun severalTimesInTextOrderWithoutDuplicates() {
        assertEquals(listOf(LocalTime(8, 0), LocalTime(16, 0)), times("Bringen 8 Uhr, abholen 16:00, wirklich 8:00"))
    }

    @Test
    fun oneTimeMakesAnAppointmentWithEveryoneNamed() {
        val s = Stamp(0, 0, "d")
        val members = listOf(
            Member("l", "Lisa", 1, stamp = s), Member("m", "Mia", 2, MemberKind.CHILD, stamp = s), Member("b", "Ben", 3, MemberKind.CHILD, stamp = s),
        )
        val r = CaptureRules().analyze("Lisa mit Mia und Ben morgen um 14 Uhr zum Kinderarzt", members, LocalDate(2026, 11, 29))
        assertEquals(LocalTime(14, 0), r.time)
        assertEquals(listOf("l", "m", "b"), r.participants)
        assertNull(r.concerns)
        assertEquals(LocalDate(2026, 11, 30), r.due)
        assertEquals(listOf("„14 Uhr“ → Termin um 14:00", "Dabei: Lisa, Mia, Ben", "„morgen“ → Mo 30.11."), r.reasons)

        val two = CaptureRules().analyze("Mia 8 Uhr oder 9 Uhr", members, LocalDate(2026, 11, 29))
        assertNull(two.time)
        assertEquals("m", two.concerns)
        assertTrue(two.participants.isEmpty())
        assertEquals("Mehrere Uhrzeiten erkannt (8 Uhr, 9 Uhr), bitte wählen", two.reasons.first())

        val without = CaptureRules().analyze("Lisa und Mia Schuhe kaufen", members, LocalDate(2026, 11, 29))
        assertTrue(without.participants.isEmpty())
        assertNull(without.time)
    }
}
