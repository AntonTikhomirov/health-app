package com.tikhomirov.zdorovyak.vitals

import com.tikhomirov.zdorovyak.data.BpReading
import com.tikhomirov.zdorovyak.data.GlucoseReading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VitalsTest {
    private val t = 20_800L
    private fun bp(day: Long, slot: BpSlot, sys: Int, dia: Int, pulse: Int? = null) = BpReading(day = day, slot = slot.name, sys = sys, dia = dia, pulse = pulse)

    @Test fun bpLevelsAtBoundaries() {
        assertEquals(BpLevel.NORMAL, Vitals.bpLevel(119, 69))
        assertEquals(BpLevel.ELEVATED, Vitals.bpLevel(120, 69))
        assertEquals(BpLevel.ELEVATED, Vitals.bpLevel(134, 84))
        assertEquals(BpLevel.HIGH, Vitals.bpLevel(135, 70))
        assertEquals(BpLevel.HIGH, Vitals.bpLevel(118, 85))   // решает худшее число
        assertEquals(BpLevel.SEVERE, Vitals.bpLevel(180, 80))
        assertEquals(BpLevel.SEVERE, Vitals.bpLevel(150, 110))
        assertEquals(BpLevel.LOW, Vitals.bpLevel(88, 60))
        assertEquals(BpLevel.HIGH, Vitals.bpLevel(150, 55))   // высокое верхнее важнее низкого нижнего
    }

    @Test fun glucoseDependsOnCalibration() {
        assertEquals(GlucoseLevel.LOW, Vitals.glucoseLevel(3.8, false))
        assertEquals(GlucoseLevel.NORMAL, Vitals.glucoseLevel(6.0, false))
        assertEquals(GlucoseLevel.ELEVATED, Vitals.glucoseLevel(6.1, false))
        assertEquals(GlucoseLevel.HIGH, Vitals.glucoseLevel(7.0, false))
        assertEquals(GlucoseLevel.NORMAL, Vitals.glucoseLevel(5.5, true))
        assertEquals(GlucoseLevel.ELEVATED, Vitals.glucoseLevel(5.6, true))
        assertEquals(GlucoseLevel.HIGH, Vitals.glucoseLevel(6.1, true))
    }

    @Test fun repeatedReadingsDoNotOutweighOtherSlots() {
        val l = listOf(bp(t, BpSlot.AM, 150, 90, 70), bp(t, BpSlot.AM, 150, 90, 72), bp(t, BpSlot.AM, 150, 90), bp(t, BpSlot.PM, 130, 80))
        val s = Vitals.summary(l, t - 6, t)!!
        assertEquals(140, s.all.sys); assertEquals(85, s.all.dia); assertEquals(1, s.days)
        assertEquals(150, s.am!!.sys); assertEquals(71, s.am!!.pulse); assertEquals(130, s.pm!!.sys)
        assertNull(Vitals.summary(l, t - 6, t - 1))
    }

    @Test fun diaryKeepsTodayAndYesterdayAndSortsNewestFirst() {
        val d = Vitals.diary(listOf(bp(t - 5, BpSlot.PM, 128, 79)), listOf(GlucoseReading(t - 3, 5.4)), t)
        assertEquals(listOf(t, t - 1, t - 3, t - 5), d.map { it.day })
        assertEquals(5.4, d[2].glucose!!, 0.0); assertNull(d[3].am); assertEquals(128, d[3].pm!!.sys)
    }

    @Test fun typing() {
        fun int(s: String) = s.fold("") { a, c -> Vitals.typeInt(a, c) }
        assertEquals("138", int("138")); assertEquals("80", int("080"))
        assertTrue(Vitals.complete("88")); assertTrue(Vitals.complete("138")); assertTrue(!Vitals.complete("13")); assertTrue(!Vitals.complete("8"))
        fun gl(s: String) = s.fold("") { a, c -> Vitals.typeGlucose(a, c) }
        assertEquals("5,6", gl("56")); assertEquals("5,6", gl("5,6")); assertEquals("5,6", gl("5,67"))
        assertEquals("12,4", gl("124")); assertEquals("12", gl("12")); assertEquals("", gl(",")); assertEquals("5,0", gl("50"))
    }

    @Test fun validation() {
        assertNull(Vitals.bpError(138, 88, null)); assertNull(Vitals.bpError(138, 88, 70))
        assertNotNull(Vitals.bpError(138, null, null)); assertNotNull(Vitals.bpError(88, 138, null)); assertNotNull(Vitals.bpError(138, 88, 7))
        assertNull(Vitals.glucoseError(5.6)); assertNotNull(Vitals.glucoseError(0.5)); assertNotNull(Vitals.glucoseError(null))
    }

    @Test fun remindersOnlyForWhatIsMissing() {
        assertNull(Vitals.reminder(BpSlot.AM, true, true)); assertNull(Vitals.reminder(BpSlot.PM, true, false))
        assertEquals("Сахар натощак", Vitals.reminder(BpSlot.AM, true, false)!!.first)
        assertEquals("Утреннее давление", Vitals.reminder(BpSlot.AM, false, true)!!.first)
        assertEquals("Вечернее давление", Vitals.reminder(BpSlot.PM, false, true)!!.first)
    }

    @Test fun coachSeesWeekAndDoesNotJudgeOneDay() {
        assertEquals("", Vitals.coachLines(emptyList(), emptyList(), t, false))
        val one = Vitals.coachLines(listOf(bp(t, BpSlot.AM, 150, 95)), emptyList(), t, false)
        assertTrue(one, "150/95" in one && "мало дней" in one)
        val three = Vitals.coachLines((0..2).map { bp(t - it, BpSlot.AM, 140, 88) }, listOf(GlucoseReading(t, 6.4)), t, false)
        assertTrue(three, "уровень: высокое" in three && "6.4" in three)
    }
}
