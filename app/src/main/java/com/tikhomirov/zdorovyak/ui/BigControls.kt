package com.tikhomirov.zdorovyak.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tikhomirov.zdorovyak.ui.theme.Manrope
import com.tikhomirov.zdorovyak.ui.theme.TNUM
import com.tikhomirov.zdorovyak.ui.theme.Z

/*
 * Крупные элементы 0.9.0. Рассчитаны на палец в зале: главная кнопка 80 dp, второстепенные от 64 dp,
 * цифры 56–72 sp. Один набор на все экраны, чтобы приложение выглядело одинаково.
 */

/** Главное действие экрана. */
@Composable
fun BigButton(text: String, modifier: Modifier = Modifier, color: Color = Z.Lime, sub: String? = null, enabled: Boolean = true, onClick: () -> Unit) {
    Column(
        modifier.fillMaxWidth().heightIn(min = 80.dp).clip(RoundedCornerShape(26.dp))
            .background(if (enabled) color else Z.Surface3)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        val c = if (enabled) Z.OnAccent else Z.Muted
        Text(text, color = c, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, lineHeight = 26.sp, textAlign = TextAlign.Center)
        if (sub != null) Text(sub, color = c.copy(alpha = 0.8f), fontSize = 15.sp, textAlign = TextAlign.Center)
    }
}

/** Второстепенное действие: тёмная, но тоже крупная. */
@Composable
fun BigSecondary(text: String, modifier: Modifier = Modifier, color: Color = Z.Text, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.fillMaxWidth().heightIn(min = 64.dp).clip(RoundedCornerShape(22.dp)).background(Z.Surface3)
            .alpha(if (enabled) 1f else 0.5f)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = color, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 21.sp, textAlign = TextAlign.Center) }
}

/** Крупная строка-кнопка: иконка, название, подпись и что-нибудь справа. */
@Composable
fun BigRow(
    title: String, modifier: Modifier = Modifier, sub: String? = null, icon: ImageVector? = null, accent: Color = Z.Lime,
    bg: Color = Z.Surface2, fg: Color = Z.Text, trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 84.dp).clip(RoundedCornerShape(26.dp)).background(bg)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = if (fg == Z.OnAccent) fg else accent, modifier = Modifier.size(30.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = fg, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, lineHeight = 23.sp)
            if (sub != null) Text(sub, color = if (fg == Z.OnAccent) fg.copy(alpha = 0.8f) else Z.Muted, fontSize = 15.sp, lineHeight = 20.sp)
        }
        trailing?.invoke()
    }
}

/** Плитка: крупная подпись и строка под ней. */
@Composable
fun BigTile(title: String, sub: String, modifier: Modifier = Modifier, icon: ImageVector? = null, accent: Color = Z.Lime, onClick: () -> Unit) {
    Column(
        modifier.heightIn(min = 124.dp).clip(RoundedCornerShape(28.dp)).background(Z.Surface2)
            .clickable(role = Role.Button, onClick = onClick).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = accent, modifier = Modifier.size(28.dp))
        Text(title, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
        Text(sub, color = Z.Muted, fontSize = 15.sp, lineHeight = 19.sp)
    }
}

/** Большая цифра с ровными знаками. */
@Composable
fun Digits(text: String, size: TextUnit = 72.sp, color: Color = Z.Text, modifier: Modifier = Modifier) =
    Text(text, modifier, color = color, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = size, lineHeight = size * 1.1f,
        letterSpacing = (-2).sp, maxLines = 1, softWrap = false, style = TextStyle(fontFeatureSettings = TNUM))

/** «− 14 +». Нажатие на саму цифру открывает выбор плиткой, если передан [onValue]. */
@Composable
fun BigStepper(
    label: String, value: String, hint: String?, minusDesc: String, plusDesc: String,
    onMinus: () -> Unit, onPlus: () -> Unit, modifier: Modifier = Modifier, valueSize: TextUnit = 64.sp, onValue: (() -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Z.Surface).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), color = Z.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            if (hint != null) Text(hint, color = Z.Muted, fontSize = 15.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StepKey("−", minusDesc, onMinus)
            Box(
                Modifier.weight(1f).heightIn(min = 104.dp).clip(RoundedCornerShape(24.dp))
                    .then(if (onValue != null) Modifier.clickable(role = Role.Button, onClickLabel = "Выбрать", onClick = onValue) else Modifier),
                contentAlignment = Alignment.Center,
            ) { Digits(value, if (value.length > 3) valueSize * 0.72f else valueSize) }
            StepKey("+", plusDesc, onPlus)
        }
    }
}

@Composable
private fun StepKey(sign: String, desc: String, onClick: () -> Unit) {
    Box(
        Modifier.size(width = 100.dp, height = 104.dp).clip(RoundedCornerShape(24.dp)).background(Z.Surface3)
            .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = desc },
        contentAlignment = Alignment.Center,
    ) { Text(sign, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 48.sp) }
}

/** Варианты крупными кнопками в несколько строк — вместо прокрутки мелких «чипов» вбок. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> BigChoice(options: List<Pair<T, String>>, selected: (T) -> Boolean, color: Color = Z.Lime, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (k, t) ->
            val on = selected(k)
            Box(
                Modifier.heightIn(min = 54.dp).clip(RoundedCornerShape(18.dp)).background(if (on) color else Z.Surface3)
                    .clickable(role = Role.Button) { onSelect(k) }.padding(horizontal = 18.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) { Text(t, color = if (on) Z.OnAccent else Z.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
}

/** Переключатель строкой на всю ширину: нажимается вся строка, а не только рычажок. */
@Composable
fun BigSwitch(title: String, checked: Boolean, sub: String? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 68.dp).clip(RoundedCornerShape(22.dp)).background(Z.Surface2)
            .clickable(role = Role.Switch) { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            if (sub != null) Muted(sub)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** Плитки с числами в три колонки: выбор веса, повторов, граммов. */
@Composable
fun <T> TilePicker(options: List<Pair<T, String>>, selected: T?, accent: Color, onPick: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (v, t) ->
                    val on = v == selected
                    Box(
                        Modifier.weight(1f).heightIn(min = 92.dp).clip(RoundedCornerShape(24.dp)).background(if (on) accent else Z.Surface2)
                            .clickable(role = Role.Button) { onPick(v) },
                        contentAlignment = Alignment.Center,
                    ) { Text(t, color = if (on) Z.OnAccent else Z.Text, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp) }
                }
                repeat(3 - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

/** Шапка полноэкранного шага: крупная кнопка «Назад», название и подпись справа. */
@Composable
fun BigHeader(title: String, onBack: () -> Unit, trailing: String? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.size(60.dp).clip(RoundedCornerShape(20.dp)).background(Z.Surface2).clickable(role = Role.Button, onClick = onBack)
                .semantics { contentDescription = "Назад" },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, modifier = Modifier.size(28.dp)) }
        Text(title, Modifier.weight(1f), fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, lineHeight = 26.sp,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (trailing != null) Text(trailing, color = Z.Muted, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 17.sp)
    }
}

/** Полноэкранный шаг: шапка, прокручиваемое содержимое и действия, прижатые к низу под большой палец. */
@Composable
fun BigScreen(
    title: String, onBack: () -> Unit, trailing: String? = null, scroll: Boolean = true,
    bottom: (@Composable ColumnScope.() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BigHeader(title, onBack, trailing)
        Column(Modifier.weight(1f).then(if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier),
            verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
        if (bottom != null) Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = bottom)
    }
}

@Composable
fun ScreenTitle(text: String, sub: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, lineHeight = 35.sp, letterSpacing = (-0.6).sp)
        if (sub != null) Text(sub, color = Z.Muted, fontSize = 16.sp, lineHeight = 22.sp)
    }
}

internal val doneBg = Color(0xFF2C3A15)

/** Обводка активного элемента. */
internal fun Modifier.outline(on: Boolean, color: Color, radius: Int) =
    if (on) border(2.dp, color, RoundedCornerShape(radius.dp)) else this

/** Кнопка шага с подписью: «+0,1», «−1». */
@Composable
fun BigStep(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) = Box(
    modifier.heightIn(min = 96.dp).clip(RoundedCornerShape(26.dp)).background(Z.Surface3).clickable(role = Role.Button, onClick = onClick),
    contentAlignment = Alignment.Center,
) { Text(text, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp) }

/** Кнопка с произвольным содержимым для рядов и карточек: не ниже 60 dp. */
@Composable
fun ActionButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, color: Color = Z.Surface3, content: @Composable RowScope.() -> Unit) =
    Button(onClick, modifier.heightIn(min = 60.dp), enabled = enabled, shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = if (color == Z.Surface3) Z.Text else Z.OnAccent,
            disabledContainerColor = Z.Surface2, disabledContentColor = Z.Muted), content = content)
