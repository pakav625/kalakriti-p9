package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.domain.model.AiChatMessage
import com.example.domain.model.AiConversation
import com.example.domain.model.AiMessageRole
import com.example.domain.model.AuthMethod
import com.example.domain.model.ChatMessage
import com.example.domain.model.CraftCategory
import com.example.domain.model.CropAspectRatio
import com.example.domain.model.ImageCropState
import com.example.domain.model.ImageEnhancementPreset
import com.example.domain.model.OrderRequest
import com.example.domain.model.OrderStatus
import com.example.domain.model.Product
import com.example.domain.model.ProductDraft
import com.example.domain.model.ProductReview
import com.example.domain.model.ProductStatus
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import org.json.JSONArray
import org.json.JSONObject

/**
 * Durable local backup store for unpublished product drafts, order requests,
 * and buyer reviews so work is never lost when cloud sync or auth is temporarily unavailable.
 */
class LocalMarketplaceStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun ImageCropState.toJson(): JSONObject = JSONObject()
        .put("sourceUri", sourceUri)
        .put("fallbackResId", fallbackResId ?: 0)
        .put("aspectRatio", aspectRatio.name)
        .put("rotationDegrees", rotationDegrees)
        .put("zoom", zoom.toDouble())
        .put("focusX", focusX.toDouble())
        .put("focusY", focusY.toDouble())

    private fun JSONObject.toImageCropState(): ImageCropState = ImageCropState(
        sourceUri = optString("sourceUri"),
        fallbackResId = optInt("fallbackResId", 0).takeIf { it != 0 },
        aspectRatio = runCatching {
            CropAspectRatio.valueOf(optString("aspectRatio"))
        }.getOrDefault(CropAspectRatio.ORIGINAL),
        rotationDegrees = optInt("rotationDegrees", 0),
        zoom = optDouble("zoom", 1.0).toFloat().coerceIn(1f, 5f),
        focusX = optDouble("focusX", 0.5).toFloat().coerceIn(0f, 1f),
        focusY = optDouble("focusY", 0.5).toFloat().coerceIn(0f, 1f)
    )

    fun saveDraftBackup(draft: ProductDraft) {
        val rotationsObj = JSONObject()
        draft.additionalImageRotations.forEach { (uri, deg) ->
            if (uri.isNotBlank()) rotationsObj.put(uri, deg)
        }
        val cropStatesObj = JSONObject()
        draft.additionalCropStates.forEach { (uri, cropState) ->
            if (uri.isNotBlank()) cropStatesObj.put(uri, cropState.toJson())
        }
        val obj = JSONObject()
            .put("editingProductId", draft.editingProductId ?: "")
            .put("title", draft.title)
            .put("category", draft.category.name)
            .put("description", draft.description)
            .put("tags", JSONArray(draft.tags))
            .put("priceText", draft.priceText)
            .put("quantityText", draft.quantityText)
            .put("materialsNote", draft.materialsNote)
            .put("localImageUri", draft.localImageUri ?: "")
            .put("enhancementPreset", draft.enhancementPreset.name)
            .put("createdWithAi", draft.createdWithAi)
            .put("status", draft.status.name)
            .put("additionalImageUris", JSONArray(draft.additionalImageUris))
            .put("primaryImageRotationDeg", draft.primaryImageRotationDeg)
            .put("additionalImageRotations", rotationsObj)
            .put("additionalCropStates", cropStatesObj)
        draft.primaryCropState?.let { obj.put("primaryCropState", it.toJson()) }
        prefs.edit().putString(KEY_DRAFT_BACKUP, obj.toString()).apply()
    }

    fun loadDraftBackup(): ProductDraft? {
        val raw = prefs.getString(KEY_DRAFT_BACKUP, null).orEmpty()
        if (raw.isBlank()) return null
        return runCatching {
            val obj = JSONObject(raw)
            val tags = obj.optJSONArray("tags")?.toStringList().orEmpty()
            val extraUris = obj.optJSONArray("additionalImageUris")?.toStringList().orEmpty()
            val rotJson = obj.optJSONObject("additionalImageRotations")
            val rotationsMap = buildMap {
                if (rotJson != null) {
                    val keys = rotJson.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        if (k.isNotBlank()) put(k, rotJson.optInt(k, 0))
                    }
                }
            }
            val cropJson = obj.optJSONObject("additionalCropStates")
            val cropMap = buildMap {
                if (cropJson != null) {
                    val keys = cropJson.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val entry = cropJson.optJSONObject(k)
                        if (k.isNotBlank() && entry != null) put(k, entry.toImageCropState())
                    }
                }
            }
            val primaryCrop = obj.optJSONObject("primaryCropState")?.toImageCropState()
            ProductDraft(
                editingProductId = obj.optString("editingProductId").takeIf { it.isNotBlank() },
                title = obj.optString("title"),
                category = runCatching {
                    CraftCategory.valueOf(obj.optString("category"))
                }.getOrDefault(CraftCategory.POTTERY),
                description = obj.optString("description"),
                tags = tags,
                priceText = obj.optString("priceText"),
                quantityText = obj.optString("quantityText"),
                materialsNote = obj.optString("materialsNote"),
                localImageUri = obj.optString("localImageUri").takeIf { it.isNotBlank() },
                enhancementPreset = runCatching {
                    ImageEnhancementPreset.valueOf(obj.optString("enhancementPreset"))
                }.getOrDefault(ImageEnhancementPreset.ORIGINAL),
                createdWithAi = obj.optBoolean("createdWithAi", false),
                status = runCatching {
                    ProductStatus.valueOf(obj.optString("status"))
                }.getOrDefault(ProductStatus.PUBLISHED),
                additionalImageUris = extraUris,
                primaryImageRotationDeg = obj.optInt("primaryImageRotationDeg", 0),
                additionalImageRotations = rotationsMap,
                primaryCropState = primaryCrop,
                additionalCropStates = cropMap
            ).takeIf {
                it.title.isNotBlank() || it.description.isNotBlank() ||
                    it.priceText.isNotBlank() || it.localImageUri != null ||
                    it.additionalImageUris.isNotEmpty()
            }
        }.getOrNull()
    }

    fun clearDraftBackup() {
        prefs.edit().remove(KEY_DRAFT_BACKUP).apply()
    }

    fun saveOrders(orders: List<OrderRequest>) {
        val arr = JSONArray()
        orders.forEach { order ->
            arr.put(
                JSONObject()
                    .put("id", order.id)
                    .put("productId", order.productId)
                    .put("productTitle", order.productTitle)
                    .put("productImageResId", order.productImageResId ?: 0)
                    .put("productImageUri", order.productImageUri ?: "")
                    .put("buyerId", order.buyerId)
                    .put("buyerName", order.buyerName)
                    .put("sellerId", order.sellerId)
                    .put("sellerName", order.sellerName)
                    .put("quantity", order.quantity)
                    .put("unitPriceInr", order.unitPriceInr)
                    .put("totalPriceInr", order.totalPriceInr)
                    .put("shippingAddress", order.shippingAddress)
                    .put("buyerNote", order.buyerNote)
                    .put("trackingNote", order.trackingNote)
                    .put("status", order.status.name)
                    .put("createdAtLabel", order.createdAtLabel)
                    .put("updatedAtLabel", order.updatedAtLabel)
                    .put("conversationId", order.conversationId ?: "")
                    .put("hasReview", order.hasReview)
                    .put("buyerAvatarUrl", order.buyerAvatarUrl ?: "")
                    .put("sellerAvatarUrl", order.sellerAvatarUrl ?: "")
                    .put("orderReference", order.orderReference)
                    .put("subtotalInr", order.subtotalInr)
                    .put("shippingInr", order.shippingInr)
                    .put("grandTotalInr", order.grandTotalInr)
                    .put("buyerPhone", order.buyerPhone)
                    .put("sellerPhone", order.sellerPhone)
            )
        }
        prefs.edit().putString(KEY_ORDERS, arr.toString()).apply()
    }

    fun loadOrders(): List<OrderRequest> {
        val raw = prefs.getString(KEY_ORDERS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val resId = obj.optInt("productImageResId", 0)
                    val qty = obj.optInt("quantity", 1).coerceAtLeast(1)
                    val unitPrice = obj.optDouble("unitPriceInr", 0.0)
                    val legacyTotal = obj.optDouble("totalPriceInr", unitPrice * qty)
                    val subtotal = obj.optDouble("subtotalInr", unitPrice * qty)
                    val shipping = obj.optDouble("shippingInr", com.example.domain.model.FLAT_SHIPPING_INR)
                    val grandTotal = obj.optDouble("grandTotalInr", legacyTotal)
                    add(
                        OrderRequest(
                            id = obj.optString("id"),
                            productId = obj.optString("productId"),
                            productTitle = obj.optString("productTitle"),
                            productImageResId = resId.takeIf { it != 0 },
                            productImageUri = obj.optString("productImageUri").takeIf { it.isNotBlank() },
                            buyerId = obj.optString("buyerId"),
                            buyerName = obj.optString("buyerName"),
                            sellerId = obj.optString("sellerId"),
                            sellerName = obj.optString("sellerName"),
                            quantity = qty,
                            unitPriceInr = unitPrice,
                            totalPriceInr = grandTotal,
                            shippingAddress = obj.optString("shippingAddress"),
                            buyerNote = obj.optString("buyerNote"),
                            trackingNote = obj.optString("trackingNote"),
                            status = runCatching {
                                OrderStatus.valueOf(obj.optString("status"))
                            }.getOrDefault(OrderStatus.REQUESTED),
                            createdAtLabel = obj.optString("createdAtLabel", "Just now"),
                            updatedAtLabel = obj.optString("updatedAtLabel", "Just now"),
                            conversationId = obj.optString("conversationId").takeIf { it.isNotBlank() },
                            hasReview = obj.optBoolean("hasReview", false),
                            buyerAvatarUrl = obj.optString("buyerAvatarUrl").takeIf { it.isNotBlank() },
                            sellerAvatarUrl = obj.optString("sellerAvatarUrl").takeIf { it.isNotBlank() },
                            orderReference = obj.optString("orderReference"),
                            subtotalInr = subtotal,
                            shippingInr = shipping,
                            grandTotalInr = grandTotal,
                            buyerPhone = obj.optString("buyerPhone"),
                            sellerPhone = obj.optString("sellerPhone")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveReviews(reviews: List<ProductReview>) {
        val arr = JSONArray()
        reviews.forEach { review ->
            arr.put(
                JSONObject()
                    .put("id", review.id)
                    .put("productId", review.productId)
                    .put("reviewerId", review.reviewerId)
                    .put("reviewerName", review.reviewerName)
                    .put("rating", review.rating)
                    .put("comment", review.comment)
                    .put("isVerifiedBuyer", review.isVerifiedBuyer)
                    .put("createdAtLabel", review.createdAtLabel)
                    .put("reviewerAvatarUrl", review.reviewerAvatarUrl ?: "")
            )
        }
        prefs.edit().putString(KEY_REVIEWS, arr.toString()).apply()
    }

    fun loadReviews(): List<ProductReview> {
        val raw = prefs.getString(KEY_REVIEWS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        ProductReview(
                            id = obj.optString("id"),
                            productId = obj.optString("productId"),
                            reviewerId = obj.optString("reviewerId"),
                            reviewerName = obj.optString("reviewerName"),
                            rating = obj.optInt("rating", 5).coerceIn(1, 5),
                            comment = obj.optString("comment"),
                            isVerifiedBuyer = obj.optBoolean("isVerifiedBuyer", false),
                            createdAtLabel = obj.optString("createdAtLabel", "Just now"),
                            reviewerAvatarUrl = obj.optString("reviewerAvatarUrl").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveProductGallery(galleryByProductId: Map<String, List<String>>) {
        val obj = JSONObject()
        galleryByProductId.forEach { (productId, uris) ->
            if (uris.isNotEmpty()) obj.put(productId, JSONArray(uris))
        }
        prefs.edit().putString(KEY_PRODUCT_GALLERY, obj.toString()).apply()
    }

    fun loadProductGallery(): Map<String, List<String>> {
        val raw = prefs.getString(KEY_PRODUCT_GALLERY, null).orEmpty()
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val list = obj.optJSONArray(key)?.toStringList().orEmpty()
                    if (list.isNotEmpty()) put(key, list)
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun savePendingAvatarPath(userId: String, filePath: String?) {
        val current = loadPendingAvatarPaths().toMutableMap()
        if (filePath.isNullOrBlank()) {
            current.remove(userId)
        } else {
            current[userId] = filePath
        }
        val obj = JSONObject()
        current.forEach { (uid, path) -> obj.put(uid, path) }
        prefs.edit().putString(KEY_PENDING_AVATARS, obj.toString()).apply()
    }

    fun loadPendingAvatarPaths(): Map<String, String> {
        val raw = prefs.getString(KEY_PENDING_AVATARS, null).orEmpty()
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val path = obj.optString(key)
                    if (path.isNotBlank()) put(key, path)
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun saveProfileAvatar(key: String, avatarUrl: String?) {
        if (key.isBlank()) return
        val current = loadProfileAvatars().toMutableMap()
        if (avatarUrl.isNullOrBlank()) {
            current.remove(key)
        } else {
            current[key] = avatarUrl
        }
        val obj = JSONObject()
        current.forEach { (k, url) -> obj.put(k, url) }
        prefs.edit().putString(KEY_PROFILE_AVATARS, obj.toString()).apply()
    }

    fun loadProfileAvatars(): Map<String, String> {
        val raw = prefs.getString(KEY_PROFILE_AVATARS, null).orEmpty()
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val url = obj.optString(key)
                    if (url.isNotBlank()) put(key, url)
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun saveChatMessages(messagesByConversation: Map<String, List<ChatMessage>>) {
        val obj = JSONObject()
        messagesByConversation.forEach { (convId, messages) ->
            if (messages.isEmpty()) return@forEach
            val arr = JSONArray()
            messages.takeLast(150).forEach { msg ->
                arr.put(
                    JSONObject()
                        .put("id", msg.id)
                        .put("conversationId", msg.conversationId)
                        .put("senderId", msg.senderId)
                        .put("senderName", msg.senderName)
                        .put("body", msg.body)
                        .put("timestamp", msg.timestamp)
                        .put("isFromCurrentRole", msg.isFromCurrentRole)
                        .put("imageUri", msg.imageUri ?: "")
                        .put("imageMimeType", msg.imageMimeType ?: "")
                        .put("uploadFailed", msg.uploadFailed)
                )
            }
            obj.put(convId, arr)
        }
        prefs.edit().putString(KEY_CHAT_MESSAGES, obj.toString()).apply()
    }

    fun loadChatMessages(): Map<String, List<ChatMessage>> {
        val raw = prefs.getString(KEY_CHAT_MESSAGES, null).orEmpty()
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val convId = keys.next()
                    val arr = obj.optJSONArray(convId) ?: continue
                    val list = buildList {
                        for (i in 0 until arr.length()) {
                            val m = arr.optJSONObject(i) ?: continue
                            add(
                                ChatMessage(
                                    id = m.optString("id"),
                                    conversationId = m.optString("conversationId", convId),
                                    senderId = m.optString("senderId"),
                                    senderName = m.optString("senderName"),
                                    body = m.optString("body"),
                                    timestamp = m.optString("timestamp", "Just now"),
                                    isFromCurrentRole = m.optBoolean("isFromCurrentRole", false),
                                    imageUri = m.optString("imageUri").takeIf { it.isNotBlank() },
                                    imageMimeType = m.optString("imageMimeType").takeIf { it.isNotBlank() },
                                    isUploading = false,
                                    uploadFailed = m.optBoolean("uploadFailed", false)
                                )
                            )
                        }
                    }
                    if (list.isNotEmpty()) put(convId, list)
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun saveAiConversation(userId: String, conversation: AiConversation) {
        if (userId.isBlank()) return
        val root = runCatching {
            JSONObject(prefs.getString(KEY_AI_CONVERSATIONS, "{}").orEmpty())
        }.getOrDefault(JSONObject())
        root.put(
            userId,
            JSONObject()
                .put("id", conversation.id)
                .put("userId", conversation.userId)
                .put("title", conversation.title)
                .put("lastMessage", conversation.lastMessage)
                .put("lastTimestamp", conversation.lastTimestamp)
        )
        prefs.edit().putString(KEY_AI_CONVERSATIONS, root.toString()).apply()
    }

    fun loadAiConversation(userId: String): AiConversation? {
        if (userId.isBlank()) return null
        val raw = prefs.getString(KEY_AI_CONVERSATIONS, null).orEmpty()
        if (raw.isBlank()) return null
        return runCatching {
            val obj = JSONObject(raw).optJSONObject(userId) ?: return@runCatching null
            AiConversation(
                id = obj.optString("id"),
                userId = obj.optString("userId", userId),
                title = obj.optString("title", "Kalakriti AI").ifBlank { "Kalakriti AI" },
                lastMessage = obj.optString("lastMessage"),
                lastTimestamp = obj.optString("lastTimestamp", "Just now")
            ).takeIf { it.id.isNotBlank() }
        }.getOrNull()
    }

    fun saveAiMessages(userId: String, messages: List<AiChatMessage>) {
        if (userId.isBlank()) return
        val root = runCatching {
            JSONObject(prefs.getString(KEY_AI_MESSAGES, "{}").orEmpty())
        }.getOrDefault(JSONObject())
        val arr = JSONArray()
        messages.takeLast(120).forEach { m ->
            arr.put(
                JSONObject()
                    .put("id", m.id)
                    .put("conversationId", m.conversationId)
                    .put("userId", m.userId)
                    .put("role", m.role.name)
                    .put("content", m.content)
                    .put("timestamp", m.timestamp)
                    .put("imageUri", m.imageUri ?: "")
                    .put("imageMimeType", m.imageMimeType ?: "")
                    .put("sendFailed", m.sendFailed)
            )
        }
        root.put(userId, arr)
        prefs.edit().putString(KEY_AI_MESSAGES, root.toString()).apply()
    }

    fun loadAiMessages(userId: String): List<AiChatMessage> {
        if (userId.isBlank()) return emptyList()
        val raw = prefs.getString(KEY_AI_MESSAGES, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONObject(raw).optJSONArray(userId) ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val m = arr.optJSONObject(i) ?: continue
                    add(
                        AiChatMessage(
                            id = m.optString("id"),
                            conversationId = m.optString("conversationId"),
                            userId = m.optString("userId", userId),
                            role = if (m.optString("role").equals("ASSISTANT", ignoreCase = true)) {
                                AiMessageRole.ASSISTANT
                            } else {
                                AiMessageRole.USER
                            },
                            content = m.optString("content"),
                            timestamp = m.optString("timestamp", "Just now"),
                            imageUri = m.optString("imageUri").takeIf { it.isNotBlank() },
                            imageMimeType = m.optString("imageMimeType").takeIf { it.isNotBlank() },
                            isPending = false,
                            sendFailed = m.optBoolean("sendFailed", false)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun clearAiChat(userId: String, removeConversationEntry: Boolean = false) {
        if (userId.isBlank()) return
        val msgRoot = runCatching {
            JSONObject(prefs.getString(KEY_AI_MESSAGES, "{}").orEmpty())
        }.getOrDefault(JSONObject())
        msgRoot.remove(userId)
        val convRoot = runCatching {
            JSONObject(prefs.getString(KEY_AI_CONVERSATIONS, "{}").orEmpty())
        }.getOrDefault(JSONObject())
        if (removeConversationEntry) {
            convRoot.remove(userId)
        } else {
            convRoot.optJSONObject(userId)?.let { obj ->
                obj.put("lastMessage", "")
                convRoot.put(userId, obj)
            }
        }
        prefs.edit()
            .putString(KEY_AI_MESSAGES, msgRoot.toString())
            .putString(KEY_AI_CONVERSATIONS, convRoot.toString())
            .apply()
    }

    fun saveReadNotificationIds(userId: String, ids: Set<String>) {
        if (userId.isBlank()) return
        val root = runCatching {
            JSONObject(prefs.getString(KEY_READ_NOTIFICATION_IDS, "{}").orEmpty())
        }.getOrDefault(JSONObject())
        root.put(userId, JSONArray(ids.take(250)))
        prefs.edit().putString(KEY_READ_NOTIFICATION_IDS, root.toString()).apply()
    }

    fun loadReadNotificationIds(userId: String): Set<String> {
        if (userId.isBlank()) return emptySet()
        val raw = prefs.getString(KEY_READ_NOTIFICATION_IDS, null).orEmpty()
        if (raw.isBlank()) return emptySet()
        return runCatching {
            val arr = JSONObject(raw).optJSONArray(userId) ?: return@runCatching emptySet()
            arr.toStringList().toSet()
        }.getOrDefault(emptySet())
    }

    fun savePendingSyncQueue(ops: List<PendingSyncOperation>) {
        val arr = JSONArray()
        ops.forEach { op ->
            val obj = when (op) {
                is PendingSyncOperation.UpsertProfile -> JSONObject()
                    .put("type", "UPSERT_PROFILE")
                    .put("id", op.id)
                    .put("userId", op.userId)
                    .put("createdAtMs", op.createdAtMs)
                    .put("lastError", op.lastError ?: "")
                    .put("fullName", op.profile.fullName)
                    .put("phoneNumber", op.profile.phoneNumber)
                    .put("email", op.profile.email)
                    .put("role", op.profile.role.name)
                    .put("studioOrCity", op.profile.studioOrCity)
                    .put("bio", op.profile.bio)
                    .put("craftSpecialty", op.profile.craftSpecialty)
                    .put("avatarUrl", CloudUrlPolicy.sanitizeForCloud(op.profile.avatarUrl) ?: "")
                    .put("isOnboarded", op.profile.isOnboarded)
                    .put("yearsOfExperience", op.profile.yearsOfExperience)
                    .put("shippingAddress", op.profile.shippingAddress)
                    .put("city", op.profile.city)
                    .put("state", op.profile.state)
                    .put("pinCode", op.profile.pinCode)

                is PendingSyncOperation.UploadAvatar -> JSONObject()
                    .put("type", "UPLOAD_AVATAR")
                    .put("id", op.id)
                    .put("userId", op.userId)
                    .put("localFilePath", op.localFilePath)
                    .put("createdAtMs", op.createdAtMs)
                    .put("lastError", op.lastError ?: "")

                is PendingSyncOperation.UpsertProduct -> JSONObject()
                    .put("type", "UPSERT_PRODUCT")
                    .put("id", op.id)
                    .put("productId", op.productId)
                    .put("sellerId", op.product.sellerId)
                    .put("sellerName", op.product.sellerName)
                    .put("sellerLocation", op.product.sellerLocation)
                    .put("title", op.product.title)
                    .put("category", op.product.category.name)
                    .put("description", op.product.description)
                    .put("priceInr", op.product.priceInr)
                    .put("availableQuantity", op.product.availableQuantity)
                    .put("tags", JSONArray(op.product.tags))
                    .put("status", op.product.status.name)
                    .put("localImageUri", op.product.localImageUri ?: "")
                    .put("enhancedImageUrl", op.product.enhancedImageUrl ?: "")
                    .put("isFeatured", op.product.isFeatured)
                    .put("isRecommended", op.product.isRecommended)
                    .put("createdWithAi", op.product.createdWithAi)
                    .put("enhancementApplied", op.product.enhancementApplied.name)
                    .put("materialsNote", op.product.materialsNote)
                    .put("additionalImageUris", JSONArray(op.product.additionalImageUris))
                    .put("localPrimaryImagePath", op.localPrimaryImagePath ?: "")
                    .put("localEnhancedImagePath", op.localEnhancedImagePath ?: "")
                    .put("primaryRotationDeg", op.primaryRotationDeg)
                    .put("uploadedPrimaryImageUrl", op.uploadedPrimaryImageUrl ?: "")
                    .put("uploadedEnhancedImageUrl", op.uploadedEnhancedImageUrl ?: "")
                    .put("createdAtMs", op.createdAtMs)
                    .put("lastError", op.lastError ?: "")

                is PendingSyncOperation.CreateOrder -> JSONObject()
                    .put("type", "CREATE_ORDER")
                    .put("id", op.id)
                    .put("orderId", op.orderId)
                    .put("productId", op.order.productId)
                    .put("productTitle", op.order.productTitle)
                    .put("productImageResId", op.order.productImageResId ?: 0)
                    .put("productImageUri", op.order.productImageUri ?: "")
                    .put("buyerId", op.order.buyerId)
                    .put("buyerName", op.order.buyerName)
                    .put("sellerId", op.order.sellerId)
                    .put("sellerName", op.order.sellerName)
                    .put("quantity", op.order.quantity)
                    .put("unitPriceInr", op.order.unitPriceInr)
                    .put("totalPriceInr", op.order.totalPriceInr)
                    .put("shippingAddress", op.order.shippingAddress)
                    .put("buyerNote", op.order.buyerNote)
                    .put("trackingNote", op.order.trackingNote)
                    .put("status", op.order.status.name)
                    .put("createdAtLabel", op.order.createdAtLabel)
                    .put("updatedAtLabel", op.order.updatedAtLabel)
                    .put("conversationId", op.order.conversationId ?: "")
                    .put("hasReview", op.order.hasReview)
                    .put("orderReference", op.order.orderReference)
                    .put("subtotalInr", op.order.subtotalInr)
                    .put("shippingInr", op.order.shippingInr)
                    .put("grandTotalInr", op.order.grandTotalInr)
                    .put("buyerPhone", op.order.buyerPhone)
                    .put("sellerPhone", op.order.sellerPhone)
                    .put("createdAtMs", op.createdAtMs)
                    .put("lastError", op.lastError ?: "")

                is PendingSyncOperation.UpdateOrderStatus -> JSONObject()
                    .put("type", "UPDATE_ORDER_STATUS")
                    .put("id", op.id)
                    .put("orderId", op.orderId)
                    .put("actorUserId", op.actorUserId)
                    .put("status", op.status.name)
                    .put("trackingNote", op.trackingNote)
                    .put("createdAtMs", op.createdAtMs)
                    .put("lastError", op.lastError ?: "")
            }
            arr.put(obj)
        }
        prefs.edit().putString(KEY_PENDING_SYNC_QUEUE, arr.toString()).apply()
    }

    fun loadPendingSyncQueue(): List<PendingSyncOperation> {
        val raw = prefs.getString(KEY_PENDING_SYNC_QUEUE, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis())
                    val lastError = obj.optString("lastError").takeIf { it.isNotBlank() }
                    when (obj.optString("type")) {
                        "UPSERT_PROFILE" -> {
                            val role = runCatching { UserRole.valueOf(obj.optString("role")) }
                                .getOrDefault(UserRole.BUYER)
                            add(
                                PendingSyncOperation.UpsertProfile(
                                    id = id,
                                    userId = obj.optString("userId"),
                                    profile = UserProfile(
                                        id = obj.optString("userId"),
                                        fullName = obj.optString("fullName"),
                                        phoneNumber = obj.optString("phoneNumber"),
                                        email = obj.optString("email"),
                                        role = role,
                                        studioOrCity = obj.optString("studioOrCity"),
                                        bio = obj.optString("bio"),
                                        craftSpecialty = obj.optString("craftSpecialty"),
                                        avatarUrl = CloudUrlPolicy.sanitizeForCloud(obj.optString("avatarUrl")),
                                        isOnboarded = obj.optBoolean("isOnboarded", true),
                                        authMethod = AuthMethod.GOOGLE,
                                        yearsOfExperience = obj.optInt("yearsOfExperience", 0),
                                        shippingAddress = obj.optString("shippingAddress"),
                                        city = obj.optString("city"),
                                        state = obj.optString("state"),
                                        pinCode = obj.optString("pinCode")
                                    ),
                                    createdAtMs = createdAtMs,
                                    lastError = lastError
                                )
                            )
                        }
                        "UPLOAD_AVATAR" -> {
                            val path = obj.optString("localFilePath")
                            if (path.isNotBlank()) {
                                add(
                                    PendingSyncOperation.UploadAvatar(
                                        id = id,
                                        userId = obj.optString("userId"),
                                        localFilePath = path,
                                        createdAtMs = createdAtMs,
                                        lastError = lastError
                                    )
                                )
                            }
                        }
                        "UPSERT_PRODUCT" -> {
                            val productId = obj.optString("productId", id)
                            val category = runCatching { CraftCategory.valueOf(obj.optString("category")) }
                                .getOrDefault(CraftCategory.POTTERY)
                            val status = runCatching { ProductStatus.valueOf(obj.optString("status")) }
                                .getOrDefault(ProductStatus.PUBLISHED)
                            val preset = runCatching { ImageEnhancementPreset.valueOf(obj.optString("enhancementApplied")) }
                                .getOrDefault(ImageEnhancementPreset.ORIGINAL)
                            add(
                                PendingSyncOperation.UpsertProduct(
                                    id = id,
                                    productId = productId,
                                    product = Product(
                                        id = productId,
                                        sellerId = obj.optString("sellerId"),
                                        sellerName = obj.optString("sellerName"),
                                        sellerLocation = obj.optString("sellerLocation"),
                                        title = obj.optString("title"),
                                        category = category,
                                        description = obj.optString("description"),
                                        priceInr = obj.optDouble("priceInr", 0.0),
                                        availableQuantity = obj.optInt("availableQuantity", 0),
                                        tags = obj.optJSONArray("tags")?.toStringList().orEmpty(),
                                        status = status,
                                        imageResId = null,
                                        localImageUri = obj.optString("localImageUri").takeIf { it.isNotBlank() },
                                        enhancedImageUrl = obj.optString("enhancedImageUrl").takeIf { it.isNotBlank() },
                                        isFeatured = obj.optBoolean("isFeatured", false),
                                        isRecommended = obj.optBoolean("isRecommended", false),
                                        createdWithAi = obj.optBoolean("createdWithAi", false),
                                        enhancementApplied = preset,
                                        materialsNote = obj.optString("materialsNote"),
                                        additionalImageUris = obj.optJSONArray("additionalImageUris")?.toStringList().orEmpty()
                                    ),
                                    localPrimaryImagePath = obj.optString("localPrimaryImagePath").takeIf { it.isNotBlank() },
                                    localEnhancedImagePath = obj.optString("localEnhancedImagePath").takeIf { it.isNotBlank() },
                                    primaryRotationDeg = obj.optInt("primaryRotationDeg", 0),
                                    uploadedPrimaryImageUrl = CloudUrlPolicy.sanitizeForCloud(
                                        obj.optString("uploadedPrimaryImageUrl")
                                    ),
                                    uploadedEnhancedImageUrl = CloudUrlPolicy.sanitizeForCloud(
                                        obj.optString("uploadedEnhancedImageUrl")
                                    ),
                                    createdAtMs = createdAtMs,
                                    lastError = lastError
                                )
                            )
                        }
                        "CREATE_ORDER" -> {
                            val orderId = obj.optString("orderId").takeIf { it.isNotBlank() } ?: continue
                            val qty = obj.optInt("quantity", 1).coerceAtLeast(1)
                            val unitPrice = obj.optDouble("unitPriceInr", 0.0)
                            val legacyTotal = obj.optDouble("totalPriceInr", unitPrice * qty)
                            val subtotal = obj.optDouble("subtotalInr", unitPrice * qty)
                            val shipping = obj.optDouble("shippingInr", com.example.domain.model.FLAT_SHIPPING_INR)
                            val grandTotal = obj.optDouble("grandTotalInr", legacyTotal)
                            val resId = obj.optInt("productImageResId", 0)
                            add(
                                PendingSyncOperation.CreateOrder(
                                    id = id,
                                    orderId = orderId,
                                    order = OrderRequest(
                                        id = orderId,
                                        productId = obj.optString("productId"),
                                        productTitle = obj.optString("productTitle"),
                                        productImageResId = resId.takeIf { it != 0 },
                                        productImageUri = obj.optString("productImageUri").takeIf { it.isNotBlank() },
                                        buyerId = obj.optString("buyerId"),
                                        buyerName = obj.optString("buyerName"),
                                        sellerId = obj.optString("sellerId"),
                                        sellerName = obj.optString("sellerName"),
                                        quantity = qty,
                                        unitPriceInr = unitPrice,
                                        totalPriceInr = grandTotal,
                                        shippingAddress = obj.optString("shippingAddress"),
                                        buyerNote = obj.optString("buyerNote"),
                                        trackingNote = obj.optString("trackingNote"),
                                        status = runCatching { OrderStatus.valueOf(obj.optString("status")) }
                                            .getOrDefault(OrderStatus.REQUESTED),
                                        createdAtLabel = obj.optString("createdAtLabel", "Just now"),
                                        updatedAtLabel = obj.optString("updatedAtLabel", "Just now"),
                                        conversationId = obj.optString("conversationId").takeIf { it.isNotBlank() },
                                        hasReview = obj.optBoolean("hasReview", false),
                                        orderReference = obj.optString("orderReference"),
                                        subtotalInr = subtotal,
                                        shippingInr = shipping,
                                        grandTotalInr = grandTotal,
                                        buyerPhone = obj.optString("buyerPhone"),
                                        sellerPhone = obj.optString("sellerPhone")
                                    ),
                                    createdAtMs = createdAtMs,
                                    lastError = lastError
                                )
                            )
                        }
                        "UPDATE_ORDER_STATUS" -> {
                            val orderId = obj.optString("orderId").takeIf { it.isNotBlank() } ?: continue
                            val status = runCatching { OrderStatus.valueOf(obj.optString("status")) }
                                .getOrDefault(OrderStatus.REQUESTED)
                            add(
                                PendingSyncOperation.UpdateOrderStatus(
                                    id = id,
                                    orderId = orderId,
                                    actorUserId = obj.optString("actorUserId"),
                                    status = status,
                                    trackingNote = obj.optString("trackingNote"),
                                    createdAtMs = createdAtMs,
                                    lastError = lastError
                                )
                            )
                        }
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun JSONArray.toStringList(): List<String> = buildList {
        for (i in 0 until length()) {
            val v = optString(i)
            if (v.isNotBlank()) add(v)
        }
    }

    companion object {
        private const val PREFS_NAME = "kalakruti_marketplace_backup"
        private const val KEY_DRAFT_BACKUP = "pending_product_draft"
        private const val KEY_ORDERS = "order_requests"
        private const val KEY_REVIEWS = "product_reviews"
        private const val KEY_PRODUCT_GALLERY = "product_gallery_uris"
        private const val KEY_PENDING_SYNC_QUEUE = "pending_sync_queue_v1"
        private const val KEY_CHAT_MESSAGES = "local_chat_messages_v1"
        private const val KEY_PENDING_AVATARS = "pending_avatar_paths_v1"
        private const val KEY_PROFILE_AVATARS = "cached_profile_avatars_v1"
        private const val KEY_AI_CONVERSATIONS = "kalakruti_ai_conversations_v1"
        private const val KEY_AI_MESSAGES = "kalakruti_ai_messages_v1"
        private const val KEY_READ_NOTIFICATION_IDS = "read_notification_ids_v1"
    }
}
