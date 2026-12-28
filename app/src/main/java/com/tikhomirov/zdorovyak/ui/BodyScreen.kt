package com.tikhomirov.zdorovyak.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tikhomirov.zdorovyak.ui.theme.Z
import kotlinx.coroutines.launch

@Composable
fun BodyScreen(modifier: Modifier, onWeight: () -> Unit, onMeasure: () -> Unit, onOpenLabs: () -> Unit, onPhotos: (PhotoMode) -> Unit, onOpenVitals: () -> Unit = {}) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val profile by app.settings.profile.collectAsState()
    val weights by app.db.body().weights().collectAsState(initial = emptyList())
    val measurements by app.db.body().measurements().collectAsState(initial = emptyList())
    var allWeights by remember { mutableStateOf(false) }
    val labReports by app.db.labs().reports().collectAsState(initial = emptyList())
    val labResults by app.db.labs().results().collectAsState(initial = emptyList())


    LazyColumn(modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            ZCard {
                weights.firstOrNull()?.let { w ->
                    Digits("%.1f".format(ru, w.weightKg), 72.sp)
                    val month = weights.firstOrNull { it.day <= w.day - 28 }
                    Text("кг, ${dayLabel(w.day).lowercase()}" + (month?.let { m ->
                        val d = w.weightKg - m.weightKg
                        ", за месяц ${if (d > 0) "+" else if (d < 0) "−" else ""}${kotlin.math.abs(d).r1()}"
                    } ?: ""), color = Z.Muted, fontSize = 17.sp)
                    Sparkline(weights.take(60).reversed().map { it.weightKg }, Z.Lime, Modifier.fillMaxWidth().height(90.dp))
                    val bmi = w.weightKg / Math.pow(profile.heightCm / 100.0, 2.0)
                    Muted("ИМТ ${bmi.r1()}${profile.targetWeightKg?.let { t -> ", до цели ${(w.weightKg - t).r1()} кг" } ?: ""}" +
                        // Среднее за 7 записей сглаживает колебания воды
                        if (weights.size >= 3) ", среднее ${minOf(7, weights.size)} записей ${weights.take(7).map { it.weightKg }.average().r1()} кг" else "")
                } ?: Muted("Пока нет записей. Взвешивайтесь утром натощак, так тренд честнее.")
                BigButton("Записать вес", onClick = onWeight)
            }
        }
        item { VitalsRow(onOpenVitals) }
        item { BodyPhotosCard(onPhotos) }
        item {
            ZCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    CardHeader("Замеры, см", null, Z.Lime)
                }
                BigSecondary("Записать замеры", onClick = onMeasure)
                if (measurements.isEmpty()) Muted("Талия — главный показатель, раз в 1–2 недели.")
                measurements.take(6).forEach { m ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(dayLabel(m.day))
                        Muted(listOfNotNull(m.waist?.let { "талия ${it.r1()}" }, m.chest?.let { "грудь ${it.r1()}" },
                            m.hips?.let { "бёдра ${it.r1()}" }, m.arm?.let { "рука ${it.r1()}" }, m.thigh?.let { "бедро ${it.r1()}" },
                            m.neck?.let { "шея ${it.r1()}" }).joinToString(" · "), Modifier.weight(1f).padding(horizontal = 8.dp))
                        IconButton(onClick = { scope.launch { app.db.body().deleteMeasurement(m) } }) { Icon(Icons.Filled.Delete, "Удалить", tint = Z.Muted) }
                    }
                }
            }
        }
        item {
            val last = labReports.firstOrNull()
            val rows = com.tikhomirov.zdorovyak.labs.LabTable.rows(labResults)
            val out = rows.filter { it.latest.flag == "H" || it.latest.flag == "L" }
            BigRow("Анализы", icon = Icons.Filled.Science, accent = Z.Blue, sub = when {
                last == null -> "Загрузить PDF или фото бланка"
                else -> "${dayLabel(last.day)}, показателей ${rows.size}" +
                    if (out.isNotEmpty()) "\nВне нормы: " + out.take(3).joinToString { it.name } + (if (out.size > 3) " и ещё ${out.size - 3}" else "") else ""
            }, onClick = onOpenLabs)
        }
        item { SectionTitle("История веса") }
        items(if (allWeights) weights else weights.take(7), key = { it.id }) { w ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(dayLabel(w.day), Modifier.weight(1f))
                Text("${w.weightKg.r1()} кг", fontWeight = FontWeight.SemiBold)
                w.bodyFatPct?.let { Muted("  ${it.r1()}% жира") }
                IconButton(onClick = { scope.launch { app.db.body().deleteWeight(w) } }) { Icon(Icons.Filled.Delete, "Удалить", tint = Z.Muted) }
            }
        }
        if (!allWeights && weights.size > 7) item { BigSecondary("Показать все: ${weights.size}") { allWeights = true } }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
