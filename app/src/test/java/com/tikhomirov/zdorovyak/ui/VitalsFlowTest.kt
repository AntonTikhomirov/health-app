package com.tikhomirov.zdorovyak.ui

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.tikhomirov.zdorovyak.App
import com.tikhomirov.zdorovyak.MainActivity
import com.tikhomirov.zdorovyak.data.BpReading
import com.tikhomirov.zdorovyak.data.GlucoseReading
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Дневник давления и сахара: ввод с «Сегодня», второй замер, дозапись за вчера, замена и удаление, графики. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w393dp-h873dp-xhdpi")
class VitalsFlowTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val app get() = rule.activity.application as App
    private fun type(s: String) = s.forEach { rule.desc(if (it == ',') "Запятая" else "Цифра $it") }

    @Test fun recordBpTwiceAndGlucose() = with(rule) {
        desc("Сегодня, утро: записать давление"); await("Верхнее")
        onNodeWithText("Сохранить").assertIsNotEnabled()
        type("1428871"); shot("50-bp")   // курсор сам переходит: 142, 88, 71
        tap("Сохранить"); await("142/88"); await("Высокое"); shot("51-bp-done")
        tap("Ещё замер через минуту"); await("Верхнее"); type("13684"); tap("Сохранить")
        await("139/86"); await("Утро, среднее из 2"); tap("Готово")
        await("139/86")

        desc("Сегодня, сахар: записать"); await("ммоль/л"); type("58"); await("5,8"); shot("52-glucose")
        tap("Сохранить"); await("В норме"); tap("Готово"); await("5,8")
        shot("53-today")

        val v = app.db.vitals(); val t = today()
        assertEquals(listOf(142, 136), runBlocking { v.bpOn(t, "AM") }.map { it.sys })
        assertEquals(listOf(71, null), runBlocking { v.bpOn(t, "AM") }.map { it.pulse })
        assertEquals(5.8, runBlocking { v.glucoseOn(t) }!!.mmol, 0.0)

        // Замена и удаление сахара
        desc("Сегодня, сахар: 5,8, в норме"); await("Заменить"); type("6,4"); tap("Заменить"); await("Выше нормы"); tap("Готово")
        assertEquals(6.4, runBlocking { v.glucoseOn(t) }!!.mmol, 0.0)
        desc("Сегодня, сахар: 6,4, выше нормы"); await("Удалить запись"); tap("Удалить запись"); await("Дневник")
        assertNull(runBlocking { v.glucoseOn(t) })
    }

    @Test fun diaryWithHistoryAndBackfill() = with(rule) {
        val t = today()
        runBlocking {
            (2L..25L).filter { it != 9L }.forEach { d ->
                app.db.vitals().insertBp(BpReading(day = t - d, slot = "AM", sys = (134 + d * 7 % 11).toInt(), dia = (84 + d * 5 % 7).toInt(), pulse = 68))
                app.db.vitals().insertBp(BpReading(day = t - d, slot = "PM", sys = (127 + d * 3 % 10).toInt(), dia = (79 + d * 3 % 6).toInt()))
                app.db.vitals().saveGlucose(GlucoseReading(t - d, 5.6 + (d * 3 % 9) / 10.0))
            }
        }
        tab("Тело"); scrollTo("Давление и сахар"); shot("54-body"); tap("Давление и сахар")
        await("Давление, среднее за 7 дней"); shot("55-diary")
        scrollTo("Сахар натощак"); shot("56-diary-sugar")
        // Дописываем вчерашний вечер прямо из таблицы и возвращаемся в дневник
        scrollTo("ЗАПИСИ"); shot("57-table")
        desc("Вчера, вечер: записать давление"); await("Давление, вчера"); type("12979"); tap("Сохранить"); await("129/79"); tap("Готово")
        await("Давление и сахар")
        assertEquals(129, runBlocking { app.db.vitals().bpOn(t - 1, "PM") }.single().sys)
        desc("Вчера, вечер: 129/79, чуть выше нормы"); await("Записано: 129/79"); desc("Удалить замер 129/79")
        waitUntil(5_000) { runBlocking { app.db.vitals().bpOn(t - 1, "PM") }.isEmpty() }
        desc("Назад"); await("Записать давление")
        scrollTo("По цельной крови"); shot("58-reminders"); tap("По цельной крови")
        assertEquals(true, app.settings.glucoseWholeBlood.value)
        desc("Назад"); await("Записать вес")
    }
}
