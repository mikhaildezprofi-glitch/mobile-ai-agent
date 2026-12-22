package com.mikhaildezprofi.mobileaiagent.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.util.Locale

private const val AURORA_VOICE_PREFS = "aurora_voice"

@Composable
fun AuroraLiveModeScreen(
    avatarStyle: String,
    avatarImagePath: String?,
    isThinking: Boolean,
    latestAssistantResponse: String,
    onOpenVoiceSettings: () -> Unit,
    onRecognizedText: (String) -> Unit
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(AURORA_VOICE_PREFS, Context.MODE_PRIVATE) }
    val selectedVoiceName = prefs.getString("voice_name", null)
    val speechRate = prefs.getFloat("speech_rate", 1f)
    val speechPitch = prefs.getFloat("speech_pitch", 1f)
    var ttsReady by remember { mutableStateOf(false) }
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    var listening by remember { mutableStateOf(false) }
    var speechStatus by remember { mutableStateOf("Нажмите на микрофон и говорите") }

    DisposableEffect(context) {
        val engine = TextToSpeech(context.applicationContext) { result ->
            ttsReady = result == TextToSpeech.SUCCESS
            if (result == TextToSpeech.SUCCESS) engineSafeLanguage(ttsEngine)
        }
        ttsEngine = engine
        onDispose {
            engine.stop()
            engine.shutdown()
            ttsEngine = null
            ttsReady = false
        }
    }

    LaunchedEffect(ttsReady, selectedVoiceName, speechRate, speechPitch) {
        val engine = ttsEngine
        if (ttsReady && engine != null) {
            val voices = engine.voices.orEmpty()
            val selected = voices.firstOrNull { it.name == selectedVoiceName }
            if (selected != null) engine.voice = selected else engine.language = Locale.getDefault()
            engine.setSpeechRate(speechRate.coerceIn(0.7f, 1.4f))
            engine.setPitch(speechPitch.coerceIn(0.7f, 1.4f))
        }
    }

    var lastSpoken by remember { mutableStateOf("") }
    LaunchedEffect(latestAssistantResponse, isThinking, ttsReady) {
        val clean = latestAssistantResponse.trim()
        if (ttsReady && !isThinking && clean.isNotBlank() && clean != lastSpoken) {
            lastSpoken = clean
            ttsEngine?.speak(clean.take(4000), TextToSpeech.QUEUE_FLUSH, null, "aurora-live-response")
            speechStatus = "Аврора отвечает голосом"
        }
    }

    val recognitionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        listening = false
        val recognized = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
            ?.trim()
            .orEmpty()
        if (result.resultCode == android.app.Activity.RESULT_OK && recognized.isNotBlank()) {
            speechStatus = "Распознано. Отправляю запрос…"
            onRecognizedText(recognized)
        } else {
            speechStatus = "Речь не распознана. Попробуйте ещё раз."
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startAuroraRecognition(context, recognitionLauncher::launch) {
            listening = true
            speechStatus = "Слушаю…"
        } else {
            speechStatus = "Нет разрешения на микрофон"
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onOpenVoiceSettings) { Text("Голос и речь") }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AuroraAvatarDisplay(
                style = avatarStyle,
                imagePath = avatarImagePath,
                isThinking = isThinking || listening,
                modifier = Modifier.size(232.dp)
            )
            Spacer(Modifier.height(18.dp))
            Text("AURORA LIVE", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            Text(
                when {
                    listening -> "Слушаю вас…"
                    isThinking -> "Обдумываю ответ…"
                    else -> speechStatus
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            FilledTonalButton(
                onClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        startAuroraRecognition(context, recognitionLauncher::launch) {
                            listening = true
                            speechStatus = "Слушаю…"
                        }
                    } else {
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                enabled = !isThinking && !listening,
                modifier = Modifier.fillMaxWidth().height(58.dp)
            ) { Text(if (listening) "Слушаю…" else "Нажмите и говорите") }
            Spacer(Modifier.height(8.dp))
            Text("Голосовой ввод использует доступный на устройстве сервис распознавания речи.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun engineSafeLanguage(engine: TextToSpeech?) {
    runCatching { engine?.language = Locale.getDefault() }
}

private fun startAuroraRecognition(
    context: Context,
    launch: (Intent) -> Unit,
    onStarted: () -> Unit
) {
    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, Locale.getDefault().toLanguageTag())
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        putExtra(RecognizerIntent.EXTRA_PROMPT, "Говорите с AURORA")
    }
    if (intent.resolveActivity(context.packageManager) != null) {
        onStarted()
        launch(intent)
    }
}

@Composable
fun AuroraVoiceSettingsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(AURORA_VOICE_PREFS, Context.MODE_PRIVATE) }
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    var ready by remember { mutableStateOf(false) }
    var availableVoices by remember { mutableStateOf<List<Voice>>(emptyList()) }
    var selectedVoiceName by remember { mutableStateOf(prefs.getString("voice_name", null)) }
    var speechRate by remember { mutableFloatStateOf(prefs.getFloat("speech_rate", 1f)) }
    var speechPitch by remember { mutableFloatStateOf(prefs.getFloat("speech_pitch", 1f)) }
    var voiceMenuExpanded by remember { mutableStateOf(false) }
    var previewStatus by remember { mutableStateOf("Выберите голос и прослушайте образец.") }

    DisposableEffect(context) {
        val engine = TextToSpeech(context.applicationContext) { result ->
            ready = result == TextToSpeech.SUCCESS
            if (result == TextToSpeech.SUCCESS) {
                availableVoices = ttsEngine?.voices.orEmpty().sortedWith(compareBy<Voice>({ it.locale.displayLanguage }, { it.name }))
            }
        }
        ttsEngine = engine
        onDispose {
            engine.stop()
            engine.shutdown()
            ttsEngine = null
        }
    }

    LaunchedEffect(ready) {
        if (ready) {
            availableVoices = ttsEngine?.voices.orEmpty().sortedWith(compareBy<Voice>({ it.locale.displayLanguage }, { it.name }))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Голос и речь") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Доступные голоса устройства", fontWeight = FontWeight.SemiBold)
                Box {
                    OutlinedButton(onClick = { voiceMenuExpanded = true }, modifier = Modifier.fillMaxWidth(), enabled = ready) {
                        Text(availableVoices.firstOrNull { it.name == selectedVoiceName }?.let { "${it.locale.displayLanguage}: ${it.name}" } ?: "Системный голос по умолчанию")
                    }
                    DropdownMenu(expanded = voiceMenuExpanded, onDismissRequest = { voiceMenuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Системный голос по умолчанию") },
                            onClick = { selectedVoiceName = null; voiceMenuExpanded = false }
                        )
                        availableVoices.forEach { voice ->
                            DropdownMenuItem(
                                text = { Text("${voice.locale.displayLanguage} · ${voice.name}") },
                                onClick = { selectedVoiceName = voice.name; voiceMenuExpanded = false }
                            )
                        }
                    }
                }
                Text("Скорость речи: ${"%.1f".format(Locale.US, speechRate)}")
                Slider(value = speechRate, onValueChange = { speechRate = it }, valueRange = 0.7f..1.4f)
                Text("Высота голоса: ${"%.1f".format(Locale.US, speechPitch)}")
                Slider(value = speechPitch, onValueChange = { speechPitch = it }, valueRange = 0.7f..1.4f)
                OutlinedButton(
                    enabled = ready,
                    onClick = {
                        val engine = ttsEngine ?: return@OutlinedButton
                        val voice = availableVoices.firstOrNull { it.name == selectedVoiceName }
                        if (voice != null) engine.voice = voice else engine.language = Locale.getDefault()
                        engine.setSpeechRate(speechRate)
                        engine.setPitch(speechPitch)
                        val result = engine.speak("Здравствуйте. Я Аврора. Проверка выбранного голоса.", TextToSpeech.QUEUE_FLUSH, null, "aurora-voice-preview")
                        previewStatus = if (result == TextToSpeech.SUCCESS) "Воспроизводится пример голоса." else "Не удалось запустить воспроизведение."
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Прослушать образец") }
                Text(if (ready) previewStatus else "Инициализация системного синтезатора речи…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (availableVoices.isEmpty() && ready) {
                    Text("Система не вернула отдельный список голосов. Будет использован голос по умолчанию.", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                prefs.edit()
                    .putString("voice_name", selectedVoiceName)
                    .putFloat("speech_rate", speechRate)
                    .putFloat("speech_pitch", speechPitch)
                    .apply()
                onDismiss()
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}
