package com.tikhomirov.zdorovyak.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tikhomirov.zdorovyak.data.FoodEntry
import com.tikhomirov.zdorovyak.nutrition.MealRating
import com.tikhomirov.zdorovyak.ui.theme.Manrope
import com.tikhomirov.zdorovyak.ui.theme.Z

/** Сколько осталось на день и три полосы БЖУ — общая карточка для «Сегодня» и «Еды». */
@Composable
fun KcalLeft(entries: List<FoodEntry>, dt: DayTarget) {
    val left = dt.target.kcal - entries.sumOf { it.kcal }
    Digits(kotlin.math.abs(left).r0(), 64.sp, if (left >= 0) Z.Text else Z.Fat)
    Text(if (left >= 0) "ккал осталось из ${dt.target.kcal.r0()}" else "ккал сверх ${dt.target.kcal.r0()}", color = Z.Muted, fontSize = 17.sp)
    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MacroBar("Белок", entries.sumOf { it.protein }, dt.target.protein, Z.Protein, Modifier.weight(1f))
        MacroBar("Жиры", entries.sumOf { it.fat }, dt.target.fat, Z.Fat, Modifier.weight(1f))
        MacroBar("Углеводы", entries.sumOf { it.carbs }, dt.target.carbs, Z.Carbs, Modifier.weight(1f))
    }
    ActivityBurnRow(dt)
}

/** День питания: сколько осталось, приёмы с оценкой и одна большая кнопка записи. */
@Composable
fun NutritionScreen(modifier: Modifier, day: Long, onDay: (Long) -> Unit, onAdd: () -> Unit, onMeal: (String) -> Unit) {
    val app = LocalApp.current
    val profile by app.settings.profile.collectAsState()
    val energy by app.settings.energy.collectAsState()
    val entries by remember(day) { app.db.food().forDay(day) }.collectAsState(initial = emptyList())
    var showEnergyNote by remember { mutableStateOf(false) }
    // Калории за 7 дней, заканчивая выбранным днём (для столбиков «Неделя»)
    var week by remember { mutableStateOf<List<Pair<String, Double>>>(emptyList()) }
    LaunchedEffect(day, entries) {
        val byDay = app.db.food().kcalByDay(day - 6, day).associate { it.day to it.kcal }
        week = (day - 6..day).map { d ->
            java.time.LocalDate.ofEpochDay(d).dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, ru).removeSuffix(".").replaceFirstChar { it.uppercase() } to (byDay[d] ?: 0.0)
        }
    }
    val dt = rememberDayTarget(day)

    LazyColumn(modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onDay(day - 1) }, Modifier.size(56.dp)) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Предыдущий день", Modifier.size(32.dp)) }
                Text(dayLabel(day), Modifier.weight(1f), fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, textAlign = TextAlign.Center)
                IconButton(onClick = { onDay(day + 1) }, Modifier.size(56.dp), enabled = day < today()) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Следующий день", Modifier.size(32.dp))
                }
            }
        }
        item { ZCard { KcalLeft(entries, dt) } }
        item { BigButton("Записать еду", onClick = onAdd) }
        meals.forEach { m ->
            item(key = m) {
                val list = entries.filter { it.meal == m }
                val r = MealRating.rate(m, list, dt.target.kcal)
                BigRow(m, sub = if (list.isEmpty()) "Пока пусто" else "${list.sumOf { it.kcal }.r0()} ккал, белка ${list.sumOf { it.protein }.r0()} г\n${list.joinToString { it.name }}",
                    trailing = { if (r.level.short.isNotEmpty()) Text(r.level.short, color = ratingColor(r.level), fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp) }) { onMeal(m) }
            }
        }
        if (week.any { it.second > 0 }) item {
            ZCard {
                val logged = week.filter { it.second > 0 }
                CardHeader("Неделя", null, Z.Lime) { Muted("в среднем ${(logged.sumOf { it.second } / logged.size).r0()} ккал") }
                WeekKcalBars(week, profile.kcalTarget.toDouble())
            }
        }
        item {
            val status = when {
                !profile.autoTargets -> "Нормы заданы вручную"
                energy.adaptive && energy.tdee != null -> "Нормы авто, ${if (energy.baseMode) "базовый " else ""}расход по факту около ${energy.tdee!!.r0()} ккал"
                energy.formulaTdee != null -> "Нормы авто, ${if (profile.activityToTarget) "базовый " else ""}расход по формуле около ${energy.formulaTdee!!.r0()} ккал" +
                    (if (profile.useLeanMass && energy.leanKg != null) " (по сухой массе ${energy.leanKg!!.r0()} кг)" else "")
                else -> "Нормы авто, нужен вес"
            }
            val more = energy.note.isNotBlank() && profile.autoTargets
            Row(Modifier.fillMaxWidth().clickable(enabled = more) { showEnergyNote = !showEnergyNote }.padding(vertical = 12.dp)) {
                Muted(status + if (more) (if (showEnergyNote) "  ▴" else "  ▾") else "")
            }
            if (showEnergyNote && more) Muted(energy.note)
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
