package com.tikhomirov.zdorovyak.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Stop
import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.tikhomirov.zdorovyak.voice.VoiceInput
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tikhomirov.zdorovyak.ui.theme.Z
import kotlinx.coroutines.launch

private const val PAUSE = "Сделать паузу"
private val prompts = listOf("Разбери мой день", "Что съесть на ужин?", PAUSE, "Как идёт неделя?")

@Composable
fun CoachScreen(modifier: Modifier, pending: String? = null, consumePending: () -> Unit = {}, onPause: () -> Unit = {}, onPauseHub: () -> Unit = {}) {
    val app = LocalApp.current
    val snack = LocalSnack.current
    val scope = rememberCoroutineScope()
    val messages by app.db.chat().all().collectAsState(initial = emptyList())
    var input by rememberSaveable { mutableStateOf("") }
    var thinking by remember { mutableStateOf(false) }
    var typing by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    var memoryOpen by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    val ctx = LocalContext.current
    val speaking by app.speaker.speaking.collectAsState()
    val ttsError by app.speaker.error.collectAsState()
    var listening by remember { mutableStateOf(false) }
    var voicePrefix by remember { mutableStateOf("") }
    val voice = remember { VoiceInput(ctx) }
    DisposableEffect(Unit) { onDispose { voice.stop(); app.speaker.stop() } }
    LaunchedEffect(ttsError) { ttsError?.let { snack(it); app.speaker.clearError() } }

    fun send(text: String, byVoice: Boolean) {
        if (text.isBlank() || thinking) return
        input = ""; thinking = true
        app.speaker.stop()
        scope.launch {
            runCatching { app.coach.send(text) }
                .onSuccess { reply ->
                    val mode = app.settings.ttsWhen
                    if (app.settings.ttsEngine != "off" && (mode == "always" || (mode == "voice" && byVoice))) {
                        val id = app.db.chat().last(1).firstOrNull()?.id ?: -1L
                        app.speaker.speak(reply, id)
                    }
                }
                .onFailure { snack(it.message ?: "Ошибка") }
            thinking = false
        }
    }

    fun onVoiceText(text: String) {
        val full = (voicePrefix + " " + text).trim()
        if (text.isNotBlank() && app.settings.voiceAutoSend) send(full, byVoice = true) else input = full
    }

    // Запасной путь: системное окно диктовки Google, если служба распознавания недоступна напрямую
    val dictation = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { onVoiceText(it) }
        }
    }

    fun startListening() {
        app.speaker.stop()
        voicePrefix = input.trim()
        if (!voice.available) {
            runCatching { dictation.launch(VoiceInput.intent()) }.onFailure { snack("На телефоне нет распознавания речи. Установите приложение Google.") }
            return
        }
        listening = true
        voice.start(
            onPartial = { input = (voicePrefix + " " + it).trim() },
            onFinal = { onVoiceText(it) },
            onError = { snack(it); input = voicePrefix },
            onEnd = { listening = false },
        )
    }

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) startListening() else snack("Без доступа к микрофону диктовка не работает")
    }

    // Сообщение, пришедшее из «Паузы» (разбор недели, рассказ о паузе): отправляем сразу
    LaunchedEffect(pending) { pending?.let { consumePending(); send(it, byVoice = false) } }

    LaunchedEffect(messages.size, thinking) { val n = list.layoutInfo.totalItemsCount; if (n > 0) list.animateScrollToItem(n - 1) }

    Column(modifier.imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { memoryOpen = true }) { Text("Что коуч помнит") }
            if (speaking != null) TextButton(onClick = { app.speaker.stop() }) { Text("Остановить голос") }
            if (speaking == null) TextButton(onClick = { confirmClear = true }) { Text("Очистить чат") }
        }
        LazyColumn(Modifier.weight(1f).padding(horizontal = 12.dp), state = list, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (messages.isEmpty()) item {
                ZCard {
                    Text("Здесь можно разобрать что угодно: срыв в питании, нет сил на тренировку, тревога, плохой сон. Коуч видит ваши данные из приложения, анализы и помнит прошлые разговоры.")
                    Muted("Можно говорить голосом: большая кнопка «Сказать». Ответ на голосовой вопрос коуч зачитает вслух (настраивается в Настройках → Голос коуча).")
                    Muted("Это не замена психотерапевту и врачу. В кризисе: телефон психологической помощи 1303 (Алматы, круглосуточно), экстренно 112.")
                }
            }
            items(messages, key = { it.id }) { m ->
                val mine = m.role == "user"
                Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
                    Column(
                        Modifier.widthIn(max = 330.dp).clip(RoundedCornerShape(24.dp))
                            .background(if (mine) Z.Lime.copy(alpha = 0.18f) else Z.Surface).padding(16.dp),
                    ) {
                        Text(m.content, fontSize = 17.sp, lineHeight = 24.sp)
                        if (!mine && app.settings.ttsEngine != "off") {
                            val playing = speaking == m.id
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                IconButton(onClick = { if (playing) app.speaker.stop() else app.speaker.speak(m.content, m.id) }) {
                                    Icon(if (playing) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                        if (playing) "Остановить" else "Озвучить", tint = if (playing) Z.Lime else Z.Muted)
                                }
                            }
                        }
                    }
                }
            }
            if (thinking) item { Muted("Коуч думает…") }
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!typing && !listening && input.isBlank()) prompts.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { p ->
                        BigSecondary(p, Modifier.weight(1f), color = if (p == PAUSE) Z.Calm else Z.Text, enabled = !thinking) { if (p == PAUSE) onPause() else send(p, byVoice = false) }
                    }
                }
            }
            if (typing || listening || input.isNotBlank()) OutlinedTextField(input, { input = it }, Modifier.fillMaxWidth().focusRequester(focus),
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 18.sp), shape = RoundedCornerShape(22.dp), colors = fieldColors(),
                placeholder = { Text(if (listening) "Говорите…" else "Напишите или надиктуйте…") }, maxLines = 5)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BigButton(if (listening) "Закончить" else "Сказать", Modifier.weight(1.8f), color = if (listening) Z.Red else Z.Lime, enabled = !thinking) {
                    if (listening) voice.finish()
                    else if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startListening()
                    else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                }
                if (input.isNotBlank() && !listening) BigSecondary("Отправить", Modifier.weight(1f).heightIn(min = 80.dp), color = Z.Lime, enabled = !thinking) {
                    typing = false; send(input.trim(), byVoice = false)
                } else BigSecondary(if (typing) "Скрыть" else "Текст", Modifier.weight(1f).heightIn(min = 80.dp), enabled = !listening) { typing = !typing }
            }
        }
        LaunchedEffect(typing) { if (typing) runCatching { focus.requestFocus() } }
    }

    if (memoryOpen) {
        var mem by remember { mutableStateOf(app.settings.coachMemory) }
        AlertDialog(
            onDismissRequest = { memoryOpen = false },
            title = { Text("Память коуча") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Muted("Обновляется автоматически каждые 10 сообщений. Можно поправить вручную.")
                    OutlinedTextField(mem, { mem = it }, Modifier.fillMaxWidth(), minLines = 6)
                }
            },
            confirmButton = { TextButton(onClick = { app.settings.coachMemory = mem; memoryOpen = false }) { Text("Сохранить") } },
            dismissButton = { TextButton(onClick = { memoryOpen = false }) { Text("Закрыть") } },
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Очистить переписку?") },
            text = { Text("Сообщения удалятся. Долговременная память останется (её можно поправить отдельно).") },
            confirmButton = { TextButton(onClick = { scope.launch { app.coach.clearChat() }; confirmClear = false }) { Text("Очистить") } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Отмена") } },
        )
    }
}
