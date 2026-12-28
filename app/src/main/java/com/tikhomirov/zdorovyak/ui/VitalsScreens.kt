package com.tikhomirov.zdorovyak.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tikhomirov.zdorovyak.data.BpReading
import com.tikhomirov.zdorovyak.data.GlucoseReading
import com.tikhomirov.zdorovyak.strength.TrainingReminder
import com.tikhomirov.zdorovyak.ui.theme.Manrope
import com.tikhomirov.zdorovyak.ui.theme.TNUM
import com.tikhomirov.zdorovyak.ui.theme.Z
import com.tikhomirov.zdorovyak.vitals.BpAvg
import com.tikhomirov.zdorovyak.vitals.BpLevel
import com.tikhomirov.zdorovyak.vitals.BpSlot
import com.tikhomirov.zdorovyak.vitals.GlucoseLevel
import com.tikhomirov.zdorovyak.vitals.Vitals
import com.tikhomirov.zdorovyak.vitals.VitalsReminder
import kotlinx.coroutines.launch
import java.time.LocalTime

// Линии графиков: пара проверена на различимость при дальтонизме на фоне карточки
private val SysLine = Color(0xFFD9863B)
private val DiaLine = Color(0xFF4C9FEA)

private fun BpLevel.color() = when (this) {
    BpLevel.LOW -> Z.Blue; BpLevel.NORMAL -> Z.Lime; BpLevel.ELEVATED -> Z.Fat; BpLevel.HIGH, BpLevel.SEVERE -> Z.Red
}

private fun GlucoseLevel.color() = when (this) {
    GlucoseLevel.LOW -> Z.Blue; GlucoseLevel.NORMAL -> Z.Lime; GlucoseLevel.ELEVATED -> Z.Fat; GlucoseLevel.HIGH -> Z.Red
}

private fun BpAvg.text() = "$sys/$dia"
private fun mmol(v: Double) = "%.1f".format(ru, v)

/** Цветная точка и слово: уровень не передаём одним цветом. */
@Composable
private fun LevelLine(text: String, color: Color, size: Int = 18) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Box(Modifier.size(12.dp).clip(CircleShape).background(color))
    Text(text, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = size.sp)
}

// ---------- Ввод ----------

/** Своя цифровая клавиатура: крупная, всегда на экране, не перекрывает поля. */
@Composable
private fun Keypad(comma: Boolean, onKey: (Char) -> Unit, onBack: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("123", "456", "789", if (comma) ",0<" else " 0<").forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { k ->
                    if (k == ' ') Spacer(Modifier.weight(1f)) else Box(
                        Modifier.weight(1f).height(64.dp).clip(RoundedCornerShape(20.dp)).background(Z.Surface3)
                            .clickable(role = Role.Button) { if (k == '<') onBack() else onKey(k) }
                            .semantics { contentDescription = when (k) { '<' -> "Стереть"; ',' -> "Запятая"; else -> "Цифра $k" } },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (k == '<') Icon(Icons.AutoMirrored.Filled.Backspace, null, Modifier.size(28.dp))
                        else Text(k.toString(), fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun NumBox(label: String, value: String, active: Boolean, modifier: Modifier, onClick: () -> Unit) = Column(
    modifier.clip(RoundedCornerShape(24.dp)).background(Z.Surface2).outline(active, Z.Lime, 24)
        .clickable(role = Role.Button, onClick = onClick).padding(vertical = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Text(label, color = Z.Muted, fontSize = 15.sp)
    Digits(value.ifEmpty { "–" }, 44.sp, if (value.isEmpty()) Z.Faint else Z.Text)
}

/** Давление: три числа подряд, курсор переходит сам. После записи — оценка и предложение второго замера. */
@Composable
fun BpScreen(day: Long, startSlot: BpSlot, onClose: () -> Unit) {
    val app = LocalApp.current
    val snack = LocalSnack.current
    val scope = rememberCoroutineScope()
    var slot by rememberSaveable { mutableStateOf(startSlot) }
    var sys by rememberSaveable { mutableStateOf("") }
    var dia by rememberSaveable { mutableStateOf("") }
    var pulse by rememberSaveable { mutableStateOf("") }
    var field by rememberSaveable { mutableIntStateOf(0) }
    var fresh by rememberSaveable { mutableStateOf(false) }   // поле выбрали нажатием: первая цифра заменяет старое число
    var saved by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val all by app.db.vitals().bp().collectAsState(initial = emptyList())
    val here = all.filter { it.day == day && it.slot == slot.name }.sortedBy { it.id }
    BackHandler { onClose() }

    val title = "Давление, ${dayLabel(day).lowercase()}"
    val avg = Vitals.average(here)
    if (saved && avg != null) {
        BigScreen(title, onClose, bottom = {
            BigSecondary("Ещё замер через минуту") { sys = ""; dia = ""; pulse = ""; field = 0; fresh = false; saved = false }
            BigButton("Готово", onClick = onClose)
        }) {
            val level = Vitals.bpLevel(avg.sys, avg.dia)
            Column(Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Muted(slot.ru + if (avg.count > 1) ", среднее из ${avg.count}" else "")
                Digits(avg.text(), 80.sp)
                LevelLine(level.ru, level.color(), 22)
                avg.pulse?.let { Muted("Пульс $it") }
            }
            ZCard { Text(Vitals.bpAdvice(level), fontSize = 17.sp, lineHeight = 24.sp) }
            if (avg.count == 1 && level != BpLevel.SEVERE) Muted("Точнее два замера с перерывом 1–2 минуты: приложение возьмёт среднее.")
        }
        return
    }

    val s = sys.toIntOrNull(); val d = dia.toIntOrNull(); val p = pulse.toIntOrNull()
    val error = Vitals.bpError(s, d, p)
    fun value(i: Int) = when (i) { 0 -> sys; 1 -> dia; else -> pulse }
    fun set(i: Int, v: String) = when (i) { 0 -> sys = v; 1 -> dia = v; else -> pulse = v }
    BigScreen(title, onClose, bottom = {
        Keypad(comma = false, onKey = { k ->
            val v = Vitals.typeInt(if (fresh) "" else value(field), k)
            set(field, v); fresh = false
            if (Vitals.complete(v) && field < 2) { field++; fresh = true }
        }, onBack = {
            if (value(field).isEmpty() && field > 0) field--
            set(field, value(field).dropLast(1)); fresh = false
        })
        BigButton("Сохранить", enabled = error == null && !saving) {
            saving = true
            scope.launch {
                runCatching { app.db.vitals().insertBp(BpReading(day = day, slot = slot.name, sys = s!!, dia = d!!, pulse = p)) }
                    .onSuccess { saved = true }.onFailure { snack("Не записано: ${it.message}") }
                saving = false
            }
        }
    }) {
        BigChoice(BpSlot.entries.map { it to it.ru }, { it == slot }) { slot = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Верхнее", "Нижнее", "Пульс").forEachIndexed { i, l -> NumBox(l, value(i), field == i, Modifier.weight(1f)) { field = i; fresh = true } }
        }
        if (s != null && d != null && Vitals.complete(dia) && error != null) Text(error, color = Z.Red, fontSize = 16.sp)
        else if (here.isEmpty()) Muted("Посидите 5 минут спокойно, спина и рука на опоре. Пульс можно не вводить.")
        here.forEach { r ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Записано: ${r.sys}/${r.dia}" + (r.pulse?.let { ", пульс $it" } ?: ""), Modifier.weight(1f), fontSize = 17.sp)
                IconButton(onClick = { scope.launch { app.db.vitals().deleteBp(r) } }, Modifier.size(48.dp)) { Icon(Icons.Filled.Delete, "Удалить замер ${r.sys}/${r.dia}", tint = Z.Muted) }
            }
        }
    }
}

/** Сахар натощак: одно число. За день одна запись, новая заменяет прежнюю. */
@Composable
fun GlucoseScreen(day: Long, onClose: () -> Unit) {
    val app = LocalApp.current
    val snack = LocalSnack.current
    val scope = rememberCoroutineScope()
    val whole by app.settings.glucoseWholeBlood.collectAsState()
    var text by rememberSaveable { mutableStateOf("") }
    var was by remember { mutableStateOf<GlucoseReading?>(null) }
    var fresh by rememberSaveable { mutableStateOf(true) }
    var saved by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    LaunchedEffect(day) {
        was = app.db.vitals().glucoseOn(day)
        if (text.isEmpty()) was?.let { text = mmol(it.mmol) }
    }
    BackHandler { onClose() }
    val v = text.replace(',', '.').toDoubleOrNull()
    val title = "Сахар натощак, ${dayLabel(day).lowercase()}"
    if (saved && v != null) {
        BigScreen(title, onClose, bottom = { BigButton("Готово", onClick = onClose) }) {
            val level = Vitals.glucoseLevel(v, whole)
            Column(Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Digits(mmol(v), 96.sp)
                Muted("ммоль/л")
                LevelLine(level.ru, level.color(), 22)
            }
            ZCard { Text(Vitals.glucoseAdvice(level, whole), fontSize = 17.sp, lineHeight = 24.sp) }
        }
        return
    }
    val error = Vitals.glucoseError(v)
    BigScreen(title, onClose, bottom = {
        Keypad(comma = true, onKey = { k -> text = Vitals.typeGlucose(if (fresh) "" else text, k); fresh = false },
            onBack = { text = text.dropLast(1); fresh = false })
        BigButton(if (was == null) "Сохранить" else "Заменить", enabled = error == null && !saving) {
            saving = true
            scope.launch {
                runCatching { app.db.vitals().saveGlucose(GlucoseReading(day = day, mmol = v!!)) }
                    .onSuccess { saved = true }.onFailure { snack("Не записано: ${it.message}") }
                saving = false
            }
        }
    }) {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Digits(text.ifEmpty { "–" }, 96.sp, if (text.isEmpty()) Z.Faint else Z.Text)
            Muted("ммоль/л")
        }
        if (v != null && error != null && text.length > 1) Text(error, color = Z.Red, fontSize = 16.sp)
        else if (was == null) Muted("Утром до завтрака, не ели 8 часов. Вода не мешает.")
        was?.let { r -> BigSecondary("Удалить запись") { scope.launch { app.db.vitals().deleteGlucose(r); onClose() } } }
    }
}

// ---------- Сегодня и Тело ----------

@Composable
private fun VitalsCell(label: String?, value: String?, color: Color?, desc: String, modifier: Modifier, onClick: () -> Unit) = Column(
    modifier.heightIn(min = if (label == null) 56.dp else 84.dp).clip(RoundedCornerShape(20.dp)).background(Z.Surface3)
        .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = desc }.padding(horizontal = 6.dp, vertical = 10.dp),
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
) {
    if (label != null) Text(label, color = Z.Muted, fontSize = 14.sp)
    if (value == null) Text(if (label == null) "+" else "Записать", color = Z.Muted, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (color != null) Box(Modifier.size(9.dp).clip(CircleShape).background(color))
        Text(value, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = if (label == null) 16.sp else 19.sp, maxLines = 1, softWrap = false,
            style = TextStyle(fontFeatureSettings = TNUM))
    }
}

/** Три ячейки дня: утро, вечер, сахар. Пустая ячейка сразу открывает ввод за этот день. */
@Composable
private fun DayCells(d: com.tikhomirov.zdorovyak.vitals.VitalsDay, whole: Boolean, labels: Boolean, modifier: Modifier, onBp: (Long, BpSlot) -> Unit, onGlucose: (Long) -> Unit) {
    val name = dayLabel(d.day)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(BpSlot.AM to d.am, BpSlot.PM to d.pm).forEach { (slot, a) ->
            val level = a?.let { Vitals.bpLevel(it.sys, it.dia) }
            VitalsCell(if (labels) slot.ru else null, a?.text(), level?.color(),
                "$name, ${slot.ru.lowercase()}: " + (a?.let { "${it.text()}, ${level!!.ru.lowercase()}" } ?: "записать давление"), Modifier.weight(1f)) { onBp(d.day, slot) }
        }
        val gl = d.glucose?.let { Vitals.glucoseLevel(it, whole) }
        VitalsCell(if (labels) "Сахар" else null, d.glucose?.let(::mmol), gl?.color(),
            "$name, сахар: " + (d.glucose?.let { "${mmol(it)}, ${gl!!.ru.lowercase()}" } ?: "записать"), Modifier.weight(if (labels) 1f else 0.75f)) { onGlucose(d.day) }
    }
}

@Composable
fun VitalsTodayCard(onBp: (Long, BpSlot) -> Unit, onGlucose: (Long) -> Unit, onOpen: () -> Unit) {
    val app = LocalApp.current
    val bp by app.db.vitals().bp().collectAsState(initial = emptyList())
    val sugar by app.db.vitals().glucose().collectAsState(initial = emptyList())
    val whole by app.settings.glucoseWholeBlood.collectAsState()
    val t = today()
    ZCard {
        CardHeader("Давление и сахар", Icons.Filled.MonitorHeart, Z.Red) { TextButton(onClick = onOpen) { Text("Дневник") } }
        DayCells(Vitals.diary(bp, sugar, t).first { it.day == t }, whole, true, Modifier.fillMaxWidth(), onBp, onGlucose)
    }
}

@Composable
fun VitalsRow(onOpen: () -> Unit) {
    val app = LocalApp.current
    val bp by app.db.vitals().bp().collectAsState(initial = emptyList())
    val sugar by app.db.vitals().glucose().collectAsState(initial = emptyList())
    val week = Vitals.summary(bp, today() - 6, today())
    BigRow("Давление и сахар", icon = Icons.Filled.MonitorHeart, accent = Z.Red, onClick = onOpen, sub = listOfNotNull(
        week?.let { "Среднее за 7 дней ${it.all.text()}" },
        sugar.firstOrNull()?.let { "Сахар ${mmol(it.mmol)}, ${dayLabel(it.day).lowercase()}" },
    ).joinToString("\n").ifEmpty { "Утром и вечером давление, натощак сахар" })
}

// ---------- Дневник ----------

private class Line(val name: String, val color: Color, val points: List<Pair<Long, Double>>)

/** Линии по датам (пропущенные дни не сжимаются) и пунктирные пороги с подписями. */
@Composable
private fun TrendChart(lines: List<Line>, guides: List<Pair<Double, String>>, from: Long, to: Long, desc: String) {
    val measurer = rememberTextMeasurer()
    val style = TextStyle(color = Z.Muted, fontSize = 13.sp)
    if (lines.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        lines.forEach { l ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(width = 16.dp, height = 3.dp).background(l.color)); Muted(l.name)
            }
        }
    }
    Canvas(Modifier.fillMaxWidth().height(170.dp).semantics { contentDescription = desc }) {
        val ys = lines.flatMap { l -> l.points.map { it.second } } + guides.map { it.first }
        val pad = ((ys.max() - ys.min()) * 0.12).coerceAtLeast(0.3)
        val lo = ys.min() - pad; val hi = ys.max() + pad
        val left = 38.dp.toPx(); val right = size.width - 8.dp.toPx()
        fun x(d: Long) = left + (right - left) * (d - from) / (to - from).coerceAtLeast(1).toFloat()
        fun y(v: Double) = (size.height * (1 - (v - lo) / (hi - lo))).toFloat()
        guides.forEach { (v, t) ->
            drawLine(Z.Faint, Offset(left, y(v)), Offset(right, y(v)), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())))
            val m = measurer.measure(t, style)
            drawText(m, topLeft = Offset(0f, y(v) - m.size.height / 2f))
        }
        lines.forEach { l ->
            val path = Path()
            l.points.forEachIndexed { i, (d, v) -> if (i == 0) path.moveTo(x(d), y(v)) else path.lineTo(x(d), y(v)) }
            drawPath(path, l.color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            l.points.lastOrNull()?.let { (d, v) -> drawCircle(Z.Surface2, 6.dp.toPx(), Offset(x(d), y(v))); drawCircle(l.color, 4.dp.toPx(), Offset(x(d), y(v))) }
        }
    }
    Row(Modifier.fillMaxWidth().padding(start = 38.dp), horizontalArrangement = Arrangement.SpaceBetween) { Muted(dayLabel(from)); Muted(dayLabel(to)) }
}

@Composable
fun VitalsScreen(onClose: () -> Unit, onBp: (Long, BpSlot) -> Unit, onGlucose: (Long) -> Unit) {
    val app = LocalApp.current
    val bp by app.db.vitals().bp().collectAsState(initial = emptyList())
    val sugar by app.db.vitals().glucose().collectAsState(initial = emptyList())
    val whole by app.settings.glucoseWholeBlood.collectAsState()
    var allDays by rememberSaveable { mutableStateOf(false) }
    val t = today()
    BackHandler { onClose() }
    BigScreen("Давление и сахар", onClose) {
        BigButton("Записать давление") { onBp(t, Vitals.slotFor(LocalTime.now().hour)) }
        BigSecondary("Записать сахар натощак") { onGlucose(t) }

        ZCard {
            CardHeader("Давление, среднее за 7 дней", null, Z.Red)
            val s = Vitals.summary(bp, t - 6, t)
            if (s == null) Muted("За неделю замеров нет.") else {
                Digits(s.all.text(), 56.sp)
                if (s.days >= Vitals.MIN_DAYS) Vitals.bpLevel(s.all.sys, s.all.dia).let { LevelLine(it.ru, it.color()) }
                else Muted("Для вывода нужны замеры хотя бы за ${Vitals.MIN_DAYS} дня, пока ${s.days}.")
                Muted(listOfNotNull(s.am?.let { "Утро ${it.text()}" }, s.pm?.let { "вечер ${it.text()}" }, s.all.pulse?.let { "пульс $it" }).joinToString(", ").replaceFirstChar { it.uppercase() })
            }
            val from = maxOf(t - 29, bp.minOfOrNull { it.day } ?: t)
            val days = (from..t).mapNotNull { d -> Vitals.summary(bp, d, d)?.let { d to it.all } }
            if (days.size >= 2) TrendChart(
                listOf(Line("Верхнее", SysLine, days.map { it.first to it.second.sys.toDouble() }), Line("Нижнее", DiaLine, days.map { it.first to it.second.dia.toDouble() })),
                listOf(Vitals.HOME_SYS.toDouble() to "${Vitals.HOME_SYS}", Vitals.HOME_DIA.toDouble() to "${Vitals.HOME_DIA}"),
                from, t, "График давления за ${days.size} дн., последний день ${days.last().second.text()}")
        }

        ZCard {
            CardHeader("Сахар натощак", null, Z.Red)
            val (normal, high) = Vitals.glucoseBounds(whole)
            val week = sugar.filter { it.day in (t - 6)..t }
            if (week.isEmpty()) Muted("За неделю замеров нет.") else {
                val a = week.map { it.mmol }.average()
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) { Digits(mmol(a), 56.sp); Muted("ммоль/л, среднее за 7 дней", Modifier.padding(bottom = 10.dp)) }
                Vitals.glucoseLevel(Math.round(a * 10) / 10.0, whole).let { LevelLine(it.ru, it.color()) }
            }
            val month = sugar.filter { it.day in (t - 29)..t }.sortedBy { it.day }
            if (month.size >= 2) TrendChart(listOf(Line("Сахар", DiaLine, month.map { it.day to it.mmol })), listOf(normal to mmol(normal), high to mmol(high)),
                month.first().day, t, "График сахара за ${month.size} дн., последний ${mmol(month.last().mmol)}")
        }

        SectionTitle("Записи")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Spacer(Modifier.width(66.dp))
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Утро" to 1f, "Вечер" to 1f, "Сахар" to 0.75f).forEach { (l, w) ->
                    Text(l, Modifier.weight(w), color = Z.Muted, fontSize = 14.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
        val rows = Vitals.diary(bp, sugar, t)
        (if (allDays) rows else rows.take(14)).forEach { d ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(dayLabel(d.day), Modifier.width(66.dp), fontSize = 15.sp, maxLines = 1, softWrap = false)
                DayCells(d, whole, false, Modifier.weight(1f), onBp, onGlucose)
            }
        }
        if (!allDays && rows.size > 14) BigSecondary("Показать все: ${rows.size}") { allDays = true }
        Muted("Нажмите на ячейку, чтобы дописать или исправить.")

        VitalsReminders()

        SectionTitle("Глюкометр")
        BigChoice(listOf(false to "По плазме", true to "По цельной крови"), { it == whole }) { app.settings.saveGlucoseWholeBlood(it) }
        Muted("Как откалиброван прибор, написано в инструкции. Большинство современных — по плазме. От этого зависят пороги: сейчас норма ниже ${mmol(Vitals.glucoseBounds(whole).first)}, высокий от ${mmol(Vitals.glucoseBounds(whole).second)}.")
        Muted("Пороги давления для дома — Европейское общество кардиологов, 2024. Сахара — клинический протокол РК по диабету 2 типа. Это дневник, а не диагноз: решения по лечению принимает врач.")
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun VitalsReminders() {
    val app = LocalApp.current
    var am by remember { mutableIntStateOf(app.settings.vitalsAmHour) }
    var pm by remember { mutableIntStateOf(app.settings.vitalsPmHour) }
    var allowed by remember { mutableStateOf(TrainingReminder.canNotify(app)) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    fun save() {
        app.settings.vitalsAmHour = am; app.settings.vitalsPmHour = pm
        runCatching { VitalsReminder.scheduleAll(app, app.settings) }
    }
    fun options(vararg h: Int) = listOf(-1 to "Нет") + h.map { it to "$it:00" }
    SectionTitle("Напоминания")
    if (!allowed && Build.VERSION.SDK_INT >= 33) BigSecondary("Разрешить уведомления", color = Z.Lime) { ask.launch(Manifest.permission.POST_NOTIFICATIONS) }
    Muted("Утром: давление и сахар")
    BigChoice(options(6, 7, 8, 9, 10), { it == am }) { am = it; save() }
    Muted("Вечером: давление")
    BigChoice(options(19, 20, 21, 22), { it == pm }) { pm = it; save() }
    Muted("Если всё уже записано, напоминание не придёт.")
}
