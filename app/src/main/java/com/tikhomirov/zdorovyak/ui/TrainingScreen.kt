package com.tikhomirov.zdorovyak.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tikhomirov.zdorovyak.data.Profile
import com.tikhomirov.zdorovyak.strength.Catalog
import com.tikhomirov.zdorovyak.ui.theme.Z
import com.tikhomirov.zdorovyak.strength.CalDay
import com.tikhomirov.zdorovyak.strength.DayStatus
import com.tikhomirov.zdorovyak.strength.Schedule
import com.tikhomirov.zdorovyak.strength.repsText
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.FitnessCenter
import kotlinx.coroutines.launch

@Composable
fun TrainingScreen(modifier: Modifier, onStartWorkout: () -> Unit, onOther: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val profile by app.settings.profile.collectAsState()
    val programEntity by app.db.training().activeProgram().collectAsState(initial = null)
    val workouts by app.db.training().finishedWorkouts().collectAsState(initial = emptyList())
    val others by app.db.training().others().collectAsState(initial = emptyList())
    val states by app.db.training().states().collectAsState(initial = emptyList())
    val cardio by app.db.garmin().lastActivities(10).collectAsState(initial = emptyList())
    var setupOpen by remember { mutableStateOf(false) }
    val draft by app.db.training().unfinished().collectAsState(initial = null)
    var loaded by remember { mutableStateOf(false) }
    var scheduleOpen by remember { mutableStateOf(false) }
    var sheetDay by remember { mutableStateOf<CalDay?>(null) }
    var weekStart by remember { mutableStateOf(Schedule.weekStart(today())) }
    var openLog by remember { mutableStateOf<Long?>(null) }
    var logLimit by remember { mutableStateOf(10) }
    var logs by remember { mutableStateOf<List<com.tikhomirov.zdorovyak.strength.WorkoutLog>>(emptyList()) }
    LaunchedEffect(workouts, logLimit) { logs = workouts.take(logLimit).mapNotNull { app.training.workoutLog(it.id) } }

    LaunchedEffect(programEntity) { loaded = true }

    // Первый запуск: сразу показываем настройку. Фиксируем это в setupOpen, иначе после нажатия «Составить»
    // (screeningPassed = true, профиль сохранён) экран переключится и отменит составление программы на полпути.
    val autoSetup = loaded && programEntity == null && !app.settings.screeningPassed
    LaunchedEffect(autoSetup) { if (autoSetup) setupOpen = true }
    if (setupOpen || autoSetup) {
        ProgramSetup(profile, onDone = { setupOpen = false }, modifier = modifier)
    } else {
        val plan = app.training.parsePlan(programEntity)
        val cal = rememberCalendar()
        val stateMap = states.associateBy { it.exerciseId }
        LazyColumn(modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (draft != null) item { ResumeCard(onContinue = onStartWorkout) }
            cal?.let { c ->
                item {
                    ZCard {
                        CardHeader("Дни: ${Schedule.describe(profile.weekdays)}", null, Z.Orange) {
                            TextButton(onClick = { scheduleOpen = true }) { Text("Изменить") }
                        }
                        WeekStrip(c, weekStart, onWeek = { weekStart = it }) { sheetDay = it }
                        Muted("Нажмите на день, чтобы отметить, перенести или посмотреть запись.")
                    }
                }
            }
            if (plan == null) item {
                BigButton("Составить программу", color = Z.Orange, sub = "Дни, инвентарь, ограничения") { setupOpen = true }
            } else if (draft == null) item {
                val t = cal?.todayDay
                val planned = t?.status == DayStatus.TODAY
                val dayName = if (planned) t?.planDay else cal?.next?.planDay
                val names = plan.days.firstOrNull { it.name == dayName }?.exercises.orEmpty().mapNotNull { pe ->
                    (stateMap[pe.exerciseId]?.variantId?.let { Catalog[it] } ?: Catalog[pe.exerciseId])?.nameRu }
                ZCard {
                    ScreenTitle(when {
                        planned -> "Сегодня день ${t?.planDay ?: ""}"
                        t?.status == DayStatus.DONE -> "Сегодня сделано"
                        else -> "Сегодня отдых"
                    }, if (planned) names.joinToString(", ") else cal?.next?.let { n ->
                        "Следующая: ${n.date.format(java.time.format.DateTimeFormatter.ofPattern("EEEE, d MMMM", ru))}, день ${n.planDay ?: ""}\n" + names.joinToString(", ") })
                    if (planned) BigButton("Начать тренировку", color = Z.Orange, onClick = onStartWorkout)
                    else BigSecondary("Тренировка вне плана", onClick = onStartWorkout)
                }
            }
            item { BigRow("Прочая активность", icon = Icons.Filled.Construction, accent = Z.Sand, sub = "Дрова, стройка, переноска", onClick = onOther) }
            cal?.let { c ->
                item {
                    ZCard {
                        CardHeader("Последние 5 недель", null, Z.Orange)
                        DisciplineRow(c)
                        WeeksGrid(c) { sheetDay = it }
                    }
                }
            }
            if (plan != null) item {
                ZCard {
                    CardHeader("Программа", Icons.Filled.FitnessCenter, Z.Orange) { Pill(if (plan.source == "ai") "составил ИИ" else "базовая", Z.Orange) }
                    if (plan.rationale.isNotBlank()) Muted(plan.rationale)
                    BigSecondary("Пересобрать") { setupOpen = true }
                }
            }
            plan?.days?.forEach { d ->
                item { SectionTitle("День ${d.name}${cal?.days?.firstOrNull { it.day >= today() && it.planDay == d.name && (it.status == DayStatus.TODAY || it.status == DayStatus.PLANNED) }?.let { " · ближайший: " + dayLabel(it.day) } ?: ""}") }
                item {
                    ZCard {
                        d.exercises.forEach { pe ->
                            val st = stateMap[pe.exerciseId]
                            val ex = st?.variantId?.let { Catalog[it] } ?: Catalog[pe.exerciseId]
                            Row(Modifier.fillMaxWidth()) {
                                Text(ex?.nameRu ?: pe.exerciseId, Modifier.weight(1f))
                                Muted(buildString {
                                    append("${st?.sets ?: pe.sets}×${repsText(ex?.id ?: pe.exerciseId, st?.targetReps ?: pe.repMin)}")
                                    if ((st?.weightKg ?: 0.0) > 0) append(" · ${st!!.weightKg.r1()} кг")
                                    if (st?.calibrated != true) append(" · прикидка")
                                })
                            }
                        }
                    }
                }
            }
            if (others.isNotEmpty()) item { SectionTitle("Прочая активность") }
            items(others.take(10), key = { "o${it.id}" }) { o ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(o.title)
                        Muted("${dayLabel(o.day)} · ${o.activeMinutes} мин · RPE ${o.rpe} · ${o.load} ед.${if (o.replacesWorkout) " · вместо тренировки" else ""}")
                    }
                    IconButton(onClick = { scope.launch { app.db.training().deleteOther(o) } }) { Icon(Icons.Filled.Delete, "Удалить", tint = Z.Muted) }
                }
            }
            if (cardio.isNotEmpty()) {
                item { SectionTitle("Кардио из Garmin") }
                items(cardio, key = { "g${it.activityId}" }) { a ->
                    Row(Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(a.name.ifBlank { a.type })
                            Muted(buildString {
                                append("${dayLabel(a.day)} · ${a.durationMin.r0()} мин")
                                a.distanceKm?.takeIf { it > 0.05 }?.let { append(" · ${it.r1()} км") }
                                a.avgHr?.let { append(" · пульс $it") }
                            })
                        }
                        a.trainingLoad?.let { Pill("нагрузка ${it.r0()}", Z.Blue) }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("Дневник тренировок", Modifier.weight(1f))
                    if (workouts.isNotEmpty()) Muted("всего ${workouts.size}")
                }
            }
            if (workouts.isEmpty()) item { Muted("Пока пусто. После первой тренировки здесь будут подходы, веса, оценки и что движок поменял на следующий раз.") }
            items(logs, key = { "w${it.workout.id}" }) { log -> WorkoutLogRow(log) { openLog = log.workout.id } }
            if (workouts.size > logLimit) item {
                BigSecondary("Показать ещё") { logLimit += 20 }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (scheduleOpen) ScheduleDialog(
        planDays = app.training.parsePlan(programEntity)?.days?.size,
        onDismiss = { scheduleOpen = false },
        onRebuild = { setupOpen = true },
    )
    sheetDay?.let { d -> DaySheet(d, today(), onStartWorkout = onStartWorkout, onDismiss = { sheetDay = null }) }
    openLog?.let { id -> WorkoutLogSheet(id) { openLog = null } }
}

@Composable
private fun ProgramSetup(profile: Profile, onDone: () -> Unit, modifier: Modifier) {
    val app = LocalApp.current
    val snack = LocalSnack.current
    val scope = rememberCoroutineScope()
    var inv by remember { mutableStateOf(profile.inventory) }
    var weekdays by remember { mutableStateOf(profile.weekdays) }
    val days = weekdays.size
    var minutes by remember { mutableStateOf(profile.sessionMinutes.toString()) }
    var limitations by remember { mutableStateOf(profile.limitations) }
    var experience by remember { mutableStateOf(profile.experience) }
    var kbText by remember { mutableStateOf(inv.kettlebells.joinToString(", ") { it.r1() }) }
    var dbMin by remember { mutableStateOf(inv.dbMin.r1()) }
    var dbMax by remember { mutableStateOf(inv.dbMax.r1()) }
    var dbStep by remember { mutableStateOf(inv.dbStep.r1()) }
    var bbMin by remember { mutableStateOf(inv.barbellMin.r1()) }
    var bbMax by remember { mutableStateOf(inv.barbellMax.r1()) }
    var bbStep by remember { mutableStateOf(inv.barbellStep.r1()) }
    val redFlags = listOf(
        "Боль или давление в груди при нагрузке",
        "Известные болезни сердца, аритмия",
        "Неконтролируемое давление",
        "Операция за последние 3 месяца",
        "Острая боль в спине или суставах сейчас",
    )
    val flags = remember { mutableStateListOf(*Array(redFlags.size) { false }) }
    var building by remember { mutableStateOf<String?>(null) }
    var log by remember { mutableStateOf<List<String>>(emptyList()) }

    Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ScreenTitle("Настройка силовой программы")
        Muted("ИИ выбирает упражнения из каталога, движок проверяет план и ведёт прогрессию. Первые 2 тренировки — прикидка весов без тестов на максимум.")

        SectionTitle("Инвентарь")
        CheckRow("Гантели разборные", inv.dumbbells) { inv = inv.copy(dumbbells = it) }
        if (inv.dumbbells) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NumField("от, кг", dbMin, { dbMin = it }, Modifier.weight(1f))
            NumField("до, кг", dbMax, { dbMax = it }, Modifier.weight(1f))
            NumField("шаг, кг", dbStep, { dbStep = it }, Modifier.weight(1f))
        }
        TextField1("Гири, кг через запятую (если есть)", kbText, { kbText = it })
        CheckRow("Штанга", inv.barbell) { inv = inv.copy(barbell = it) }
        if (inv.barbell) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NumField("гриф, кг", bbMin, { bbMin = it }, Modifier.weight(1f))
            NumField("макс, кг", bbMax, { bbMax = it }, Modifier.weight(1f))
            NumField("шаг, кг", bbStep, { bbStep = it }, Modifier.weight(1f))
        }
        CheckRow("Скамья", inv.bench) { inv = inv.copy(bench = it) }
        CheckRow("Турник", inv.pullupBar) { inv = inv.copy(pullupBar = it) }
        CheckRow("Резинки", inv.bands) { inv = inv.copy(bands = it) }
        CheckRow("Тренажёры / блоки (зал)", inv.machines) { inv = inv.copy(machines = it) }

        SectionTitle("Режим")
        Text("Дни тренировок")
        WeekdayPicker(weekdays) { weekdays = it }
        ScheduleHints(weekdays)
        NumField("Минут на тренировку", minutes, { minutes = it }, decimal = false)
        TextField1("Опыт (например: «год назад ходил в зал»)", experience, { experience = it })
        TextField1("Что беречь (колено, поясница, плечо…)", limitations, { limitations = it }, single = false)

        SectionTitle("Безопасность")
        Muted("Отметьте, если что-то из этого есть:")
        redFlags.forEachIndexed { i, f -> CheckRow(f, flags[i]) { flags[i] = it } }
        if (flags.any { it }) Text("Сначала обсудите нагрузки с врачом. Программу можно собрать, но начинайте только после его согласия.", color = Z.Red)

        building?.let { Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.padding(end = 12.dp)); Text(it) } }
        log.forEach { Muted(it) }
        BigButton("Составить программу", color = Z.Orange, enabled = building == null && days in 2..4, onClick = {
            val kbs = kbText.split(',', ';', ' ').mapNotNull { it.trim().replace(',', '.').toDoubleOrNull() }
            val inv2 = inv.copy(kettlebells = kbs,
                dbMin = dbMin.toDoubleOrNull() ?: inv.dbMin, dbMax = dbMax.toDoubleOrNull() ?: inv.dbMax,
                dbStep = dbStep.toDoubleOrNull()?.takeIf { it > 0 } ?: inv.dbStep,
                barbellMin = bbMin.toDoubleOrNull() ?: inv.barbellMin, barbellMax = bbMax.toDoubleOrNull() ?: inv.barbellMax,
                barbellStep = bbStep.toDoubleOrNull()?.takeIf { it > 0 } ?: inv.barbellStep)
            val p = profile.copy(inventory = inv2, trainingDays = days, trainingWeekdays = weekdays.sorted(),
                sessionMinutes = minutes.toIntOrNull() ?: 50, limitations = limitations, experience = experience)
            app.settings.saveProfile(p)
            app.settings.screeningPassed = true
            building = "Составляю…"
            scope.launch {
                runCatching { app.training.buildProgram(p) { building = it } }
                    .onSuccess { (plan, l) ->
                        log = l
                        snack(if (plan.source == "ai") "Программа готова" else "Собран базовый план (без ИИ)")
                        building = null
                        if (l.isEmpty() || plan.source == "ai") onDone()
                    }
                    .onFailure { building = null; snack(it.message ?: "Ошибка") }
            }
        })
        if (app.training.parsePlan(null) == null) BigSecondary("Закрыть", onClick = onDone)
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun CheckRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) = BigSwitch(text, checked, onChange = onChange)

/** Физтруд по дому: минуты и тяжесть кнопками. */
@Composable
fun OtherActivityScreen(onClose: () -> Unit) {
    val app = LocalApp.current
    val snack = LocalSnack.current
    val scope = rememberCoroutineScope()
    var title by rememberSaveable { mutableStateOf("") }
    var minutes by rememberSaveable { mutableStateOf(60) }
    var rpe by rememberSaveable { mutableStateOf(5) }
    var zones by rememberSaveable { mutableStateOf("") }
    var replaces by rememberSaveable { mutableStateOf(false) }
    val sel = zones.split(',').filter { it.isNotBlank() }.toSet()
    val load = minutes * rpe
    BackHandler { onClose() }
    BigScreen("Прочая активность", onClose, bottom = {
        BigButton("Сохранить", color = Z.Sand, sub = "Нагрузка $load${if (load >= 400) ", тяжёлый день" else ""}") {
            scope.launch {
                runCatching { app.training.addOther(today(), title.ifBlank { "Физработа" }, minutes, rpe, sel, replaces) }
                    .onSuccess { snack("Записано"); onClose() }.onFailure { snack("Не записано: ${it.message}") }
            }
        }
    }) {
        TextField1("Что делал: дрова, стройка, переноска", title, { title = it })
        BigStepper("Минут без перекуров", "$minutes", null, "Меньше минут", "Больше минут",
            onMinus = { minutes = (minutes - 10).coerceAtLeast(5) }, onPlus = { minutes = (minutes + 10).coerceAtMost(720) })
        Text("Насколько тяжело", color = Z.Muted, fontSize = 16.sp)
        BigChoice(listOf(3 to "Легко", 5 to "Заметно", 7 to "Тяжело", 9 to "На пределе"), { it == rpe }, Z.Sand) { rpe = it }
        Text("Что нагружал", color = Z.Muted, fontSize = 16.sp)
        BigChoice(listOf("LEGS" to "Ноги", "BACK" to "Спина", "ARMS" to "Руки", "SHOULDERS" to "Плечи", "CORE" to "Кор"), { it in sel }, Z.Sand) {
            zones = (if (it in sel) sel - it else sel + it).joinToString(",")
        }
        BigSwitch("Вместо силовой тренировки", replaces) { replaces = it }
    }
}
