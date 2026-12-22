package com.example.data.supabase.repositories

import com.example.data.repository.CategoryRecord
import com.example.domain.model.AiChatMessage
import com.example.domain.model.AiConversation
import com.example.domain.model.AiMessageRole
import com.example.domain.model.AppNotification
import com.example.domain.model.AuthMethod
import com.example.domain.model.ChatMessage
import com.example.domain.model.Conversation
import com.example.domain.model.CraftCategory
import com.example.domain.model.Enquiry
import com.example.domain.model.EnquiryStatus
import com.example.domain.model.ImageEnhancementPreset
import com.example.domain.model.OrderRequest
import com.example.domain.model.OrderStatus
import com.example.domain.model.Product
import com.example.domain.model.ProductReview
import com.example.domain.model.ProductStatus
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import org.json.JSONArray
import org.json.JSONObject

internal object SupabaseMappers {
    fun JSONObject.toUserProfile(): UserProfile = UserProfile(
        id = getString("id"),
        fullName = optString("full_name"),
        phoneNumber = optString("phone_number"),
        email = optString("email"),
        role = runCatching { UserRole.valueOf(optString("role")) }.getOrDefault(UserRole.BUYER),
        studioOrCity = optString("studio_or_city"),
        bio = optString("bio"),
        craftSpecialty = optString("craft_specialty"),
        avatarUrl = optString("avatar_url").takeIf { it.isNotBlank() && it != "null" },
        isOnboarded = optBoolean("is_onboarded", false),
        authMethod = AuthMethod.GOOGLE,
        yearsOfExperience = optInt("years_of_experience", 0),
        shippingAddress = optString("shipping_address"),
        city = optString("city"),
        state = optString("state"),
        pinCode = optString("pin_code")
    )

    fun isMissingColumnError(error: com.example.data.repository.DataError): Boolean {
        val msg = error.userMessage
        return error.serverErrorCode.equals("PGRST204", ignoreCase = true) ||
            error.serverErrorCode == "42703" ||
            (error.httpStatusCode == 400 &&
                ((msg.contains("Could not find the", ignoreCase = true) &&
                    msg.contains("column", ignoreCase = true)) ||
                    (msg.contains("column", ignoreCase = true) &&
                        msg.contains("does not exist", ignoreCase = true))))
    }

    fun isMissingFunctionError(error: com.example.data.repository.DataError): Boolean {
        val msg = error.userMessage
        return error.serverErrorCode.equals("PGRST202", ignoreCase = true) ||
            error.httpStatusCode == 404 ||
            (msg.contains("Could not find the function", ignoreCase = true))
    }

    fun UserProfile.toProfileJson(includeExtendedAddressFields: Boolean = true): JSONObject = JSONObject()
        .put("id", id)
        .put("full_name", fullName.trim())
        .put("phone_number", phoneNumber.trim())
        .put("email", email.trim())
        .put("role", role.name)
        .put("studio_or_city", studioOrCity.trim())
        .put("bio", bio.trim())
        .put("craft_specialty", craftSpecialty.trim())
        .apply {
            val cloudAvatar = com.example.data.repository.CloudUrlPolicy.sanitizeForCloud(avatarUrl)
            if (cloudAvatar != null) {
                put("avatar_url", cloudAvatar)
            }
        }
        .put("is_onboarded", isOnboarded)
        .put("auth_method", AuthMethod.GOOGLE.name)
        .put("years_of_experience", yearsOfExperience.coerceAtLeast(0))
        .apply {
            if (includeExtendedAddressFields) {
                put("shipping_address", shippingAddress.trim())
                put("city", city.trim())
                put("state", state.trim())
                put("pin_code", pinCode.trim())
            }
        }

    fun JSONObject.toCategoryRecord(): CategoryRecord {
        val rawId = optString("id")
        val cat = runCatching { CraftCategory.valueOf(rawId) }
            .getOrElse { CraftCategory.fromLabel(optString("display_name")) }
        return CategoryRecord(
            category = cat,
            displayName = optString("display_name").ifBlank { cat.displayName },
            regionHint = optString("region_hint").ifBlank { cat.regionHint },
            description = optString("description").ifBlank { cat.description },
            sortOrder = optInt("sort_order", 0)
        )
    }

    fun JSONObject.toProduct(): Product {
        val tagsJson = optJSONArray("tags")
        val tags = buildList {
            if (tagsJson != null) {
                for (i in 0 until tagsJson.length()) {
                    val value = tagsJson.optString(i).trim()
                    if (value.isNotBlank()) add(value)
                }
            }
        }
        val galleryJson = optJSONArray("additional_image_urls")
        val galleryUrls = buildList {
            if (galleryJson != null) {
                for (i in 0 until galleryJson.length()) {
                    val value = galleryJson.optString(i).trim()
                    if (com.example.data.repository.CloudUrlPolicy.isPermanentCloudUrl(value)) {
                        add(value)
                    }
                }
            }
        }
        return Product(
            id = getString("id"),
            sellerId = getString("seller_id"),
            sellerName = optString("seller_name"),
            sellerLocation = optString("seller_location"),
            title = optString("title"),
            category = runCatching { CraftCategory.valueOf(optString("category_id")) }
                .getOrDefault(CraftCategory.POTTERY),
            description = optString("description"),
            priceInr = optDouble("price_inr", 0.0),
            availableQuantity = optInt("available_quantity", 0),
            tags = tags,
            status = runCatching { ProductStatus.valueOf(optString("status")) }
                .getOrDefault(ProductStatus.PUBLISHED),
            imageResId = null,
            localImageUri = optString("image_url").takeIf { it.isNotBlank() && it != "null" },
            enhancedImageUrl = optString("enhanced_image_url").takeIf { it.isNotBlank() && it != "null" },
            createdAtLabel = optString("created_at").take(10),
            isFeatured = optBoolean("is_featured", false),
            isRecommended = optBoolean("is_recommended", false),
            createdWithAi = optBoolean("created_with_ai", false),
            enhancementApplied = runCatching {
                ImageEnhancementPreset.valueOf(optString("enhancement_preset"))
            }.getOrDefault(ImageEnhancementPreset.ORIGINAL),
            materialsNote = optString("materials_note"),
            additionalImageUris = galleryUrls
        )
    }

    fun Product.toProductJson(includeGalleryField: Boolean = true): JSONObject {
        val tagsArray = JSONArray().apply { tags.forEach { put(it.trim().lowercase()) } }
        return JSONObject()
            .put("id", id)
            .put("seller_id", sellerId)
            .put("seller_name", sellerName.trim())
            .put("seller_location", sellerLocation.trim())
            .put("category_id", category.name)
            .put("title", title.trim())
            .put("description", description.trim())
            .put("price_inr", priceInr)
            .put("available_quantity", availableQuantity)
            .put("tags", tagsArray)
            .put("status", status.name)
            .put("image_url", com.example.data.repository.CloudUrlPolicy.sanitizeForCloud(localImageUri) ?: JSONObject.NULL)
            .put("enhanced_image_url", com.example.data.repository.CloudUrlPolicy.sanitizeForCloud(enhancedImageUrl) ?: JSONObject.NULL)
            .put("is_featured", isFeatured)
            .put("is_recommended", isRecommended)
            .put("created_with_ai", createdWithAi)
            .put("enhancement_preset", enhancementApplied.name)
            .put("materials_note", materialsNote.trim())
            .apply {
                if (includeGalleryField) {
                    val cloudGallery = JSONArray().apply {
                        additionalImageUris
                            .mapNotNull { com.example.data.repository.CloudUrlPolicy.sanitizeForCloud(it) }
                            .distinct()
                            .forEach { put(it) }
                    }
                    put("additional_image_urls", cloudGallery)
                }
            }
    }

    fun JSONObject.toProductReview(): ProductReview = ProductReview(
        id = getString("id"),
        productId = getString("product_id"),
        reviewerId = getString("reviewer_id"),
        reviewerName = optString("reviewer_name").ifBlank { "Kalakriti Buyer" },
        rating = optInt("rating", 5).coerceIn(1, 5),
        comment = optString("comment"),
        createdAtLabel = optString("created_at").take(10).ifBlank { "Just now" },
        reviewerAvatarUrl = optString("reviewer_avatar_url").takeIf { it.isNotBlank() && it != "null" }
    )

    fun ProductReview.toProductReviewJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("product_id", productId)
        .put("reviewer_id", reviewerId)
        .put("reviewer_name", reviewerName.trim().ifBlank { "Kalakriti Buyer" })
        .put("rating", rating.coerceIn(1, 5))
        .put("comment", comment.trim())

    fun JSONObject.toEnquiry(): Enquiry = Enquiry(
        id = getString("id"),
        productId = getString("product_id"),
        productTitle = optString("product_title"),
        productImageResId = null,
        productImageUri = optString("product_image_url").takeIf { it.isNotBlank() && it != "null" },
        buyerId = getString("buyer_id"),
        buyerName = optString("buyer_name"),
        sellerId = getString("seller_id"),
        sellerName = optString("seller_name"),
        message = optString("message"),
        requestedQuantity = optInt("requested_quantity", 1),
        status = runCatching { EnquiryStatus.valueOf(optString("status")) }
            .getOrDefault(EnquiryStatus.PENDING),
        createdAtLabel = optString("created_at").take(10),
        conversationId = getString("conversation_id")
    )

    fun Enquiry.toEnquiryJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("product_id", productId)
        .put("product_title", productTitle.trim())
        .put("product_image_url", productImageUri ?: JSONObject.NULL)
        .put("buyer_id", buyerId)
        .put("buyer_name", buyerName.trim())
        .put("seller_id", sellerId)
        .put("seller_name", sellerName.trim())
        .put("conversation_id", conversationId)
        .put("message", message.trim())
        .put("requested_quantity", requestedQuantity)
        .put("status", status.name)

    fun JSONObject.toOrderRequest(): OrderRequest {
        val qty = optInt("quantity", 1).coerceAtLeast(1)
        val unitPrice = optDouble("unit_price_inr", 0.0)
        val legacyTotal = optDouble("total_price_inr", unitPrice * qty)
        val subtotal = optDouble("subtotal_inr", unitPrice * qty).takeIf { it > 0.0 } ?: (unitPrice * qty)
        val shipping = optDouble("shipping_inr", com.example.domain.model.FLAT_SHIPPING_INR)
        val grandTotal = optDouble("grand_total_inr", legacyTotal).takeIf { it > 0.0 } ?: legacyTotal
        return OrderRequest(
            id = getString("id"),
            productId = getString("product_id"),
            productTitle = optString("product_title"),
            productImageResId = null,
            productImageUri = optString("product_image_url").takeIf { it.isNotBlank() && it != "null" },
            buyerId = getString("buyer_id"),
            buyerName = optString("buyer_name"),
            sellerId = getString("seller_id"),
            sellerName = optString("seller_name"),
            quantity = qty,
            unitPriceInr = unitPrice,
            totalPriceInr = grandTotal,
            shippingAddress = optString("shipping_address"),
            buyerNote = optString("buyer_note"),
            trackingNote = optString("tracking_note"),
            status = runCatching { OrderStatus.valueOf(optString("status")) }
                .getOrDefault(OrderStatus.REQUESTED),
            createdAtLabel = optString("created_at").take(16).replace('T', ' ').ifBlank { "Just now" },
            updatedAtLabel = optString("updated_at").take(16).replace('T', ' ').ifBlank { "Just now" },
            conversationId = optString("conversation_id").takeIf { it.isNotBlank() && it != "null" },
            hasReview = optBoolean("has_review", false),
            orderReference = optString("order_reference"),
            subtotalInr = subtotal,
            shippingInr = shipping,
            grandTotalInr = grandTotal,
            buyerPhone = optString("buyer_phone").ifBlank { optString("buyerPhone") },
            sellerPhone = optString("seller_phone").ifBlank { optString("sellerPhone") }
        )
    }

    fun OrderRequest.toOrderJson(
        includePhase2Fields: Boolean = true,
        includePhoneFields: Boolean = includePhase2Fields
    ): JSONObject {
        val safeQty = quantity.coerceAtLeast(1)
        val safeUnitPrice = unitPriceInr.coerceAtLeast(0.0)
        val safeSubtotal = subtotalInr.takeIf { it >= 0.0 } ?: (safeUnitPrice * safeQty)
        val safeShipping = shippingInr.coerceAtLeast(0.0)
        val safeGrandTotal = maxOf(grandTotalInr, totalPriceInr, safeSubtotal + safeShipping)
            .coerceAtLeast(safeSubtotal)
        val safeConversationId = conversationId?.trim()?.takeIf { it.isNotBlank() }
        return JSONObject()
            .put("id", id)
            .put("product_id", productId)
            .put("product_title", productTitle.trim())
            .put(
                "product_image_url",
                com.example.data.repository.CloudUrlPolicy.sanitizeForCloud(productImageUri) ?: JSONObject.NULL
            )
            .put("buyer_id", buyerId)
            .put("buyer_name", buyerName.trim())
            .put("seller_id", sellerId)
            .put("seller_name", sellerName.trim())
            .put("conversation_id", safeConversationId ?: JSONObject.NULL)
            .put("quantity", safeQty)
            .put("unit_price_inr", safeUnitPrice)
            .put("total_price_inr", safeGrandTotal)
            .put("shipping_address", shippingAddress.trim())
            .put("buyer_note", buyerNote.trim())
            .put("tracking_note", trackingNote.trim())
            .put("status", status.name)
            .put("has_review", hasReview)
            .apply {
                if (includePhase2Fields) {
                    put("order_reference", orderReference.trim())
                    put("subtotal_inr", safeSubtotal)
                    put("shipping_inr", safeShipping)
                    put("grand_total_inr", safeGrandTotal)
                }
                if (includePhoneFields) {
                    put("buyer_phone", buyerPhone.trim())
                    put("seller_phone", sellerPhone.trim())
                }
            }
    }

    const val ENQUIRY_ORDER_PREFIX = "__KALAKRITI_ORDER_V1__:"

    fun isOrderEnquiryMessage(rawMessage: String?): Boolean =
        rawMessage?.startsWith(ENQUIRY_ORDER_PREFIX) == true

    fun resolveFallbackConversationId(order: OrderRequest): String =
        order.conversationId?.trim()?.takeIf { it.isNotBlank() }
            ?: java.util.UUID.nameUUIDFromBytes(
                "kalakruti_order_conv_${order.id}".toByteArray(Charsets.UTF_8)
            ).toString()

    fun toEnquiryStatus(status: OrderStatus): String = when (status) {
        OrderStatus.REQUESTED -> "PENDING"
        OrderStatus.CONFIRMED,
        OrderStatus.PACKED,
        OrderStatus.SHIPPED -> "REPLIED"
        OrderStatus.DELIVERED,
        OrderStatus.CANCELLED -> "CLOSED"
    }

    fun OrderRequest.toFallbackConversationJson(
        convId: String = resolveFallbackConversationId(this)
    ): JSONObject = JSONObject()
        .put("id", convId)
        .put("buyer_id", buyerId)
        .put("buyer_name", buyerName.trim().ifBlank { "Kalakriti Buyer" })
        .put("seller_id", sellerId)
        .put("seller_name", sellerName.trim().ifBlank { "Kalakriti Artisan" })
        .put("seller_location", "")
        .put("product_id", productId)
        .put("product_title", productTitle.trim().ifBlank { "Handcrafted Item" })
        .put(
            "product_image_url",
            com.example.data.repository.CloudUrlPolicy.sanitizeForCloud(productImageUri) ?: JSONObject.NULL
        )
        .put("last_message", "Order $displayReference (${quantity.coerceAtLeast(1)}x) - ${status.label}")
        .put("unread_for_buyer", false)
        .put("unread_for_seller", status == OrderStatus.REQUESTED)

    fun OrderRequest.toEnquiryOrderEnvelopeJson(overrideUpdatedAtLabel: String? = null): String {
        val safeQty = quantity.coerceAtLeast(1)
        val safeUnitPrice = unitPriceInr.coerceAtLeast(0.0)
        val safeSubtotal = subtotalInr.takeIf { it >= 0.0 } ?: (safeUnitPrice * safeQty)
        val safeShipping = shippingInr.coerceAtLeast(0.0)
        val safeGrandTotal = maxOf(grandTotalInr, totalPriceInr, safeSubtotal + safeShipping)
            .coerceAtLeast(safeSubtotal)
        val envelope = JSONObject()
            .put("v", 1)
            .put("orderReference", orderReference.trim())
            .put("quantity", safeQty)
            .put("unitPriceInr", safeUnitPrice)
            .put("subtotalInr", safeSubtotal)
            .put("shippingInr", safeShipping)
            .put("grandTotalInr", safeGrandTotal)
            .put("shippingAddress", shippingAddress.trim())
            .put("buyerNote", buyerNote.trim())
            .put("trackingNote", trackingNote.trim())
            .put("status", status.name)
            .put("hasReview", hasReview)
            .put("buyerPhone", buyerPhone.trim())
            .put("sellerPhone", sellerPhone.trim())
            .put("updatedAtLabel", overrideUpdatedAtLabel?.trim()?.takeIf { it.isNotBlank() } ?: updatedAtLabel)
        return ENQUIRY_ORDER_PREFIX + envelope.toString()
    }

    fun OrderRequest.toFallbackEnquiryJson(
        convId: String = resolveFallbackConversationId(this)
    ): JSONObject = JSONObject()
        .put("id", id)
        .put("product_id", productId)
        .put("product_title", productTitle.trim().ifBlank { "Handcrafted Item" })
        .put(
            "product_image_url",
            com.example.data.repository.CloudUrlPolicy.sanitizeForCloud(productImageUri) ?: JSONObject.NULL
        )
        .put("buyer_id", buyerId)
        .put("buyer_name", buyerName.trim().ifBlank { "Kalakriti Buyer" })
        .put("seller_id", sellerId)
        .put("seller_name", sellerName.trim().ifBlank { "Kalakriti Artisan" })
        .put("conversation_id", convId)
        .put("message", toEnquiryOrderEnvelopeJson())
        .put("requested_quantity", quantity.coerceAtLeast(1))
        .put("status", toEnquiryStatus(status))

    fun JSONObject.toOrderRequestFromEnquiryOrNull(): OrderRequest? {
        val rawMsg = optString("message")
        if (!isOrderEnquiryMessage(rawMsg)) return null
        val payloadStr = rawMsg.removePrefix(ENQUIRY_ORDER_PREFIX).trim()
        val envelope = runCatching { JSONObject(payloadStr) }.getOrNull() ?: return null
        val id = optString("id").takeIf { it.isNotBlank() } ?: return null
        val productId = optString("product_id").takeIf { it.isNotBlank() } ?: return null
        val buyerId = optString("buyer_id").takeIf { it.isNotBlank() } ?: return null
        val sellerId = optString("seller_id").takeIf { it.isNotBlank() } ?: return null

        val qty = envelope.optInt("quantity", optInt("requested_quantity", 1)).coerceAtLeast(1)
        val unitPrice = envelope.optDouble("unitPriceInr", 0.0).coerceAtLeast(0.0)
        val subtotal = envelope.optDouble("subtotalInr", unitPrice * qty)
            .takeIf { it > 0.0 } ?: (unitPrice * qty)
        val shipping = envelope.optDouble("shippingInr", com.example.domain.model.FLAT_SHIPPING_INR)
            .coerceAtLeast(0.0)
        val grandTotal = envelope.optDouble("grandTotalInr", subtotal + shipping)
            .takeIf { it > 0.0 } ?: (subtotal + shipping)
        val enquiryFallbackStatus = when (optString("status").uppercase()) {
            "REPLIED" -> OrderStatus.CONFIRMED
            "CLOSED" -> OrderStatus.DELIVERED
            else -> OrderStatus.REQUESTED
        }
        val status = runCatching {
            OrderStatus.valueOf(envelope.optString("status"))
        }.getOrDefault(enquiryFallbackStatus)
        val createdLabel = optString("created_at").take(16).replace('T', ' ').ifBlank { "Just now" }
        val updatedLabel = envelope.optString("updatedAtLabel")
            .takeIf { it.isNotBlank() && it != "null" } ?: createdLabel

        return OrderRequest(
            id = id,
            productId = productId,
            productTitle = optString("product_title"),
            productImageResId = null,
            productImageUri = optString("product_image_url").takeIf { it.isNotBlank() && it != "null" },
            buyerId = buyerId,
            buyerName = optString("buyer_name"),
            sellerId = sellerId,
            sellerName = optString("seller_name"),
            quantity = qty,
            unitPriceInr = unitPrice,
            totalPriceInr = grandTotal,
            shippingAddress = envelope.optString("shippingAddress"),
            buyerNote = envelope.optString("buyerNote"),
            trackingNote = envelope.optString("trackingNote"),
            status = status,
            createdAtLabel = createdLabel,
            updatedAtLabel = updatedLabel,
            conversationId = optString("conversation_id").takeIf { it.isNotBlank() && it != "null" },
            hasReview = envelope.optBoolean("hasReview", false),
            orderReference = envelope.optString("orderReference"),
            subtotalInr = subtotal,
            shippingInr = shipping,
            grandTotalInr = grandTotal,
            buyerPhone = envelope.optString("buyerPhone"),
            sellerPhone = envelope.optString("sellerPhone")
        )
    }

    fun JSONObject.toConversation(): Conversation = Conversation(
        id = getString("id"),
        buyerId = getString("buyer_id"),
        buyerName = optString("buyer_name"),
        sellerId = getString("seller_id"),
        sellerName = optString("seller_name"),
        sellerLocation = optString("seller_location"),
        productId = optString("product_id").takeIf { it.isNotBlank() && it != "null" },
        productTitle = optString("product_title").takeIf { it.isNotBlank() && it != "null" },
        productImageResId = null,
        productImageUri = optString("product_image_url").takeIf { it.isNotBlank() && it != "null" },
        lastMessage = optString("last_message"),
        lastTimestamp = optString("last_message_at").take(16).replace('T', ' '),
        unreadForBuyer = optBoolean("unread_for_buyer", false),
        unreadForSeller = optBoolean("unread_for_seller", false)
    )

    fun Conversation.toConversationJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("buyer_id", buyerId)
        .put("buyer_name", buyerName.trim())
        .put("seller_id", sellerId)
        .put("seller_name", sellerName.trim())
        .put("seller_location", sellerLocation.trim())
        .put("product_id", productId ?: JSONObject.NULL)
        .put("product_title", productTitle ?: JSONObject.NULL)
        .put("product_image_url", productImageUri ?: JSONObject.NULL)
        .put("last_message", lastMessage.trim())
        .put("unread_for_buyer", unreadForBuyer)
        .put("unread_for_seller", unreadForSeller)

    fun JSONObject.toChatMessage(): ChatMessage = ChatMessage(
        id = getString("id"),
        conversationId = getString("conversation_id"),
        senderId = getString("sender_id"),
        senderName = optString("sender_name"),
        body = optString("body"),
        timestamp = optString("created_at").take(16).replace('T', ' '),
        imageUri = optString("image_url").takeIf { it.isNotBlank() && it != "null" },
        imageMimeType = optString("image_mime_type").takeIf { it.isNotBlank() && it != "null" }
    )

    fun JSONObject.toNotification(): AppNotification = AppNotification(
        id = getString("id"),
        userId = getString("user_id"),
        title = optString("title"),
        body = optString("body"),
        type = optString("type", "GENERAL"),
        referenceId = optString("reference_id").takeIf { it.isNotBlank() && it != "null" },
        isRead = optBoolean("is_read", false),
        createdAtLabel = optString("created_at").take(16).replace('T', ' ')
    )

    fun JSONObject.toAiConversation(): AiConversation = AiConversation(
        id = getString("id"),
        userId = getString("user_id"),
        title = optString("title", "Kalakriti AI").ifBlank { "Kalakriti AI" },
        lastMessage = optString("last_message"),
        lastTimestamp = optString("last_message_at").take(16).replace('T', ' ').ifBlank { "Just now" }
    )

    fun JSONObject.toAiChatMessage(): AiChatMessage = AiChatMessage(
        id = getString("id"),
        conversationId = getString("conversation_id"),
        userId = getString("user_id"),
        role = if (optString("role").equals("ASSISTANT", ignoreCase = true)) {
            AiMessageRole.ASSISTANT
        } else {
            AiMessageRole.USER
        },
        content = optString("content"),
        timestamp = optString("created_at").take(16).replace('T', ' ').ifBlank { "Just now" },
        imageUri = optString("image_url").takeIf { it.isNotBlank() && it != "null" },
        imageMimeType = optString("image_mime_type").takeIf { it.isNotBlank() && it != "null" }
    )

    fun AiChatMessage.toAiMessageJson(): JSONObject {
        val cloudImage = com.example.data.repository.CloudUrlPolicy.sanitizeForCloud(imageUri)
        val safeContent = content.trim().ifBlank {
            if (cloudImage != null) "" else "[Craft note]"
        }
        return JSONObject()
            .put("id", id)
            .put("conversation_id", conversationId)
            .put("user_id", userId)
            .put("role", role.name)
            .put("content", safeContent)
            .apply {
                if (cloudImage != null) {
                    put("image_url", cloudImage)
                }
                if (!imageMimeType.isNullOrBlank()) {
                    put("image_mime_type", imageMimeType)
                }
            }
    }
}
