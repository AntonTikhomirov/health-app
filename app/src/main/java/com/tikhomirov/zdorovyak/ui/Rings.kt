package com.tikhomirov.zdorovyak.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tikhomirov.zdorovyak.ui.theme.Z

/** Сколько съедено и сколько нужно по каждому показателю. */
data class Macros(val kcal: Double, val protein: Double, val fat: Double, val carbs: Double)

/**
 * Неделя по калориям: столбики по дням против нормы (пунктир). Сегодняшний день — ярче.
 * [days] — 7 пар (подпись дня, ккал), [target] — норма.
 */
@Composable
fun WeekKcalBars(days: List<Pair<String, Double>>, target: Double, modifier: Modifier = Modifier) {
    val max = maxOf(target * 1.25, days.maxOfOrNull { it.second } ?: 0.0, 1.0)
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(84.dp)) {
            val n = days.size.coerceAtLeast(1)
            val slot = size.width / n
            val bw = slot * 0.46f
            val ty = size.height - (target / max * size.height).toFloat()
            days.forEachIndexed { i, (_, k) ->
                val h = (k / max * size.height).toFloat()
                val x = i * slot + (slot - bw) / 2
                val last = i == days.lastIndex
                val c = when {
                    k <= 0.0 -> Z.Surface3
                    k > target * 1.1 -> Z.Red
                    k >= target * 0.85 -> Z.Kcal
                    else -> Z.Kcal.copy(alpha = 0.55f)
                }
                drawRoundRect(Z.Surface3, Offset(x, 0f), Size(bw, size.height), androidx.compose.ui.geometry.CornerRadius(bw / 2))
                if (h > 0) drawRoundRect(if (last) c else c.copy(alpha = c.alpha * 0.8f), Offset(x, size.height - h), Size(bw, h),
                    androidx.compose.ui.geometry.CornerRadius(bw / 2))
            }
            // линия нормы
            var x = 0f
            while (x < size.width) {
                drawLine(Z.Text.copy(alpha = 0.45f), Offset(x, ty), Offset((x + 6.dp.toPx()).coerceAtMost(size.width), ty), 1.2.dp.toPx())
                x += 10.dp.toPx()
            }
        }
        Row(Modifier.fillMaxWidth()) {
            days.forEachIndexed { i, (label, _) ->
                Text(label, Modifier.weight(1f), color = if (i == days.lastIndex) Z.Text else Z.Muted, fontSize = 11.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}
