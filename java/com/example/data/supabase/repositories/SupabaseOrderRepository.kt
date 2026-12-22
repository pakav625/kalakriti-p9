package com.example.data.supabase.repositories

import com.example.data.repository.DataError
import com.example.data.repository.DataResult
import com.example.data.repository.OrderRepository
import com.example.data.supabase.SupabaseRestClient
import com.example.data.supabase.repositories.SupabaseMappers.resolveFallbackConversationId
import com.example.data.supabase.repositories.SupabaseMappers.toEnquiryOrderEnvelopeJson
import com.example.data.supabase.repositories.SupabaseMappers.toEnquiryStatus
import com.example.data.supabase.repositories.SupabaseMappers.toFallbackConversationJson
import com.example.data.supabase.repositories.SupabaseMappers.toFallbackEnquiryJson
import com.example.data.supabase.repositories.SupabaseMappers.toOrderJson
import com.example.data.supabase.repositories.SupabaseMappers.toOrderRequest
import com.example.data.supabase.repositories.SupabaseMappers.toOrderRequestFromEnquiryOrNull
import com.example.domain.model.OrderRequest
import com.example.domain.model.OrderStatus
import org.json.JSONObject

private const val TABLE_ORDERS = "orders"
private const val TABLE_CONVERSATIONS = "conversations"
private const val TABLE_ENQUIRIES = "enquiries"
private const val TAG_ORDER_REPO = "SupabaseOrderRepo"
private const val SCHEMA_RETRY_COOLDOWN_MS = 60_000L

/**
 * Supabase PostgreSQL repository for Kalakriti orders.
 * Uses `public.orders` when provisioned, and automatically bridges to the existing
 * `public.conversations` + `public.enquiries` tables whenever `public.orders` returns
 * HTTP 404 PGRST205 so cross-device buyer/seller orders sync live immediately.
 */
class SupabaseOrderRepository(
    private val client: SupabaseRestClient
) : OrderRepository {

    @Volatile
    private var schemaUnavailableUntilMs: Long = 0L

    @Volatile
    private var legacyOrderColumnsDetected: Boolean = false

    @Volatile
    private var missingPhoneColumnsDetected: Boolean = false

    fun resetSchemaAvailability() {
        schemaUnavailableUntilMs = 0L
        legacyOrderColumnsDetected = false
        missingPhoneColumnsDetected = false
    }

    private fun isTemporarilyOrdersTableUnavailable(): Boolean {
        val until = schemaUnavailableUntilMs
        return until > 0L && System.currentTimeMillis() < until
    }

    private fun isMissingOrderSchemaError(error: DataError): Boolean =
        error.serverErrorCode.equals("PGRST205", ignoreCase = true) ||
            (error.httpStatusCode == 404 && error.userMessage.contains("schema", ignoreCase = true))

    private fun markOrdersTableUnavailable() {
        schemaUnavailableUntilMs = System.currentTimeMillis() + SCHEMA_RETRY_COOLDOWN_MS
    }

    private fun <T> trackOrdersTableAvailability(res: DataResult<T>): DataResult<T> {
        if (res is DataResult.Error && isMissingOrderSchemaError(res.error)) {
            markOrdersTableUnavailable()
        } else if (res is DataResult.Success) {
            schemaUnavailableUntilMs = 0L
        }
        return res
    }

    private fun isMissingPhoneColumnError(error: DataError): Boolean {
        val msg = error.userMessage
        return SupabaseMappers.isMissingColumnError(error) && (
            msg.contains("buyer_phone", ignoreCase = true) ||
                msg.contains("seller_phone", ignoreCase = true)
            )
    }

    override suspend fun getOrders(): DataResult<List<OrderRequest>> = getOrdersForUser(null)

    override suspend fun getOrdersForUser(userId: String?): DataResult<List<OrderRequest>> {
        if (isTemporarilyOrdersTableUnavailable()) {
            return getOrdersFromEnquiriesFallback(userId)
        }
        val params = buildList {
            add("select" to "*")
            add("order" to "updated_at.desc")
            val cleanUid = userId?.trim().orEmpty()
            if (cleanUid.isNotBlank() && cleanUid.none { it == ',' || it == '(' || it == ')' }) {
                add("or" to "(buyer_id.eq.$cleanUid,seller_id.eq.$cleanUid)")
            }
        }
        val primary = trackOrdersTableAvailability(
            client.getArray(
                table = TABLE_ORDERS,
                queryParams = params
            ).map { arr ->
                if (arr.length() > 0) {
                    val sample = arr.getJSONObject(0)
                    legacyOrderColumnsDetected = !(sample.has("order_reference") &&
                        sample.has("subtotal_inr") &&
                        sample.has("shipping_inr") &&
                        sample.has("grand_total_inr"))
                    missingPhoneColumnsDetected = !legacyOrderColumnsDetected &&
                        !(sample.has("buyer_phone") && sample.has("seller_phone"))
                }
                (0 until arr.length()).map { arr.getJSONObject(it).toOrderRequest() }
            }
        )
        return if (primary is DataResult.Error && isMissingOrderSchemaError(primary.error)) {
            android.util.Log.i(
                TAG_ORDER_REPO,
                "public.orders unavailable (404 PGRST205); reading orders via live enquiries bridge."
            )
            getOrdersFromEnquiriesFallback(userId)
        } else {
            primary
        }
    }

    override suspend fun createOrder(order: OrderRequest): DataResult<OrderRequest> {
        if (order.shippingAddress.isBlank()) {
            return DataResult.Error(DataError.Validation("Please enter a delivery address."))
        }
        if (order.quantity < 1) {
            return DataResult.Error(DataError.Validation("Order quantity must be at least 1."))
        }
        if (isTemporarilyOrdersTableUnavailable()) {
            return createOrderViaEnquiriesFallback(order)
        }

        val initialPhase2 = !legacyOrderColumnsDetected
        val initialPhones = initialPhase2 && !missingPhoneColumnsDetected

        var result = insertOrderAttempt(
            order = order,
            includePhase2 = initialPhase2,
            includePhones = initialPhones
        )

        // Tier 2 fallback: Phase 2 columns present, phone columns not yet migrated.
        if (initialPhones && result is DataResult.Error && isMissingPhoneColumnError(result.error)) {
            missingPhoneColumnsDetected = true
            android.util.Log.w(
                TAG_ORDER_REPO,
                "orders table missing buyer_phone/seller_phone (${result.error.serverErrorCode}); retrying without phone columns."
            )
            result = insertOrderAttempt(order = order, includePhase2 = true, includePhones = false)
        }

        // Tier 3 fallback: Legacy schema without Phase 2 columns.
        if (initialPhase2 && result is DataResult.Error && SupabaseMappers.isMissingColumnError(result.error)) {
            legacyOrderColumnsDetected = true
            missingPhoneColumnsDetected = true
            android.util.Log.w(
                TAG_ORDER_REPO,
                "orders table missing Phase 2 columns (${result.error.serverErrorCode}); retrying with legacy schema."
            )
            result = insertOrderAttempt(order = order, includePhase2 = false, includePhones = false)
        }

        // Idempotent retry handling: if order ID already exists on server, fetch and return it.
        if (result is DataResult.Error && result.error.httpStatusCode == 409) {
            val existingRes = client.getSingleOrNull(
                table = TABLE_ORDERS,
                queryParams = listOf("id" to "eq.${order.id}", "select" to "*")
            )
            if (existingRes is DataResult.Success && existingRes.data != null) {
                val existing = existingRes.data.toOrderRequest()
                if (existing.buyerId == order.buyerId) {
                    return trackOrdersTableAvailability(
                        DataResult.Success(mergePhase2OrderFields(existing, order))
                    )
                }
            }
        }

        val tracked = trackOrdersTableAvailability(result)
        if (tracked is DataResult.Error && isMissingOrderSchemaError(tracked.error)) {
            android.util.Log.i(
                TAG_ORDER_REPO,
                "public.orders unavailable (404 PGRST205); saving order ${order.displayReference} via live enquiries bridge."
            )
            return createOrderViaEnquiriesFallback(order)
        }
        if (tracked is DataResult.Error) {
            android.util.Log.w(
                TAG_ORDER_REPO,
                "createOrder failed for ${order.displayReference} [HTTP ${tracked.error.httpStatusCode ?: "none"} ${tracked.error.serverErrorCode.orEmpty()}]: ${tracked.error.userMessage}"
            )
        }
        return tracked
    }

    private suspend fun insertOrderAttempt(
        order: OrderRequest,
        includePhase2: Boolean,
        includePhones: Boolean
    ): DataResult<OrderRequest> =
        client.insertReturning(
            table = TABLE_ORDERS,
            payload = order.toOrderJson(
                includePhase2Fields = includePhase2,
                includePhoneFields = includePhones
            )
        ).map { mergePhase2OrderFields(it.toOrderRequest(), order) }

    private fun mergePhase2OrderFields(remote: OrderRequest, requested: OrderRequest): OrderRequest =
        remote.copy(
            orderReference = remote.orderReference.ifBlank { requested.orderReference },
            subtotalInr = if (remote.subtotalInr > 0.0) remote.subtotalInr else requested.subtotalInr,
            shippingInr = if (remote.shippingInr >= 0.0) remote.shippingInr else requested.shippingInr,
            grandTotalInr = if (remote.grandTotalInr > 0.0) remote.grandTotalInr else requested.grandTotalInr,
            buyerPhone = remote.buyerPhone.ifBlank { requested.buyerPhone },
            sellerPhone = remote.sellerPhone.ifBlank { requested.sellerPhone }
        )

    override suspend fun updateOrderStatus(
        orderId: String,
        status: OrderStatus,
        trackingNote: String
    ): DataResult<OrderRequest?> {
        if (isTemporarilyOrdersTableUnavailable()) {
            return updateOrderStatusViaEnquiriesFallback(orderId, status, trackingNote)
        }
        val primary = trackOrdersTableAvailability(
            client.patchReturning(
                table = TABLE_ORDERS,
                queryParams = listOf("id" to "eq.$orderId"),
                payload = JSONObject()
                    .put("status", status.name)
                    .put("tracking_note", trackingNote.trim())
            ).map { json -> json?.toOrderRequest() }
        )
        return when {
            primary is DataResult.Error && isMissingOrderSchemaError(primary.error) ->
                updateOrderStatusViaEnquiriesFallback(orderId, status, trackingNote)
            primary is DataResult.Success && primary.data == null ->
                updateOrderStatusViaEnquiriesFallback(orderId, status, trackingNote)
            else -> primary
        }
    }

    override suspend fun markOrderReviewed(orderId: String): DataResult<Unit> {
        if (isTemporarilyOrdersTableUnavailable()) {
            return markOrderReviewedViaEnquiriesFallback(orderId)
        }
        val primary = trackOrdersTableAvailability(
            client.patch(
                table = TABLE_ORDERS,
                queryParams = listOf("id" to "eq.$orderId"),
                payload = JSONObject().put("has_review", true)
            )
        )
        return if (primary is DataResult.Error && isMissingOrderSchemaError(primary.error)) {
            markOrderReviewedViaEnquiriesFallback(orderId)
        } else {
            primary
        }
    }

    // region Live Enquiries + Conversations Cloud Bridge (used when public.orders is 404 PGRST205)

    private suspend fun getOrdersFromEnquiriesFallback(userId: String?): DataResult<List<OrderRequest>> {
        val params = buildList {
            add("select" to "*")
            add("order" to "created_at.desc")
            add("limit" to "100")
            val cleanUid = userId?.trim().orEmpty()
            if (cleanUid.isNotBlank() && cleanUid.none { it == ',' || it == '(' || it == ')' }) {
                add("or" to "(buyer_id.eq.$cleanUid,seller_id.eq.$cleanUid)")
            }
        }
        return client.getArray(
            table = TABLE_ENQUIRIES,
            queryParams = params
        ).map { arr ->
            (0 until arr.length()).mapNotNull { idx ->
                arr.getJSONObject(idx).toOrderRequestFromEnquiryOrNull()
            }
        }
    }

    private suspend fun createOrderViaEnquiriesFallback(order: OrderRequest): DataResult<OrderRequest> {
        val convId = resolveFallbackConversationId(order)
        val convRes = client.insertIgnoreDuplicates(
            table = TABLE_CONVERSATIONS,
            payload = order.toFallbackConversationJson(convId)
        )
        if (convRes is DataResult.Error && convRes.error.httpStatusCode != 409) {
            return convRes
        }

        val insertRes = client.insertReturning(
            table = TABLE_ENQUIRIES,
            payload = order.toFallbackEnquiryJson(convId)
        )
        if (insertRes is DataResult.Success) {
            val parsed = insertRes.data.toOrderRequestFromEnquiryOrNull()
            return DataResult.Success(
                if (parsed != null) mergePhase2OrderFields(parsed, order).copy(conversationId = convId)
                else order.copy(conversationId = convId)
            )
        }

        if (insertRes is DataResult.Error && insertRes.error.httpStatusCode == 409) {
            val existingRes = client.getSingleOrNull(
                table = TABLE_ENQUIRIES,
                queryParams = listOf("id" to "eq.${order.id}", "select" to "*")
            )
            if (existingRes is DataResult.Success && existingRes.data != null) {
                val parsed = existingRes.data.toOrderRequestFromEnquiryOrNull()
                if (parsed != null && parsed.buyerId == order.buyerId) {
                    return DataResult.Success(mergePhase2OrderFields(parsed, order).copy(conversationId = convId))
                }
            }
        }
        return insertRes as DataResult.Error
    }

    private suspend fun updateOrderStatusViaEnquiriesFallback(
        orderId: String,
        status: OrderStatus,
        trackingNote: String
    ): DataResult<OrderRequest?> {
        val existingRes = client.getSingleOrNull(
            table = TABLE_ENQUIRIES,
            queryParams = listOf("id" to "eq.$orderId", "select" to "*")
        )
        if (existingRes is DataResult.Error) return existingRes
        val existingOrder = existingRes.getOrNull()?.toOrderRequestFromEnquiryOrNull()
            ?: return DataResult.Success(null)

        val cleanNote = trackingNote.trim()
        val updatedOrder = existingOrder.copy(
            status = status,
            trackingNote = cleanNote.ifBlank { existingOrder.trackingNote },
            updatedAtLabel = "Just now"
        )
        val payload = JSONObject()
            .put("message", updatedOrder.toEnquiryOrderEnvelopeJson(overrideUpdatedAtLabel = updatedOrder.updatedAtLabel))
            .put("status", toEnquiryStatus(status))
        return client.patchReturning(
            table = TABLE_ENQUIRIES,
            queryParams = listOf("id" to "eq.$orderId"),
            payload = payload
        ).map { json -> json?.toOrderRequestFromEnquiryOrNull() ?: updatedOrder }
    }

    private suspend fun markOrderReviewedViaEnquiriesFallback(orderId: String): DataResult<Unit> {
        val existingRes = client.getSingleOrNull(
            table = TABLE_ENQUIRIES,
            queryParams = listOf("id" to "eq.$orderId", "select" to "*")
        )
        if (existingRes is DataResult.Error) return existingRes
        val existingOrder = existingRes.getOrNull()?.toOrderRequestFromEnquiryOrNull()
            ?: return DataResult.Success(Unit)

        val updatedOrder = existingOrder.copy(hasReview = true)
        return client.patch(
            table = TABLE_ENQUIRIES,
            queryParams = listOf("id" to "eq.$orderId"),
            payload = JSONObject().put("message", updatedOrder.toEnquiryOrderEnvelopeJson())
        )
    }

    // endregion
}
