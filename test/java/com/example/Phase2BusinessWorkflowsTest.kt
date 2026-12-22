package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.LocalMarketplaceStore
import com.example.data.supabase.repositories.SupabaseMappers.toOrderJson
import com.example.data.supabase.repositories.SupabaseMappers.toOrderRequest
import com.example.data.supabase.repositories.SupabaseMappers.toProfileJson
import com.example.data.supabase.repositories.SupabaseMappers.toUserProfile
import com.example.domain.model.CraftCategory
import com.example.domain.model.FLAT_SHIPPING_INR
import com.example.domain.model.OnboardingValidation
import com.example.domain.model.OrderPricing
import com.example.domain.model.OrderRequest
import com.example.domain.model.OrderStatus
import com.example.domain.model.ProductDraft
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.domain.model.WhatsAppOrderFormatter
import com.example.ui.components.BuyerBottomNavigation
import com.example.ui.components.SellerBottomNavigation
import com.example.ui.i18n.EnglishStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.screens.auth.RoleSelectionScreen
import com.example.ui.screens.seller.AiProductWorkflowScreen
import com.example.ui.theme.KalakrutiTheme
import com.example.ui.utils.WhatsAppLaunchResult
import com.example.ui.utils.WhatsAppLauncher
import com.example.ui.viewmodel.AiCatalogUiState
import com.example.ui.viewmodel.BuyerTab
import com.example.ui.viewmodel.SellerTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase2BusinessWorkflowsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun onboardingValidation_normalizesIndianWhatsAppAndEnforcesAllFields() {
        assertEquals("919876543210", OnboardingValidation.normalizeWhatsAppDigits("98765 43210"))
        assertEquals("919876543210", OnboardingValidation.normalizeWhatsAppDigits("+91-98765-43210"))
        assertEquals("919876543210", OnboardingValidation.normalizeWhatsAppDigits("09876543210"))
        assertEquals("", OnboardingValidation.normalizeWhatsAppDigits("12345"))

        assertNotNull(OnboardingValidation.validateFullName("A"))
        assertNotNull(OnboardingValidation.validateWhatsAppNumber("999"))
        assertNotNull(OnboardingValidation.validateShippingAddress("Short"))
        assertNotNull(OnboardingValidation.validateCity("J"))
        assertNotNull(OnboardingValidation.validateState("R"))
        assertNotNull(OnboardingValidation.validatePinCode("30201"))
        assertNotNull(OnboardingValidation.validatePinCode("3020AB"))

        val incomplete = UserProfile(
            id = "u1",
            fullName = "Ananya Verma",
            phoneNumber = "",
            email = "a@example.com",
            role = UserRole.BUYER,
            studioOrCity = "Jaipur",
            bio = "",
            isOnboarded = true
        )
        assertFalse(OnboardingValidation.isProfileComplete(incomplete))
        assertFalse(incomplete.hasCompleteOnboarding())

        val complete = incomplete.copy(
            phoneNumber = "+91 98765 43210",
            shippingAddress = "42 Hawa Mahal Road, Badi Chaupar",
            city = "Jaipur",
            state = "Rajasthan",
            pinCode = "302002"
        )
        assertTrue(OnboardingValidation.isProfileComplete(complete))
        assertTrue(complete.hasCompleteOnboarding())
        assertTrue(complete.formattedShippingAddress().contains("302002"))
    }

    @Test
    fun orderPricing_appliesFlat99ShippingAndValidatesStockAndReference() {
        assertEquals(99.0, FLAT_SHIPPING_INR, 0.001)
        val breakdown = OrderPricing.compute(unitPriceInr = 1250.0, quantity = 3)
        assertEquals(3750.0, breakdown.subtotalInr, 0.001)
        assertEquals(99.0, breakdown.shippingInr, 0.001)
        assertEquals(3849.0, breakdown.grandTotalInr, 0.001)

        assertNotNull(OrderPricing.validateQuantity(requestedQty = 0, availableStock = 5))
        assertNotNull(OrderPricing.validateQuantity(requestedQty = 6, availableStock = 5))
        assertNotNull(OrderPricing.validateQuantity(requestedQty = 1, availableStock = 0))
        assertNull(OrderPricing.validateQuantity(requestedQty = 2, availableStock = 5))

        val ref = OrderPricing.generateOrderReference(nowMillis = 1766361600000L, suffix = "ab12")
        assertTrue("Expected KK-YYYYMMDD-XXXX format, got $ref", Regex("^KK-\\d{8}-AB12$").matches(ref))
    }

    @Test
    fun whatsAppFormatter_includesAllOrderDetailsAndEncodesSpecialCharactersSafely() {
        val order = OrderRequest(
            id = "ord_uuid_123456",
            orderReference = "KK-20261222-9F3A",
            productId = "prod_1",
            productTitle = "Blue Pottery Vase & Lid",
            buyerId = "buyer_1",
            buyerName = "Ananya Verma",
            sellerId = "seller_1",
            sellerName = "Meera Kumari",
            quantity = 2,
            unitPriceInr = 1500.0,
            subtotalInr = 3000.0,
            shippingInr = 99.0,
            grandTotalInr = 3099.0,
            totalPriceInr = 3099.0,
            shippingAddress = "12 MG Road, Apt #4B, Bengaluru 560001",
            buyerNote = "Gift wrap & fragile tag?",
            status = OrderStatus.REQUESTED
        )

        val msg = WhatsAppOrderFormatter.buildOrderMessage(order, buyerWhatsApp = "+91 98111 22233")
        assertTrue(msg.contains("KK-20261222-9F3A"))
        assertTrue(msg.contains("Blue Pottery Vase & Lid"))
        assertTrue(msg.contains("₹3,000"))
        assertTrue(msg.contains("₹99"))
        assertTrue(msg.contains("₹3,099"))
        assertTrue(msg.contains("Gift wrap & fragile tag?"))
        assertTrue(msg.contains("Pending your confirmation"))

        val url = WhatsAppOrderFormatter.buildWhatsAppUrl("+91 98765 43210", msg)
        assertNotNull(url)
        assertTrue(url!!.startsWith("https://api.whatsapp.com/send?phone=919876543210&text="))
        val encodedText = url.substringAfter("&text=")
        assertFalse("Raw ampersand must be encoded", encodedText.contains("&"))
        assertFalse("Raw space must be encoded", encodedText.contains(" "))
        assertFalse("Raw newline must be encoded", encodedText.contains("\n"))
        assertNull(WhatsAppOrderFormatter.buildWhatsAppUrl("123", msg))
    }

    @Test
    fun supabaseMappersAndLocalStore_roundTripProfileAddressAndOrderPricingFields() {
        val profile = UserProfile(
            id = "usr_p2",
            fullName = "Rohan Kulkarni",
            phoneNumber = "+91 98222 33445",
            email = "rohan@example.com",
            role = UserRole.BUYER,
            studioOrCity = "Pune, Maharashtra",
            bio = "Collector",
            shippingAddress = "14 FC Road, Shivajinagar",
            city = "Pune",
            state = "Maharashtra",
            pinCode = "411004",
            isOnboarded = true
        )
        val parsedProfile = profile.toProfileJson().toUserProfile()
        assertEquals("14 FC Road, Shivajinagar", parsedProfile.shippingAddress)
        assertEquals("Pune", parsedProfile.city)
        assertEquals("Maharashtra", parsedProfile.state)
        assertEquals("411004", parsedProfile.pinCode)
        assertTrue(parsedProfile.hasCompleteOnboarding())

        val order = OrderRequest(
            id = "ord_p2",
            orderReference = "KK-20261222-C0DE",
            productId = "prod_1",
            productTitle = "Dhokra Brass Horse",
            buyerId = "usr_p2",
            buyerName = "Rohan Kulkarni",
            sellerId = "seller_1",
            sellerName = "Bastar Collective",
            quantity = 1,
            unitPriceInr = 2200.0,
            subtotalInr = 2200.0,
            shippingInr = 99.0,
            grandTotalInr = 2299.0,
            totalPriceInr = 2299.0,
            shippingAddress = profile.formattedShippingAddress(),
            status = OrderStatus.REQUESTED
        )
        val parsedOrder = order.toOrderJson().toOrderRequest()
        assertEquals("KK-20261222-C0DE", parsedOrder.orderReference)
        assertEquals(2200.0, parsedOrder.subtotalInr, 0.001)
        assertEquals(99.0, parsedOrder.shippingInr, 0.001)
        assertEquals(2299.0, parsedOrder.grandTotalInr, 0.001)
        assertEquals(OrderStatus.REQUESTED, parsedOrder.status)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalMarketplaceStore(context)
        store.saveOrders(listOf(order))
        val loaded = store.loadOrders().first { it.id == "ord_p2" }
        assertEquals("KK-20261222-C0DE", loaded.orderReference)
        assertEquals(99.0, loaded.shippingInr, 0.001)
        assertEquals(2299.0, loaded.grandTotalInr, 0.001)
    }

    @Test
    fun whatsAppLauncher_handlesUnavailableAndInvalidPhoneGracefully() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val invalidResult = WhatsAppLauncher.launchOrderMessage(context, "99", "Order test")
        assertTrue(invalidResult is WhatsAppLaunchResult.InvalidPhone)

        // Robolectric has no WhatsApp installed, so it must return Unavailable with safe web fallback URL
        val unavailableResult = WhatsAppLauncher.launchOrderMessage(context, "+91 98765 43210", "Order KK-1")
        assertTrue(unavailableResult is WhatsAppLaunchResult.Unavailable)
        val webUrl = (unavailableResult as WhatsAppLaunchResult.Unavailable).webUrl
        assertTrue(webUrl.startsWith("https://api.whatsapp.com/send?phone=919876543210&text="))
    }

    @Test
    fun bottomNavigation_rendersPhase2SellerFiveTabsAndBuyerFourTabs() {
        assertEquals(5, SellerTab.entries.size)
        assertEquals(4, BuyerTab.entries.size)

        var selectedSellerTab: SellerTab? = null
        var selectedBuyerTab: BuyerTab? = null

        composeTestRule.setContent {
            KalakrutiTheme {
                CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                    androidx.compose.foundation.layout.Column {
                        SellerBottomNavigation(
                            activeTab = SellerTab.HOME,
                            onSelect = { selectedSellerTab = it }
                        )
                        BuyerBottomNavigation(
                            activeTab = BuyerTab.EXPLORE,
                            onSelect = { selectedBuyerTab = it }
                        )
                    }
                }
            }
        }

        composeTestRule.onNodeWithTag("seller_nav_ai_assistant").assertIsDisplayed().performClick()
        assertEquals(SellerTab.AI_ASSISTANT, selectedSellerTab)

        composeTestRule.onNodeWithTag("buyer_nav_saved").assertIsDisplayed().performClick()
        assertEquals(BuyerTab.SAVED, selectedBuyerTab)
    }

    @Test
    fun roleSelectionMandatoryMode_hidesBackArrow() {
        composeTestRule.setContent {
            KalakrutiTheme {
                CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                    RoleSelectionScreen(
                        onSelectRole = {},
                        onBack = {},
                        isMandatory = true
                    )
                }
            }
        }
        composeTestRule.onNodeWithText("Step 1 of 2 • Account type").assertIsDisplayed()
        composeTestRule.onNodeWithTag("topbar_back_button").assertDoesNotExist()
    }

    @Test
    fun aiProductStudioStep3_displaysAiSuggestedPriceCardRangeAndRequiredQuantity() {
        val draft = ProductDraft(
            title = "Hand-painted Madhubani Wall Plate",
            category = CraftCategory.PAINTING,
            description = "Intricate folk painting plate.",
            priceText = "1800",
            quantityText = "",
            aiSuggestedPriceInr = 1800.0,
            aiPriceRangeMinInr = 1400.0,
            aiPriceRangeMaxInr = 2400.0,
            aiPricingExplanation = "Based only on visible linework density and glossy finish in the photo; exact diameter and base material are unconfirmed.",
            createdWithAi = true
        )

        composeTestRule.setContent {
            KalakrutiTheme {
                CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                    AiProductWorkflowScreen(
                        draft = draft,
                        step = 3,
                        aiState = AiCatalogUiState.Idle,
                        onBack = {},
                        onSetStep = {},
                        onImageUriPicked = {},
                        onBitmapCaptured = {},
                        onSampleSelected = {},
                        onPresetSelected = {},
                        onGenerateWithAi = {},
                        onUpdateDraft = { _, _, _, _, _, _, _, _ -> },
                        onPreview = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("ai_pricing_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("AI Suggested Price").assertIsDisplayed()
        composeTestRule.onNodeWithText("Range: ₹1,400 – ₹2,400").assertIsDisplayed()
        composeTestRule.onNodeWithTag("use_ai_price_chip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_qty_input").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_price_input").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun supabaseMappers_legacySchemaFallbackOmitsNewColumnsAndDetectsPgrst204() {
        val profile = UserProfile(
            id = "usr_legacy",
            fullName = "Pranav Parmar",
            phoneNumber = "8511047724",
            email = "p@example.com",
            role = UserRole.SELLER,
            studioOrCity = "Vadodara, Gujarat",
            bio = "",
            shippingAddress = "dabka padra",
            city = "Vadodara",
            state = "Gujarat",
            pinCode = "391440",
            isOnboarded = true
        )
        val legacyProfileJson = profile.toProfileJson(includeExtendedAddressFields = false)
        assertFalse(legacyProfileJson.has("city"))
        assertFalse(legacyProfileJson.has("state"))
        assertFalse(legacyProfileJson.has("pin_code"))
        assertFalse(legacyProfileJson.has("shipping_address"))
        assertEquals("Vadodara, Gujarat", legacyProfileJson.getString("studio_or_city"))

        val order = OrderRequest(
            id = "ord_legacy",
            orderReference = "KK-20261222-ABCD",
            productId = "p1",
            productTitle = "Terracotta Vase",
            buyerId = "b1",
            buyerName = "Buyer",
            sellerId = "s1",
            sellerName = "Seller",
            quantity = 2,
            unitPriceInr = 500.0,
            subtotalInr = 1000.0,
            shippingInr = 99.0,
            grandTotalInr = 1099.0,
            totalPriceInr = 1099.0,
            shippingAddress = "dabka padra, Vadodara, Gujarat 391440",
            status = OrderStatus.REQUESTED
        )
        val legacyOrderJson = order.toOrderJson(includePhase2Fields = false)
        assertFalse(legacyOrderJson.has("order_reference"))
        assertFalse(legacyOrderJson.has("subtotal_inr"))
        assertFalse(legacyOrderJson.has("shipping_inr"))
        assertFalse(legacyOrderJson.has("grand_total_inr"))
        assertEquals(1099.0, legacyOrderJson.getDouble("total_price_inr"), 0.001)

        val err = com.example.data.repository.DataError.Validation(
            message = "Could not find the 'city' column of 'profiles' in the schema cache",
            httpStatusCode = 400,
            serverErrorCode = "PGRST204"
        )
        assertTrue(com.example.data.supabase.repositories.SupabaseMappers.isMissingColumnError(err))
    }
}

