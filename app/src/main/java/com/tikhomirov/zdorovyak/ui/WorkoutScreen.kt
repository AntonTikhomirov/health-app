package com.tikhomirov.zdorovyak.ui

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tikhomirov.zdorovyak.data.SetLog
import com.tikhomirov.zdorovyak.strength.Catalog
import com.tikhomirov.zdorovyak.strength.Engine
import com.tikhomirov.zdorovyak.strength.Feel
import com.tikhomirov.zdorovyak.strength.Load
import com.tikhomirov.zdorovyak.strength.SEC_PER_REP
import com.tikhomirov.zdorovyak.strength.SessionItem
import com.tikhomirov.zdorovyak.strength.SessionPlan
import com.tikhomirov.zdorovyak.strength.TrainingRepo
import com.tikhomirov.zdorovyak.strength.repsText
import com.tikhomirov.zdorovyak.ui.theme.Manrope
import com.tikhomirov.zdorovyak.ui.theme.Z
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Шаги тренировки. Каждый — отдельный экран с одним решением. */
private enum class WStep { LIST, SET, PICK_WEIGHT, PICK_REPS, REST, FEEL, DONE }

private fun podhod(n: Int) = when { n % 10 == 1 && n % 100 != 11 -> "$n подход"; n % 10 in 2..4 && n % 100 !in 12..14 -> "$n подхода"; else -> "$n подходов" }

/**
 * Тренировка (0.9.0). Подход записывается в базу в момент нажатия «Записать подход», экран — только окно в эту запись:
 * погас телефон, система выгрузила приложение, пришёл звонок — тренировка продолжается с того же места.
 */
@Composable
fun WorkoutScreen(onClose: () -> Unit) {
    val app = LocalApp.current
    val ctx = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val snack = LocalSnack.current
    val profile by app.settings.profile.collectAsState()

    var session by remember { mutableStateOf<SessionPlan?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf<TrainingRepo.Draft?>(null) }
    var previous by remember { mutableStateOf<Map<String, List<SetLog>>>(emptyMap()) }
    var result by remember { mutableStateOf<Pair<TrainingRepo.Draft, List<String>>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirmEnd by remember { mutableStateOf(false) }

    // Место в тренировке и ещё не подтверждённые цифры тоже переживают выгрузку приложения
    val startedAt by rememberSaveable { mutableStateOf(System.currentTimeMillis()) }
    var step by rememberSaveable { mutableStateOf(WStep.LIST) }
    var placed by rememberSaveable { mutableStateOf(false) }
    var ex by rememberSaveable { mutableStateOf(0) }
    var setIdx by rememberSaveable { mutableStateOf(0) }
    var weight by rememberSaveable { mutableStateOf(0.0) }
    var reps by rememberSaveable { mutableStateOf(0) }
    var backTo by rememberSaveable { mutableStateOf(WStep.LIST) }

    // Экран не гаснет, пока идёт тренировка
    DisposableEffect(Unit) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }

    // Функция, а не значение: эффект загрузки ниже должен видеть уже загруженную тренировку
    fun plan() = session?.items?.filter { it.skippedReason == null }.orEmpty()
    val items = plan()
    fun logged(i: SessionItem) = draft?.sets?.get(i.exercise.id).orEmpty()
    fun rated(i: SessionItem) = draft?.feedback?.containsKey(i.exercise.id) == true
    fun setCount(i: SessionItem) = maxOf(i.sets, (logged(i).maxOfOrNull { it.setIndex } ?: -1) + 1)
    fun nextSet(i: SessionItem): Int? = (0 until setCount(i)).firstOrNull { k -> logged(i).none { it.setIndex == k } }
    fun weightsOf(i: SessionItem) = profile.inventory.weightsFor(i.exercise.load).filter { it > 0 }

    fun openSet(e: Int, idx: Int, from: WStep) {
        val item = plan().getOrNull(e) ?: return
        val mine = logged(item)
        val saved = mine.firstOrNull { it.setIndex == idx }
        ex = e; setIdx = idx; backTo = from
        weight = saved?.weightKg ?: mine.lastOrNull { it.setIndex < idx }?.weightKg
            ?: item.state.weightKg.takeIf { it > 0 } ?: weightsOf(item).firstOrNull() ?: 0.0
        reps = saved?.reps ?: item.state.targetReps
        step = WStep.SET
    }

    /** Открыть упражнение там, где остановились: следующий подход, оценка или уже записанное для правки. */
    fun openExercise(e: Int) {
        val item = plan().getOrNull(e) ?: return
        val n = nextSet(item)
        when {
            n != null && !rated(item) -> openSet(e, n, WStep.LIST)
            !rated(item) -> { ex = e; step = WStep.FEEL }
            else -> openSet(e, 0, WStep.LIST)
        }
    }

    fun nextExercise(after: Int): Int? = plan().let { l -> (1..l.size).map { (after + it) % l.size }.firstOrNull { !rated(l[it]) } }

    LaunchedEffect(Unit) {
        val s = app.training.nextSession(profile)
        draft = app.training.draft()
        previous = s?.items.orEmpty().associate { it.exercise.id to app.training.previousSets(it.exercise.id) }
        session = s
        loaded = true
        // Возврат к начатой тренировке: сразу на нужный экран, а не в начало
        if (!placed && draft != null) {
            val list = plan()
            val last = draft!!.sets.values.flatten().maxByOrNull { it.id }?.exerciseId
            val cur = list.indexOfFirst { it.exercise.id == last }
            if (cur >= 0) {
                if (app.settings.restExercise == last && app.settings.restUntil > System.currentTimeMillis() && nextSet(list[cur]) != null) {
                    ex = cur; step = WStep.REST
                } else if (!rated(list[cur])) openExercise(cur)
            }
        }
        placed = true
    }

    fun back() {
        when (step) {
            WStep.PICK_WEIGHT, WStep.PICK_REPS -> step = WStep.SET
            WStep.SET -> step = if (backTo == WStep.SET) WStep.LIST else backTo
            WStep.REST, WStep.FEEL -> step = WStep.LIST
            WStep.LIST, WStep.DONE -> onClose()
        }
    }
    BackHandler { back() }

    fun saveSet() {
        val s = session ?: return
        val item = items.getOrNull(ex) ?: return
        if (busy) return
        busy = true
        scope.launch {
            val fix = logged(item).any { it.setIndex == setIdx }
            runCatching {
                app.training.saveSet(s, item.exercise.id, setIdx, if (weightsOf(item).isEmpty()) 0.0 else weight, reps, startedAt)
                draft = app.training.draft()
            }.onSuccess {
                when {
                    fix -> step = if (backTo == WStep.SET) WStep.LIST else backTo
                    nextSet(item) == null -> step = WStep.FEEL
                    else -> {
                        app.settings.restExercise = item.exercise.id
                        app.settings.restUntil = System.currentTimeMillis() + item.plan.restSec * 1000L
                        step = WStep.REST
                    }
                }
            }.onFailure { snack("Подход не записан: ${it.message ?: "ошибка базы"}") }
            busy = false
        }
    }

    fun saveFeel(f: Feel, pain: Int) {
        val item = items.getOrNull(ex) ?: return
        if (busy) return
        busy = true
        scope.launch {
            runCatching { app.training.saveFeel(item.exercise.id, f, pain); draft = app.training.draft() }
                .onSuccess { nextExercise(ex)?.let { openExercise(it) } ?: run { step = WStep.LIST } }
                .onFailure { snack("Оценка не записана: ${it.message ?: "ошибка базы"}") }
            busy = false
        }
    }

    fun finish() {
        val d = draft ?: return
        if (busy) return
        busy = true
        scope.launch {
            runCatching { app.training.finishDraft(profile) }
                .onSuccess { app.settings.restUntil = 0; result = d to it; step = WStep.DONE }
                .onFailure { snack(it.message ?: "Ошибка") }
            busy = false
        }
    }

    if (!loaded) return
    val s = session
    if (s == null) {
        BigScreen("Тренировка", onClose) { Muted("Нет активной программы. Составьте её во вкладке «Силовые».") }
        return
    }
    result?.let { (d, msgs) -> DoneStep(d, msgs, onClose); return }

    val item = items.getOrNull(ex)
    val place = "${ex + 1} из ${items.size}"
    if (step != WStep.LIST && item != null) when (step) {
        WStep.SET -> SetStep(
            item, items, ex, setIdx, setCount(item), logged(item), previous[item.exercise.id].orEmpty(), weight, reps, weightsOf(item), ::rated,
            onBack = ::back, onChip = { openSet(ex, it, backTo) },
            onWeight = { weight = it }, onReps = { reps = it },
            onPickWeight = { step = WStep.PICK_WEIGHT }, onPickReps = { step = WStep.PICK_REPS },
            onEnough = { step = WStep.FEEL }, onSave = ::saveSet,
        )
        WStep.PICK_WEIGHT -> BigScreen("Вес, кг", ::back, place) {
            Muted(item.exercise.nameRu)
            TilePicker(weightsOf(item).map { it to it.r1() }, weight, Z.Orange) { weight = it; step = WStep.SET }
        }
        WStep.PICK_REPS -> BigScreen(if (item.exercise.timed) "Сколько секунд" else "Сколько раз", ::back, place) {
            Muted(item.exercise.nameRu)
            val range = if (item.exercise.timed) 2..24 else 1..30
            TilePicker(range.map { it to if (item.exercise.timed) "${it * SEC_PER_REP}" else "$it" }, reps, Z.Orange) { reps = it; step = WStep.SET }
        }
        WStep.REST -> {
            val last = logged(item).maxByOrNull { it.id }
            val n = nextSet(item)
            RestStep(item, last, n, place, onBack = ::back, onFix = { last?.let { openSet(ex, it.setIndex, WStep.REST) } },
                onNext = { app.settings.restUntil = 0; if (n != null) openSet(ex, n, WStep.LIST) else step = WStep.FEEL },
                onDone = { buzz(ctx) })
        }
        WStep.FEEL -> FeelStep(item, logged(item), place, onBack = ::back,
            onMore = { openSet(ex, setCount(item).let { c -> nextSet(item) ?: c }, WStep.LIST) }, onFeel = ::saveFeel)
        else -> {}
    } else {
        val d = draft
        val allRated = items.isNotEmpty() && items.all { rated(it) }
        BigScreen("День ${s.dayName}" + (if (s.calibration) ", прикидка" else "") + (if (s.deload) ", разгрузка" else ""), onClose,
            bottom = {
                when {
                    d == null -> BigButton("Начать тренировку", color = Z.Orange, enabled = items.isNotEmpty()) { openExercise(0) }
                    allRated -> BigButton("Завершить тренировку", color = Z.Orange, enabled = !busy) { finish() }
                    else -> {
                        BigButton("Продолжить", color = Z.Orange) { openExercise(nextExercise(ex + items.size - 1) ?: 0) }
                        BigSecondary("Закончить на этом") { confirmEnd = true }
                    }
                }
            }) {
            Text(if (d == null) "Записи пока нет. Каждый подход сохранится сразу." else "Записано ${podhod(d.setCount)}, всё сохранено.",
                color = if (d == null) Z.Muted else Z.Lime, fontSize = 16.sp)
            items.forEachIndexed { i, it0 ->
                val sets = logged(it0)
                val done = rated(it0)
                val cur = d != null && !done && i == ex
                BigRow(
                    it0.exercise.nameRu, Modifier.outline(cur, Z.Orange, 26),
                    sub = if (sets.isNotEmpty()) setsText(it0.exercise.id, sets.map { x -> x.weightKg to x.reps }) else planText(it0),
                    trailing = {
                        if (done) Box(Modifier.size(40.dp).clip(RoundedCornerShape(20.dp)).background(Z.Lime), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Check, "Готово", tint = Z.OnAccent)
                        } else Text("${sets.size} из ${setCount(it0)}", color = if (sets.isEmpty()) Z.Muted else Z.Orange,
                            fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                    },
                ) { openExercise(i) }
            }
            s.items.filter { it.skippedReason != null }.forEach { Muted("Пропуск: ${it.exercise.nameRu} (${it.skippedReason})") }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Z.Surface).padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (s.calibration) "Прикидка: два разминочных подхода с лёгким весом, потом рабочий вес «на 10 раз с запасом». Останавливайтесь, когда в запасе ещё 2 повтора. Вышло 15 и больше — следующий подход тяжелее."
                    else "Без отказа: в последнем подходе остаётся 1–3 повтора в запасе.", color = Z.Muted, fontSize = 15.sp, lineHeight = 21.sp)
                if (s.deload) Text("Разгрузочная неделя: подходов меньше, вес тот же.", color = Z.Orange, fontSize = 15.sp)
                s.labourNote?.let { Text(it, color = Z.Sand, fontSize = 15.sp, lineHeight = 21.sp) }
                s.breakNote?.let { Text(it, color = Z.Orange, fontSize = 15.sp) }
            }
        }
    }

    if (confirmEnd) EndDialog(draft?.setCount ?: 0, onDismiss = { confirmEnd = false }, onEnd = { confirmEnd = false; finish() }) {
        confirmEnd = false
        scope.launch { app.training.discardDraft(); app.settings.restUntil = 0; onClose() }
    }
}

@Composable
internal fun EndDialog(sets: Int, onDismiss: () -> Unit, onEnd: () -> Unit, onDiscard: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Закончить на этом?") },
    text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("${podhod(sets).replaceFirstChar { it.uppercase() }} останется в дневнике. Цели изменятся только у оценённых упражнений.", fontSize = 16.sp)
            BigButton("Закончить", color = Z.Orange, onClick = onEnd)
            BigSecondary("Удалить эту запись", color = Z.Red, onClick = onDiscard)
        }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("Вернуться", fontSize = 16.sp) } },
)

private fun planText(i: SessionItem): String =
    "${podhod(i.sets)} по ${repsText(i.exercise.id, i.state.targetReps)}" + if (i.state.weightKg > 0) ", ${i.state.weightKg.r1()} кг" else ""

@Composable
private fun SetStep(
    item: SessionItem, items: List<SessionItem>, ex: Int, setIdx: Int, setCount: Int, logged: List<SetLog>, prev: List<SetLog>,
    weight: Double, reps: Int, weights: List<Double>, rated: (SessionItem) -> Boolean,
    onBack: () -> Unit, onChip: (Int) -> Unit, onWeight: (Double) -> Unit, onReps: (Int) -> Unit,
    onPickWeight: () -> Unit, onPickReps: () -> Unit, onEnough: () -> Unit, onSave: () -> Unit,
) {
    val e = item.exercise
    val saved = logged.any { it.setIndex == setIdx }
    val was = prev.firstOrNull { it.setIndex == setIdx } ?: prev.lastOrNull()
    BigScreen("Подход ${setIdx + 1}", onBack, "${ex + 1} из ${items.size}", bottom = {
        BigButton(if (saved) "Сохранить исправление" else "Записать подход ${setIdx + 1}", color = Z.Orange, onClick = onSave)
        if (!saved && logged.isNotEmpty() && !rated(item)) BigSecondary("Хватит, оценить упражнение", onClick = onEnough)
    }) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items.forEachIndexed { i, it0 ->
                Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp))
                    .background(when { rated(it0) -> Z.Lime; i == ex -> Z.Orange; else -> Z.Surface3 }))
            }
        }
        ScreenTitle(e.nameRu, e.cue.ifBlank { null })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val chips = maxOf(setCount, setIdx + 1)
            (0 until chips).forEach { k ->
                val l = logged.firstOrNull { it.setIndex == k }
                Column(
                    Modifier.weight(1f).heightIn(min = 66.dp).clip(RoundedCornerShape(20.dp)).background(if (l != null) doneBg else Z.Surface2)
                        .outline(k == setIdx, Z.Orange, 20).clickable(role = Role.Button) { onChip(k) }.padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Text(if (chips > 3) "${k + 1}" else "Подход ${k + 1}", color = Z.Muted, fontSize = 13.sp)
                    Text(l?.let { if (it.weightKg > 0) "${it.weightKg.r1()} × ${it.reps}" else repsText(e.id, it.reps) } ?: "–",
                        color = if (l != null) Z.Lime else Z.Muted, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, maxLines = 1)
                }
            }
        }
        if (weights.isNotEmpty()) BigStepper(
            when (e.load) { Load.DUMBBELL -> "Вес гантели, кг"; Load.KETTLEBELL -> "Вес гири, кг"; Load.BARBELL -> "Штанга с грифом, кг"; else -> "Вес, кг" },
            weight.r1(), was?.weightKg?.takeIf { it > 0 }?.let { "прошлый раз ${it.r1()}" }, "Меньше вес", "Больше вес",
            onMinus = { Engine.nextDown(weights, weight)?.let(onWeight) }, onPlus = { Engine.nextUp(weights, weight)?.let(onWeight) }, onValue = onPickWeight,
        )
        BigStepper(
            if (e.timed) "Секунд" else "Повторов", if (e.timed) "${reps * SEC_PER_REP}" else "$reps",
            was?.let { "прошлый раз ${repsText(e.id, it.reps)}" }, if (e.timed) "Меньше секунд" else "Меньше повторов",
            if (e.timed) "Больше секунд" else "Больше повторов",
            onMinus = { if (reps > 1) onReps(reps - 1) }, onPlus = { if (reps < 99) onReps(reps + 1) }, onValue = onPickReps,
        )
    }
}

@Composable
private fun RestStep(item: SessionItem, last: SetLog?, next: Int?, place: String, onBack: () -> Unit, onFix: () -> Unit, onNext: () -> Unit, onDone: () -> Unit) {
    val app = LocalApp.current
    var until by remember { mutableStateOf(app.settings.restUntil) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    // Отсчёт от времени окончания, а не тиками: после засыпания экрана таймер показывает правду
    LaunchedEffect(until) {
        val ahead = until > System.currentTimeMillis()
        while (System.currentTimeMillis() < until) { now = System.currentTimeMillis(); delay(250) }
        now = System.currentTimeMillis()
        if (ahead) onDone()
    }
    fun shift(ms: Long) { until = (maxOf(until, System.currentTimeMillis()) + ms); app.settings.restUntil = until; now = System.currentTimeMillis() }
    val left = ((until - now).coerceAtLeast(0) + 999) / 1000
    val total = maxOf(item.plan.restSec.toLong(), left).coerceAtLeast(1)
    BigScreen("Отдых", onBack, place, bottom = {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigSecondary("−15 с", Modifier.weight(1f)) { shift(-15_000) }
            BigSecondary("+15 с", Modifier.weight(1f)) { shift(15_000) }
        }
        BigButton(if (left > 0) "Начать раньше" else next?.let { "К подходу ${it + 1}" } ?: "Оценить упражнение", color = Z.Orange, onClick = onNext)
    }) {
        if (last != null) BigRow(
            "Подход ${last.setIndex + 1} записан", bg = doneBg,
            sub = (if (last.weightKg > 0) "${last.weightKg.r1()} кг × " else "") + repsText(item.exercise.id, last.reps),
            trailing = { Text("Исправить", color = Z.Lime, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 16.sp) }, onClick = onFix)
        Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(264.dp)) {
                val sw = 18.dp.toPx()
                val tl = Offset(sw / 2, sw / 2); val sz = Size(size.width - sw, size.height - sw)
                drawArc(Z.Surface3, 0f, 360f, false, tl, sz, style = Stroke(sw))
                val p = left / total.toFloat()
                drawArc(if (left > 0) Z.Orange else Z.Lime, -90f, if (left > 0) 360f * p else 360f, false, tl, sz, style = Stroke(sw, cap = StrokeCap.Round))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (left > 0) "Осталось" else "Пора", color = Z.Muted, fontSize = 16.sp)
                Digits("%d:%02d".format(left / 60, left % 60), 64.sp)
            }
        }
        if (next != null) Text("Дальше: ${item.exercise.nameRu.lowercase()}, подход ${next + 1}", color = Z.Muted, fontSize = 16.sp, lineHeight = 22.sp)
    }
}

/** Конец отдыха: короткая вибрация, чтобы не смотреть на экран. */
private fun buzz(ctx: Context) {
    runCatching {
        @Suppress("DEPRECATION")
        (ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 250, 150, 250), -1))
    }
}

/** Боль словами. Числа — середины зон движка: 3–4 снижает вес, от 5 снимает упражнение. */
private val pains = listOf(0 to "Нет", 2 to "Чуть", 4 to "Заметно", 7 to "Сильно")

@Composable
private fun FeelStep(item: SessionItem, sets: List<SetLog>, place: String, onBack: () -> Unit, onMore: () -> Unit, onFeel: (Feel, Int) -> Unit) {
    var pain by rememberSaveable(item.exercise.id) { mutableStateOf(0) }
    BigScreen("Как далось?", onBack, place) {
        ScreenTitle(item.exercise.nameRu, setsText(item.exercise.id, sets.map { it.weightKg to it.reps }))
        Text("Боль или дискомфорт", color = Z.Muted, fontSize = 16.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pains.forEach { (v, t) ->
                val on = pain == v
                Box(Modifier.weight(1f).heightIn(min = 64.dp).clip(RoundedCornerShape(20.dp))
                    .background(if (on) (if (v >= 4) Z.Red else Z.Text) else Z.Surface3).clickable(role = Role.Button) { pain = v },
                    contentAlignment = Alignment.Center) {
                    Text(t, color = if (on) Z.OnAccent else Z.Text, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                }
            }
        }
        if (pain >= 5) Text("Упражнение снимем или заменим. Если боль острая или повторяется, покажитесь врачу.", color = Z.Red, fontSize = 15.sp, lineHeight = 21.sp)
        else if (pain >= 3) Text("В следующий раз возьмём вес легче.", color = Z.Fat, fontSize = 15.sp)
        FeelButton("Легко", "Мог бы ещё 4 раза и больше", Z.Blue) { onFeel(Feel.EASY, pain) }
        FeelButton("Нормально", "Оставалось 2–3 повтора", Z.Lime) { onFeel(Feel.NORMAL, pain) }
        FeelButton("Тяжело", "Почти до отказа", Z.Red) { onFeel(Feel.HARD, pain) }
        BigSecondary("Сделаю ещё подход", onClick = onMore)
    }
}

@Composable
private fun FeelButton(title: String, sub: String, color: Color, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().heightIn(min = 116.dp).clip(RoundedCornerShape(30.dp)).background(color).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(title, color = Z.OnAccent, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp)
        Text(sub, color = Z.OnAccent.copy(alpha = 0.8f), fontSize = 16.sp)
    }
}

@Composable
private fun DoneStep(d: TrainingRepo.Draft, msgs: List<String>, onClose: () -> Unit) {
    BigScreen("Готово", onClose, bottom = { BigButton("Закрыть", color = Z.Orange, onClick = onClose) }) {
        ScreenTitle("День ${d.workout.dayName}", "${podhod(d.setCount).replaceFirstChar { it.uppercase() }} в дневнике.")
        d.sets.entries.sortedBy { e -> e.value.minOf { it.id } }.forEach { (id, sets) ->
            val f = Feel.entries.firstOrNull { it.name == d.feedback[id]?.feel }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Z.Surface).padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(Catalog[id]?.nameRu ?: id, Modifier.weight(1f), fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                    if (f != null) Text(f.ru, color = feelColor(f), fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                }
                Text(setsText(id, sets.map { it.weightKg to it.reps }), color = Z.Muted, fontSize = 16.sp)
            }
        }
        if (msgs.isNotEmpty()) {
            SectionTitle("Что дальше")
            msgs.forEach { Text(it, fontSize = 16.sp, lineHeight = 22.sp) }
        }
    }
}

/** Карточка на «Сегодня»: незаконченная тренировка ждёт в базе. */
@Composable
fun ResumeCard(onContinue: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val snack = LocalSnack.current
    val profile by app.settings.profile.collectAsState()
    val w by app.db.training().unfinished().collectAsState(initial = null)
    val sets by app.db.training().unfinishedSets().collectAsState(initial = emptyList())
    var confirm by remember { mutableStateOf(false) }
    val cur = w ?: return
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Z.Surface).outline(true, Z.Orange, 30).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenTitle(if (cur.day == today()) "Тренировка идёт" else "Тренировка не закончена",
            "${dayLabel(cur.day)}, день ${cur.dayName}, ${podhod(sets.size)}." +
                (sets.lastOrNull()?.let { "\nОстановились здесь: ${(Catalog[it.exerciseId]?.nameRu ?: "").lowercase()}" } ?: ""))
        BigButton("Продолжить", color = Z.Orange, onClick = onContinue)
        BigSecondary("Закончить на этом") { confirm = true }
    }
    if (confirm) EndDialog(sets.size, onDismiss = { confirm = false }, onEnd = {
        confirm = false
        scope.launch { app.training.finishDraft(profile); snack("Тренировка в дневнике") }
    }) { confirm = false; scope.launch { app.training.discardDraft() } }
}
