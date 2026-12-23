package com.tikhomirov.zdorovyak.nutrition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class BodyCompTest {
    private val today = 1000L

    @Test fun rfmMatchesFormula() {
        // 64 − 20 × 183 / 120 = 33,5
        assertEquals(33.5, BodyComp.rfm(Sex.M, 183.0, 120.0), 1e-9)
        assertEquals(45.5, BodyComp.rfm(Sex.F, 183.0, 120.0), 1e-9)
    }

    @Test fun navyMatchesReference() {
        // Мужчина 180 см, талия 90, шея 40 → ≈ 18,4 % (формула Hodgdon–Beckett, метрика)
        val p = BodyComp.navy(Sex.M, 180.0, 90.0, 40.0)!!
        assertTrue("navy=$p", abs(p - 18.4) < 0.2)
        assertNull(BodyComp.navy(Sex.M, 180.0, 40.0, 40.0))
        assertNull(BodyComp.navy(Sex.F, 165.0, 80.0, 33.0))          // женщине нужны бёдра
        assertNotNull(BodyComp.navy(Sex.F, 165.0, 80.0, 33.0, 100.0))
    }

    @Test fun katchMcArdle() {
        assertEquals(370 + 21.6 * 78, BodyComp.bmrKatch(78.0), 1e-9)
    }

    @Test fun antonByWaistOnly() {
        // Рост 183, вес 117, талия 120 → RFM 33,5 %, сухая масса ≈ 77,8 кг, BMR ≈ 2051
        val e = BodyComp.estimate(Sex.M, 183, 117.0, today, waist = today to 120.0)!!
        assertEquals(BodyComp.Source.RFM, e.source)
        assertEquals(33.5, e.fatPct, 1e-9)
        assertEquals(77.8, e.leanKg, 0.05)
        assertEquals(2051.0, BodyComp.bmrKatch(e.leanKg), 1.0)
    }

    @Test fun priorityManualScaleNavyRfm() {
        val w = today to 120.0; val n = today to 45.0
        assertEquals(BodyComp.Source.MANUAL,
            BodyComp.estimate(Sex.M, 183, 117.0, today, manualPct = 30.0, scaleFat = today to 28.0, waist = w, neck = n)!!.source)
        assertEquals(BodyComp.Source.SCALE,
            BodyComp.estimate(Sex.M, 183, 117.0, today, scaleFat = today to 28.0, waist = w, neck = n)!!.source)
        assertEquals(BodyComp.Source.NAVY, BodyComp.estimate(Sex.M, 183, 117.0, today, waist = w, neck = n)!!.source)
        assertEquals(BodyComp.Source.RFM, BodyComp.estimate(Sex.M, 183, 117.0, today, waist = w)!!.source)
    }

    @Test fun staleAndInsaneDataIgnored() {
        assertNull(BodyComp.estimate(Sex.M, 183, 117.0, today))
        assertNull(BodyComp.estimate(Sex.M, 183, 117.0, today, waist = (today - 200) to 120.0))
        // Старые весы игнорируются, свежая талия — работает
        assertEquals(BodyComp.Source.RFM,
            BodyComp.estimate(Sex.M, 183, 117.0, today, scaleFat = (today - 200) to 25.0, waist = today to 120.0)!!.source)
        // Ручной ввод вне 3–60 % не принимается
        assertEquals(BodyComp.Source.RFM, BodyComp.estimate(Sex.M, 183, 117.0, today, manualPct = 90.0, waist = today to 120.0)!!.source)
    }

    @Test fun antonTargetsByLeanMass() {
        val lean = 117.0 * (1 - 0.335)
        val base = TargetInput(
            sex = Sex.M, ageYears = 50, heightCm = 183, weightKg = 117.0, targetWeightKg = null,
            activity = Activity.LIGHT, goal = GoalMode.LOSE, rateKgPerWeek = 0.5, proteinPerKg = 1.8,
            activitySeparate = true,
        )
        val byLean = NutritionMath.targets(base.copy(leanKg = lean))
        assertEquals(2051, byLean.bmr)
        assertEquals((2.2 * lean).toInt(), byLean.protein)       // 171
        assertTrue(byLean.fat >= lean.toInt())                     // ≥ 1 г/кг сухой массы
        val sum = byLean.protein * 4 + byLean.fat * 9 + byLean.carbs * 4
        assertTrue("макросы сходятся с калориями: $sum vs ${byLean.kcal}", abs(sum - byLean.kcal) <= 10)
        // Без сухой массы — по-старому (Миффлин, белок от веса)
        val byWeight = NutritionMath.targets(base)
        assertEquals(2069, byWeight.bmr)
        assertEquals((1.8 * 117).toInt() + 1, byWeight.protein)
    }
}
