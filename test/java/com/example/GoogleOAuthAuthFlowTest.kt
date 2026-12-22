package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.SessionPreferences
import com.example.data.supabase.RealtimeEvent
import com.example.data.supabase.RealtimeTable
import com.example.data.supabase.StorageBucket
import com.example.data.supabase.SupabaseConfig
import com.example.data.supabase.SupabaseRealtimeClient
import com.example.data.supabase.SupabaseStorageService
import com.example.domain.model.AuthMethod
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.ui.screens.auth.AuthScreen
import com.example.ui.theme.KalakrutiTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GoogleOAuthAuthFlowTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var sessionPreferences: SessionPreferences

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        sessionPreferences = SessionPreferences(context)
        sessionPreferences.clearAll()
    }

    @Test
    fun `supabase config exposes all three required storage buckets and realtime tables`() {
        assertEquals("product-images", SupabaseConfig.PRODUCT_IMAGES_BUCKET)
        assertEquals("profile-images", SupabaseConfig.PROFILE_IMAGES_BUCKET)
        assertEquals("enhanced-images", SupabaseConfig.ENHANCED_IMAGES_BUCKET)

        assertTrue(SupabaseConfig.REALTIME_TABLES.containsAll(
            listOf("enquiries", "conversations", "notifications", "orders")
        ))
        assertFalse(SupabaseConfig.REALTIME_TABLES.contains("messages"))
    }

    @Test
    fun `supabase config builds secure wss realtime url and validates config placeholders`() {
        assertFalse(
            SupabaseConfig.isConfigured(
                "https://YOUR_PROJECT_REF.supabase.co",
                "YOUR_SUPABASE_PUBLISHABLE_KEY"
            )
        )
        assertTrue(
            SupabaseConfig.isConfigured(
                "https://kalakruti-test.supabase.co",
                "sb_publishable_test_key_1234567890"
            )
        )

        val wsUrl = SupabaseConfig.buildRealtimeWebSocketUrl(
            baseUrl = "https://kalakruti-test.supabase.co/",
            apiKey = "sb_publishable_test_key_1234567890"
        )
        assertTrue(wsUrl.startsWith("wss://kalakruti-test.supabase.co/realtime/v1/websocket?"))
        assertTrue(wsUrl.contains("apikey=sb_publishable_test_key_1234567890"))
        assertTrue(wsUrl.contains("vsn=1.0.0"))

        assertThrowsIllegalArgument {
            SupabaseConfig.buildRealtimeWebSocketUrl("http://insecure.supabase.co", "key_12345678901234567890")
        }
    }

    @Test
    fun `storage segment sanitizer prevents path traversal and empty keys`() {
        assertEquals("firebase_uid_123-abc", SupabaseConfig.sanitizeStorageSegment("firebase_uid_123-abc"))
        assertEquals("prod123", SupabaseConfig.sanitizeStorageSegment("../prod/123"))
        assertThrowsIllegalArgument { SupabaseConfig.sanitizeStorageSegment("   ../  ") }
    }

    @Test
    fun `realtime client parses postgres_changes frames for all live tables`() {
        val messageFrame = JSONObject()
            .put("event", "postgres_changes")
            .put(
                "payload",
                JSONObject().put(
                    "data",
                    JSONObject()
                        .put("table", "notifications")
                        .put("type", "INSERT")
                        .put(
                            "record",
                            JSONObject()
                                .put("id", "notif-1")
                                .put("user_id", "firebase_uid_42")
                                .put("title", "New buyer enquiry")
                        )
                )
            )
            .toString()

        val parsed = SupabaseRealtimeClient.parseRealtimeFrame(messageFrame) as? RealtimeEvent.RowChanged
        assertNotNull(parsed)
        assertEquals(RealtimeTable.NOTIFICATIONS, parsed!!.table)
        assertEquals("INSERT", parsed.eventType)
        assertEquals("New buyer enquiry", parsed.record?.optString("title"))

        // Heartbeat / unrelated frames return null safely.
        assertNull(SupabaseRealtimeClient.parseRealtimeFrame("""{"event":"phx_reply","payload":{"status":"ok"}}"""))
        assertNull(SupabaseRealtimeClient.parseRealtimeFrame(""))

        // Channel status reply detection.
        assertEquals(
            SupabaseRealtimeClient.ChannelStatusSignal.JOINED,
            SupabaseRealtimeClient.parseChannelStatus("""{"topic":"realtime:public","event":"phx_reply","payload":{"status":"ok"}}""")
        )
        assertEquals(
            SupabaseRealtimeClient.ChannelStatusSignal.ERROR,
            SupabaseRealtimeClient.parseChannelStatus("""{"topic":"realtime:public","event":"phx_reply","payload":{"status":"error"}}""")
        )
        assertEquals(
            SupabaseRealtimeClient.ChannelStatusSignal.ERROR,
            SupabaseRealtimeClient.parseChannelStatus("""{"topic":"realtime:public","event":"phx_error"}""")
        )
        assertNull(
            SupabaseRealtimeClient.parseChannelStatus("""{"topic":"phoenix","event":"phx_reply","payload":{"status":"ok"}}""")
        )
    }

    @Test
    fun `storage buckets generate owner-scoped paths and public urls`() {
        val base = "https://kalakruti-test.supabase.co/"
        assertEquals(
            "https://kalakruti-test.supabase.co/storage/v1/object/public/product-images/uid_1/prod_9.jpg",
            SupabaseStorageService.buildPublicObjectUrl(base, StorageBucket.PRODUCT_IMAGES, "uid_1", "prod_9")
        )
        assertEquals(
            "https://kalakruti-test.supabase.co/storage/v1/object/public/profile-images/uid_1/avatar.jpg",
            SupabaseStorageService.buildPublicObjectUrl(base, StorageBucket.PROFILE_IMAGES, "uid_1", "avatar")
        )
        assertEquals(
            "https://kalakruti-test.supabase.co/storage/v1/object/public/enhanced-images/uid_1/prod_9.jpg",
            SupabaseStorageService.buildPublicObjectUrl(base, StorageBucket.ENHANCED_IMAGES, "uid_1", "prod_9")
        )
        assertEquals(10L * 1024L * 1024L, StorageBucket.PRODUCT_IMAGES.maxFileSizeBytes)
        assertEquals(5L * 1024L * 1024L, StorageBucket.PROFILE_IMAGES.maxFileSizeBytes)
        assertEquals(10L * 1024L * 1024L, StorageBucket.ENHANCED_IMAGES.maxFileSizeBytes)

        val wrappedAuthErr = SupabaseStorageService.parseStorageError(
            httpCode = 400,
            rawBody = """{"statusCode":"403","error":"Unauthorized","message":"JWS Protected Header is invalid","code":"AccessDenied"}""",
            bucketId = "product-images"
        )
        assertTrue(wrappedAuthErr.contains("Third-Party Auth", ignoreCase = true))

        val missingBucketErr = SupabaseStorageService.parseStorageError(
            httpCode = 404,
            rawBody = """{"statusCode":"404","error":"not_found","message":"Bucket not found"}""",
            bucketId = "product-images"
        )
        assertTrue(missingBucketErr.contains("not found", ignoreCase = true))
    }

    @Test
    fun `session preferences persists profile and role without storing auth tokens`() = runBlocking {
        val profile = UserProfile(
            id = "firebase_uid_99",
            fullName = "Meera Kumari",
            phoneNumber = "",
            email = "meera.artisan@gmail.com",
            role = UserRole.SELLER,
            studioOrCity = "Jaipur, Rajasthan",
            bio = "Handcrafted blue pottery",
            craftSpecialty = "Pottery",
            avatarUrl = "https://lh3.googleusercontent.com/photo.jpg",
            isOnboarded = true,
            authMethod = AuthMethod.GOOGLE
        )
        sessionPreferences.saveProfile(profile)
        val saved = sessionPreferences.sessionFlow.first()
        assertTrue(saved.isAuthenticated)
        assertEquals("firebase_uid_99", saved.userId)
        assertEquals(UserRole.SELLER, saved.role)
        assertEquals("Meera Kumari", saved.fullName)
        assertEquals("https://lh3.googleusercontent.com/photo.jpg", saved.avatarUrl)

        sessionPreferences.signOutKeepingRole()
        val afterSignOut = sessionPreferences.sessionFlow.first()
        assertFalse(afterSignOut.isAuthenticated)
        assertEquals(UserRole.SELLER, afterSignOut.role)
    }

    @Test
    fun `auth screen shows prominent Google button with logo and zero phone or OTP UI`() {
        var googleClicks = 0
        var clearErrorClicks = 0
        composeTestRule.setContent {
            KalakrutiTheme {
                AuthScreen(
                    isBusy = false,
                    errorMessage = "Google sign-in was cancelled.",
                    onBack = {},
                    onGoogleSignIn = { googleClicks++ },
                    onClearError = { clearErrorClicks++ }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("auth_google_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithContentDescription("Google logo").assertIsDisplayed()
        composeTestRule.onNodeWithText("Continue with Google").assertIsDisplayed()
        composeTestRule.onNodeWithText("Google sign-in was cancelled.").assertIsDisplayed().performClick()

        assertEquals(1, googleClicks)
        assertTrue(clearErrorClicks >= 1)

        // Confirm phone/OTP UI elements do not exist.
        assertTrue(composeTestRule.onAllNodesWithText("+91", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithText("OTP", substring = true, ignoreCase = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithText("mobile number", substring = true, ignoreCase = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `auth screen disables Google button while connecting`() {
        composeTestRule.setContent {
            KalakrutiTheme {
                AuthScreen(
                    isBusy = true,
                    errorMessage = null,
                    onBack = {},
                    onGoogleSignIn = {},
                    onClearError = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("auth_google_button").assertIsNotEnabled()
        composeTestRule.onNodeWithText("Connecting to Google...").assertIsDisplayed()
    }

    private fun assertThrowsIllegalArgument(block: () -> Unit) {
        val threw = try {
            block()
            false
        } catch (_: IllegalArgumentException) {
            true
        }
        assertTrue("Expected IllegalArgumentException to be thrown", threw)
    }
}
