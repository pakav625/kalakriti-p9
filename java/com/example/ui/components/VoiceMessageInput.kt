package com.example.ui.components

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.domain.model.AppLanguage
import com.example.ui.theme.CardSurface
import com.example.ui.theme.DarkBrown
import com.example.ui.theme.DeepMaroon
import com.example.ui.theme.DeepMaroonDark
import com.example.ui.theme.DeepMaroonSoft
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedBrown
import com.example.ui.theme.SandBeige
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface VoiceCaptureUiState {
    data object Idle : VoiceCaptureUiState

    data class Listening(
        val partialTranscript: String = "",
        val levelFraction: Float = 0.25f,
        val isFallbackRecorder: Boolean = false
    ) : VoiceCaptureUiState

    data object Transcribing : VoiceCaptureUiState
}

/**
 * ============================================================================
 * Voice Message Controller & Dictation Engine
 * ============================================================================
 * Handles live speech-to-text dictation in chat composer bars:
 * - Uses on-device [SpeechRecognizer] with real-time partial results.
 * - Automatically falls back to [MediaRecorder] audio capture + Gemini audio transcription
 *   if system SpeechRecognizer is unavailable on the device or emulator.
 * ============================================================================
 */
class VoiceMessageController internal constructor(
    private val context: Context,
    private val scope: kotlinx.coroutines.CoroutineScope,
    private val launchSystemSpeechIntent: (Intent) -> Unit,
    private val onRequestPermission: () -> Unit,
    private val onTranscribeFallbackAudio: (suspend (ByteArray, String) -> Result<String>)?,
    private val onAutoSendText: (String) -> Unit,
    private val onToast: (String) -> Unit
) {
    var uiState by mutableStateOf<VoiceCaptureUiState>(VoiceCaptureUiState.Idle)
        internal set

    var activeLanguageTag: String = AppLanguage.ENGLISH.bcp47Tag

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var mediaRecorder: MediaRecorder? = null
    private var recordingFile: File? = null
    private var amplitudeJob: Job? = null
    private var latestPartialText: String = ""
    private var didReceiveReadyForSpeech: Boolean = false
    private var speechStartElapsedMs: Long = 0L

    fun onMicButtonTapped() {
        when (uiState) {
            is VoiceCaptureUiState.Idle -> {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    startVoiceCapture()
                } else {
                    onRequestPermission()
                }
            }
            is VoiceCaptureUiState.Listening -> stopAndSend()
            is VoiceCaptureUiState.Transcribing -> Unit
        }
    }

    fun onPermissionResult(granted: Boolean) {
        if (granted) {
            startVoiceCapture()
        } else {
            onToast("Microphone permission is needed to speak your message.")
        }
    }

    fun onSystemSpeechIntentResult(resultCode: Int, data: Intent?) {
        if (resultCode == Activity.RESULT_OK && data != null) {
            val matches = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val transcript = matches?.firstOrNull()?.trim().orEmpty()
            if (transcript.isNotBlank()) {
                onAutoSendText(transcript)
            } else {
                onToast("Didn't catch any speech. Please try again.")
            }
        }
        uiState = VoiceCaptureUiState.Idle
    }

    fun cancel() {
        mainHandler.post {
            stopRecognizerInternal()
            stopRecorderInternal(deleteFile = true)
            latestPartialText = ""
            uiState = VoiceCaptureUiState.Idle
        }
    }

    fun stopAndSend() {
        val current = uiState as? VoiceCaptureUiState.Listening ?: return
        if (current.isFallbackRecorder) {
            finishFallbackRecordingAndTranscribe()
            return
        }
        mainHandler.post {
            val recognizer = speechRecognizer
            if (recognizer != null) {
                runCatching { recognizer.stopListening() }.onFailure {
                    val fallback = latestPartialText.trim()
                    stopRecognizerInternal()
                    uiState = VoiceCaptureUiState.Idle
                    if (fallback.isNotBlank()) {
                        onAutoSendText(fallback)
                    }
                }
            } else {
                val fallback = latestPartialText.trim()
                uiState = VoiceCaptureUiState.Idle
                if (fallback.isNotBlank()) {
                    onAutoSendText(fallback)
                }
            }
        }
    }

    fun release() {
        stopRecognizerInternal()
        stopRecorderInternal(deleteFile = true)
        latestPartialText = ""
        uiState = VoiceCaptureUiState.Idle
    }

    private fun startVoiceCapture() {
        latestPartialText = ""
        speechStartElapsedMs = android.os.SystemClock.elapsedRealtime()
        didReceiveReadyForSpeech = false

        val canUseOnDeviceRecognizer = runCatching {
            SpeechRecognizer.isRecognitionAvailable(context)
        }.getOrDefault(false)

        if (canUseOnDeviceRecognizer) {
            startSpeechRecognizer()
        } else {
            startFallbackVoiceCapture(preferInAppRecorder = true)
        }
    }

    private fun startSpeechRecognizer() {
        mainHandler.post {
            stopRecognizerInternal()
            val recognizer = runCatching {
                SpeechRecognizer.createSpeechRecognizer(context)
            }.getOrNull()

            if (recognizer == null) {
                startFallbackVoiceCapture(preferInAppRecorder = true)
                return@post
            }

            speechStartElapsedMs = android.os.SystemClock.elapsedRealtime()
            speechRecognizer = recognizer
            uiState = VoiceCaptureUiState.Listening(
                partialTranscript = "",
                levelFraction = 0.25f,
                isFallbackRecorder = false
            )

            recognizer.setRecognitionListener(object : RecognitionListener {
                private fun runOnMain(block: () -> Unit) {
                    if (Looper.myLooper() == Looper.getMainLooper()) {
                        block()
                    } else {
                        mainHandler.post(block)
                    }
                }

                override fun onReadyForSpeech(params: Bundle?) {
                    runOnMain { didReceiveReadyForSpeech = true }
                }

                override fun onBeginningOfSpeech() {
                    runOnMain { didReceiveReadyForSpeech = true }
                }

                override fun onRmsChanged(rmsdB: Float) {
                    runOnMain {
                        val current = uiState as? VoiceCaptureUiState.Listening ?: return@runOnMain
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.15f, 1f)
                        if (kotlin.math.abs(normalized - current.levelFraction) > 0.04f) {
                            uiState = current.copy(levelFraction = normalized)
                        }
                    }
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() = Unit

                override fun onPartialResults(partialResults: Bundle?) {
                    runOnMain {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            ?.trim()
                            .orEmpty()
                        if (partial.isNotBlank()) {
                            latestPartialText = partial
                            val current = uiState as? VoiceCaptureUiState.Listening ?: return@runOnMain
                            uiState = current.copy(partialTranscript = partial)
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    runOnMain {
                        val finalText = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            ?.trim()
                            .orEmpty()
                            .ifBlank { latestPartialText.trim() }
                        stopRecognizerInternal()
                        latestPartialText = ""
                        uiState = VoiceCaptureUiState.Idle
                        if (finalText.isNotBlank()) {
                            onAutoSendText(finalText)
                        } else {
                            onToast("Didn't catch any speech. Tap the mic and speak clearly.")
                        }
                    }
                }

                override fun onError(error: Int) {
                    runOnMain {
                        val partialFallback = latestPartialText.trim()
                        stopRecognizerInternal()
                        latestPartialText = ""

                        // If user already spoke valid partial words before timeout/no-match, send them!
                        if (partialFallback.isNotBlank() &&
                            (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
                        ) {
                            uiState = VoiceCaptureUiState.Idle
                            onAutoSendText(finalFallbackOrBlank(partialFallback))
                            return@runOnMain
                        }

                        if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                            uiState = VoiceCaptureUiState.Idle
                            onToast("Microphone permission is needed to speak your message.")
                            return@runOnMain
                        }

                        val elapsedMs = android.os.SystemClock.elapsedRealtime() - speechStartElapsedMs
                        val abortedImmediately = !didReceiveReadyForSpeech || elapsedMs < 2_500L
                        val isServiceOrAudioError = error == SpeechRecognizer.ERROR_CLIENT ||
                            error == SpeechRecognizer.ERROR_AUDIO ||
                            error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                            error == SpeechRecognizer.ERROR_SERVER_DISCONNECTED ||
                            error == SpeechRecognizer.ERROR_NETWORK ||
                            error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                            error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE

                        if ((abortedImmediately || isServiceOrAudioError) &&
                            onTranscribeFallbackAudio != null
                        ) {
                            uiState = VoiceCaptureUiState.Idle
                            startFallbackVoiceCapture(preferInAppRecorder = true)
                            return@runOnMain
                        }

                        uiState = VoiceCaptureUiState.Idle
                        val friendly = when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH,
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard. Check microphone and try again."
                            SpeechRecognizer.ERROR_NETWORK,
                            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network error during voice recognition. Please try again."
                            else -> "Voice recognition interrupted. Please try again."
                        }
                        onToast(friendly)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = buildSpeechIntent(activeLanguageTag)
            runCatching {
                recognizer.startListening(intent)
            }.onFailure {
                stopRecognizerInternal()
                uiState = VoiceCaptureUiState.Idle
                startFallbackVoiceCapture(preferInAppRecorder = true)
            }
        }
    }

    private fun finalFallbackOrBlank(text: String): String = text.trim()

    private fun startFallbackVoiceCapture(preferInAppRecorder: Boolean = false) {
        if (preferInAppRecorder && onTranscribeFallbackAudio != null && startInAppMediaRecorder()) {
            return
        }

        // Try system RecognizerIntent if present; otherwise use MediaRecorder + Gemini transcription.
        val speechIntent = buildSpeechIntent(activeLanguageTag)
        val hasSystemSpeechActivity = runCatching {
            speechIntent.resolveActivity(context.packageManager) != null
        }.getOrDefault(false)

        if (hasSystemSpeechActivity) {
            runCatching {
                launchSystemSpeechIntent(speechIntent)
            }.onSuccess {
                return
            }
        }

        if (onTranscribeFallbackAudio != null && startInAppMediaRecorder()) {
            return
        }

        uiState = VoiceCaptureUiState.Idle
        onToast("Voice recognition service is unavailable on this device.")
    }

    private fun startInAppMediaRecorder(): Boolean {
        stopRecorderInternal(deleteFile = true)
        val outFile = File(context.cacheDir, "voice_msg_${System.currentTimeMillis()}.m4a")
        val recorder = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
        }.getOrNull() ?: return false

        val started = runCatching {
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setAudioEncodingBitRate(64_000)
            recorder.setAudioSamplingRate(16_000)
            recorder.setOutputFile(outFile.absolutePath)
            recorder.prepare()
            recorder.start()
        }.isSuccess

        if (!started) {
            runCatching { recorder.release() }
            runCatching { outFile.delete() }
            return false
        }

        mediaRecorder = recorder
        recordingFile = outFile
        uiState = VoiceCaptureUiState.Listening(
            partialTranscript = "",
            levelFraction = 0.25f,
            isFallbackRecorder = true
        )

        amplitudeJob?.cancel()
        amplitudeJob = scope.launch {
            while (isActive && uiState is VoiceCaptureUiState.Listening) {
                val amp = runCatching { mediaRecorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                val normalized = (amp / 18_000f).coerceIn(0.18f, 1f)
                val current = uiState as? VoiceCaptureUiState.Listening
                if (current != null && current.isFallbackRecorder) {
                    uiState = current.copy(levelFraction = normalized)
                }
                delay(90L)
            }
        }
        return true
    }

    private fun finishFallbackRecordingAndTranscribe() {
        val file = recordingFile
        stopRecorderInternal(deleteFile = false)
        if (file == null || !file.exists() || file.length() == 0L || onTranscribeFallbackAudio == null) {
            runCatching { file?.delete() }
            uiState = VoiceCaptureUiState.Idle
            onToast("No audio recorded. Please try again.")
            return
        }
        uiState = VoiceCaptureUiState.Transcribing
        scope.launch {
            val bytes = withContext(Dispatchers.IO) {
                runCatching { file.readBytes() }.getOrNull().also {
                    runCatching { file.delete() }
                }
            }
            if (bytes == null || bytes.isEmpty()) {
                uiState = VoiceCaptureUiState.Idle
                onToast("Could not read recorded audio. Please try again.")
                return@launch
            }
            val result = onTranscribeFallbackAudio.invoke(bytes, "audio/mp4")
            uiState = VoiceCaptureUiState.Idle
            result.fold(
                onSuccess = { text ->
                    val clean = text.trim()
                    if (clean.isNotBlank()) {
                        onAutoSendText(clean)
                    } else {
                        onToast("Didn't catch any speech. Please try again.")
                    }
                },
                onFailure = { err ->
                    onToast(err.message?.takeIf { it.isNotBlank() } ?: "Could not transcribe voice message.")
                }
            )
        }
    }

    private fun stopRecognizerInternal() {
        val rec = speechRecognizer
        speechRecognizer = null
        if (rec != null) {
            runCatching { rec.cancel() }
            runCatching { rec.destroy() }
        }
    }

    private fun stopRecorderInternal(deleteFile: Boolean) {
        amplitudeJob?.cancel()
        amplitudeJob = null
        val rec = mediaRecorder
        mediaRecorder = null
        if (rec != null) {
            runCatching { rec.stop() }
            runCatching { rec.reset() }
            runCatching { rec.release() }
        }
        val f = recordingFile
        if (deleteFile && f != null) {
            recordingFile = null
            runCatching { f.delete() }
        } else if (deleteFile) {
            recordingFile = null
        }
    }

    private fun buildSpeechIntent(languageTag: String): Intent {
        val effectiveTag = if (languageTag.startsWith("en", ignoreCase = true)) {
            java.util.Locale.getDefault().toLanguageTag().ifBlank { "en-US" }
        } else {
            languageTag
        }
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, effectiveTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, effectiveTag)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 3_000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2_000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1_800L)
        }
    }
}

@Composable
fun rememberVoiceMessageController(
    appLanguage: AppLanguage = AppLanguage.ENGLISH,
    onTranscribeFallbackAudio: (suspend (ByteArray, String) -> Result<String>)? = null,
    onAutoSendText: (String) -> Unit,
    onToast: (String) -> Unit
): VoiceMessageController {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val latestAutoSend by rememberUpdatedState(onAutoSendText)
    val latestToast by rememberUpdatedState(onToast)
    val latestTranscribe by rememberUpdatedState(onTranscribeFallbackAudio)

    lateinit var controllerRef: VoiceMessageController

    val systemSpeechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        controllerRef.onSystemSpeechIntentResult(res.resultCode, res.data)
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        controllerRef.onPermissionResult(granted)
    }

    val controller = remember(context) {
        VoiceMessageController(
            context = context,
            scope = scope,
            launchSystemSpeechIntent = { intent -> systemSpeechLauncher.launch(intent) },
            onRequestPermission = { audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
            onTranscribeFallbackAudio = { bytes, mime ->
                latestTranscribe?.invoke(bytes, mime)
                    ?: Result.failure(IllegalStateException("Speech transcription unavailable."))
            },
            onAutoSendText = { text ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                latestAutoSend(text)
            },
            onToast = { msg -> latestToast(msg) }
        )
    }
    controllerRef = controller
    controller.activeLanguageTag = appLanguage.bcp47Tag

    DisposableEffect(controller) {
        onDispose { controller.release() }
    }

    return controller
}

@Composable
fun VoiceMicTrailingIcon(
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val tint by animateColorAsState(
        targetValue = if (enabled) DeepMaroon else MutedBrown,
        animationSpec = tween(150),
        label = "voice_mic_tint"
    )
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.testTag(testTag)
    ) {
        Icon(
            imageVector = Icons.Rounded.Mic,
            contentDescription = "Speak message to auto-send",
            tint = tint
        )
    }
}

@Composable
fun VoiceListeningComposerBar(
    state: VoiceCaptureUiState,
    testTagPrefix: String,
    onCancel: () -> Unit,
    onStopAndSend: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "voice_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "voice_mic_pulse"
    )

    val listening = state as? VoiceCaptureUiState.Listening
    val isTranscribing = state is VoiceCaptureUiState.Transcribing
    val level = listening?.levelFraction ?: 0.2f
    val partial = listening?.partialTranscript.orEmpty()
    val isFallbackRecorder = listening?.isFallbackRecorder == true

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = DeepMaroonSoft.copy(alpha = 0.55f),
        border = BorderStroke(1.2.dp, DeepMaroon.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .testTag("${testTagPrefix}_voice_listening_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onCancel,
                enabled = !isTranscribing,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(CardSurface)
                    .testTag("${testTagPrefix}_voice_cancel_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Cancel voice input",
                    tint = DarkBrown
                )
            }

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .graphicsLayer {
                        val s = if (isTranscribing) 1f else pulseScale
                        scaleX = s
                        scaleY = s
                    }
                    .clip(CircleShape)
                    .background(DeepMaroon),
                contentAlignment = Alignment.Center
            ) {
                if (isTranscribing) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    val barMultipliers = listOf(0.55f, 0.9f, 1.0f, 0.75f, 0.45f)
                    barMultipliers.forEachIndexed { idx, mult ->
                        val barFraction by animateFloatAsState(
                            targetValue = if (isTranscribing) 0.25f else (level * mult).coerceIn(0.2f, 1f),
                            animationSpec = spring(stiffness = 500f),
                            label = "voice_bar_$idx"
                        )
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height((6 + 14 * barFraction).dp)
                                .clip(RoundedCornerShape(50))
                                .background(DeepMaroon)
                        )
                    }
                    Text(
                        text = when {
                            isTranscribing -> "Generating & sending…"
                            isFallbackRecorder -> "Recording… Tap send"
                            else -> "Listening…"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = DeepMaroonDark,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }

                Text(
                    text = when {
                        isTranscribing -> "Converting your voice into a message"
                        partial.isNotBlank() -> partial
                        isFallbackRecorder -> "Speak clearly, then tap send"
                        else -> "Speak now — message sends automatically"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (partial.isNotBlank()) DarkBrown else MutedBrown,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("${testTagPrefix}_voice_partial_text")
                )
            }

            IconButton(
                onClick = onStopAndSend,
                enabled = !isTranscribing,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (isTranscribing) SandBeige else DeepMaroon)
                    .testTag("${testTagPrefix}_voice_stop_send_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Finish speaking and send message",
                    tint = if (isTranscribing) MutedBrown else Color.White
                )
            }
        }
    }
}
