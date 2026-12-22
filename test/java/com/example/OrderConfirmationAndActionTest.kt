package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.data.repository.DataError
import com.example.data.repository.LocalMarketplaceStore
import com.example.data.repository.PendingSyncOperation
import com.example.data.supabase.repositories.SupabaseMappers
import com.example.data.supabase.repositories.SupabaseMappers.toEnquiryOrderEnvelopeJson
import com.example.data.supabase.repositories.SupabaseMappers.toFallbackConversationJson
import com.example.data.supabase.repositories.SupabaseMappers.toFallbackEnquiryJson
import com.example.data.supabase.repositories.SupabaseMappers.toOrderJson
import com.example.data.supabase.repositories.SupabaseMappers.toOrderRequestFromEnquiryOrNull
import com.example.domain.model.AppNotification
import com.example.domain.model.OrderRequest
import com.example.domain.model.OrderSmsFormatter
import com.example.domain.model.OrderStatus
import com.example.domain.model.UserRole
import com.example.domain.model.WhatsAppOrderFormatter
import com.example.ui.screens.shared.BuyerOrderConfirmationDialog
import com.example.ui.screens.shared.OrdersListScreen
import com.example.ui.screens.shared.SellerOrderActionDialog
import com.example.ui.theme.KalakrutiTheme
import com.example.ui.utils.WhatsAppLauncher
import com.example.ui.viewmodel.WhatsAppHandoffState
import com.example.ui.viewmodel.coordinators.OrderWhatsAppCoordinator
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OrderConfirmationAndActionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleOrder = OrderRequest(
        id = "ord_test_99",
        orderReference = "KK-20261222-TEST",
        productId = "prod_vase",
        productTitle = "Handcrafted Blue Pottery Vase",
        productImageResId = null,
        productImageUri = "https://example.com/vase.jpg",
        buyerId = "buyer_123",
        buyerName = "Meera Sharma",
        sellerId = "seller_456",
        sellerName = "Asha Devi Studio",
        quantity = 2,
        unitPriceInr = 1200.0,
        subtotalInr = 2400.0,
        shippingInr = 99.0,
        grandTotalInr = 2499.0,
        totalPriceInr = 2499.0,
        shippingAddress = "Flat 402, Lotus Heights, Pune, Maharashtra 411001",
        buyerNote = "Please pack securely with bubble wrap",
        status = OrderStatus.REQUESTED,
        buyerPhone = "+919876543210",
        sellerPhone = "+919123456789"
    )

    @Test
    fun orderSmsFormatter_formatsSellerMessagesCorrectly() {
        val requestedSms = OrderSmsFormatter.buildSmsMessage(sampleOrder, "Asha Devi Studio")
        assertTrue(requestedSms.contains("Namaste Meera Sharma"))
        assertTrue(requestedSms.contains("KK-20261222-TEST"))
        assertTrue(requestedSms.contains("Handcrafted Blue Pottery Vase"))
        assertTrue(requestedSms.contains("received your order request"))

        val confirmedOrder = sampleOrder.copy(status = OrderStatus.CONFIRMED)
        val confirmedSms = OrderSmsFormatter.buildSmsMessage(confirmedOrder, "Asha Devi Studio")
        assertTrue(confirmedSms.contains("CONFIRMED"))

        val shippedOrder = sampleOrder.copy(status = OrderStatus.SHIPPED, trackingNote = "DTDC-987654")
        val shippedSms = OrderSmsFormatter.buildSmsMessage(shippedOrder, "Asha Devi Studio")
        assertTrue(shippedSms.contains("DISPATCHED"))
        assertTrue(shippedSms.contains("DTDC-987654"))
    }

    @Test
    fun orderSmsFormatter_formatsBuyerMessagesCorrectly() {
        val buyerSms = OrderSmsFormatter.buildBuyerSmsMessage(sampleOrder)
        assertTrue(buyerSms.contains("Namaste Asha Devi Studio"))
        assertTrue(buyerSms.contains("KK-20261222-TEST"))
        assertTrue(buyerSms.contains("Handcrafted Blue Pottery Vase"))
        assertTrue(buyerSms.contains("Flat 402, Lotus Heights"))
    }

    @Test
    fun orderWhatsAppCoordinator_preservesBuyerAndSellerPhone() {
        val local = listOf(sampleOrder)
        val remoteWithoutPhone = listOf(
            sampleOrder.copy(buyerPhone = "", sellerPhone = "")
        )
        val merged = OrderWhatsAppCoordinator.mergeOrders(local = local, remote = remoteWithoutPhone)
        assertEquals(1, merged.size)
        assertEquals("+919876543210", merged[0].buyerPhone)
        assertEquals("+919123456789", merged[0].sellerPhone)
    }

    @Test
    fun localMarketplaceStore_persistsAndRestoresPhones() {
        val context = RuntimeEnvironment.getApplication()
        val store = LocalMarketplaceStore(context)
        store.saveOrders(listOf(sampleOrder))

        val loaded = store.loadOrders()
        assertEquals(1, loaded.size)
        assertEquals(sampleOrder.id, loaded[0].id)
        assertEquals("+919876543210", loaded[0].buyerPhone)
        assertEquals("+919123456789", loaded[0].sellerPhone)
    }

    @Test
    fun whatsAppLauncher_launchSmsBuildsValidIntent() {
        val context = RuntimeEnvironment.getApplication()
        val ok = WhatsAppLauncher.launchSms(
            context = context,
            rawPhone = "+91 98765 43210",
            message = "Test order SMS"
        )
        assertTrue(ok)
    }

    @Test
    fun whatsAppLauncher_launchDialerBuildsValidIntent() {
        val context = RuntimeEnvironment.getApplication()
        val ok = WhatsAppLauncher.launchDialer(
            context = context,
            rawPhone = "+91 98765 43210"
        )
        assertTrue(ok)
    }

    @Test
    fun buyerOrderConfirmationDialog_rendersAndInteracts() {
        var viewOrderClicked = false
        var reopenWhatsAppClicked = false
        var sendSmsClicked = false
        var dismissClicked = false

        val handoff = WhatsAppHandoffState.ConfirmationDialog(
            order = sampleOrder,
            sellerPhone = sampleOrder.sellerPhone,
            message = WhatsAppOrderFormatter.buildOrderMessage(sampleOrder, sampleOrder.buyerPhone)
        )

        composeTestRule.setContent {
            KalakrutiTheme {
                BuyerOrderConfirmationDialog(
                    handoff = handoff,
                    onViewOrder = { viewOrderClicked = true },
                    onOpenWhatsAppAgain = { reopenWhatsAppClicked = true },
                    onSendSms = { sendSmsClicked = true },
                    onDismiss = { dismissClicked = true }
                )
            }
        }

        composeTestRule.onNodeWithText("Order Request Initiated!").assertIsDisplayed()
        composeTestRule.onNodeWithText("KK-20261222-TEST").assertIsDisplayed()

        composeTestRule.onNodeWithTag("order_confirmation_view_order_button").assertIsDisplayed().performClick()
        assertTrue(viewOrderClicked)

        composeTestRule.onNodeWithTag("order_confirmation_reopen_whatsapp_button").assertIsDisplayed().performClick()
        assertTrue(reopenWhatsAppClicked)

        composeTestRule.onNodeWithTag("order_confirmation_send_sms_button").assertIsDisplayed().performClick()
        assertTrue(sendSmsClicked)

        composeTestRule.onNodeWithTag("order_confirmation_dismiss_button").assertIsDisplayed().performClick()
        assertTrue(dismissClicked)
    }

    @Test
    fun sellerOrderActionDialog_rendersAndInteracts() {
        var openOrderClicked = false
        var sendSmsClicked = false
        var openWhatsAppClicked = false
        var callBuyerClicked = false
        var dismissClicked = false

        composeTestRule.setContent {
            KalakrutiTheme {
                SellerOrderActionDialog(
                    order = sampleOrder,
                    onOpenOrder = { openOrderClicked = true },
                    onSendSms = { sendSmsClicked = true },
                    onOpenWhatsApp = { openWhatsAppClicked = true },
                    onCallBuyer = { callBuyerClicked = true },
                    onDismiss = { dismissClicked = true }
                )
            }
        }

        composeTestRule.onNodeWithText("Order Actions").assertIsDisplayed()
        composeTestRule.onNodeWithText("KK-20261222-TEST").assertIsDisplayed()

        composeTestRule.onNodeWithTag("seller_action_open_order").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(openOrderClicked)

        composeTestRule.onNodeWithTag("seller_action_send_sms").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(sendSmsClicked)

        composeTestRule.onNodeWithTag("seller_action_open_whatsapp").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(openWhatsAppClicked)

        composeTestRule.onNodeWithTag("seller_action_call_buyer").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(callBuyerClicked)

        composeTestRule.onNodeWithTag("seller_order_action_dismiss_button").assertIsDisplayed().performClick()
        assertTrue(dismissClicked)
    }

    @Test
    fun buyerOrderConfirmationDialog_buttonsDoNotOverlap() {
        val handoff = WhatsAppHandoffState.ConfirmationDialog(
            order = sampleOrder,
            sellerPhone = sampleOrder.sellerPhone,
            message = WhatsAppOrderFormatter.buildOrderMessage(sampleOrder, sampleOrder.buyerPhone),
            isPendingCloudSync = true
        )

        composeTestRule.setContent {
            KalakrutiTheme {
                BuyerOrderConfirmationDialog(
                    handoff = handoff,
                    onViewOrder = {},
                    onOpenWhatsAppAgain = {},
                    onSendSms = {},
                    onDismiss = {}
                )
            }
        }

        val viewBounds = composeTestRule.onNodeWithTag("order_confirmation_view_order_button").getUnclippedBoundsInRoot()
        val waBounds = composeTestRule.onNodeWithTag("order_confirmation_reopen_whatsapp_button").getUnclippedBoundsInRoot()
        val smsBounds = composeTestRule.onNodeWithTag("order_confirmation_send_sms_button").getUnclippedBoundsInRoot()
        val dismissBounds = composeTestRule.onNodeWithTag("order_confirmation_dismiss_button").getUnclippedBoundsInRoot()

        assertTrue("WhatsApp button should sit below View Order button", waBounds.top >= viewBounds.bottom - 1.dp)
        assertTrue("SMS button should sit to the right of WhatsApp button", smsBounds.left >= waBounds.right - 1.dp)
        assertTrue("Continue Shopping should sit below SMS button without overlap", dismissBounds.top >= smsBounds.bottom - 1.dp)
        assertTrue("Continue Shopping should sit below WhatsApp button without overlap", dismissBounds.top >= waBounds.bottom - 1.dp)
        composeTestRule.onNodeWithText("Saved on this device — cloud sync is pending.", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun ordersListScreen_supportsRefreshAndPendingSyncBadge() {
        var refreshed = false
        composeTestRule.setContent {
            KalakrutiTheme {
                OrdersListScreen(
                    orders = listOf(sampleOrder),
                    viewerRole = UserRole.SELLER,
                    onBack = {},
                    onOpenOrder = {},
                    onRefresh = { refreshed = true },
                    pendingSyncOrderIds = setOf(sampleOrder.id)
                )
            }
        }

        composeTestRule.onNodeWithText("Pending").assertIsDisplayed()
        composeTestRule.onNodeWithText("Dispatched").assertIsDisplayed()
        composeTestRule.onNodeWithText("Delivered").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sync pending").assertIsDisplayed()
        composeTestRule.onNodeWithTag("orders_refresh_button").assertIsDisplayed().performClick()
        assertTrue(refreshed)
    }

    @Test
    fun localMarketplaceStore_persistsPendingOrderSyncOperations() {
        val context = RuntimeEnvironment.getApplication()
        val store = LocalMarketplaceStore(context)
        val createOp = PendingSyncOperation.CreateOrder(
            id = "order_create_${sampleOrder.id}",
            orderId = sampleOrder.id,
            order = sampleOrder,
            lastError = "Network"
        )
        val statusOp = PendingSyncOperation.UpdateOrderStatus(
            id = "order_status_${sampleOrder.id}",
            orderId = sampleOrder.id,
            actorUserId = sampleOrder.sellerId,
            status = OrderStatus.CONFIRMED,
            trackingNote = "Packed carefully",
            lastError = "503"
        )
        store.savePendingSyncQueue(listOf(createOp, statusOp))

        val loaded = store.loadPendingSyncQueue()
        assertEquals(2, loaded.size)
        val loadedCreate = loaded[0] as PendingSyncOperation.CreateOrder
        assertEquals(sampleOrder.id, loadedCreate.orderId)
        assertEquals(sampleOrder.orderReference, loadedCreate.order.orderReference)
        assertEquals(sampleOrder.buyerPhone, loadedCreate.order.buyerPhone)

        val loadedStatus = loaded[1] as PendingSyncOperation.UpdateOrderStatus
        assertEquals(OrderStatus.CONFIRMED, loadedStatus.status)
        assertEquals("Packed carefully", loadedStatus.trackingNote)
    }

    @Test
    fun supabaseMappers_toOrderJson_includesPhonesAndSafeTotals() {
        val fullJson = sampleOrder.toOrderJson(includePhase2Fields = true, includePhoneFields = true)
        assertEquals("+919876543210", fullJson.getString("buyer_phone"))
        assertEquals("+919123456789", fullJson.getString("seller_phone"))
        assertEquals("KK-20261222-TEST", fullJson.getString("order_reference"))
        assertTrue(fullJson.getDouble("grand_total_inr") >= fullJson.getDouble("subtotal_inr"))

        val noPhoneJson = sampleOrder.toOrderJson(includePhase2Fields = true, includePhoneFields = false)
        assertFalse(noPhoneJson.has("buyer_phone"))
        assertTrue(noPhoneJson.has("order_reference"))

        val brokenTotalsOrder = sampleOrder.copy(subtotalInr = 1000.0, shippingInr = 99.0, grandTotalInr = 0.0, totalPriceInr = 0.0)
        val fixedJson = brokenTotalsOrder.toOrderJson(includePhase2Fields = true, includePhoneFields = false)
        assertEquals(1099.0, fixedJson.getDouble("grand_total_inr"), 0.001)
    }

    @Test
    fun buyerOrderConfirmationDialog_noOverlapAtNarrowWidthAndLargeFont() {
        val handoff = WhatsAppHandoffState.ConfirmationDialog(
            order = sampleOrder,
            sellerPhone = sampleOrder.sellerPhone,
            message = WhatsAppOrderFormatter.buildOrderMessage(sampleOrder, sampleOrder.buyerPhone),
            isPendingCloudSync = true
        )

        composeTestRule.setContent {
            val currentDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = currentDensity.density, fontScale = 1.3f)
            ) {
                KalakrutiTheme {
                    Box(modifier = Modifier.width(320.dp)) {
                        BuyerOrderConfirmationDialog(
                            handoff = handoff,
                            onViewOrder = {},
                            onOpenWhatsAppAgain = {},
                            onSendSms = {},
                            onDismiss = {}
                        )
                    }
                }
            }
        }

        val viewBounds = composeTestRule.onNodeWithTag("order_confirmation_view_order_button").getUnclippedBoundsInRoot()
        val waBounds = composeTestRule.onNodeWithTag("order_confirmation_reopen_whatsapp_button").getUnclippedBoundsInRoot()
        val smsBounds = composeTestRule.onNodeWithTag("order_confirmation_send_sms_button").getUnclippedBoundsInRoot()
        val dismissBounds = composeTestRule.onNodeWithTag("order_confirmation_dismiss_button").getUnclippedBoundsInRoot()

        assertTrue("WhatsApp button should sit below View Order at 1.3x font scale", waBounds.top >= viewBounds.bottom - 1.dp)
        assertTrue("SMS button should not overlap WhatsApp button horizontally", smsBounds.left >= waBounds.right - 1.dp)
        assertTrue("Continue Shopping should sit below WhatsApp/SMS row at 1.3x font scale", dismissBounds.top >= smsBounds.bottom - 1.dp)
        assertTrue("Continue Shopping should sit below WhatsApp button at 1.3x font scale", dismissBounds.top >= waBounds.bottom - 1.dp)
    }

    @Test
    fun supabaseMappers_enquiryOrderEnvelopeRoundTripsAndIgnoresNormalEnquiries() {
        val convJson = sampleOrder.toFallbackConversationJson()
        assertEquals(sampleOrder.buyerId, convJson.getString("buyer_id"))
        assertEquals(sampleOrder.sellerId, convJson.getString("seller_id"))

        val enquiryJson = sampleOrder.toFallbackEnquiryJson()
        assertTrue(SupabaseMappers.isOrderEnquiryMessage(enquiryJson.getString("message")))
        assertEquals("PENDING", enquiryJson.getString("status"))

        val restored = enquiryJson.toOrderRequestFromEnquiryOrNull()
        assertNotNull(restored)
        assertEquals(sampleOrder.id, restored!!.id)
        assertEquals(sampleOrder.orderReference, restored.orderReference)
        assertEquals(sampleOrder.grandTotalInr, restored.grandTotalInr, 0.01)
        assertEquals(sampleOrder.buyerPhone, restored.buyerPhone)
        assertEquals(sampleOrder.sellerPhone, restored.sellerPhone)
        assertEquals(OrderStatus.REQUESTED, restored.status)

        val shippedJson = JSONObject(enquiryJson.toString())
            .put("status", SupabaseMappers.toEnquiryStatus(OrderStatus.SHIPPED))
            .put(
                "message",
                sampleOrder.copy(
                    status = OrderStatus.SHIPPED,
                    trackingNote = "BLUEDART-55",
                    hasReview = true
                ).toEnquiryOrderEnvelopeJson(overrideUpdatedAtLabel = "2026-12-22 10:30")
            )
        val restoredShipped = shippedJson.toOrderRequestFromEnquiryOrNull()!!
        assertEquals(OrderStatus.SHIPPED, restoredShipped.status)
        assertEquals("BLUEDART-55", restoredShipped.trackingNote)
        assertTrue(restoredShipped.hasReview)
        assertEquals("2026-12-22 10:30", restoredShipped.updatedAtLabel)

        val normalEnquiry = JSONObject()
            .put("id", "enq_plain")
            .put("product_id", "prod_vase")
            .put("buyer_id", "b1")
            .put("seller_id", "s1")
            .put("message", "Hello, can you make this in blue?")
        assertNull(normalEnquiry.toOrderRequestFromEnquiryOrNull())
    }

    @Test
    fun supabaseMappers_isMissingColumnErrorHandlesPostgres42703AndPgrst204() {
        val pg42703 = DataError.Validation(
            message = "column profiles.shipping_address does not exist",
            httpStatusCode = 400,
            serverErrorCode = "42703"
        )
        assertTrue(SupabaseMappers.isMissingColumnError(pg42703))

        val pgrst204 = DataError.Validation(
            message = "Could not find the 'buyer_phone' column of 'orders' in the schema cache",
            httpStatusCode = 400,
            serverErrorCode = "PGRST204"
        )
        assertTrue(SupabaseMappers.isMissingColumnError(pgrst204))
    }

    @Test
    fun orderWhatsAppCoordinator_reconcilesSellerNotificationsAndRespectsPersistedReadIds() {
        val context = RuntimeEnvironment.getApplication()
        val store = LocalMarketplaceStore(context)

        val synthNotifs = OrderWhatsAppCoordinator.reconcileNotificationsWithOrders(
            userId = sampleOrder.sellerId,
            orders = listOf(sampleOrder),
            remoteNotifications = listOf(
                AppNotification(
                    id = "meta_row",
                    userId = sampleOrder.sellerId,
                    title = "Saved Address",
                    body = "{}",
                    type = "PROFILE_META",
                    isRead = true
                )
            ),
            readNotificationIds = emptySet()
        )
        assertEquals(1, synthNotifs.size)
        assertEquals("order_notif_${sampleOrder.id}", synthNotifs[0].id)
        assertFalse(synthNotifs[0].isRead)
        assertTrue(synthNotifs[0].body.contains(sampleOrder.displayReference))

        store.saveReadNotificationIds(sampleOrder.sellerId, setOf(synthNotifs[0].id))
        val loadedReadIds = store.loadReadNotificationIds(sampleOrder.sellerId)
        val afterRead = OrderWhatsAppCoordinator.reconcileNotificationsWithOrders(
            userId = sampleOrder.sellerId,
            orders = listOf(sampleOrder),
            remoteNotifications = emptyList(),
            readNotificationIds = loadedReadIds
        )
        assertEquals(1, afterRead.size)
        assertTrue(afterRead[0].isRead)

        // When server DB trigger already inserted a notification for the order, don't duplicate it.
        val withServerTrigger = OrderWhatsAppCoordinator.reconcileNotificationsWithOrders(
            userId = sampleOrder.sellerId,
            orders = listOf(sampleOrder),
            remoteNotifications = listOf(
                AppNotification(
                    id = "db_notif_1",
                    userId = sampleOrder.sellerId,
                    title = "New Order Request",
                    body = "Server notification",
                    type = "ORDER",
                    referenceId = sampleOrder.id,
                    isRead = false
                )
            ),
            readNotificationIds = emptySet()
        )
        assertEquals(1, withServerTrigger.size)
        assertEquals("db_notif_1", withServerTrigger[0].id)

        // Buyer sees status alert when seller advances order past REQUESTED.
        val shippedOrder = sampleOrder.copy(status = OrderStatus.SHIPPED)
        val buyerNotifs = OrderWhatsAppCoordinator.reconcileNotificationsWithOrders(
            userId = sampleOrder.buyerId,
            orders = listOf(shippedOrder),
            remoteNotifications = emptyList(),
            readNotificationIds = emptySet()
        )
        assertEquals(1, buyerNotifs.size)
        assertEquals("Order Shipped", buyerNotifs[0].title)
    }
}
