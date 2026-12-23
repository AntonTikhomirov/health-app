package com.tikhomirov.zdorovyak.ui

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import com.tikhomirov.zdorovyak.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Прокликивает приложение без телефона: все вкладки, составление программы без ИИ,
 * полную тренировку-прикидку с сохранением, коуч, анализы, настройки. По дороге снимает экраны в build/screens.
 * Диалоги с полями ввода здесь не открываем: в Robolectric они не «засыпают» (проблема среды, не приложения).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w393dp-h873dp-xhdpi")
class SmokeTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun clickThroughApp() = with(rule) {
        onNodeWithText("Здоровяк").assertExists()
        shot("01-today-empty")
        tab("Тело"); onNodeWithText("Записать вес").assertExists()
        tap("Записать вес"); await("80,0"); shot("02-weight"); tap("+1"); tap("Сохранить"); await("Записать вес")
        tab("Еда"); onNodeWithText("Записать еду").assertExists()

        // Силовые: экран настройки → базовый план (ключа Claude нет)
        tab("Силовые"); await("Настройка силовой программы"); shot("03-setup")
        scrollTo("Составить программу"); tap("Составить программу")
        await("Ключ Claude не задан — использую базовый план.")
        // Ждём, пока план сохранится (снэкбар), иначе «Закрыть» успевает раньше записи в базу и экран остаётся пустым
        await("Собран базовый план (без ИИ)")
        scrollTo("Закрыть"); tap("Закрыть")
        await("Дни: Пн-Ср-Пт")
        shot("04-training")
        waitUntil(15_000) { has("Начать тренировку") || has("Тренировка вне плана") }
        scrollTo("на этой неделе"); scrollTo("базовая"); scrollTo("Прочая активность")
        tap("Прочая активность"); await("Насколько тяжело"); shot("05-other"); desc("Назад")
        await("Дни: Пн-Ср-Пт")

        // Тренировка-прикидка целиком: подход за подходом, оценка «Нормально»
        waitUntil(15_000) { has("Начать тренировку") || has("Тренировка вне плана") }
        tap(if (has("Начать тренировку")) "Начать тренировку" else "Тренировка вне плана")
        await("Записи пока нет. Каждый подход сохранится сразу."); shot("06-workout-list")
        tap("Начать тренировку")
        var sets = 0; var rated = 0
        while (!has("Завершить тренировку")) {
            check(sets < 40)
            waitUntil(15_000) { onAllNodesWithTextStart("Записать подход") || has("Как далось?") || has("Завершить тренировку") }
            when {
                has("Как далось?") -> { if (rated == 0) shot("09-feel"); tap("Нормально"); rated++; waitUntil(15_000) { !has("Как далось?") } }
                onAllNodesWithTextStart("Записать подход") -> {
                    if (sets == 0) {
                        shot("07-set"); desc("Больше вес")
                    }
                    sets++
                    tap("Записать подход", substring = true)
                    waitUntil(15_000) { has("Отдых") || has("Как далось?") }
                    if (has("Отдых")) { if (sets == 1) shot("08-rest"); tap("Начать раньше") }
                }
            }
        }
        shot("10-workout-list-done")
        tap("Завершить тренировку"); await("ЧТО ДАЛЬШЕ"); shot("11-done")
        scrollTo("Вес подтверждён", substring = true)
        tap("Закрыть")

        // Дневник: запись открывается, видны подходы и выводы движка (история приходит из Room асинхронно)
        scrollTo("упр. · ", substring = true); tap("упр. · ", substring = true)
        await("ЧТО ИЗМЕНИЛОСЬ НА СЛЕДУЮЩИЙ РАЗ")
        runOnUiThread { activity.onBackPressedDispatcher.onBackPressed() }
        waitForIdle()

        // Коуч
        tab("Коуч"); shot("12-coach")
        onNodeWithText("Что коуч помнит").assertExists(); onNodeWithText("Разбери мой день").assertExists()
        tap("Текст")
        onNodeWithText("Напишите или надиктуйте…").performTextInput("Привет"); await("Отправить")

        // Анализы: из «Тела» открывается отдельный экран
        tab("Тело"); shot("13-body")
        scrollTo("Анализы"); tap("Анализы")
        await("PDF или фото"); onNodeWithText("Не диагноз", substring = true).assertExists(); shot("14-labs")
        desc("Назад"); await("Записать вес")

        // Сегодня: тренировка уже записана
        tab("Сегодня"); await("Тренировка сделана"); shot("15-today")
        onNodeWithText("ккал осталось из", substring = true).assertExists()

        // Настройки
        desc("Настройки"); shot("16-settings")
        onNodeWithText("CLAUDE API").assertExists()
        scrollTo("СОСТАВ ТЕЛА"); onNodeWithText("Нормы по сухой массе").assertExists(); shot("17-settings-body")
        scrollTo("ГОЛОС КОУЧА"); onNodeWithText("Google на телефоне").assertExists()
        scrollTo("Войти в Garmin")
        desc("Назад"); await("Здоровяк")
    }

    private fun AppRule.onAllNodesWithTextStart(t: String) =
        onAllNodes(androidx.compose.ui.test.hasText(t, substring = true)).fetchSemanticsNodes().isNotEmpty()
}
