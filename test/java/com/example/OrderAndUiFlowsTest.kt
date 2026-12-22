package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.repository.LocalPreviewDataLayer
import com.example.domain.model.AppLanguage
import com.example.domain.model.CraftCategory
import com.example.domain.model.OrderRequest
import com.example.domain.model.OrderStatus
import com.example.domain.model.Product
import com.example.domain.model.ProductStatus
import com.example.domain.model.UserRole
import com.example.ui.i18n.EnglishStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.screens.auth.AuthScreen
import com.example.ui.screens.buyer.ProductDetailScreen
import com.example.ui.theme.KalakrutiTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OrderAndUiFlowsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun buyerProductDetail_showsOrderNowWithoutEnquireOrMessageButtons() {
        val sampleProduct = Product(
            id = "prod_test_1",
            sellerId = "seller_1",
            sellerName = "Meera Kumari",
            sellerLocation = "Jaipur, Rajasthan",
            title = "Hand-painted Blue Pottery Vase",
            category = CraftCategory.POTTERY,
            description = "Crafted ceramic vase.",
            priceInr = 2400.0,
            availableQuantity = 4,
            status = ProductStatus.PUBLISHED
        )

        composeTestRule.setContent {
            KalakrutiTheme {
                CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                    ProductDetailScreen(
                        product = sampleProduct,
                        viewerRole = UserRole.BUYER,
                        isSaved = false,
                        reviews = emptyList(),
                        isVerifiedBuyer = false,
                        onBack = {},
                        onToggleSave = {},
                        onRequestOrder = { _, _, _ -> },
                        onSubmitReview = { _, _ -> },
                        onEditAsSeller = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("detail_request_order_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Order Now").assertIsDisplayed()
        composeTestRule.onNodeWithTag("detail_enquire_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("detail_message_button").assertDoesNotExist()
    }

    @Test
    fun authScreen_displaysLanguageHintAndOpensLanguageSettings() {
        var openedLanguage = false
        composeTestRule.setContent {
            KalakrutiTheme {
                CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                    AuthScreen(
                        isBusy = false,
                        errorMessage = null,
                        onBack = {},
                        onGoogleSignIn = {},
                        onClearError = {},
                        selectedLanguage = AppLanguage.ENGLISH,
                        onOpenLanguage = { openedLanguage = true }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("auth_language_hint").assertIsDisplayed()
        composeTestRule.onNodeWithText(EnglishStrings.languageHintMiniSentence).assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_language_hint").performClick()
        assertTrue(openedLanguage)
    }

    @Test
    fun localOrderRepository_supportsCreateUpdateStatusAndMarkReviewed() = runBlocking {
        val dataLayer = LocalPreviewDataLayer()
        val buyerId = "buyer_order_test"
        val sellerId = "seller_order_test"
        val order = OrderRequest(
            id = "ord_test_99",
            productId = "prod_1",
            productTitle = "Brass Peacock Diya",
            buyerId = buyerId,
            buyerName = "Ananya Verma",
            sellerId = sellerId,
            sellerName = "Meera Kumari",
            quantity = 2,
            unitPriceInr = 1200.0,
            totalPriceInr = 2400.0,
            shippingAddress = "12 MG Road, Bengaluru",
            status = OrderStatus.REQUESTED
        )

        val created = dataLayer.orders.createOrder(order)
        assertTrue(created.isSuccess)

        val fetchedOrders = dataLayer.orders.getOrders().getOrNull().orEmpty()
        assertTrue(fetchedOrders.any { it.id == "ord_test_99" })

        val updated = dataLayer.orders.updateOrderStatus(
            orderId = "ord_test_99",
            status = OrderStatus.CONFIRMED,
            trackingNote = "Packed at studio"
        ).getOrNull()!!
        assertEquals(OrderStatus.CONFIRMED, updated.status)
        assertEquals("Packed at studio", updated.trackingNote)

        dataLayer.orders.markOrderReviewed("ord_test_99")
        val afterReview = dataLayer.orders.getOrders().getOrNull().orEmpty().first { it.id == "ord_test_99" }
        assertTrue(afterReview.hasReview)
    }
}
