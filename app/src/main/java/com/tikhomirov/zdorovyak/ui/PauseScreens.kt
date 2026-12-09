package com.tikhomirov.zdorovyak.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tikhomirov.zdorovyak.data.PauseLog
import com.tikhomirov.zdorovyak.pause.Alt
import com.tikhomirov.zdorovyak.pause.FEELINGS
import com.tikhomirov.zdorovyak.pause.Need
import com.tikhomirov.zdorovyak.pause.Outcome
import com.tikhomirov.zdorovyak.pause.Pause
import com.tikhomirov.zdorovyak.pause.PauseRepo
import com.tikhomirov.zdorovyak.pause.Why
import com.tikhomirov.zdorovyak.ui.theme.Manrope
import com.tikhomirov.zdorovyak.ui.theme.TNUM
import com.tikhomirov.zdorovyak.ui.theme.Z
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * «Пауза» (0.7.0): экран остановки перед едой не от голода, центр программы и мелкие элементы (тег «почему ем»).
 * Тон интерфейса: спокойный, без запретов и оценок. Пауза засчитывается при любом исходе — метрика осознанность.
 */

/** Мягкий «живой» фон: два медленно плывущих пятна лаванды и мяты. */
@Composable
fun AuroraBox(modifier: Modifier = Modifier, a: Color = Z.Calm, b: Color = Z.Mint, strength: Float = 0.16f, content: @Composable BoxScope.() -> Unit) {
    val t = rememberInfiniteTransition(label = "aurora")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Reverse), label = "p")
    Box(modifier.drawBehind {
        drawRect(Brush.radialGradient(listOf(a.copy(alpha = strength), Color.Transparent),
            center = Offset(size.width * (0.15f + 0.25f * p), size.height * 0.1f), radius = size.maxDimension * 0.7f))
        drawRect(Brush.radialGradient(listOf(b.copy(alpha = strength * 0.8f), Color.Transparent),
            center = Offset(size.width * (0.95f - 0.3f * p), size.height * (0.55f + 0.2f * p)), radius = size.maxDimension * 0.6f))
    }, content = content)
}

private enum class Step { HUNGER, HUNGRY, FEEL, NEED, ALT, TIMER, CHECK, MINDFUL, DONE }

/** Полноэкранный сценарий паузы. [onLogFood] — перейти к записи еды (тег уже подставлен). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PauseFlow(onClose: () -> Unit, onLogFood: () -> Unit, onCoach: (String) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val program by app.settings.pause.collectAsState()
    var step by remember { mutableStateOf(Step.HUNGER) }
    var hunger by remember { mutableIntStateOf(3) }
    var feeling by remember { mutableStateOf("") }
    var need by remember { mutableStateOf<Need?>(null) }
    var alt by remember { mutableStateOf<Alt?>(null) }
    var minutes by remember { mutableIntStateOf(Pause.TIMER_MIN) }
    var started by remember { mutableStateOf(0L) }
    var outcome by remember { mutableStateOf<Outcome?>(null) }
    var weekCount by remember { mutableIntStateOf(0) }

    fun finish(o: Outcome, next: Step) {
        outcome = o
        app.pause.pendingWhy = when (o) {
            Outcome.HUNGRY -> Why.HUNGER
            Outcome.MINDFUL, Outcome.ATE -> whyFor(need, feeling)
            Outcome.LET_GO -> null
        }
        scope.launch {
            app.pause.save(today(), started.takeIf { it > 0 } ?: System.currentTimeMillis(), hunger, feeling, need, alt, o)
            weekCount = app.db.pause().range(today() - 6, today()).count { it.outcome != null && it.outcome != Outcome.HUNGRY.name }
        }
        step = next
    }

    AuroraBox(Modifier.fillMaxSize().background(Z.Bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Spa, null, tint = Z.Calm, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text("Пауза", Modifier.weight(1f), fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                StepDots(step)
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Закрыть", tint = Z.Muted) }
            }
            AnimatedContent(step, Modifier.weight(1f).fillMaxWidth(), label = "step", transitionSpec = {
                (slideInHorizontally { it / 4 } + fadeIn(tween(250))) togetherWith fadeOut(tween(150))
            }) { s ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 20.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    when (s) {
                        Step.HUNGER -> {
                            Question("Насколько ты сейчас голоден?", "Физический голод нарастает постепенно и проходит от любой еды. Эмоциональный — внезапный и хочет чего-то конкретного.")
                            HungerScale(hunger) { hunger = it }
                            Spacer(Modifier.height(8.dp))
                            Primary("Дальше") {
                                if (started == 0L) started = System.currentTimeMillis()
                                step = if (Pause.isHunger(hunger)) Step.HUNGRY else Step.FEEL
                            }
                        }
                        Step.HUNGRY -> {
                            Question("Похоже, это голод", "Голод — не враг. Поешь нормально, сидя и без спешки. Полноценная еда сейчас лучше, чем кусочничать весь вечер.")
                            Primary("Записать еду") { finish(Outcome.HUNGRY, Step.DONE); onLogFood() }
                            Secondary("Всё-таки не уверен — разобраться") { step = Step.FEEL }
                        }
                        Step.FEEL -> {
                            Question("Что ты сейчас чувствуешь?", "Просто назови. Когда чувство названо словами, оно уже чуть слабее.")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                FEELINGS.forEach { f -> BigChip(f, feeling == f, Z.Calm) { feeling = if (feeling == f) "" else f } }
                            }
                            Spacer(Modifier.height(8.dp))
                            Primary("Дальше", enabled = feeling.isNotBlank()) { step = Step.NEED }
                            Secondary("Не знаю — пропустить") { step = Step.NEED }
                        }
                        Step.NEED -> {
                            Question("Чего на самом деле хочется?", "Еда сейчас — способ что-то получить. Что именно?")
                            Need.entries.forEach { n ->
                                NeedRow(n, need == n) { need = n; step = Step.ALT }
                            }
                        }
                        Step.ALT -> {
                            val n = need ?: Need.CALM
                            Question("Что попробуешь вместо еды?", "Выбери одно. Это не запрет: через ${Pause.TIMER_MIN} минут сам решишь, есть или нет.")
                            Pause.altsFor(n, program.alts).forEach { a ->
                                AltRow(a, alt?.id == a.id) { alt = a }
                            }
                            if (Pause.altsFor(n, program.alts).isEmpty()) Muted("В меню нет вариантов для «${n.ru.lowercase()}». Добавь свои в разделе «Пауза».")
                            Spacer(Modifier.height(8.dp))
                            Primary("Запустить ${Pause.TIMER_MIN} минут", enabled = alt != null) { minutes = Pause.TIMER_MIN; step = Step.TIMER }
                            Secondary("Просто подождать ${Pause.TIMER_MIN} минут") { alt = null; minutes = Pause.TIMER_MIN; step = Step.TIMER }
                        }
                        Step.TIMER -> TimerStep(minutes, alt) { step = Step.CHECK }
                        Step.CHECK -> {
                            Question("Как сейчас?", "Любой ответ нормальный. Ты уже сделал главное — остановился.")
                            Primary("Отпустило") { finish(Outcome.LET_GO, Step.DONE) }
                            OptionRow("Всё ещё хочу — съем осознанно", Z.Mint) { finish(Outcome.MINDFUL, Step.MINDFUL) }
                            OptionRow("Подожду ещё 5 минут", Z.Calm) { minutes = 5; step = Step.TIMER }
                            OptionRow("Уже съел, не дождался", Z.Muted) { finish(Outcome.ATE, Step.DONE) }
                        }
                        Step.MINDFUL -> {
                            Question("Тогда — с удовольствием", "Это твоё решение, а не срыв. Пять правил на этот раз:")
                            listOf(
                                "Положи порцию на тарелку, упаковку убери.",
                                "Сядь за стол. Без телефона и телевизора.",
                                "Первые три кусочка — медленно. Какой вкус, текстура?",
                                "Остановись, когда станет «приятно», а не «до дна».",
                                "Никакой вины. Запиши и отметь, что это было.",
                            ).forEachIndexed { i, t -> Numbered(i + 1, t) }
                            Spacer(Modifier.height(8.dp))
                            Primary("Понятно") { step = Step.DONE }
                        }
                        Step.DONE -> {
                            Breath(Modifier.align(Alignment.CenterHorizontally).size(120.dp), still = true)
                            Text(when (outcome) {
                                Outcome.LET_GO -> "Отпустило. Это и есть навык."
                                Outcome.MINDFUL -> "Осознанный выбор засчитан."
                                Outcome.ATE -> "Это данные, а не провал."
                                Outcome.HUNGRY -> "Поешь спокойно."
                                null -> "Пауза засчитана."
                            }, Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, lineHeight = 30.sp)
                            Text(when (outcome) {
                                Outcome.ATE -> "Что было за минуту до? Отметь причину в записи — и в следующий раз пауза получится раньше."
                                Outcome.HUNGRY -> "Голод — сигнал, его не нужно терпеть."
                                else -> if (weekCount > 0) "Пауз за неделю: $weekCount." else "Каждая пауза делает следующую проще."
                            }, Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = Z.Muted, fontSize = 15.sp, lineHeight = 21.sp)
                            Spacer(Modifier.height(8.dp))
                            if (outcome == Outcome.MINDFUL || outcome == Outcome.ATE) Primary("Записать еду") { onLogFood() }
                            else Primary("Готово") { onClose() }
                            Secondary("Рассказать коучу") {
                                onCoach(buildString {
                                    append("Сделал паузу перед едой. Голод $hunger из 10")
                                    if (feeling.isNotBlank()) append(", чувствовал: ${feeling.lowercase()}")
                                    need?.let { append(", на самом деле хотелось: ${it.ru.lowercase()}") }
                                    alt?.let { append(". Попробовал: ${it.text.lowercase()}") }
                                    append(". Итог: ${outcome?.ru?.lowercase() ?: "—"}.")
                                })
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun whyFor(need: Need?, feeling: String): Why? = when {
    feeling in listOf("Напряжение", "Раздражение", "Тревога") -> Why.STRESS
    feeling == "Скука" -> Why.BOREDOM
    feeling == "Усталость" -> Why.TIRED
    feeling in listOf("Грусть", "Пустота", "Одиночество") -> Why.LOW
    feeling in listOf("Радость", "Азарт") -> Why.CELEBRATE
    need == Need.REWARD -> Why.REWARD
    need == Need.REST -> Why.TIRED
    need == Need.CALM -> Why.STRESS
    need == Need.DISTRACT -> Why.BOREDOM
    need == Need.JOY -> Why.CELEBRATE
    need == Need.CONNECT -> Why.LOW
    else -> null
}

@Composable
private fun StepDots(step: Step) {
    val order = listOf(Step.HUNGER, Step.FEEL, Step.NEED, Step.ALT, Step.TIMER, Step.CHECK)
    val idx = when (step) { Step.HUNGRY -> 0; Step.MINDFUL, Step.DONE -> 6; else -> order.indexOf(step) }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(end = 4.dp)) {
        order.indices.forEach { i ->
            Box(Modifier.size(if (i == idx) 16.dp else 6.dp, 6.dp).clip(CircleShape)
                .background(if (i <= idx) Z.Calm else Z.Surface3))
        }
    }
}

@Composable
private fun Question(title: String, sub: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, lineHeight = 32.sp, letterSpacing = (-0.6).sp)
        Text(sub, color = Z.Muted, fontSize = 15.sp, lineHeight = 21.sp)
    }
}

@Composable
private fun Primary(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Z.Calm, contentColor = Z.OnAccent, disabledContainerColor = Z.Surface2)) {
        Text(text, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
    }
}

@Composable
private fun Secondary(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) { Text(text, color = Z.Muted, fontSize = 15.sp) }
}

@Composable
private fun OptionRow(text: String, color: Color, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Z.Surface).border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
        .clickable(onClick = onClick).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(12.dp))
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun BigChip(text: String, selected: Boolean, color: Color, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(if (selected) color else Z.Surface)
        .border(1.dp, if (selected) color else Z.Line, RoundedCornerShape(50))
        .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 11.dp)) {
        Text(text, color = if (selected) Z.OnAccent else Z.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun NeedRow(n: Need, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (selected) Z.Calm.copy(alpha = 0.18f) else Z.Surface)
        .clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(n.ru, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
            Muted(n.hint)
        }
        Text("→", color = Z.Calm, fontSize = 18.sp)
    }
}

@Composable
private fun AltRow(a: Alt, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (selected) Z.Mint.copy(alpha = 0.16f) else Z.Surface)
        .border(1.dp, if (selected) Z.Mint else Color.Transparent, RoundedCornerShape(20.dp))
        .clickable(onClick = onClick).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(a.text, Modifier.weight(1f), fontSize = 15.sp, lineHeight = 20.sp)
        Spacer(Modifier.width(8.dp))
        Pill("${a.minutes} мин", Z.Mint)
    }
}

@Composable
private fun Numbered(n: Int, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(Z.Mint.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Text("$n", color = Z.Mint, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.width(12.dp))
        Text(text, Modifier.padding(top = 3.dp), fontSize = 16.sp, lineHeight = 22.sp)
    }
}

/** Шкала голода 1–10 с подписью зоны. */
@Composable
private fun HungerScale(value: Int, onChange: (Int) -> Unit) {
    val (label, color) = when (value) {
        in 1..2 -> "Совсем не голоден" to Z.Calm
        in 3..4 -> "Не голоден, просто хочется" to Z.Calm
        in 5..6 -> "Немного проголодался" to Z.Fat
        in 7..8 -> "Голоден" to Z.Mint
        else -> "Очень голоден" to Z.Mint
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Z.Surface).padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("$value", color = color, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 56.sp,
                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = TNUM))
            Text(" / 10", color = Z.Faint, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.padding(bottom = 10.dp))
        }
        Text(label, color = Z.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Slider(value = value.toFloat(), onValueChange = { onChange(it.toInt().coerceIn(1, 10)) }, valueRange = 1f..10f, steps = 8,
            modifier = Modifier.semantics { contentDescription = "Голод от 1 до 10" },
            colors = SliderDefaults.colors(thumbColor = color, activeTrackColor = color, inactiveTrackColor = Z.Surface3,
                activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Muted("сыт"); Muted("голоден") }
    }
}

/** Дышащий круг: вдох 4 с, выдох 6 с (медленное дыхание снижает возбуждение). */
@Composable
private fun Breath(modifier: Modifier, still: Boolean = false) {
    val t = rememberInfiniteTransition(label = "breath")
    val s by t.animateFloat(0.6f, 0.6f, infiniteRepeatable(keyframes {
        durationMillis = 10_000
        0.6f at 0 using FastOutSlowInEasing
        1f at 4_000 using FastOutSlowInEasing
        0.6f at 10_000
    }), label = "s")
    val k = if (still) 0.85f else s
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().scale(k).clip(CircleShape).background(Brush.radialGradient(listOf(Z.Calm.copy(alpha = 0.55f), Z.Mint.copy(alpha = 0.12f)))))
        Box(Modifier.fillMaxSize(0.62f).scale(k).clip(CircleShape).background(Z.Calm.copy(alpha = 0.32f)))
    }
}

@Composable
private fun TimerStep(minutes: Int, alt: Alt?, onDone: () -> Unit) {
    var left by remember(minutes) { mutableIntStateOf(minutes * 60) }
    LaunchedEffect(minutes) {
        while (left > 0) { delay(1000); left-- }
        onDone()
    }
    val inhale = rememberInfiniteTransition(label = "lbl").animateFloat(0f, 10f,
        infiniteRepeatable(tween(10_000, easing = LinearEasing)), label = "ph").value < 4f
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(alt?.text ?: "Просто побудь с этим", textAlign = TextAlign.Center, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, lineHeight = 26.sp)
        Box(Modifier.size(240.dp), contentAlignment = Alignment.Center) {
            Breath(Modifier.fillMaxSize())
            val prog = left / (minutes * 60f)
            Canvas(Modifier.fillMaxSize().padding(4.dp)) {
                drawArc(Z.Surface3, -90f, 360f, false, style = Stroke(4.dp.toPx()))
                drawArc(Z.Mint, -90f, 360f * prog, false, style = Stroke(4.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("%d:%02d".format(left / 60, left % 60), color = Z.Text, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp,
                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = TNUM))
                Text(if (inhale) "вдох" else "выдох", color = Z.Text.copy(alpha = 0.85f), fontSize = 13.sp)
            }
        }
        Text("Тяга — как волна: нарастает, доходит до пика и спадает сама, обычно за 10–20 минут. Не борись с ней — наблюдай, где она в теле и как меняется.",
            color = Z.Muted, textAlign = TextAlign.Center, fontSize = 14.sp, lineHeight = 20.sp)
        TextButton(onClick = onDone) { Text("Уже отпустило", color = Z.Calm) }
    }
}

// ---------------------------------------------------------------------------------------------
// Центр программы

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PauseHub(onClose: () -> Unit, onPause: () -> Unit, onCoach: (String) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val program by app.settings.pause.collectAsState()
    val pauses by app.db.pause().since(today() - 6).collectAsState(initial = emptyList())
    val food by app.db.food().forDay(today()).collectAsState(initial = emptyList())
    var week by remember { mutableStateOf<PauseRepo.Week?>(null) }
    LaunchedEffect(pauses, food) { week = app.pause.week() }
    var addAlt by remember { mutableStateOf(false) }
    var addPlan by remember { mutableStateOf(false) }
    var sourcesOpen by remember { mutableStateOf(false) }
    var reviewing by remember { mutableStateOf(false) }
    var confirmStop by remember { mutableStateOf(false) }
    val stage = Pause.stage(program.startDay, today())

    AuroraBox(Modifier.fillMaxSize().background(Z.Bg), strength = 0.12f) {
        Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") }
                Text("Пауза", fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
            }

            if (stage == null) {
                ZCard {
                    Text("Перестать заедать стресс", fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, lineHeight = 28.sp)
                    Text("Заедание — это привычка: напряжение или скука → еда → короткое облегчение. Мозг запоминает облегчение, поэтому запреты не работают. Работает другое:",
                        fontSize = 15.sp, lineHeight = 21.sp)
                    Numbered(1, "Замечать, почему ешь: одна отметка у записи еды.")
                    Numbered(2, "Ставить паузу между тягой и едой — 10 минут.")
                    Numbered(3, "Давать себе то, что правда нужно: отдых, покой, радость. И планировать вкусное, а не запрещать его.")
                    Muted("8 недель, по 2–3 минуты в день. Калории и вес программа не трогает.")
                    Primary("Начать 8 недель") { app.pause.start() }
                }
            } else {
                StageCard(stage)
            }

            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(listOf(Z.Calm, Z.Mint))).clickable(onClick = onPause).padding(22.dp)) {
                Column {
                    Text("Тянет к еде?", color = Z.OnAccent, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                    Text("Нажми — 10 минут паузы и осознанный выбор", color = Z.OnAccent.copy(alpha = 0.8f), fontSize = 14.sp)
                }
            }

            week?.let { w ->
                val s = w.stats
                SectionTitle("Эта неделя")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BentoTile("${s.emotionalPct}%", "не от голода", Z.Calm, Modifier.weight(1f))
                    BentoTile("${s.pauses}", "пауз", Z.Mint, Modifier.weight(1f))
                    BentoTile(if (s.pauses == 0) "–" else "${s.awarePct}%", "пауз осознанно", Z.Lime, Modifier.weight(1f))
                }
                if (s.tagged > 0) ZCard {
                    CardHeader("Почему ел", null, Z.Calm) { Muted("${s.tagged} из ${s.entries}") }
                    val max = s.byWhy.values.maxOrNull() ?: 1
                    s.byWhy.entries.sortedByDescending { it.value }.forEach { (why, n) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(why.ru, Modifier.width(150.dp), fontSize = 14.sp)
                            Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(Z.Surface2)) {
                                Box(Modifier.fillMaxWidth(n / max.toFloat()).height(10.dp).clip(RoundedCornerShape(5.dp))
                                    .background(if (why.emotional) Z.Calm else Z.Mint))
                            }
                            Text("  $n", fontFamily = Manrope, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (w.untagged > 0) Muted("Без отметки: ${w.untagged}. Отметить можно в «Питании» — нажми на запись.")
                } else if (stage != null) Muted("Пока нет отметок «почему ем». Добавь их к записям в «Питании» — нажми на запись.")
                ZCard {
                    CardHeader("Карта триггеров", null, Z.Mint) { Muted("4 недели") }
                    if (w.triggers.isEmpty()) Muted("Нужно больше данных: хотя бы 4 случая «не от голода». Тогда здесь появятся связи со временем, стрессом и сном из Garmin.")
                    else w.triggers.forEach { Text("• $it", fontSize = 15.sp, lineHeight = 21.sp) }
                }
            }

            ZCard {
                CardHeader("Планы «если — то»", null, Z.Fat) {
                    IconButton(onClick = { addPlan = true }) { Icon(Icons.Filled.Add, "Добавить план", tint = Z.Fat) }
                }
                if (program.plans.isEmpty()) Muted("Готовое решение на трудную минуту. Например: «Если вечером после тяжёлого дня тянет к холодильнику, то я сначала 10 минут гуляю». Такие планы заметно лучше простого намерения.")
                program.plans.forEachIndexed { i, p ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(p, Modifier.weight(1f), fontSize = 15.sp, lineHeight = 20.sp)
                        IconButton(onClick = { app.pause.removePlan(i) }) { Icon(Icons.Filled.Close, "Удалить", tint = Z.Faint) }
                    }
                }
            }

            ZCard {
                CardHeader("Меню вместо еды", null, Z.Mint) {
                    IconButton(onClick = { addAlt = true }) { Icon(Icons.Filled.Add, "Добавить", tint = Z.Mint) }
                }
                Muted("Под каждую потребность — что тебе правда помогает. Убирай лишнее, добавляй своё.")
                Need.entries.forEach { n ->
                    val list = Pause.altsFor(n, program.alts)
                    Text(n.ru, color = Z.Calm, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
                    list.forEach { a ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(a.text, Modifier.weight(1f), fontSize = 14.sp, lineHeight = 19.sp, color = if (a.custom) Z.Text else Z.Muted)
                            IconButton(onClick = { app.pause.removeAlt(a.id) }) { Icon(Icons.Filled.Close, "Убрать", tint = Z.Faint, modifier = Modifier.size(18.dp)) }
                        }
                    }
                }
                TextButton(onClick = { app.pause.resetAlts() }) { Text("Вернуть стандартные варианты", color = Z.Muted) }
            }

            if (stage != null) {
                OutlinedButton(onClick = {
                    reviewing = true
                    scope.launch {
                        val msg = app.pause.reviewMessage()
                        app.pause.markReviewed(stage.week)
                        reviewing = false
                        onCoach(msg)
                    }
                }, Modifier.fillMaxWidth().height(52.dp), enabled = !reviewing, shape = RoundedCornerShape(18.dp)) {
                    if (reviewing) CircularProgressIndicator(Modifier.size(18.dp)) else Text("Разобрать неделю с коучем")
                }
            }

            ZCard {
                Row(Modifier.fillMaxWidth().clickable { sourcesOpen = !sourcesOpen }) {
                    Text("Откуда эти методики", Modifier.weight(1f), fontFamily = Manrope, fontWeight = FontWeight.Bold)
                    Text(if (sourcesOpen) "▴" else "▾", color = Z.Muted)
                }
                if (sourcesOpen) METHODS.forEach { (t, d) ->
                    Text(t, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Muted(d)
                }
            }
            if (stage != null) TextButton(onClick = { confirmStop = true }) { Text("Остановить программу", color = Z.Faint) }
            Spacer(Modifier.height(40.dp))
        }
    }

    if (addAlt) {
        var text by remember { mutableStateOf("") }
        var need by remember { mutableStateOf(Need.CALM) }
        AlertDialog(onDismissRequest = { addAlt = false }, title = { Text("Своя альтернатива") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextField1("Что помогает", text, { text = it }, single = false)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Need.entries.forEach { n -> FilterChip(need == n, { need = n }, label = { Text(n.ru) }) }
                }
            }
        }, confirmButton = {
            TextButton(onClick = { app.pause.addAlt(text, need); addAlt = false }, enabled = text.isNotBlank()) { Text("Добавить") }
        }, dismissButton = { TextButton(onClick = { addAlt = false }) { Text("Отмена") } })
    }
    if (addPlan) {
        var ifText by remember { mutableStateOf("") }
        var thenText by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { addPlan = false }, title = { Text("План «если — то»") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextField1("Если… (ситуация)", ifText, { ifText = it }, single = false)
                TextField1("то я… (конкретное действие)", thenText, { thenText = it }, single = false)
                Muted("Чем конкретнее ситуация и действие, тем лучше срабатывает.")
            }
        }, confirmButton = {
            TextButton(onClick = {
                app.pause.addPlan("Если ${ifText.trim().removePrefix("если ").removePrefix("Если ")}, то ${thenText.trim().removePrefix("то ")}")
                addPlan = false
            }, enabled = ifText.isNotBlank() && thenText.isNotBlank()) { Text("Сохранить") }
        }, dismissButton = { TextButton(onClick = { addPlan = false }) { Text("Отмена") } })
    }
    if (confirmStop) AlertDialog(onDismissRequest = { confirmStop = false }, title = { Text("Остановить программу?") },
        text = { Text("Этапы и вечерние подсказки выключатся. Отметки, паузы и меню останутся, кнопка «Пауза» продолжит работать.") },
        confirmButton = { TextButton(onClick = { app.pause.stop(); confirmStop = false }) { Text("Остановить") } },
        dismissButton = { TextButton(onClick = { confirmStop = false }) { Text("Отмена") } })
}

private val METHODS = listOf(
    "Самонаблюдение" to "Отмечать, когда и почему ешь, — основа поведенческих программ при переедании (КПТ, Фэйрберн; рекомендации NICE). Само наблюдение уже снижает автоматизм.",
    "Назвать чувство" to "Называние эмоции словами снижает её интенсивность (affect labeling, исследования Либермана, 2007).",
    "Пауза и «волна» тяги" to "Тяга нарастает и спадает сама. Наблюдать за ней вместо борьбы — техника urge surfing; осознанность к тяге снижала переедание из-за тяги в пилотных исследованиях приложения Eat Right Now (Брюер).",
    "Шкала голода" to "Различать физический и эмоциональный голод учат программы осознанного питания (MB-EAT, Кристеллер; Am I Hungry?), в RCT они уменьшали эпизоды переедания.",
    "Планы «если — то»" to "Implementation intentions (Голвитцер): заранее решённое действие на конкретную ситуацию. В метаанализах — средний и выше эффект, в том числе для снижения нездоровых перекусов.",
    "Без запретов" to "Жёсткие пищевые запреты усиливают переедание (теория ограничения, Поливи и Херман). Поэтому запланированное удовольствие от еды — часть программы.",
    "Дыхание 4–6" to "Медленное дыхание с удлинённым выдохом снижает физиологическое возбуждение при стрессе.",
)

@Composable
private fun StageCard(stage: com.tikhomirov.zdorovyak.pause.Stage) {
    ZCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (stage.week <= Pause.WEEKS) "НЕДЕЛЯ ${stage.week} ИЗ ${Pause.WEEKS}" else "ПРОГРАММА ПРОЙДЕНА", Modifier.weight(1f), color = Z.Calm, fontSize = 11.sp,
                fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            (1..Pause.WEEKS).forEach { w ->
                Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp))
                    .background(when { w < stage.week -> Z.Calm; w == stage.week -> Z.Mint; else -> Z.Surface3 }))
            }
        }
        Text(stage.title, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
        Text(stage.focus, fontSize = 15.sp, lineHeight = 21.sp)
        stage.tasks.forEach { Row { Text("○  ", color = Z.Mint); Text(it, color = Z.Muted, fontSize = 14.sp, lineHeight = 19.sp) } }
    }
}

@Composable
fun BentoTile(value: String, label: String, color: Color, modifier: Modifier = Modifier, bg: Color = Z.Surface) {
    Column(modifier.clip(RoundedCornerShape(22.dp)).background(bg).padding(horizontal = 14.dp, vertical = 14.dp)) {
        Text(value, color = color, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp,
            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = TNUM))
        Text(label, color = Z.Muted, fontSize = 12.sp, lineHeight = 15.sp)
    }
}

// ---------------------------------------------------------------------------------------------
// Главный экран и дневник

/** Карточка на «Сегодня»: кнопка паузы + этап программы. */
@Composable
fun PauseHero(onPause: () -> Unit, onHub: () -> Unit) {
    val app = LocalApp.current
    val program by app.settings.pause.collectAsState()
    val pauses by app.db.pause().since(today() - 6).collectAsState(initial = emptyList<PauseLog>())
    val stage = Pause.stage(program.startDay, today())
    val done = pauses.count { it.outcome != null && it.outcome != Outcome.HUNGRY.name }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Z.Surface)
        .border(1.dp, Z.Calm.copy(alpha = 0.25f), RoundedCornerShape(28.dp))) {
        AuroraBox(Modifier.fillMaxWidth(), strength = 0.22f) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stage?.let { if (it.week <= Pause.WEEKS) "НЕДЕЛЯ ${it.week} ИЗ ${Pause.WEEKS} · ${it.title.uppercase()}" else "ПАУЗА · ПОДДЕРЖКА" } ?: "ПАУЗА",
                            color = Z.Calm, fontSize = 11.sp, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                        Text("Тянет к еде не от голода?", fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, lineHeight = 24.sp)
                    }
                    Breath(Modifier.size(44.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = onPause, shape = RoundedCornerShape(18.dp), modifier = Modifier.height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Z.Calm, contentColor = Z.OnAccent)) {
                        Text("Пауза · 10 мин", fontFamily = Manrope, fontWeight = FontWeight.ExtraBold)
                    }
                    TextButton(onClick = onHub) {
                        Text(if (stage == null) "Программа на 8 недель" else if (done > 0) "Пауз за неделю: $done" else "Моя программа", color = Z.Muted)
                    }
                }
            }
        }
    }
}

/** Плашка «почему ем» у записи в дневнике: нажал — выбрал из списка. */
@Composable
fun WhyTag(why: String?, onPick: (Why?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val w = Why.of(why)
    Box {
        Box(Modifier.clip(RoundedCornerShape(50))
            .background(when { w == null -> Color.Transparent; w.emotional -> Z.Calm.copy(alpha = 0.16f); else -> Z.Mint.copy(alpha = 0.14f) })
            .border(1.dp, if (w == null) Z.Line else Color.Transparent, RoundedCornerShape(50))
            .clickable { open = true }.padding(horizontal = 10.dp, vertical = 4.dp)) {
            Text(w?.short ?: "почему?", color = when { w == null -> Z.Faint; w.emotional -> Z.Calm; else -> Z.Mint }, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        DropdownMenu(open, { open = false }) {
            Why.entries.forEach { x -> DropdownMenuItem(text = { Text(x.ru) }, onClick = { onPick(x); open = false }) }
            if (w != null) DropdownMenuItem(text = { Text("Убрать отметку", color = Z.Muted) }, onClick = { onPick(null); open = false })
        }
    }
}

/** Выбор «почему ем» в диалогах добавления еды. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WhyChips(selected: Why?, onSelect: (Why?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Почему ем", color = Z.Muted, fontSize = 12.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Why.entries.forEach { w -> FilterChip(selected == w, { onSelect(if (selected == w) null else w) }, label = { Text(w.short) }) }
        }
    }
}
