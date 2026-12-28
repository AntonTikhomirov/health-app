package com.tikhomirov.zdorovyak.nutrition

import com.tikhomirov.zdorovyak.data.FoodEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MealRatingTest {
    private val base = FoodBase.parse(File("src/main/assets/foods_ru.tsv").reader())
    private fun f(name: String, g: Double, meal: String = "Обед"): FoodEntry {
        val b = base.foods.first { it.name == name }
        return FoodEntry(day = 0, time = 0, meal = meal, name = name, grams = g, kcal = b.kcal100 * g / 100, protein = b.protein100 * g / 100, fat = b.fat100 * g / 100, carbs = b.carbs100 * g / 100)
    }
    private fun rate(meal: String, vararg x: Pair<String, Double>) = MealRating.rate(meal, x.map { f(it.first, it.second, meal) }, 2200.0)

    @Test fun balancedLunchIsGreat() {
        val r = rate("Обед", "Гречка отварная" to 200.0, "Куриная грудка отварная" to 150.0, "Помидор" to 100.0, "Огурец" to 100.0)
        assertEquals(MealRating.Level.GREAT, r.level)
        assertTrue(r.bad.isEmpty()); assertFalse(r.addVeg); assertEquals(null, r.tip)
        assertTrue(r.good.any { "половина дневной нормы" in it })
    }

    @Test fun lunchWithoutVegetablesAsksForThem() {
        val r = rate("Обед", "Гречка отварная" to 200.0, "Куриная грудка отварная" to 150.0, "Масло сливочное 82,5%" to 10.0)
        assertTrue(r.bad.any { it.startsWith("Овощей почти нет") }); assertTrue(r.addVeg)
        assertEquals(MealRating.Level.GOOD, r.level)
    }

    @Test fun dumplingsWithSourCreamAreWeakest() {
        val r = rate("Ужин", "Пельмени магазинные (сваренные)" to 350.0, "Сметана 20%" to 60.0)
        assertTrue(r.bad.any { "Калорий на" in it }); assertTrue(r.bad.any { "Жира" in it })
        assertTrue(r.level == MealRating.Level.SOSO || r.level == MealRating.Level.WEAK)
    }

    @Test fun breakfastDoesNotDemandVegetables() {
        val r = rate("Завтрак", "Овсяная каша на молоке 2,5%" to 250.0, "Банан" to 120.0)
        assertFalse(r.addVeg); assertTrue(r.bad.none { "Овощей" in it }); assertTrue(r.good.any { it.startsWith("Фрукты") })
        assertTrue(r.bad.any { "Белка всего" in it })
    }

    @Test fun cookiesSnack() {
        val r = rate("Перекус", "Печенье сахарное" to 60.0, "Чай без сахара" to 250.0)
        assertTrue(r.bad.any { it.startsWith("Сладкое") }); assertFalse(r.addVeg)
        assertFalse(r.good.any { it.startsWith("Белка") })
    }

    @Test fun teaIsNotRated() = assertEquals(MealRating.Level.NONE, rate("Перекус", "Чай без сахара" to 250.0).level)
    @Test fun emptyMealIsNotRated() = assertEquals(MealRating.Level.NONE, MealRating.rate("Обед", emptyList(), 2200.0).level)

    @Test fun lookalikeNames() {
        fun t(n: String) = FoodGroups.of(n)
        assertFalse("печень — не печенье", t("Печень говяжья жареная").sweet)
        assertTrue(t("Печенье овсяное").sweet)
        assertFalse("сливки — не слива", t("Сливки 10%").fruit)
        assertFalse(t("Чай без сахара").sweet); assertFalse(t("Кока-кола без сахара").sweet); assertTrue(t("Кока-кола").sweet)
        assertFalse("сладкий перец — овощ", t("Перец сладкий красный").sweet); assertEquals(1.0, t("Перец сладкий красный").veg, 0.0)
        assertEquals(0.0, t("Пирожок печёный с капустой").veg, 0.0)
        assertEquals(0.0, t("Картофель отварной").veg, 0.0)
        assertEquals(0.0, t("Кетчуп").veg, 0.0); assertEquals(0.0, t("Зелёный чай").veg, 0.0); assertEquals(0.0, t("Томатный сок").veg, 0.0)
        assertFalse(t("Медальоны из говядины").sweet); assertTrue(t("Мёд").sweet)
        assertFalse(t("Протеиновый батончик").sweet); assertFalse(t("Сок яблочный").fruit)
        assertEquals(1.0, t("Салат из свежих овощей с маслом").veg, 0.0); assertEquals(0.0, t("Оливье").veg, 0.0)
        assertTrue(t("Сосиски молочные").processed); assertFalse(t("Крабовый салат").veg > 0)
        assertFalse(t("Овсянка с бананом").fruit); assertFalse(t("Ромштекс").alcohol); assertFalse(t("Виноград").alcohol)
    }
}
