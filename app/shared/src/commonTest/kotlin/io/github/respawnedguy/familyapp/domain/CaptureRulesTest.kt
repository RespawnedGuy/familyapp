package io.github.respawnedguy.familyapp.domain

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CaptureRulesTest {
    private val rules = CaptureRules()
    private val friday = LocalDate(2026, 11, 20)
    private val s = Stamp(0, 0, "d")
    private val mia = Member("m1", "Mia", 1, MemberKind.CHILD, stamp = s)
    private val ben = Member("m2", "Ben", 2, MemberKind.CHILD, stamp = s)
    private val members = listOf(mia, ben)

    @Test
    fun nameAndDateAreSuggestedWithReasons() {
        val r = rules.analyze("Mia braucht bis Donnerstag neue Hausschuhe", members, friday)
        assertEquals("m1", r.concerns)
        assertEquals(LocalDate(2026, 11, 26), r.due)
        assertEquals(listOf("Name „Mia“ im Text", "„Donnerstag“ → Do 26.11."), r.reasons)
    }

    @Test
    fun genitiveAndLowercaseMatch() {
        assertEquals("m2", rules.analyze("bens Turnbeutel waschen", members, friday).concerns)
        assertEquals("m1", rules.analyze("Mias Zeugnis unterschreiben", members, friday).concerns)
    }

    @Test
    fun nameInsideAnotherWordDoesNotMatch() =
        assertNull(rules.analyze("Benzin tanken, Miami buchen", members, friday).concerns)

    @Test
    fun twoNamesSuggestNobody() {
        val r = rules.analyze("Mia und Ben zum Zahnarzt", members, friday)
        assertNull(r.concerns)
        assertTrue(r.reasons.single().startsWith("Mehrere Namen erkannt"))
    }

    @Test
    fun twoDatesSuggestNoDate() {
        val r = rules.analyze("Elternabend am 3.12. oder am 10.12.", members, friday)
        assertNull(r.due)
        assertTrue(r.reasons.first().startsWith("Mehrere Daten erkannt"))
    }

    @Test
    fun nothingFoundMeansNoReasons() =
        assertEquals(Suggestions(), rules.analyze("Milch kaufen", members, friday))

    // ---- Appointment or deadline (04.12.2026: "Weihnachtsmarkt am 12.12." was a deadline) ----------

    @Test
    fun amBeforeADateWithoutTimeIsAnAllDayAppointment() {
        val r = rules.analyze("Weihnachtsmarkt am 12.12.", members, friday)
        assertEquals(ItemKind.EVENT, r.kind)
        assertNull(r.time)
        assertEquals(LocalDate(2026, 12, 12), r.due)
        assertEquals(listOf("„12.12.“ → Sa 12.12.", "„am“ vor dem Datum → Termin, ganztags"), r.reasons)
    }

    @Test
    fun bisBeforeADateIsADeadlineEvenWithATime() {
        assertEquals(ItemKind.TASK, rules.analyze("Mia braucht bis Donnerstag neue Hausschuhe", members, friday).kind)
        val r = rules.analyze("Formular bis Mittwoch 12 Uhr zurückgeben", members, friday)
        assertEquals(ItemKind.TASK, r.kind)
        assertNull(r.time, "the time belongs to the deadline, not to an appointment")
        assertEquals(LocalDate(2026, 11, 25), r.due)
        assertEquals("Frist vor dem Datum → Aufgabe, die Uhrzeit bleibt im Titel", r.reasons.first())
    }

    @Test
    fun aToDoVerbKeepsItATask() {
        assertEquals(ItemKind.TASK, rules.analyze("Zahnarzt anrufen am Montag", members, friday).kind)
        assertEquals(ItemKind.TASK, rules.analyze("Wichteln am 18.12., Geschenk besorgen", members, friday).kind)
        assertEquals(ItemKind.TASK, rules.analyze("Geburtstag Oma 8. Januar", members, friday).kind, "bare date")
    }

    @Test
    fun deadlineWordsAndWeekdaysBetween() {
        assertEquals(ItemKind.TASK, rules.analyze("Abgabe Referat am 14.12.", members, friday).kind)
        assertEquals(ItemKind.TASK, rules.analyze("Zettel bis Freitag, den 27.11. abgeben", members, friday).kind)
        assertEquals(ItemKind.EVENT, rules.analyze("Basar am Sa. 28.11.", members, friday).kind)
        assertEquals(ItemKind.EVENT, rules.analyze("Krippenspiel am Sonntag, den 20.12.", members, friday).kind)
        assertEquals(ItemKind.EVENT, rules.analyze("Sportfest am Do", members, friday).kind)
    }

    @Test
    fun allDayAppointmentWithSeveralNamesHasThemAllTakingPart() {
        val r = rules.analyze("Mia und Ben am 12.12. Weihnachtsmarkt", members, friday)
        assertEquals(ItemKind.EVENT, r.kind)
        assertEquals(listOf("m1", "m2"), r.participants)
        assertNull(r.concerns)
    }

    @Test
    fun twoDatesAskButStayAnAppointmentWhenBothAreAm() {
        val r = rules.analyze("Elternabend am 3.12. oder am 10.12.", members, friday)
        assertEquals(ItemKind.EVENT, r.kind)
        assertNull(r.due)
        assertEquals(ItemKind.TASK, rules.analyze("Kita geschlossen vom 23.12. bis 2.1.", members, friday).kind)
    }
}
