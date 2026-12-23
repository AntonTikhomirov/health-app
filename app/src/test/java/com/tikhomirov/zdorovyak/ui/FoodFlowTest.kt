package com.tikhomirov.zdorovyak.ui

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performTextInput
import com.tikhomirov.zdorovyak.App
import com.tikhomirov.zdorovyak.MainActivity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Еда целиком: приём → поиск → граммы → запись → оценка → правка. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w393dp-h873dp-xhdpi")
class FoodFlowTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun entries() = runBlocking { (rule.activity.application as App).db.food().range(today(), today()) }

    @Test fun logRateAndEdit() {
        rule.tab("Еда"); rule.tap("Записать еду")
        rule.await("Что едим?"); rule.shot("20-meal"); rule.tap("Обед")
        rule.await("Как записать?"); rule.shot("21-how"); rule.tap("Найти в списке")
        rule.onNode(hasSetTextAction()).performTextInput("гречка отварная 200")
        rule.waitUntil(15_000) { rule.has("Гречка отварная") }
        rule.shot("22-search"); rule.tap("Гречка отварная")
        rule.await("Проверь граммы"); rule.await("200 г")
        rule.desc("Больше: Гречка отварная"); rule.await("210 г")

        rule.shot("23-check")

        // Введённое, но ещё не записанное тоже не теряется
        rule.activityRule.scenario.recreate()
        rule.await("210 г")

        rule.tap("Записать обед")
        rule.await("Плохо"); rule.shot("24-review")
        assertEquals(210.0, entries().single().grams, 0.0); assertEquals("Обед", entries().single().meal)
        rule.scrollTo("Добавить салат, 200 г"); rule.tap("Добавить салат, 200 г")
        rule.waitUntil(15_000) { entries().size == 2 }
        rule.waitUntil(15_000) { !rule.has("Добавить салат, 200 г") }

        rule.shot("25-review-salad")
        rule.tap("Изменить"); rule.await("Проверь граммы")
        rule.scrollTo("Салат из огурцов и помидоров"); rule.tap("Салат из огурцов и помидоров")
        rule.shot("26-item"); rule.scrollTo("Убрать продукт"); rule.tap("Убрать продукт")
        rule.await("Обед, правка"); rule.tap("Сохранить")
        rule.waitUntil(15_000) { entries().size == 1 }
        rule.await("Готово"); rule.tap("Готово")
        rule.await("Записать еду"); rule.shot("27-food-day")
    }

    @Test fun weightByButtons() {
        rule.tab("Тело"); rule.tap("Записать вес")
        rule.await("80,0"); rule.tap("+1"); rule.tap("−0,1"); rule.await("80,9")
        rule.tap("Сохранить")
        rule.await("Записать вес")
        assertEquals(80.9, runBlocking { (rule.activity.application as App).db.body().weightsSince(0).single().weightKg }, 0.001)
    }
}
