package com.tikhomirov.zdorovyak.ui

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.tikhomirov.zdorovyak.data.FoodEntry
import com.tikhomirov.zdorovyak.data.FoodItem
import com.tikhomirov.zdorovyak.nutrition.DraftFood
import com.tikhomirov.zdorovyak.nutrition.FoodBase
import com.tikhomirov.zdorovyak.nutrition.FoodOption
import com.tikhomirov.zdorovyak.nutrition.FoodSource
import com.tikhomirov.zdorovyak.nutrition.MealRating
import com.tikhomirov.zdorovyak.nutrition.ParsedMeal
import com.tikhomirov.zdorovyak.nutrition.Portions
import com.tikhomirov.zdorovyak.pause.Why
import com.tikhomirov.zdorovyak.ui.theme.Manrope
import com.tikhomirov.zdorovyak.ui.theme.Z
import com.tikhomirov.zdorovyak.voice.VoiceInput
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalTime

val meals = listOf("Завтрак", "Обед", "Ужин", "Перекус")

fun defaultMeal(): String = when (LocalTime.now().hour) { in 4..10 -> "Завтрак"; in 11..15 -> "Обед"; in 16..21 -> "Ужин"; else -> "Перекус" }

internal fun ratingColor(l: MealRating.Level) = when (l) {
    MealRating.Level.GREAT, MealRating.Level.GOOD -> Z.Lime
    MealRating.Level.SOSO -> Z.Fat
    MealRating.Level.WEAK -> Z.Red
    MealRating.Level.NONE -> Z.Muted
}

/** Снимок камерой во временный файл, который потом можно отдать Claude. */
fun newPhotoFile(ctx: Context, prefix: String): Pair<File, Uri> {
    val dir = File(ctx.cacheDir, "photos").apply { mkdirs() }
    val f = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
    return f to photoUri(ctx, f)
}

private fun photoUri(ctx: Context, f: File): Uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)

private enum class FStep { MEAL, HOW, SAY, PHOTO, SEARCH, CHECK, ITEM, REVIEW }

private val foodsSaver = Saver<List<DraftFood>, String>({ Json.encodeToString(it) }, { Json.decodeFromString(it) })

/** Салат, который предлагает оценка: среднее огурца и помидора, без масла. */
private val saladItem = FoodItem(name = "Салат из огурцов и помидоров", kcal100 = 20.0, protein100 = 0.9, fat100 = 0.2, carbs100 = 3.5, source = FoodSource.BASE)

/** Шаг граммов: масло и сметана — по 5, остальное — по 10. */
private fun gramStep(f: DraftFood) = if (f.f100 >= 60 || Regex("масло|сметан|майонез|сахар|соус|м[её]д", RegexOption.IGNORE_CASE).containsMatchIn(f.name)) 5.0 else 10.0

/**
 * Запись еды (0.9.0): приём → как записать → граммы → оценка. Один вопрос на экран.
 * [openMeal] — открыть уже записанный приём сразу на оценке.
 */
@Composable
fun FoodFlow(day: Long, openMeal: String?, onClose: () -> Unit, onCoach: (String) -> Unit) {
    val app = LocalApp.current
    val ctx = LocalContext.current
    val snack = LocalSnack.current
    val scope = rememberCoroutineScope()
    val entries by app.db.food().forDay(day).collectAsState(initial = null)
    var step by rememberSaveable { mutableStateOf(if (openMeal != null) FStep.REVIEW else FStep.MEAL) }
    var meal by rememberSaveable { mutableStateOf(openMeal ?: defaultMeal()) }
    var foods by rememberSaveable(stateSaver = foodsSaver) { mutableStateOf(emptyList()) }
    /** true — правим весь записанный приём, false — добавляем к нему. */
    var editing by rememberSaveable { mutableStateOf(false) }
    var editIdx by rememberSaveable { mutableStateOf(-1) }
    var why by rememberSaveable { mutableStateOf(app.pause.pendingWhy?.name) }
    var photoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var comment by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    fun mine(m: String = meal) = entries.orEmpty().filter { it.meal == m }
    fun addFoods(l: List<DraftFood>) { foods = foods + l; step = FStep.CHECK }
    fun openItem(i: Int) { editIdx = i; step = FStep.ITEM }

    fun parsed(m: ParsedMeal, source: String) {
        if (m.items.isEmpty()) { snack("Ничего не распознано. Попробуй по-другому."); step = FStep.HOW; return }
        comment = m.comment
        if (why == null) why = Why.of(m.why)?.name
        // В справочник пишем только то, что взято из базы; оценки ИИ — нет
        addFoods(m.items.map { DraftFood.of(it.per100, it.grams, source, remember = !it.estimated) })
    }

    fun scanBarcode() {
        val opts = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E)
            .enableAutoZoom().build()
        GmsBarcodeScanning.getClient(ctx, opts).startScan()
            .addOnSuccessListener { bc ->
                val code = bc.rawValue ?: return@addOnSuccessListener
                busy = "Ищу продукт $code"
                scope.launch {
                    val r = runCatching { app.nutrition.lookupBarcode(code) }.getOrNull()
                    busy = null
                    val item = r?.item
                    if (item != null) addFoods(listOf(DraftFood.of(item, Portions.forName(item.name).firstOrNull()?.grams ?: 100.0, "barcode")))
                    else {
                        snack(if (r?.nameOnly != null) "Название нашлось, а цифр нет. Сфотографируй этикетку." else "Такого продукта в базе нет. Сфотографируй этикетку.")
                        foods = foods + DraftFood(name = r?.nameOnly.orEmpty(), grams = 100.0, barcode = code, source = "barcode")
                        openItem(foods.lastIndex)
                    }
                }
            }
            .addOnFailureListener { snack("Сканер недоступен: ${it.message}") }
    }

    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok && photoPath != null) step = FStep.PHOTO else photoPath = null
    }
    fun startPhoto() {
        if (!app.claude.hasKey) { snack("Для фото нужен ключ Claude в настройках"); return }
        val (f, uri) = newPhotoFile(ctx, "meal")
        photoPath = f.path
        takePhoto.launch(uri)
    }

    fun save() {
        if (saving) return
        saving = true
        scope.launch {
            runCatching { app.nutrition.saveMeal(day, meal, foods, why, if (editing) mine() else emptyList()) }
                .onSuccess { app.pause.pendingWhy = null; foods = emptyList(); why = null; comment = ""; editing = false; step = FStep.REVIEW }
                .onFailure { snack("Не записано: ${it.message ?: "ошибка базы"}") }
            saving = false
        }
    }

    fun back() {
        when (step) {
            FStep.MEAL -> onClose()
            FStep.REVIEW -> onClose()
            FStep.HOW -> step = if (foods.isNotEmpty()) FStep.CHECK else FStep.MEAL
            FStep.SAY, FStep.SEARCH -> step = FStep.HOW
            FStep.PHOTO -> { photoPath?.let { File(it).delete() }; photoPath = null; step = FStep.HOW }
            FStep.ITEM -> {
                // Пустая заготовка после ненайденного штрихкода не нужна
                foods = foods.filterIndexed { i, f -> i != editIdx || f.name.isNotBlank() }
                step = if (foods.isEmpty()) FStep.HOW else FStep.CHECK
            }
            FStep.CHECK -> if (editing) { foods = emptyList(); editing = false; step = FStep.REVIEW } else step = FStep.HOW
        }
    }
    BackHandler { back() }

    busy?.let { msg ->
        BigScreen(meal, { busy = null }) {
            Column(Modifier.fillMaxWidth().padding(top = 120.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                CircularProgressIndicator(Modifier.size(64.dp))
                Text(msg, fontSize = 18.sp, textAlign = TextAlign.Center)
            }
        }
        return
    }

    when (step) {
        FStep.MEAL -> BigScreen("Что едим?", ::back, if (day == today()) null else dayLabel(day), scroll = false) {
            val now = defaultMeal()
            meals.forEach { m ->
                val l = mine(m)
                val hot = m == now && l.isEmpty() && day == today()
                Column(
                    Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(if (hot) Z.Lime else Z.Surface2)
                        .clickable(role = Role.Button) { meal = m; step = FStep.HOW }.padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(m, color = if (hot) Z.OnAccent else Z.Text, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp)
                    Text(when { l.isNotEmpty() -> "Записан, ${l.sumOf { it.kcal }.r0()} ккал"; hot -> "Сейчас самое время"; else -> "Пока пусто" },
                        color = if (hot) Z.OnAccent.copy(alpha = 0.8f) else Z.Muted, fontSize = 16.sp)
                }
            }
        }

        FStep.HOW -> {
            var yesterday by remember { mutableStateOf<List<FoodEntry>>(emptyList()) }
            LaunchedEffect(day, meal) { yesterday = app.db.food().range(day - 1, day - 1).filter { it.meal == meal } }
            BigScreen(meal, ::back) {
                ScreenTitle("Как записать?")
                Column(
                    Modifier.fillMaxWidth().heightIn(min = 170.dp).clip(RoundedCornerShape(30.dp)).background(Z.Lime)
                        .clickable(role = Role.Button) { step = FStep.SAY }.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.Mic, null, tint = Z.OnAccent, modifier = Modifier.size(44.dp))
                    Text("Сказать", color = Z.OnAccent, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp)
                    Text("«Гречка с курицей и салат»", color = Z.OnAccent.copy(alpha = 0.8f), fontSize = 16.sp)
                }
                BigRow("Сфотографировать", icon = Icons.Filled.CameraAlt, accent = Z.Carbs, sub = "Claude узнает блюда и граммы") { startPhoto() }
                BigRow("Штрихкод", icon = Icons.Filled.QrCodeScanner, accent = Z.Fat, sub = "Для еды в упаковке") { scanBarcode() }
                BigRow("Найти в списке", icon = Icons.Filled.Search, accent = Z.Protein, sub = "Работает без интернета") { step = FStep.SEARCH }
                if (yesterday.isNotEmpty() && foods.isEmpty() && mine().isEmpty())
                    BigRow("Как вчера", icon = Icons.Filled.Replay, accent = Z.Lime, sub = "${yesterday.sumOf { it.kcal }.r0()} ккал одним нажатием") {
                        scope.launch { app.nutrition.repeatMeal(day - 1, day, meal); step = FStep.REVIEW }
                    }
            }
        }

        FStep.SAY -> SayStep(meal, ::back) { text ->
            busy = "Разбираю: «${text.take(60)}»"
            scope.launch {
                runCatching { app.nutrition.parsePhrase(text) }.onSuccess { if (busy != null) parsed(it, "phrase") }
                    .onFailure { snack(it.message ?: "Не удалось разобрать") }
                busy = null
            }
        }

        FStep.PHOTO -> {
            var hint by rememberSaveable { mutableStateOf("") }
            BigScreen(meal, ::back, bottom = {
                BigButton("Разобрать фото") {
                    val f = photoPath?.let(::File) ?: return@BigButton
                    busy = "Claude смотрит на тарелку"
                    scope.launch {
                        runCatching { app.nutrition.analyzePhoto(f, hint) }.onSuccess { r -> photoPath = null; f.delete(); if (busy != null) parsed(r, "photo") }
                            .onFailure { snack(it.message ?: "Ошибка анализа") }   // фото остаётся: можно нажать ещё раз
                        busy = null
                    }
                }
            }) {
                ScreenTitle("Есть что подсказать?", "По фото не видно масла, сахара и начинки. Можно оставить пустым.")
                TextField1("Например: гречка с курицей, ложка масла", hint, { hint = it }, single = false)
            }
        }

        FStep.SEARCH -> SearchStep(meal, ::back, onPick = { i, g -> addFoods(listOf(DraftFood.of(i, g ?: Portions.forName(i.name).lastOrNull()?.grams ?: 100.0, "manual"))) }) { name, g ->
            foods = foods + DraftFood(name = name, grams = g ?: 100.0)
            openItem(foods.lastIndex)
        }

        FStep.CHECK -> {
            val kcal = foods.sumOf { it.kcal }
            BigScreen(if (editing) "$meal, правка" else meal, ::back, bottom = {
                BigButton(if (editing) "Сохранить" else "Записать ${meal.lowercase()}", sub = "${kcal.r0()} ккал, белок ${foods.sumOf { it.protein }.r0()} г",
                    enabled = !saving && (editing || foods.any { it.grams > 0 && it.name.isNotBlank() })) { save() }
            }) {
                ScreenTitle("Проверь граммы")
                if (comment.isNotBlank()) Muted(comment)
                foods.forEachIndexed { i, f ->
                    FoodRow(f, onOpen = { openItem(i) }) { d -> foods = foods.mapIndexed { k, x -> if (k == i) x.copy(grams = (x.grams + d).coerceAtLeast(0.0)) else x } }
                }
                if (foods.isEmpty()) Muted("Всё убрано. Сохрани, и приём пищи удалится.")
                BigSecondary("Добавить ещё продукт") { step = FStep.HOW }
                Text("Почему ем", color = Z.Muted, fontSize = 16.sp)
                BigChoice(Why.entries.map { it.name to it.short }, { it == why }, Z.Calm) { why = if (why == it) null else it }
                Text("Б ${foods.sumOf { it.protein }.r0()}   Ж ${foods.sumOf { it.fat }.r0()}   У ${foods.sumOf { it.carbs }.r0()}", color = Z.Muted, fontSize = 16.sp)
            }
        }

        FStep.ITEM -> foods.getOrNull(editIdx)?.let { f ->
            ItemStep(f, ::back, onChange = { n -> foods = foods.mapIndexed { k, x -> if (k == editIdx) n else x } },
                onDelete = { foods = foods.filterIndexed { k, _ -> k != editIdx }; step = if (foods.isEmpty() && !editing) FStep.HOW else FStep.CHECK })
        } ?: LaunchedEffect(Unit) { step = FStep.HOW }

        FStep.REVIEW -> {
            val list = mine()
            val target = rememberDayTarget(day).target
            ReviewStep(meal, list, target.kcal, target.kcal - entries.orEmpty().sumOf { it.kcal }, loaded = entries != null, onClose = onClose,
                onEdit = { foods = list.map { DraftFood.of(it) }; why = list.firstNotNullOfOrNull { it.why }; editing = true; step = FStep.CHECK },
                onAdd = { step = FStep.HOW },
                onSalad = { scope.launch { app.nutrition.saveMeal(day, meal, listOf(DraftFood.of(saladItem, 200.0, "manual")), null, emptyList()) } },
                onCoach = {
                    onCoach("Разбери мой ${if (meal == "Перекус") "перекус" else meal.lowercase()}: " +
                        list.joinToString { "${it.name} ${it.grams.r0()} г" } + ". Что в составе хорошо, что лучше заменить?")
                })
        }
    }
}

@Composable
private fun FoodRow(f: DraftFood, onOpen: () -> Unit, onStep: (Double) -> Unit) {
    val st = gramStep(f)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Z.Surface).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClickLabel = "Изменить продукт", onClick = onOpen)
            .padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(f.name.ifBlank { "Без названия" }, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, lineHeight = 22.sp)
                if (f.empty) Text("Нет цифр: нажми, чтобы заполнить", color = Z.Orange, fontSize = 14.sp)
                else if (f.itemSource == FoodSource.AI) Text("Оценка ИИ, цифры примерные", color = Z.Fat, fontSize = 14.sp)
            }
            Text("${f.kcal.r0()} ккал", color = Z.Muted, fontSize = 16.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            GramKey("−", "Меньше: ${f.name}") { onStep(-st) }
            Box(Modifier.weight(1f).heightIn(min = 72.dp).clip(RoundedCornerShape(20.dp)).clickable(role = Role.Button, onClickLabel = "Выбрать порцию", onClick = onOpen),
                contentAlignment = Alignment.Center) { Digits("${f.grams.r0()} г", 34.sp) }
            GramKey("+", "Больше: ${f.name}") { onStep(st) }
        }
    }
}

@Composable
private fun GramKey(sign: String, desc: String, onClick: () -> Unit) = Box(
    Modifier.size(width = 88.dp, height = 72.dp).clip(RoundedCornerShape(20.dp)).background(Z.Surface3).clickable(role = Role.Button, onClick = onClick)
        .semantics { contentDescription = desc }, contentAlignment = Alignment.Center,
) { Text(sign, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 36.sp) }

/** «Гречка 200 г, две котлеты, чай с сахаром»: диктовка запускается сразу. */
@Composable
private fun SayStep(meal: String, onBack: () -> Unit, onParse: (String) -> Unit) {
    val app = LocalApp.current
    val snack = LocalSnack.current
    var text by rememberSaveable { mutableStateOf("") }
    var asked by rememberSaveable { mutableStateOf(false) }
    val dictation = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK)
            r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { text = (text + " " + it).trim() }
    }
    fun listen() = runCatching { dictation.launch(VoiceInput.intent()) }.onFailure { snack("На телефоне нет распознавания речи. Установите приложение Google.") }
    LaunchedEffect(Unit) { if (app.claude.hasKey && !asked) { asked = true; listen() } }
    BigScreen(meal, onBack, bottom = {
        BigSecondary(if (text.isBlank()) "Говорить" else "Сказать ещё", color = Z.Lime) { listen() }
        BigButton("Разобрать", enabled = text.isNotBlank() && app.claude.hasKey) { onParse(text.trim()) }
    }) {
        ScreenTitle("Что съел?", "Продукты и граммы разделит ИИ, калории возьмём из базы.")
        TextField1("Гречка 200 г, две котлеты, чай с сахаром", text, { text = it }, single = false)
        if (!app.claude.hasKey) Text("Для разбора фразы нужен ключ Claude в настройках. Без него работает «Найти в списке».", color = Z.Red, fontSize = 16.sp, lineHeight = 22.sp)
    }
}

@Composable
private fun SearchStep(meal: String, onBack: () -> Unit, onPick: (FoodItem, Double?) -> Unit, onManual: (String, Double?) -> Unit) {
    val app = LocalApp.current
    val recent by app.db.food().recentItems().collectAsState(initial = emptyList())
    var text by rememberSaveable { mutableStateOf("") }
    var options by remember { mutableStateOf<List<FoodOption>?>(null) }
    val (name, grams) = FoodBase.splitGrams(text)
    LaunchedEffect(text) {
        if (text.trim().length < 2) { options = null; return@LaunchedEffect }
        delay(150)
        options = app.nutrition.search(name)
    }
    BigScreen(meal, onBack) {
        TextField1("Название, можно с граммами: гречка 180", text, { text = it })
        val list = options
        if (list == null) {
            if (recent.isNotEmpty()) Text("Недавнее", color = Z.Muted, fontSize = 16.sp)
            recent.take(12).forEach { r -> BigRow(r.name, sub = "${r.kcal100.r0()} ккал на 100 г") { onPick(r, null) } }
            if (recent.isEmpty()) Muted("Начни вводить название.")
        } else {
            list.forEach { o -> BigRow(o.item.name, sub = "${o.item.kcal100.r0()} ккал на 100 г, ${FoodSource.label(o.item.source)}") { onPick(o.item, grams) } }
            if (list.isEmpty()) Muted("В базе не нашлось.")
            BigRow("Вписать «${name.trim()}»", icon = Icons.Filled.Edit, accent = Z.Protein, sub = "Этикетка, оценка ИИ или цифры с упаковки") { onManual(name.trim(), grams) }
        }
    }
}

/** Один продукт: порция плиткой, цифры на 100 г, этикетка и оценка ИИ. */
@Composable
private fun ItemStep(f: DraftFood, onBack: () -> Unit, onChange: (DraftFood) -> Unit, onDelete: () -> Unit) {
    val app = LocalApp.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var labelPath by rememberSaveable { mutableStateOf<String?>(null) }
    var numbers by rememberSaveable { mutableStateOf(f.empty) }
    var k by rememberSaveable { mutableStateOf(if (f.empty) "" else f.kcal100.r1()) }
    var p by rememberSaveable { mutableStateOf(if (f.empty) "" else f.p100.r1()) }
    var ft by rememberSaveable { mutableStateOf(if (f.empty) "" else f.f100.r1()) }
    var c by rememberSaveable { mutableStateOf(if (f.empty) "" else f.c100.r1()) }
    fun take(i: FoodItem, name: String) {
        k = i.kcal100.r1(); p = i.protein100.r1(); ft = i.fat100.r1(); c = i.carbs100.r1()
        onChange(f.copy(name = name, kcal100 = i.kcal100, p100 = i.protein100, f100 = i.fat100, c100 = i.carbs100, itemSource = i.source, remember = true))
    }
    fun num() = onChange(f.copy(kcal100 = k.toDoubleOrNull() ?: 0.0, p100 = p.toDoubleOrNull() ?: 0.0, f100 = ft.toDoubleOrNull() ?: 0.0,
        c100 = c.toDoubleOrNull() ?: 0.0, itemSource = FoodSource.USER, remember = true))

    val takeLabel = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val file = labelPath?.let(::File) ?: return@rememberLauncherForActivityResult
        labelPath = null
        if (!ok) { file.delete(); return@rememberLauncherForActivityResult }
        busy = "Claude читает этикетку"; error = null
        scope.launch {
            runCatching { app.nutrition.readLabel(file) }.onSuccess { take(it, f.name.ifBlank { it.name }) }
                .onFailure { error = it.message ?: "Не удалось прочитать этикетку" }
            busy = null
            file.delete()
        }
    }
    BigScreen(f.name.ifBlank { "Продукт" }, onBack, bottom = { BigButton("Готово", enabled = f.name.isNotBlank() && busy == null, onClick = onBack) }) {
        val st = gramStep(f)
        BigStepper("Сколько, г", f.grams.r0(), "${f.kcal.r0()} ккал", "Меньше граммов", "Больше граммов",
            onMinus = { onChange(f.copy(grams = (f.grams - st).coerceAtLeast(0.0))) }, onPlus = { onChange(f.copy(grams = f.grams + st)) }, valueSize = 56.sp)
        val portions = remember(f.name) { Portions.forName(f.name) }
        if (portions.isNotEmpty()) {
            Text("Порции", color = Z.Muted, fontSize = 16.sp)
            BigChoice(portions.flatMap { pt -> listOf(1, 2).map { n -> pt.grams * n to (if (n == 1) pt.label else "2 × ${pt.label}") + ", ${(pt.grams * n).r0()} г" } }.distinctBy { it.first },
                { it == f.grams }) { onChange(f.copy(grams = it)) }
        }
        BigChoice(listOf(50.0, 100.0, 150.0, 200.0, 250.0, 300.0, 400.0).map { it to "${it.r0()} г" }, { it == f.grams }) { onChange(f.copy(grams = it)) }
        if (!numbers) BigSecondary("Название и цифры на 100 г") { numbers = true }
        else {
            TextField1("Название", f.name, { onChange(f.copy(name = it)) })
            Text("На 100 г", color = Z.Muted, fontSize = 16.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField("ккал", k, { k = it; num() }, Modifier.weight(1f)); NumField("белки", p, { p = it; num() }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField("жиры", ft, { ft = it; num() }, Modifier.weight(1f)); NumField("углеводы", c, { c = it; num() }, Modifier.weight(1f))
            }
            BigRow("Снять этикетку", icon = Icons.Filled.DocumentScanner, accent = Z.Fat, sub = "Claude прочитает цифры") {
                if (!app.claude.hasKey) error = "Для этикетки нужен ключ Claude в настройках"
                else { val (file, uri) = newPhotoFile(ctx, "label"); labelPath = file.path; takeLabel.launch(uri) }
            }
            BigRow("Оценить по названию", icon = Icons.Filled.AutoAwesome, accent = Z.Lime, sub = "ИИ прикинет, цифры примерные") {
                if (!app.claude.hasKey) error = "Для оценки нужен ключ Claude в настройках"
                else if (f.name.isBlank()) error = "Сначала впиши название"
                else {
                    busy = "Claude оценивает «${f.name}»"; error = null
                    scope.launch {
                        runCatching { app.nutrition.estimateByName(f.name) }.onSuccess { take(it, f.name) }.onFailure { error = it.message ?: "Ошибка" }
                        busy = null
                    }
                }
            }
        }
        busy?.let { Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.padding(end = 12.dp)); Text(it, fontSize = 16.sp) } }
        error?.let { Text(it, color = Z.Red, fontSize = 16.sp) }
        BigSecondary("Убрать продукт", color = Z.Red, onClick = onDelete)
    }
}

@Composable
private fun ReviewStep(
    meal: String, items: List<FoodEntry>, dayKcal: Double, left: Double, loaded: Boolean,
    onClose: () -> Unit, onEdit: () -> Unit, onAdd: () -> Unit, onSalad: () -> Unit, onCoach: () -> Unit,
) {
    val r = remember(meal, items, dayKcal) { MealRating.rate(meal, items, dayKcal) }
    BigScreen(meal, onClose, bottom = {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigSecondary("Изменить", Modifier.weight(1f).heightIn(min = 80.dp), enabled = items.isNotEmpty(), onClick = onEdit)
            BigButton("Готово", Modifier.weight(1.4f), onClick = onClose)
        }
    }) {
        if (!loaded) return@BigScreen
        if (items.isEmpty()) { ScreenTitle("Пока пусто"); BigSecondary("Записать", onClick = onAdd); return@BigScreen }
        val c = ratingColor(r.level)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(c.copy(alpha = 0.16f)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("${items.sumOf { it.kcal }.r0()} ккал, белок ${items.sumOf { it.protein }.r0()} г, жиры ${items.sumOf { it.fat }.r0()} г, углеводы ${items.sumOf { it.carbs }.r0()} г",
                color = Z.Text, fontSize = 15.sp, lineHeight = 20.sp)
            Text(r.level.title, color = c, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, lineHeight = 33.sp)
        }
        Points("Хорошо", r.good, Icons.Filled.Check, Z.Lime)
        Points("Плохо", r.bad, Icons.Filled.PriorityHigh, Z.Red)
        r.tip?.let { Text(it, fontSize = 18.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold) }
        if (r.addVeg) BigRow("Добавить салат, 200 г", bg = doneBg, sub = "Огурцы и помидоры, 40 ккал", onClick = onSalad)
        Text(if (left >= 0) "На день осталось ${left.r0()} ккал" else "Сверх дневной нормы ${(-left).r0()} ккал", color = Z.Muted, fontSize = 17.sp)
        BigSecondary("Добавить ещё продукт", onClick = onAdd)
        BigSecondary("Спросить коуча о составе", color = Z.Calm, onClick = onCoach)
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun Points(title: String, lines: List<String>, icon: ImageVector, color: Color) {
    if (lines.isEmpty()) return
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Z.Surface).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, color = color, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
        lines.forEach {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(icon, null, tint = color, modifier = Modifier.padding(top = 1.dp).size(22.dp))
                Text(it, Modifier.weight(1f), fontSize = 17.sp, lineHeight = 23.sp)
            }
        }
    }
}
