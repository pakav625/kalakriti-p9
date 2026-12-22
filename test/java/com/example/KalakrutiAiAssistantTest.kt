package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.DataError
import com.example.data.repository.DataResult
import com.example.data.repository.LocalMarketplaceStore
import com.example.data.repository.LocalPreviewDataLayer
import com.example.data.supabase.repositories.SupabaseMappers.toAiChatMessage
import com.example.data.supabase.repositories.SupabaseMappers.toAiConversation
import com.example.data.supabase.repositories.SupabaseMappers.toAiMessageJson
import com.example.domain.model.AiChatMessage
import com.example.domain.model.AiConversation
import com.example.domain.model.AiMessageRole
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.ui.screens.shared.KalakrutiAiChatScreen
import com.example.ui.theme.KalakrutiTheme
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KalakrutiAiAssistantTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun aiChatScreen_supportsStarterPromptsSendingClearConfirmationAndLoadingState() {
        val sentMessages = mutableListOf<String>()
        var cleared = false
        val history = listOf(
            AiChatMessage(
                id = "m1",
                conversationId = "ai_conv",
                userId = "seller_1",
                role = AiMessageRole.USER,
                content = "Suggest description tags for brass lamp"
            ),
            AiChatMessage(
                id = "m2",
                conversationId = "ai_conv",
                userId = "seller_1",
                role = AiMessageRole.ASSISTANT,
                content = "Suggested tags: brass, oil lamp, handmade, pooja decor"
            )
        )

        composeTestRule.setContent {
            KalakrutiTheme {
                KalakrutiAiChatScreen(
                    messages = history,
                    isGenerating = false,
                    streamingText = "",
                    errorMessage = null,
                    onBack = {},
                    onSendMessage = { text, _, _ -> sentMessages.add(text) },
                    onRetryLast = {},
                    onClearConversation = { cleared = true },
                    onShowToast = {}
                )
            }
        }

        assertTrue(composeTestRule.onAllNodesWithText("Kalakriti AI").fetchSemanticsNodes().isNotEmpty())
        composeTestRule.onNodeWithText("AI Assistant").assertIsDisplayed()
        composeTestRule.onNodeWithText("Suggest description tags for brass lamp").assertIsDisplayed()
        composeTestRule.onNodeWithText("Suggested tags: brass, oil lamp, handmade, pooja decor").assertIsDisplayed()

        composeTestRule.onNodeWithTag("ai_message_input").performTextInput("What INR price works?")
        composeTestRule.onNodeWithTag("ai_send_button").performClick()
        assertEquals(listOf("What INR price works?"), sentMessages)

        composeTestRule.onNodeWithTag("ai_clear_chat_button").performClick()
        composeTestRule.onNodeWithTag("ai_clear_confirm_button").assertIsDisplayed().performClick()
        assertTrue("Expected clear conversation confirmation to fire callback", cleared)
    }

    @Test
    fun aiChatScreen_disablesSendAndShowsIndicatorWhileGenerating() {
        composeTestRule.setContent {
            KalakrutiTheme {
                KalakrutiAiChatScreen(
                    messages = emptyList(),
                    isGenerating = true,
                    streamingText = "Here are 3 pottery glaze ideas...",
                    errorMessage = null,
                    onBack = {},
                    onSendMessage = { _, _, _ -> },
                    onRetryLast = {},
                    onClearConversation = {},
                    onShowToast = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("ai_loading_indicator").assertIsDisplayed()
        composeTestRule.onNodeWithText("Here are 3 pottery glaze ideas...").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_send_button").assertIsNotEnabled()
    }

    @Test
    fun aiRepository_enforcesSellerOnlyRoleAccess() = runBlocking {
        val dataLayer = LocalPreviewDataLayer()

        val buyer = UserProfile(
            id = "buyer_99",
            fullName = "Buyer Account",
            phoneNumber = "",
            email = "buyer@example.com",
            role = UserRole.BUYER,
            studioOrCity = "Delhi",
            bio = ""
        )
        dataLayer.profiles.upsertProfile(buyer)

        val buyerConvResult = dataLayer.aiAssistant.getOrCreateConversation(buyer.id)
        assertTrue(buyerConvResult is DataResult.Error && buyerConvResult.error is DataError.Forbidden)

        val buyerMsgResult = dataLayer.aiAssistant.saveMessage(
            AiChatMessage(
                id = "m_buyer",
                conversationId = "ai_buyer",
                userId = buyer.id,
                role = AiMessageRole.USER,
                content = "Hello"
            )
        )
        assertTrue(buyerMsgResult is DataResult.Error && buyerMsgResult.error is DataError.Forbidden)

        val seller = buyer.copy(id = "seller_99", role = UserRole.SELLER, fullName = "Artisan Seller")
        dataLayer.profiles.upsertProfile(seller)

        val sellerConvResult = dataLayer.aiAssistant.getOrCreateConversation(seller.id)
        assertTrue(sellerConvResult is DataResult.Success)
        val conv = (sellerConvResult as DataResult.Success).data

        val saveRes = dataLayer.aiAssistant.saveMessage(
            AiChatMessage(
                id = "m_seller_1",
                conversationId = conv.id,
                userId = seller.id,
                role = AiMessageRole.USER,
                content = "Suggest Jaipur blue pottery motifs"
            )
        )
        assertTrue(saveRes is DataResult.Success)

        val loaded = dataLayer.aiAssistant.getMessages(conv.id)
        assertEquals(1, (loaded as DataResult.Success).data.size)

        val clearRes = dataLayer.aiAssistant.clearConversation(conv.id, seller.id)
        assertTrue(clearRes is DataResult.Success)
        val afterClear = dataLayer.aiAssistant.getMessages(conv.id) as DataResult.Success
        assertTrue(afterClear.data.isEmpty())
    }

    @Test
    fun localStore_persistsAndClearsAiHistoryPerSeller() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalMarketplaceStore(context)
        val userId = "seller_store_test"
        val conv = AiConversation(
            id = "ai_conv_1",
            userId = userId,
            title = "Kalakriti AI",
            lastMessage = "Try natural indigo dye",
            lastTimestamp = "Just now"
        )
        val messages = listOf(
            AiChatMessage(
                id = "msg_u1",
                conversationId = conv.id,
                userId = userId,
                role = AiMessageRole.USER,
                content = "Which dyes pair with ivory cotton?"
            ),
            AiChatMessage(
                id = "msg_a1",
                conversationId = conv.id,
                userId = userId,
                role = AiMessageRole.ASSISTANT,
                content = "Try natural indigo dye with madder red borders."
            )
        )

        store.saveAiConversation(userId, conv)
        store.saveAiMessages(userId, messages)

        assertEquals(conv.id, store.loadAiConversation(userId)?.id)
        assertEquals(2, store.loadAiMessages(userId).size)

        store.clearAiChat(userId, removeConversationEntry = true)
        assertNull(store.loadAiConversation(userId))
        assertTrue(store.loadAiMessages(userId).isEmpty())
    }

    @Test
    fun supabaseMappers_roundTripAiConversationAndMessage() {
        val convJson = JSONObject()
            .put("id", "conv_ai_1")
            .put("user_id", "seller_1")
            .put("title", "Kalakriti AI")
            .put("last_message", "Pricing tips")
            .put("last_message_at", "2026-12-20T10:15:00Z")
        val conv = convJson.toAiConversation()
        assertEquals("conv_ai_1", conv.id)
        assertEquals("Kalakriti AI", conv.title)
        assertEquals("Pricing tips", conv.lastMessage)

        val msg = AiChatMessage(
            id = "msg_1",
            conversationId = "conv_ai_1",
            userId = "seller_1",
            role = AiMessageRole.ASSISTANT,
            content = "Start with material + labour + packaging."
        )
        val msgJson = msg.toAiMessageJson()
        val parsed = msgJson.toAiChatMessage()
        assertEquals(AiMessageRole.ASSISTANT, parsed.role)
        assertEquals("Start with material + labour + packaging.", parsed.content)
    }
}
