package com.tikhomirov.zdorovyak.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tikhomirov.zdorovyak.App
import com.tikhomirov.zdorovyak.vitals.BpSlot
import com.tikhomirov.zdorovyak.ui.theme.Z
import com.tikhomirov.zdorovyak.ui.theme.Manrope
import androidx.compose.foundation.background
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

val LocalApp = staticCompositionLocalOf<App> { error("no app") }
val LocalSnack = staticCompositionLocalOf<(String) -> Unit> { {} }

enum class PhotoMode { CAPTURE, COMPARE }

enum class Tab(val title: String, val icon: ImageVector) {
    TODAY("Сегодня", Icons.Filled.Today),
    FOOD("Еда", Icons.Filled.Restaurant),
    TRAINING("Силовые", Icons.Filled.FitnessCenter),
    BODY("Тело", Icons.Filled.Accessibility),
    COACH("Коуч", Icons.AutoMirrored.Filled.Chat),
}

/** Экраны ввода поверх вкладок (0.9.0): вместо окошек с мелкими полями. */
enum class Entry { FOOD, WEIGHT, MEASURE, OTHER_ACTIVITY, BP, GLUCOSE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot(app: App) {
    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var workoutOpen by rememberSaveable { mutableStateOf(false) }
    var labsOpen by rememberSaveable { mutableStateOf(false) }
    var photoMode by rememberSaveable { mutableStateOf<PhotoMode?>(null) }
    var pauseOpen by rememberSaveable { mutableStateOf(false) }
    var pauseHubOpen by rememberSaveable { mutableStateOf(false) }
    var coachPending by remember { mutableStateOf<String?>(null) }
    var entry by rememberSaveable { mutableStateOf<Entry?>(null) }
    var foodDay by rememberSaveable { mutableStateOf(today()) }
    var foodMeal by rememberSaveable { mutableStateOf<String?>(null) }   // открыть уже записанный приём
    fun food(day: Long, meal: String? = null) { foodDay = day; foodMeal = meal; entry = Entry.FOOD }
    // Давление и сахар: дневник и ввод за выбранный день (из дневника можно дописать пропущенное)
    var vitalsOpen by rememberSaveable { mutableStateOf(false) }
    var vitalsDay by rememberSaveable { mutableStateOf(today()) }
    var bpSlot by rememberSaveable { mutableStateOf(BpSlot.AM) }
    fun bp(day: Long, slot: BpSlot) { vitalsDay = day; bpSlot = slot; entry = Entry.BP }
    fun glucose(day: Long) { vitalsDay = day; entry = Entry.GLUCOSE }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val showSnack: (String) -> Unit = { msg -> scope.launch { snack.showSnackbar(msg) } }

    // Авто-нормы КБЖУ: пересчёт при изменении профиля и при новом взвешивании (и раз в неделю — по факту)
    val profileNow by app.settings.profile.collectAsState()
    val weightsNow by app.db.body().weights().collectAsState(initial = null)
    val measurementsNow by app.db.body().measurements().collectAsState(initial = null)
    LaunchedEffect(profileNow, weightsNow, measurementsNow) {
        if (weightsNow != null) runCatching { app.nutrition.refreshTargets() }
    }

    @Composable
    fun AppContent() {
        if (photoMode != null) {
            BackHandler { photoMode = null }
            when (photoMode) {
                PhotoMode.CAPTURE -> PhotoCaptureScreen(onClose = { photoMode = null })
                else -> PhotoCompareScreen(onClose = { photoMode = null }, onCapture = { photoMode = PhotoMode.CAPTURE })
            }
            return
        }
        if (pauseOpen) {
            BackHandler { pauseOpen = false }
            PauseFlow(
                onClose = { pauseOpen = false },
                onLogFood = { pauseOpen = false; pauseHubOpen = false; tab = Tab.FOOD; food(today()) },
                onCoach = { msg -> pauseOpen = false; pauseHubOpen = false; coachPending = msg; tab = Tab.COACH },
            )
            return
        }
        if (pauseHubOpen) {
            BackHandler { pauseHubOpen = false }
            PauseHub(
                onClose = { pauseHubOpen = false },
                onPause = { pauseOpen = true },
                onCoach = { msg -> pauseHubOpen = false; coachPending = msg; tab = Tab.COACH },
            )
            return
        }
        if (settingsOpen) {
            BackHandler { settingsOpen = false }
            SettingsScreen(onClose = { settingsOpen = false })
            return
        }
        if (labsOpen) {
            BackHandler { labsOpen = false }
            LabsScreen(onClose = { labsOpen = false })
            return
        }
        if (workoutOpen) {
            BackHandler { workoutOpen = false }
            WorkoutScreen(onClose = { workoutOpen = false; tab = Tab.TRAINING })
            return
        }
        entry?.let { e ->
            val close = { entry = null }
            when (e) {
                Entry.FOOD -> FoodFlow(foodDay, foodMeal, onClose = close, onCoach = { coachPending = it; entry = null; tab = Tab.COACH })
                Entry.WEIGHT -> WeightScreen(close)
                Entry.MEASURE -> MeasureScreen(close)
                Entry.OTHER_ACTIVITY -> OtherActivityScreen(close)
                Entry.BP -> BpScreen(vitalsDay, bpSlot, close)
                Entry.GLUCOSE -> GlucoseScreen(vitalsDay, close)
            }
            return
        }
        if (vitalsOpen) {   // после entry: закрыв ввод, возвращаемся в дневник
            VitalsScreen(onClose = { vitalsOpen = false }, onBp = ::bp, onGlucose = ::glucose)
            return
        }
        // Фон: тёмный, с едва заметным свечением цвета текущей вкладки в левом верхнем углу
        val glow = when (tab) { Tab.FOOD -> Z.Lime; Tab.TRAINING -> Z.Orange; Tab.BODY -> Z.Carbs; Tab.COACH -> Z.Calm; Tab.TODAY -> Z.Lime }
        Scaffold(
            modifier = Modifier.background(Z.Bg).drawBehind {
                drawRect(Brush.radialGradient(listOf(glow.copy(alpha = 0.07f), Color.Transparent),
                    center = Offset(size.width * 0.1f, 0f), radius = size.width * 1.1f))
            },
            containerColor = Color.Transparent,
            contentColor = Z.Text,   // прозрачный фон не даёт цвета текста по умолчанию — задаём явно
            topBar = {
                TopAppBar(
                    title = {
                        Text(if (tab == Tab.TODAY) "Здоровяк" else tab.title, fontFamily = Manrope, fontWeight = FontWeight.ExtraBold,
                            fontSize = 28.sp, letterSpacing = (-0.5).sp)
                    },
                    actions = { IconButton(onClick = { settingsOpen = true }, Modifier.size(60.dp)) { Icon(Icons.Filled.Settings, "Настройки", Modifier.size(28.dp), tint = Z.Muted) } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                )
            },
            bottomBar = { BottomNav(tab) { tab = it } },
        ) { pad ->
            val m = Modifier.padding(pad).fillMaxSize()
            when (tab) {
                Tab.TODAY -> TodayScreen(m, onOpenTab = { tab = it }, onStartWorkout = { workoutOpen = true }, onPhoto = { photoMode = PhotoMode.CAPTURE },
                    onPause = { pauseOpen = true }, onPauseHub = { pauseHubOpen = true }, onFood = { food(today()) }, onWeight = { entry = Entry.WEIGHT },
                    onBp = ::bp, onGlucose = ::glucose, onVitals = { vitalsOpen = true })
                Tab.FOOD -> NutritionScreen(m, foodDay, onDay = { foodDay = it }, onAdd = { food(foodDay) }, onMeal = { food(foodDay, it) })
                Tab.TRAINING -> TrainingScreen(m, onStartWorkout = { workoutOpen = true }, onOther = { entry = Entry.OTHER_ACTIVITY })
                Tab.BODY -> BodyScreen(m, onWeight = { entry = Entry.WEIGHT }, onMeasure = { entry = Entry.MEASURE },
                    onOpenLabs = { labsOpen = true }, onPhotos = { photoMode = it }, onOpenVitals = { vitalsOpen = true })
                Tab.COACH -> CoachScreen(m, coachPending, consumePending = { coachPending = null }, onPause = { pauseOpen = true }, onPauseHub = { pauseHubOpen = true })
            }
        }
    }

    // Корневой Surface задаёт цвет текста по умолчанию для ВСЕХ экранов, включая полноэкранные (тренировка, настройки,
    // фото). Без него Text вне Scaffold получал чёрный LocalContentColor — «чёрное на чёрном» в режиме тренировки (0.4.0).
    androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = Z.Bg, contentColor = Z.Text) {
    CompositionLocalProvider(LocalApp provides app, LocalSnack provides showSnack) {
    Box(Modifier.fillMaxSize()) {
        AppContent()
        // Один на все экраны: раньше сообщения не были видны во время тренировки и в настройках
        // Сверху, потому что все кнопки внизу: сообщение не должно закрывать следующее действие.
        SnackbarHost(snack, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 68.dp)) {
            Snackbar(it, shape = RoundedCornerShape(20.dp), containerColor = Z.Surface3, contentColor = Z.Text)
        }
    }
    }
    }
}

/** Меню: пять равных вкладок, подписи видны всегда. «+» убран: действия стоят крупно на самих экранах. */
@Composable
private fun BottomNav(tab: Tab, onTab: (Tab) -> Unit) {
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(28.dp)).background(Z.Surface).padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Tab.entries.forEach { t ->
            val on = t == tab
            val c = if (on) Z.Lime else Z.Muted
            Column(
                Modifier.weight(1f).height(66.dp).clip(RoundedCornerShape(22.dp)).background(if (on) doneBg else Color.Transparent)
                    .clickable(role = Role.Tab) { onTab(t) }.semantics { contentDescription = "Вкладка ${t.title}" },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            ) {
                Icon(t.icon, null, tint = c, modifier = Modifier.size(28.dp))
                Text(t.title, color = c, fontSize = 13.sp, maxLines = 1, softWrap = false, fontFamily = Manrope, fontWeight = FontWeight.Bold)
            }
        }
    }
}
