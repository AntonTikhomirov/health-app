package com.tikhomirov.zdorovyak.pause

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PauseTest {
    private val mon = LocalDate.of(2026, 12, 7).toEpochDay()   // понедельник

    @Test fun stagesByWeek() {
        assertNull(Pause.stage(null, mon))
        assertEquals(1, Pause.stage(mon, mon)!!.week)
        assertEquals("Замечать", Pause.stage(mon, mon + 6)!!.title)
        assertEquals(2, Pause.stage(mon, mon + 7)!!.week)
        assertEquals("Пауза", Pause.stage(mon, mon + 14)!!.title)
        assertEquals("Награды и праздники", Pause.stage(mon, mon + 28)!!.title)
        assertEquals(8, Pause.stage(mon, mon + 55)!!.week)
        assertEquals("Поддержка", Pause.stage(mon, mon + 56)!!.title)
    }

    @Test fun hungerThreshold() {
        assertFalse(Pause.isHunger(6))
        assertTrue(Pause.isHunger(7))
    }

    @Test fun altsForNeedCustomFirst() {
        val all = DEFAULT_ALTS + Alt("my", "Погладить кота", Need.CALM.name, 5, custom = true)
        val calm = Pause.altsFor(Need.CALM, all)
        assertEquals("my", calm.first().id)
        assertTrue(calm.all { it.need == Need.CALM.name })
        Need.entries.forEach { assertTrue("нет альтернатив для $it", Pause.altsFor(it, DEFAULT_ALTS).isNotEmpty()) }
    }

    @Test fun statsCountAwarenessNotAbstinence() {
        val tags = listOf(Pause.Tag(mon, 13, Why.HUNGER), Pause.Tag(mon, 21, Why.STRESS), Pause.Tag(mon, 22, Why.REWARD), Pause.Tag(mon + 1, 21, Why.STRESS))
        val pauses = listOf(Pause.P(mon, 21, Outcome.LET_GO), Pause.P(mon, 22, Outcome.MINDFUL), Pause.P(mon + 1, 21, Outcome.ATE),
            Pause.P(mon + 1, 12, Outcome.HUNGRY), Pause.P(mon + 2, 20, null))
        val s = Pause.stats(6, tags, pauses)
        assertEquals(4, s.tagged)
        assertEquals(3, s.emotional)
        assertEquals(75, s.emotionalPct)
        assertEquals(3, s.pauses)            // «это был голод» и брошенная не считаются
        assertEquals(67, s.awarePct)         // отпустило + осознанно = 2 из 3
        assertEquals(Why.STRESS, s.top)
    }

    @Test fun fewDataNoTriggers() {
        val tags = listOf(Pause.Tag(mon, 21, Why.STRESS), Pause.Tag(mon, 22, Why.STRESS))
        assertTrue(Pause.triggers(tags, (mon..mon + 6).toList(), emptyMap()).isEmpty())
    }

    @Test fun eveningAndStressTriggers() {
        val days = (mon..mon + 13).toList()
        // стрессовые дни: пн, вт, ср каждой недели (6 дней), в них заедание вечером; в остальные — почти нет
        val stressDays = days.filter { LocalDate.ofEpochDay(it).dayOfWeek.value <= 3 }
        val garmin = days.associateWith { Pause.Day(if (it in stressDays) 55 else 25, 450) }
        val tags = stressDays.map { Pause.Tag(it, 21, Why.STRESS) } + Pause.Tag(mon + 4, 15, Why.BOREDOM)
        val t = Pause.triggers(tags, days, garmin)
        assertTrue(t.joinToString(), t.any { it.startsWith("Чаще всего — «стресс»") })
        assertTrue(t.joinToString(), t.any { it.startsWith("Вечер") })
        assertTrue(t.joinToString(), t.any { it.startsWith("В дни с высоким стрессом") })
        assertFalse(t.joinToString(), t.any { it.startsWith("После короткого сна") })
    }

    @Test fun tenseDay() {
        assertTrue(Pause.tenseDay(45, 480))
        assertTrue(Pause.tenseDay(20, 300))
        assertFalse(Pause.tenseDay(30, 420))
        assertFalse(Pause.tenseDay(null, null))
    }
}
