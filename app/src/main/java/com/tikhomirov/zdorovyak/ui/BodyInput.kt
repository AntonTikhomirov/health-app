package com.tikhomirov.zdorovyak.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tikhomirov.zdorovyak.data.Measurement
import com.tikhomirov.zdorovyak.data.WeightEntry
import com.tikhomirov.zdorovyak.ui.theme.Z
import kotlinx.coroutines.launch

/** Вес: цифра во весь экран и четыре кнопки. Стартует с прошлого веса, поэтому обычно хватает пары нажатий. */
@Composable
fun WeightScreen(onClose: () -> Unit) {
    val app = LocalApp.current
    val snack = LocalSnack.current
    val scope = rememberCoroutineScope()
    val profile = app.settings.profile.value
    var kg by rememberSaveable { mutableStateOf<Double?>(null) }
    var last by remember { mutableStateOf<WeightEntry?>(null) }
    var keyboard by rememberSaveable { mutableStateOf(false) }
    var text by rememberSaveable { mutableStateOf("") }
    var fat by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) {
        last = app.db.body().weightsSince(today() - 3650).lastOrNull()
        if (kg == null) kg = last?.weightKg ?: profile.targetWeightKg ?: 80.0
    }
    BackHandler { onClose() }
    val v = kg ?: return
    fun shift(tenths: Int) { kg = ((Math.round(v * 10) + tenths).coerceIn(300, 3000)) / 10.0 }
    BigScreen("Вес сегодня", onClose, bottom = {
        BigButton("Сохранить", enabled = !keyboard || text.toDoubleOrNull()?.let { it in 30.0..300.0 } == true) {
            val w = if (keyboard) text.toDouble() else v
            scope.launch {
                runCatching { app.db.body().insertWeight(WeightEntry(day = today(), weightKg = w, bodyFatPct = fat.toDoubleOrNull()?.takeIf { it in 3.0..60.0 })) }
                    .onSuccess { snack("Вес записан"); onClose() }.onFailure { snack("Не записано: ${it.message}") }
            }
        }
    }) {
        if (keyboard) {
            NumField("Вес, кг", text, { text = it }, Modifier.fillMaxWidth())
            NumField("% жира, если весы показывают", fat, { fat = it }, Modifier.fillMaxWidth())
        } else {
            Column(Modifier.fillMaxWidth().padding(vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Digits("%.1f".format(ru, v), 104.sp)
                last?.let { l ->
                    val d = v - l.weightKg
                    Text(if (kotlin.math.abs(d) < 0.05) "как ${dayLabel(l.day).lowercase()}" else "${if (d > 0) "+" else "−"}${kotlin.math.abs(d).r1()} кг, было ${l.weightKg.r1()} (${dayLabel(l.day).lowercase()})",
                        color = Z.Muted, fontSize = 17.sp)
                }
            }
            listOf(listOf("−0,1" to -1, "+0,1" to 1), listOf("−1" to -10, "+1" to 10)).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { (t, d) -> BigStep(t, Modifier.weight(1f)) { shift(d) } }
                }
            }
            BigSecondary("Ввести цифрами или добавить % жира") { text = v.r1(); keyboard = true }
        }
    }
}

/** Замеры: одно поле на строку, пустые не записываются. */
@Composable
fun MeasureScreen(onClose: () -> Unit) {
    val app = LocalApp.current
    val snack = LocalSnack.current
    val scope = rememberCoroutineScope()
    val labels = listOf("Талия, см", "Грудь, см", "Бёдра, см", "Рука, см", "Бедро, см", "Шея, см")
    val f = labels.map { rememberSaveable(it) { mutableStateOf("") } }
    var last by remember { mutableStateOf<List<Measurement>>(emptyList()) }
    LaunchedEffect(Unit) { last = app.db.body().lastMeasurements(30) }
    BackHandler { onClose() }
    val get = listOf<(Measurement) -> Double?>({ it.waist }, { it.chest }, { it.hips }, { it.arm }, { it.thigh }, { it.neck })
    BigScreen("Замеры", onClose, bottom = {
        BigButton("Сохранить", enabled = f.any { it.value.toDoubleOrNull() != null }) {
            val v = f.map { it.value.toDoubleOrNull() }
            scope.launch {
                runCatching { app.db.body().insertMeasurement(Measurement(day = today(), waist = v[0], chest = v[1], hips = v[2], arm = v[3], thigh = v[4], neck = v[5])) }
                    .onSuccess { snack("Замеры записаны"); onClose() }.onFailure { snack("Не записано: ${it.message}") }
            }
        }
    }) {
        Muted("Можно заполнить только талию: она главная. Мерить на уровне пупка, на выдохе.")
        labels.forEachIndexed { i, l ->
            val was = last.firstNotNullOfOrNull(get[i])
            NumField(l + (was?.let { " (было ${it.r1()})" } ?: ""), f[i].value, { f[i].value = it }, Modifier.fillMaxWidth())
        }
    }
}
