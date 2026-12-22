package com.example

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.ui.components.VoiceCaptureUiState
import com.example.ui.components.VoiceListeningComposerBar
import com.example.ui.components.VoiceMessageController
import com.example.ui.screens.shared.KalakrutiAiChatScreen
import com.example.ui.theme.KalakrutiTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VoiceMessageInputTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun aiChatScreen_showsVoiceButtonAndDisablesWhileGenerating() {
        composeTestRule.setContent {
            KalakrutiTheme {
                KalakrutiAiChatScreen(
                    messages = emptyList(),
                    isGenerating = true,
                    streamingText = "Thinking…",
                    errorMessage = null,
                    onBack = {},
                    onSendMessage = { _, _, _ -> },
                    onRetryLast = {},
                    onClearConversation = {},
                    onShowToast = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("ai_voice_button").assertIsDisplayed().assertIsNotEnabled()
    }

    @Test
    fun voiceListeningBar_rendersPartialTranscriptAndTriggersCancelAndSend() {
        var cancelled = false
        var sentNow = false
        composeTestRule.setContent {
            KalakrutiTheme {
                VoiceListeningComposerBar(
                    state = VoiceCaptureUiState.Listening(
                        partialTranscript = "Can you ship this to Pune by Friday?",
                        levelFraction = 0.7f,
                        isFallbackRecorder = false
                    ),
                    testTagPrefix = "chat",
                    onCancel = { cancelled = true },
                    onStopAndSend = { sentNow = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("chat_voice_listening_bar").assertIsDisplayed()
        composeTestRule.onNodeWithText("Can you ship this to Pune by Friday?").assertIsDisplayed()

        composeTestRule.onNodeWithTag("chat_voice_stop_send_button").performClick()
        assertTrue(sentNow)

        composeTestRule.onNodeWithTag("chat_voice_cancel_button").performClick()
        assertTrue(cancelled)
    }

    @Test
    fun voiceController_autoSendsRecognizedSpeechResult() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sentTexts = mutableListOf<String>()
        val controller = VoiceMessageController(
            context = context,
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
            launchSystemSpeechIntent = {},
            onRequestPermission = {},
            onTranscribeFallbackAudio = null,
            onAutoSendText = { sentTexts.add(it) },
            onToast = {}
        )

        val resultIntent = Intent().putStringArrayListExtra(
            RecognizerIntent.EXTRA_RESULTS,
            arrayListOf("Do you have custom brass diyas?")
        )
        controller.onSystemSpeechIntentResult(Activity.RESULT_OK, resultIntent)

        assertEquals(listOf("Do you have custom brass diyas?"), sentTexts)
        assertTrue(controller.uiState is VoiceCaptureUiState.Idle)
    }
}
