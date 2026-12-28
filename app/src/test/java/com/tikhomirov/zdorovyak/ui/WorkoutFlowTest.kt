package com.tikhomirov.zdorovyak.ui

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.tikhomirov.zdorovyak.App
import com.tikhomirov.zdorovyak.MainActivity
import com.tikhomirov.zdorovyak.ai.ClaudeClient
import com.tikhomirov.zdorovyak.strength.Feel
import com.tikhomirov.zdorovyak.strength.TrainingRepo
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Главная жалоба до 0.9.0: экран погас — введённое пропало. Здесь проверяем, что подход лежит в базе сразу. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w393dp-h873dp-xhdpi")
class WorkoutFlowTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val app get() = rule.activity.application as App
    private val profile get() = app.settings.profile.value

    @Before fun program() { app.settings.screeningPassed = true; runBlocking { app.training.buildProgram(profile) } }

    private fun openWorkout() {
        rule.tab("Силовые")
        rule.waitUntil(15_000) { rule.has("Начать тренировку") || rule.has("Тренировка вне плана") }
        rule.tap(if (rule.has("Начать тренировку")) "Начать тренировку" else "Тренировка вне плана")
        rule.await("Записи пока нет. Каждый подход сохранится сразу.")
    }

    @Test fun setIsSavedAtOnceAndSurvivesRestart() {
        openWorkout()
        assertNull("до первого подхода черновика нет", runBlocking { app.training.draft() })
        rule.tap("Начать тренировку")
        rule.await("Записать подход 1")
        rule.desc("Больше вес"); rule.desc("Больше повторов")
        rule.tap("Записать подход 1")
        rule.await("Подход 1 записан")

        // Другой экземпляр репозитория читает ту же базу — как приложение после перезапуска
        val d = runBlocking { TrainingRepo(app.db, ClaudeClient(app.settings)).draft() }
        assertNotNull(d); assertEquals(1, d!!.setCount)
        val set = d.sets.values.single().single()

        // Активность пересоздана: вернулись на отдых, запись на месте
        rule.activityRule.scenario.recreate()
        rule.await("Подход 1 записан")

        // Исправление заменяет подход, а не добавляет второй
        rule.tap("Исправить"); rule.await("Сохранить исправление")
        rule.desc("Меньше повторов"); rule.tap("Сохранить исправление")
        rule.await("Подход 1 записан")
        val fixed = runBlocking { app.training.draft()!!.sets.values.single().single() }
        assertEquals(set.reps - 1, fixed.reps)

        // Ушли с экрана: карточка на «Сегодня» возвращает к тому же упражнению
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.await("Записано 1 подход, всё сохранено.")
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.tab("Сегодня"); rule.await("Тренировка идёт"); rule.shot("30-resume")
        rule.tap("Продолжить")
        rule.await("Подход 1 записан")
    }

    @Test fun unratedExerciseIsLoggedButKeepsItsTarget() = runBlocking {
        val s = app.training.nextSession(profile)!!
        val (a, b) = s.items.filter { it.skippedReason == null }.take(2)
        val before = app.db.training().statesNow().associateBy { it.exerciseId }
        val now = System.currentTimeMillis()
        repeat(a.sets) { app.training.saveSet(s, a.exercise.id, it, a.state.weightKg, a.state.targetReps, now) }
        app.training.saveFeel(a.exercise.id, Feel.NORMAL, 0)
        app.training.saveSet(s, b.exercise.id, 0, b.state.weightKg, 9, now)
        val msgs = app.training.finishDraft(profile)
        assertNull(app.training.draft())
        val after = app.db.training().statesNow().associateBy { it.exerciseId }
        assertEquals(1, after[a.plan.exerciseId]!!.calibrationSessions)
        assertEquals(before[b.plan.exerciseId], after[b.plan.exerciseId])
        assertTrue(msgs.any { it.startsWith(b.exercise.nameRu) && "цель не меняем" in it })
        val log = app.training.workoutLogsOn(today()).single()
        assertEquals(a.sets + 1, log.sets)
    }

    @Test fun rebuildKeepsStartedWorkoutAndDiscardRemovesIt() = runBlocking {
        val s = app.training.nextSession(profile)!!
        val id = s.items.first { it.skippedReason == null }.exercise.id
        app.training.saveSet(s, id, 0, 10.0, 10, System.currentTimeMillis())
        app.training.buildProgram(profile)
        assertNull(app.training.draft())
        assertEquals(1, app.training.workoutLogsOn(today()).single().sets)

        app.training.saveSet(app.training.nextSession(profile)!!, id, 0, 10.0, 10, System.currentTimeMillis())
        app.training.discardDraft()
        assertNull(app.training.draft())
        assertEquals(1, app.training.workoutLogsOn(today()).size)
    }

    @Test fun forgottenWorkoutDoesNotLastAllNight() = runBlocking {
        val s = app.training.nextSession(profile)!!
        val start = System.currentTimeMillis() - 10 * 3600_000L
        repeat(3) { app.training.saveSet(s, s.items[0].exercise.id, it, 10.0, 10, start) }
        app.training.finishDraft(profile)
        assertEquals(9L, app.db.training().lastWorkouts(1).single().let { (it.finishedAt!! - it.startedAt) / 60_000 })
    }
}
