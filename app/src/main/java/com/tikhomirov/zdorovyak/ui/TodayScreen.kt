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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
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
import com.tikhomirov.zdorovyak.ui.theme.Manrope
import com.tikhomirov.zdorovyak.strength.CalDay
import com.tikhomirov.zdorovyak.strength.DayStatus
import com.tikhomirov.zdorovyak.strength.Schedule
import androidx.compose.foundation.clickable
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Restaurant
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
                onPause: () -> Unit = {}, onPauseHub: () -> Unit = {}) {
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
    LaunchedEffect(program, cal?.todayDay?.status) { session = app.training.nextSession(profile) }

    var sheetDay by remember { mutableStateOf<CalDay?>(null) }
    val photos by app.db.body().photos().collectAsState(initial = null)

    val greet = when (LocalTime.now().hour) { in 5..11 -> "Доброе утро"; in 12..17 -> "Добрый день"; else -> "Добрый вечер" }
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 0.7.0: шапка с живым «северным сиянием» — лайм и лаванда медленно плывут за приветствием
        AuroraBox(Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(28.dp)), a = Z.Lime, b = Z.Calm, strength = 0.14f) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 10.dp)) {
                Text(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", ru)).uppercase(), color = Z.Lime, fontSize = 11.sp,
                    fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                Text("$greet,\n${profile.name}", fontSize = 34.sp, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp,
                    lineHeight = 38.sp)
            }
        }

        PauseHero(onPause = onPause, onHub = onPauseHub)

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

        // Подсказка коуча: последняя непрочитанная за 2 дня
        val nudges by app.settings.nudges.collectAsState()
        nudges.lastOrNull { !it.dismissed && it.day >= today() - 1 }?.let { n ->
            val praise = n.kind == com.tikhomirov.zdorovyak.coach.NudgeKind.PRAISE.name
            val c = if (praise) Z.Lime else Z.Protein
            ZCard(accent = c) {
                CardHeader(n.title, Icons.Filled.Psychology, c)
                Text(n.text, color = Z.Text, fontSize = 15.sp, lineHeight = 21.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { scope.launch { app.nudges.toChat(n); onOpenTab(Tab.COACH) } }) { Text("Ответить коучу") }
                    TextButton(onClick = { app.nudges.dismiss(n) }) { Text("Понятно") }
                }
            }
        }

        // Питание: кольца КБЖУ
        ZCard(accent = Z.Lime, modifier = Modifier.clickable { onOpenTab(Tab.FOOD) }) {
            CardHeader("Питание", Icons.Filled.Restaurant, Z.Lime) {
                TextButton(onClick = { onOpenTab(Tab.FOOD) }) { Text("+ Еда") }
            }
            val dt = rememberDayTarget(today())
            NutritionRings(
                Macros(food.sumOf { it.kcal }, food.sumOf { it.protein }, food.sumOf { it.fat }, food.sumOf { it.carbs }),
                dt.target,
                compact = true,
            )
            ActivityBurnRow(dt)
        }

        // Тренировка: что по календарю сегодня
        ZCard(accent = Z.Orange) {
            CardHeader("Силовая", Icons.Filled.FitnessCenter, Z.Orange) {
                cal?.let { c ->
                    val total = Schedule.weekPlanTotal(c.days, Schedule.weekStart(c.today))
                    Pill("неделя ${c.discipline.thisWeek.done}/$total", Z.Orange)
                }
            }
            cal?.let { c -> WeekStrip(c, Schedule.weekStart(c.today), onWeek = null) { sheetDay = it } }
            val s = session
            val t = cal?.todayDay
            when {
                program == null -> {
                    Muted("Программы пока нет. Выберите дни и инвентарь — ИИ соберёт план, движок посчитает веса.")
                    OutlinedButton(onClick = { onOpenTab(Tab.TRAINING) }) { Text("Настроить") }
                }
                t?.status == DayStatus.DONE || t?.status == DayStatus.DONE_MANUAL || t?.status == DayStatus.REPLACED -> {
                    Text("Сегодня сделано. Так держать.", color = Z.Lime, fontFamily = Manrope, fontWeight = FontWeight.Bold)
                    cal.next?.let { Muted("Следующая — ${dayName(it.day)}${it.planDay?.let { p -> ", день $p" } ?: ""}.") }
                    if (t.status == DayStatus.DONE) TextButton(onClick = { sheetDay = t }) { Text("Посмотреть запись") }
                }
                t?.status == DayStatus.TODAY && s != null -> {
                    Text("Сегодня день ${s.dayName}${if (s.calibration) " · прикидка" else ""}${if (s.deload) " · разгрузка" else ""}",
                        color = Z.Orange, fontFamily = Manrope, fontWeight = FontWeight.Bold)
                    s.labourNote?.let { Muted(it) }
                    s.items.forEach { it2 ->
                        val w = if (it2.state.weightKg > 0) " · ${it2.state.weightKg.r1()} кг" else ""
                        Muted("${it2.exercise.nameRu}: ${it2.sets}×${it2.state.targetReps}$w${it2.skippedReason?.let { r -> " (пропуск: $r)" } ?: ""}")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onStartWorkout, colors = ButtonDefaults.buttonColors(containerColor = Z.Orange, contentColor = Z.OnAccent)) { Text("Начать") }
                        OutlinedButton(onClick = { sheetDay = t }) { Text("Перенести / пропуск") }
                    }
                }
                else -> {
                    val n = cal?.next
                    Text(when (t?.status) {
                        DayStatus.SKIPPED -> "Сегодня пропуск."
                        DayStatus.EXCUSED -> "Сегодня без тренировки — уважительная причина."
                        DayStatus.MOVED -> "Тренировка перенесена."
                        else -> "Сегодня день отдыха."
                    }, fontFamily = Manrope, fontWeight = FontWeight.Bold)
                    n?.let { Muted("Следующая — ${dayName(it.day)}${it.planDay?.let { p -> ", день $p" } ?: ""}. Восстановление — тоже часть тренировки.") }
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

        // Вес
        ZCard(modifier = Modifier.clickable { onOpenTab(Tab.BODY) }) {
            CardHeader("Вес", Icons.Filled.MonitorWeight, Z.Text) { weights.firstOrNull()?.let { Muted(dayLabel(it.day)) } }
            if (weights.isEmpty()) Muted("Записей нет")
            else {
                Row {
                    Big("${weights.first().weightKg.r1()} кг")
                    val week = weights.firstOrNull { it.day <= weights.first().day - 7 }
                    week?.let {
                        val d = weights.first().weightKg - it.weightKg
                        Spacer(Modifier.width(8.dp))
                        Muted("${if (d >= 0) "+" else ""}${d.r1()} за неделю", Modifier.padding(top = 12.dp))
                    }
                }
                Sparkline(weights.take(30).reversed().map { it.weightKg }, Z.Lime, Modifier.fillMaxWidth().height(48.dp))
            }
            profile.targetWeightKg?.let { Muted("Цель: ${it.r1()} кг") }
        }
        Spacer(Modifier.height(80.dp))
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
