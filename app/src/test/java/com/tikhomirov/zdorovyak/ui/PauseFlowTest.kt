package com.tikhomirov.zdorovyak.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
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

/** Пауза целиком: голод → чувство → потребность → альтернатива → «уже отпустило» → «Отпустило»; запись в журнале. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w393dp-h873dp-xhdpi")
class PauseFlowTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun has(text: String) = rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    private fun click(text: String) { rule.waitForIdle(); rule.onAllNodesWithText(text).onFirst().performSemanticsAction(SemanticsActions.OnClick) }

    @Test fun pauseLetGo() {
        click("Пауза")
        rule.waitUntil(5_000) { has("Насколько ты сейчас голоден?") }; rule.shot("40-pause")
        click("Дальше")
        rule.waitUntil(5_000) { has("Что ты сейчас чувствуешь?") }
        click("Напряжение")
        click("Дальше")
        rule.waitUntil(5_000) { has("Чего на самом деле хочется?") }; rule.shot("41-need")
        click("Успокоиться")
        rule.waitUntil(5_000) { has("Что попробуешь вместо еды?") }
        click("Выйти пройтись 10 минут")
        click("Запустить 10 минут")
        rule.waitUntil(5_000) { has("Уже отпустило") }
        click("Уже отпустило")
        rule.waitUntil(5_000) { has("Как сейчас?") }
        click("Отпустило")
        rule.waitUntil(5_000) { has("Отпустило. Это и есть навык.") }

        val app = rule.activity.application as App
        rule.waitUntil(5_000) { runBlocking { app.db.pause().range(0, Long.MAX_VALUE).any { it.outcome != null } } }
        val all = runBlocking { app.db.pause().range(0, Long.MAX_VALUE) }
        val log = all.single()
        assertEquals("LET_GO", log.outcome)
        assertEquals("CALM", log.need)
        assertEquals("walk", log.altId)
        assertEquals("Напряжение", log.feeling)
        rule.onNodeWithText("Готово").performClick()
        rule.waitUntil(5_000) { has("Тянет к еде не от голода") }
    }

    @Test fun hubStartsProgram() {
        click("Программа «Пауза» на 8 недель")
        rule.waitUntil(5_000) { has("Перестать заедать стресс") }
        click("Начать 8 недель")
        rule.waitUntil(5_000) { has("НЕДЕЛЯ 1 ИЗ 8") }; rule.shot("42-hub")
        assert(has("Замечать"))
    }
}
