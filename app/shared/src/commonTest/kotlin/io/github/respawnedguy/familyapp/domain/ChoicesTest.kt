package io.github.respawnedguy.familyapp.domain

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Premise of 31.12.2026: a choice that would change nothing is not offered. */
class ChoicesTest {
    private val s = Stamp(0, 0, "d")
    private val lisa = Member("m1", "Lisa", 0, stamp = s)
    private val ben = Member("m2", "Ben", 1, MemberKind.CHILD, stamp = s)
    private val alone = FamilyData(deviceId = "d", selfId = "m1", members = listOf(lisa))
    private val two = alone.copy(members = listOf(lisa, ben))
    private val task = Item("i1", "Hausschuhe", Source.TEXT, 0, "m1", stamp = s)
    private val day = LocalDate(2026, 12, 31)

    @Test
    fun personNeedsSomebodyToChooseFrom() {
        assertTrue(Choices.person(two, null, allowNone = false))
        assertFalse(Choices.person(alone, null, allowNone = false))
        assertFalse(Choices.person(alone, "m1", allowNone = false))
    }

    @Test
    fun aPersonSetEarlierCanStillBeTakenOff() {
        assertTrue(Choices.person(alone, "m1", allowNone = true))
        assertFalse(Choices.person(alone, "weg", allowNone = true))
    }

    @Test
    fun noDateIsOfferedOnce() {
        assertTrue(Choices.noDate(task))
        assertTrue(Choices.noDate(task.copy(due = day, dueDecided = true)))
        assertFalse(Choices.noDate(task.copy(dueDecided = true)))
    }

    @Test
    fun allDayIsNotOfferedForAnAllDayAppointment() {
        val event = task.copy(kind = ItemKind.EVENT, due = day)
        assertTrue(Choices.allDay(task))
        assertTrue(Choices.allDay(event.copy(time = LocalTime(14, 0))))
        assertFalse(Choices.allDay(event))
    }

    @Test
    fun savingAPersonNeedsANameAndAChange() {
        assertFalse(Choices.saveMember(null, " ", 0, MemberKind.ADULT))
        assertTrue(Choices.saveMember(null, "Oma", 0, MemberKind.ADULT))
        assertFalse(Choices.saveMember(ben, "Ben ", 1, MemberKind.CHILD))
        assertTrue(Choices.saveMember(ben, "Ben", 2, MemberKind.CHILD))
        assertFalse(Choices.saveMember(ben, "", 2, MemberKind.CHILD))
    }
}
