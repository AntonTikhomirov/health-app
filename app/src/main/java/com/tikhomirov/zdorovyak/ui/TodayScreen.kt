package com.tikhomirov.zdorovyak.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tikhomirov.zdorovyak.strength.SessionPlan
import com.tikhomirov.zdorovyak.ui.theme.Z
import com.tikhomirov.zdorovyak.vitals.BpSlot
import com.tikhomirov.zdorovyak.ui.theme.Manrope
import com.tikhomirov.zdorovyak.strength.CalDay
import com.tikhomirov.zdorovyak.strength.DayStatus
import androidx.compose.foundation.clickable
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Spa
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun TodayScreen(modifier: Modifier, onOpenTab: (Tab) -> Unit, onStartWorkout: () -> Unit, onPhoto: () -> Unit = {},
                onPause: () -> Unit = {}, onPauseHub: () -> Unit = {}, onFood: () -> Unit = {}, onWeight: () -> Unit = {},
                onBp: (Long, BpSlot) -> Unit = { _, _ -> }, onGlucose: (Long) -> Unit = {}, onVitals: () -> Unit = {}) {
    val app = LocalApp.current
    val snack = LocalSnack.current
    val scope = rememberCoroutineScope()
    val profile by app.settings.profile.collectAsState()
    val food by app.db.food().forDay(today()).collectAsState(initial = emptyList())
    val weights by app.db.body().weights().collectAsState(initial = emptyList())
    val garmin by app.db.garmin().day(today()).collectAsState(initial = null)
    val program by app.db.training().activeProgram().collectAsState(initial = null)
    var session by remember { mutableStateOf<SessionPlan?>(null) }
    var syncing by remember { mutableStateOf(false) }

    val cal = rememberCalendar()
    val draft by app.db.training().unfinished().collectAsState(initial = null)
    LaunchedEffect(program, cal?.todayDay?.status, draft == null) { session = app.training.nextSession(profile) }

    var sheetDay by remember { mutableStateOf<CalDay?>(null) }
    val photos by app.db.body().photos().collectAsState(initial = null)

    val greet = when (LocalTime.now().hour) { in 5..11 -> "Доброе утро"; in 12..17 -> "Добрый день"; else -> "Добрый вечер" }
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ScreenTitle("$greet, ${profile.name}", LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", ru)).replaceFirstChar { it.uppercase() })

        ResumeCard(onContinue = onStartWorkout)

        ZCard {
            KcalLeft(food, rememberDayTarget(today()))
            BigButton("Записать еду", onClick = onFood)
        }

        VitalsTodayCard(onBp, onGlucose, onVitals)

        // Силовая: одна кнопка в день тренировки, строка — в остальные дни
        val s = session
        val t = cal?.todayDay
        when {
            draft != null -> {}   // идёт тренировка — выше уже есть карточка «Продолжить»
            program == null -> BigRow("Настроить силовые", icon = Icons.Filled.FitnessCenter, accent = Z.Orange,
                sub = "Выбрать дни и инвентарь, программу составит ИИ") { onOpenTab(Tab.TRAINING) }
            t?.status == DayStatus.TODAY && s != null -> {
                BigButton("Начать тренировку", color = Z.Orange, onClick = onStartWorkout,
                    sub = "День ${s.dayName}, упражнений ${s.items.count { it.skippedReason == null }}" + (if (s.calibration) ", прикидка" else "") + if (s.deload) ", разгрузка" else "")
                BigSecondary("Перенести или пропустить") { sheetDay = t }
            }
            t?.status == DayStatus.DONE || t?.status == DayStatus.DONE_MANUAL || t?.status == DayStatus.REPLACED ->
                BigRow("Тренировка сделана", icon = Icons.Filled.FitnessCenter, accent = Z.Lime,
                    sub = cal.next?.let { "Следующая ${dayName(it.day)}${it.planDay?.let { p -> ", день $p" } ?: ""}" }) { sheetDay = t }
            else -> BigRow(when (t?.status) {
                DayStatus.SKIPPED -> "Сегодня пропуск"
                DayStatus.EXCUSED -> "Сегодня без тренировки"
                DayStatus.MOVED -> "Тренировка перенесена"
                else -> "Сегодня отдых"
            }, icon = Icons.Filled.FitnessCenter, accent = Z.Orange,
                sub = cal?.next?.let { "Следующая ${dayName(it.day)}${it.planDay?.let { p -> ", день $p" } ?: ""}" }) { onOpenTab(Tab.TRAINING) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
            BigTile("Вес", weights.firstOrNull()?.let { "${it.weightKg.r1()} кг, ${dayLabel(it.day).lowercase()}" } ?: "Записей нет",
                Modifier.weight(1f).fillMaxHeight(), Icons.Filled.MonitorWeight, Z.Lime, onWeight)
            BigTile("Пауза", "Тянет к еде не от голода", Modifier.weight(1f).fillMaxHeight(), Icons.Filled.Spa, Z.Calm, onPause)
        }
        val stage = com.tikhomirov.zdorovyak.pause.Pause.stage(app.settings.pause.collectAsState().value.startDay, today())
        BigSecondary(if (stage == null) "Программа «Пауза» на 8 недель" else "Моя программа «Пауза»", color = Z.Calm, onClick = onPauseHub)

        // Подсказка коуча: последняя непрочитанная за 2 дня
        val nudges by app.settings.nudges.collectAsState()
        nudges.lastOrNull { !it.dismissed && it.day >= today() - 1 }?.let { n ->
            val praise = n.kind == com.tikhomirov.zdorovyak.coach.NudgeKind.PRAISE.name
            val c = if (praise) Z.Lime else Z.Protein
            ZCard(accent = c) {
                CardHeader(n.title, Icons.Filled.Psychology, c)
                Text(n.text, color = Z.Text, fontSize = 15.sp, lineHeight = 21.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionButton(onClick = { scope.launch { app.nudges.toChat(n); onOpenTab(Tab.COACH) } }) { Text("Ответить коучу") }
                    TextButton(onClick = { app.nudges.dismiss(n) }) { Text("Понятно") }
                }
            }
        }

        // Пора сделать фото прогресса — тонкая плашка, а не карточка: это напоминание, а не раздел
        photos?.let { ph ->
            val last = ph.maxOfOrNull { it.day }
            if (com.tikhomirov.zdorovyak.body.BodyPhotos.due(last, profile.photoEveryDays)) {
                Row(Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp)).background(Z.Protein.copy(alpha = 0.12f))
                    .clickable(onClick = onPhoto).padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    androidx.compose.material3.Icon(Icons.Filled.CameraAlt, null, tint = Z.Protein, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(if (last == null) "Сделайте первые фото прогресса" else "Пора обновить фото прогресса: ${today() - last} дн.",
                        Modifier.weight(1f), color = Z.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("Снять", color = Z.Protein, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        // Восстановление (Garmin)
        ZCard(accent = Z.Blue) {
            CardHeader("Восстановление", Icons.Filled.Bedtime, Z.Blue) {
                if (app.garmin.isLoggedIn) TextButton(enabled = !syncing, onClick = {
                    syncing = true
                    scope.launch {
                        runCatching { app.garmin.sync(3) }.onSuccess(snack).onFailure { snack(it.message ?: "Ошибка Garmin") }
                        syncing = false
                    }
                }) { Text(if (syncing) "…" else "Обновить") }
            }
            val g = garmin
            if (g == null) Muted(if (app.garmin.isLoggedIn) "Нет данных за сегодня, нажмите «Обновить»." else "Подключите Garmin в настройках, чтобы видеть сон, Body Battery, HRV и стресс.")
            else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BentoTile(g.sleepMinutes?.let { "${it / 60}:${"%02d".format(it % 60)}" } ?: "–", "сон" + (g.sleepScore?.let { " · оценка $it" } ?: ""), Z.Blue, Modifier.weight(1f), Z.Bg.copy(alpha = 0.55f))
                    BentoTile(g.bodyBatteryHigh?.toString() ?: "–", "Body Battery", Z.Lime, Modifier.weight(1f), Z.Bg.copy(alpha = 0.55f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BentoTile(g.hrvAvg?.toString() ?: "–", "HRV" + (g.restingHr?.let { " · пульс $it" } ?: ""), Z.Text, Modifier.weight(1f), Z.Bg.copy(alpha = 0.55f))
                    BentoTile(g.stressAvg?.toString() ?: "–", "стресс" + (g.stressAvg?.let { if (it >= 40) " · высокий" else "" } ?: ""), if ((g.stressAvg ?: 0) >= 40) Z.Fat else Z.Text, Modifier.weight(1f), Z.Bg.copy(alpha = 0.55f))
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
    sheetDay?.let { d -> DaySheet(d, today(), onStartWorkout = onStartWorkout, onDismiss = { sheetDay = null }) }
}

private fun dayName(day: Long): String {
    val d = LocalDate.ofEpochDay(day)
    return when (day - today()) {
        1L -> "завтра"
        2L -> "послезавтра"
        else -> d.format(DateTimeFormatter.ofPattern("EEEE", ru))
    }
}
