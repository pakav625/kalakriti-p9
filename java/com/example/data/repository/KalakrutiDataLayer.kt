package com.example.data.repository

import android.graphics.Bitmap
import com.example.data.supabase.SessionTokenProvider
import com.example.data.supabase.SupabaseConfig
import com.example.data.supabase.SupabaseRestClient
import com.example.data.supabase.repositories.SupabaseAiAssistantRepository
import com.example.data.supabase.repositories.SupabaseCategoryRepository
import com.example.data.supabase.repositories.SupabaseNotificationRepository
import com.example.data.supabase.repositories.SupabaseOrderRepository
import com.example.data.supabase.repositories.SupabaseProductRepository
import com.example.data.supabase.repositories.SupabaseProfileRepository
import com.example.data.supabase.repositories.SupabaseReviewRepository
import com.example.data.supabase.repositories.SupabaseStorageRepositoryImpl
import com.example.domain.model.AiChatMessage
import com.example.domain.model.AiConversation
import com.example.domain.model.AppNotification
import com.example.domain.model.CraftCategory
import com.example.domain.model.OrderRequest
import com.example.domain.model.OrderStatus
import com.example.domain.model.Product
import com.example.domain.model.ProductReview
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import java.util.UUID

/**
 * Single centralized entry point for every Kalakruti repository.
 * ViewModels depend only on this interface — never on raw HTTP clients or demo caches.
 */
interface KalakrutiDataLayer {
    val isRemoteBackendActive: Boolean
    val profiles: ProfileRepository
    val categories: CategoryRepository
    val products: ProductRepository
    val orders: OrderRepository
    val reviews: ReviewRepository
    val aiAssistant: AiAssistantRepository
    val notifications: NotificationRepository
    val storage: MediaStorageRepository

    fun resetLocalPreviewIfApplicable() {}
    fun resetAuthConfigHint() {}
    val hasKnownJwtKeyMismatch: Boolean get() = false
    val hasKnownMissingSchema: Boolean get() = false
}

/**
 * Live Supabase-backed data layer connecting all PostgreSQL table repositories
 * through a shared [SupabaseRestClient] forwarding Firebase Auth ID tokens.
 */
class SupabaseKalakrutiDataLayer(
    tokenProvider: SessionTokenProvider
) : KalakrutiDataLayer {
    private val restClient = SupabaseRestClient(tokenProvider)

    override val isRemoteBackendActive: Boolean = true
    override val profiles: ProfileRepository = SupabaseProfileRepository(restClient)
    override val categories: CategoryRepository = SupabaseCategoryRepository(restClient)
    override val products: ProductRepository = SupabaseProductRepository(restClient)
    override val orders: OrderRepository = SupabaseOrderRepository(restClient)
    override val reviews: ReviewRepository = SupabaseReviewRepository(restClient)
    override val aiAssistant: AiAssistantRepository = SupabaseAiAssistantRepository(restClient)
    override val notifications: NotificationRepository = SupabaseNotificationRepository(restClient)
    override val storage: MediaStorageRepository = SupabaseStorageRepositoryImpl()

    override val hasKnownJwtKeyMismatch: Boolean
        get() = restClient.knownJwtKeyMismatch

    override val hasKnownMissingSchema: Boolean
        get() = restClient.knownMissingSchema

    override fun resetAuthConfigHint() {
        restClient.resetJwtKeyMismatchHint()
        (profiles as? SupabaseProfileRepository)?.resetRpcAvailability()
        (products as? SupabaseProductRepository)?.resetSchemaAvailability()
        (aiAssistant as? SupabaseAiAssistantRepository)?.resetSchemaAvailability()
        (orders as? SupabaseOrderRepository)?.resetSchemaAvailability()
        (reviews as? SupabaseReviewRepository)?.resetSchemaAvailability()
    }
}

/**
 * Local preview data layer used strictly when `SUPABASE_URL` or
 * `SUPABASE_PUBLISHABLE_KEY` are not yet configured in Secrets.
 */
class LocalPreviewDataLayer(
    private val demo: DemoKalakrutiRepository = DemoKalakrutiRepository()
) : KalakrutiDataLayer {
    private var localProfile: UserProfile? = null
    private val localOrders = mutableListOf<OrderRequest>()
    private val localReviews = mutableListOf<ProductReview>()
    private val localNotifications = mutableListOf<AppNotification>()
    private val localAiConversations = mutableMapOf<String, AiConversation>()
    private val localAiMessages = mutableMapOf<String, MutableList<AiChatMessage>>()

    override val isRemoteBackendActive: Boolean = false

    override val profiles: ProfileRepository = object : ProfileRepository {
        override suspend fun getProfile(userId: String): DataResult<UserProfile?> =
            DataResult.Success(localProfile?.takeIf { it.id == userId })

        override suspend fun getProfilesByIds(userIds: List<String>): DataResult<List<UserProfile>> =
            DataResult.Success(listOfNotNull(localProfile?.takeIf { it.id in userIds }))

        override suspend fun getSellerWhatsAppNumber(sellerId: String): DataResult<String?> =
            DataResult.Success(
                localProfile
                    ?.takeIf { it.id == sellerId && it.role == UserRole.SELLER }
                    ?.phoneNumber
                    ?.takeIf { it.isNotBlank() }
            )

        override suspend fun upsertProfile(profile: UserProfile): DataResult<UserProfile> {
            localProfile = profile
            return DataResult.Success(profile)
        }

        override suspend fun deleteProfile(userId: String): DataResult<Unit> {
            if (localProfile?.id == userId) localProfile = null
            return DataResult.Success(Unit)
        }
    }

    override val categories: CategoryRepository = object : CategoryRepository {
        override suspend fun getCategories(): DataResult<List<CategoryRecord>> =
            DataResult.Success(
                CraftCategory.entries.mapIndexed { idx, cat ->
                    CategoryRecord(
                        category = cat,
                        displayName = cat.displayName,
                        regionHint = cat.regionHint,
                        description = cat.description,
                        sortOrder = idx + 1
                    )
                }
            )
    }

    override val products: ProductRepository = object : ProductRepository {
        override suspend fun getAllProducts(): DataResult<List<Product>> =
            DataResult.Success(demo.products.value)

        override suspend fun getProductsBySeller(sellerId: String): DataResult<List<Product>> =
            DataResult.Success(demo.products.value.filter { it.sellerId == sellerId })

        override suspend fun getProductsByCategory(category: CraftCategory): DataResult<List<Product>> =
            DataResult.Success(demo.products.value.filter { it.category == category })

        override suspend fun upsertProduct(product: Product): DataResult<Product> {
            demo.upsertProduct(product)
            return DataResult.Success(product)
        }

        override suspend fun deleteProduct(productId: String): DataResult<Unit> {
            demo.deleteProduct(productId)
            return DataResult.Success(Unit)
        }

        override suspend fun getSavedProductIds(buyerId: String): DataResult<Set<String>> =
            DataResult.Success(demo.savedProductIds.value)

        override suspend fun setProductSaved(
            buyerId: String,
            productId: String,
            save: Boolean
        ): DataResult<Unit> {
            val currentlySaved = productId in demo.savedProductIds.value
            if (currentlySaved != save) demo.toggleSavedProduct(productId)
            return DataResult.Success(Unit)
        }
    }

    override val orders: OrderRepository = object : OrderRepository {
        override suspend fun getOrders(): DataResult<List<OrderRequest>> =
            DataResult.Success(localOrders.toList())

        override suspend fun createOrder(order: OrderRequest): DataResult<OrderRequest> {
            localOrders.add(0, order)
            return DataResult.Success(order)
        }

        override suspend fun updateOrderStatus(
            orderId: String,
            status: OrderStatus,
            trackingNote: String
        ): DataResult<OrderRequest?> {
            val idx = localOrders.indexOfFirst { it.id == orderId }
            if (idx == -1) return DataResult.Success(null)
            val updated = localOrders[idx].copy(
                status = status,
                trackingNote = trackingNote.trim(),
                updatedAtLabel = "Just now"
            )
            localOrders[idx] = updated
            return DataResult.Success(updated)
        }

        override suspend fun markOrderReviewed(orderId: String): DataResult<Unit> {
            val idx = localOrders.indexOfFirst { it.id == orderId }
            if (idx != -1) {
                localOrders[idx] = localOrders[idx].copy(hasReview = true)
            }
            return DataResult.Success(Unit)
        }
    }

    override val reviews: ReviewRepository = object : ReviewRepository {
        override suspend fun getReviews(): DataResult<List<ProductReview>> =
            DataResult.Success(localReviews.toList())

        override suspend fun upsertReview(review: ProductReview): DataResult<ProductReview> {
            localReviews.removeAll { it.productId == review.productId && it.reviewerId == review.reviewerId }
            localReviews.add(0, review)
            return DataResult.Success(review)
        }

        override suspend fun deleteReview(reviewId: String): DataResult<Unit> {
            localReviews.removeAll { it.id == reviewId }
            return DataResult.Success(Unit)
        }
    }

    override val aiAssistant: AiAssistantRepository = object : AiAssistantRepository {
        private fun checkSellerAccess(userId: String): DataError.Forbidden? {
            val active = localProfile
            if (active != null && (active.id != userId || active.role != UserRole.SELLER)) {
                return DataError.Forbidden("Kalakriti AI is restricted to seller/artist accounts.")
            }
            return null
        }

        override suspend fun getOrCreateConversation(userId: String): DataResult<AiConversation> {
            checkSellerAccess(userId)?.let { return DataResult.Error(it) }
            val existing = localAiConversations[userId]
            if (existing != null) return DataResult.Success(existing)
            val created = AiConversation(
                id = UUID.randomUUID().toString(),
                userId = userId,
                title = "Kalakriti AI",
                lastMessage = "",
                lastTimestamp = "Just now"
            )
            localAiConversations[userId] = created
            return DataResult.Success(created)
        }

        override suspend fun getMessages(conversationId: String): DataResult<List<AiChatMessage>> {
            val active = localProfile
            if (active != null && active.role != UserRole.SELLER) {
                return DataResult.Error(DataError.Forbidden("Kalakriti AI is restricted to seller/artist accounts."))
            }
            return DataResult.Success(localAiMessages[conversationId].orEmpty().toList())
        }

        override suspend fun saveMessage(message: AiChatMessage): DataResult<AiChatMessage> {
            checkSellerAccess(message.userId)?.let { return DataResult.Error(it) }
            localAiMessages.getOrPut(message.conversationId) { mutableListOf() }.add(message)
            return DataResult.Success(message)
        }

        override suspend fun updateConversationPreview(
            conversationId: String,
            lastMessage: String
        ): DataResult<Unit> {
            val key = localAiConversations.entries.firstOrNull { it.value.id == conversationId }?.key
            if (key != null) {
                val curr = localAiConversations[key]!!
                localAiConversations[key] = curr.copy(
                    lastMessage = lastMessage.take(180),
                    lastTimestamp = "Just now"
                )
            }
            return DataResult.Success(Unit)
        }

        override suspend fun clearConversation(
            conversationId: String,
            userId: String
        ): DataResult<Unit> {
            checkSellerAccess(userId)?.let { return DataResult.Error(it) }
            localAiMessages.remove(conversationId)
            localAiConversations[userId]?.let {
                localAiConversations[userId] = it.copy(lastMessage = "", lastTimestamp = "Just now")
            }
            return DataResult.Success(Unit)
        }
    }

    override val notifications: NotificationRepository = object : NotificationRepository {
        override suspend fun getNotifications(userId: String): DataResult<List<AppNotification>> =
            DataResult.Success(localNotifications.filter { it.userId == userId })

        override suspend fun markAsRead(notificationId: String): DataResult<Unit> {
            val idx = localNotifications.indexOfFirst { it.id == notificationId }
            if (idx != -1) {
                localNotifications[idx] = localNotifications[idx].copy(isRead = true)
            }
            return DataResult.Success(Unit)
        }
    }

    override val storage: MediaStorageRepository = object : MediaStorageRepository {
        override suspend fun uploadProductImage(
            accessToken: String,
            userId: String,
            productId: String,
            bitmap: Bitmap
        ): DataResult<String> = DataResult.Success("")

        override suspend fun uploadProductGalleryImage(
            accessToken: String,
            userId: String,
            productId: String,
            imageKey: String,
            bitmap: Bitmap
        ): DataResult<String> = DataResult.Success("")

        override suspend fun uploadProfileImage(
            accessToken: String,
            userId: String,
            bitmap: Bitmap
        ): DataResult<String> = DataResult.Success("")

        override suspend fun uploadEnhancedImage(
            accessToken: String,
            userId: String,
            productId: String,
            bitmap: Bitmap
        ): DataResult<String> = DataResult.Success("")

        override suspend fun uploadChatImage(
            accessToken: String,
            userId: String,
            messageId: String,
            bytes: ByteArray,
            mimeType: String
        ): DataResult<String> = DataResult.Success("")

        override suspend fun deleteProductImage(
            accessToken: String,
            userId: String,
            productId: String
        ): DataResult<Unit> = DataResult.Success(Unit)

        override suspend fun deleteEnhancedImage(
            accessToken: String,
            userId: String,
            productId: String
        ): DataResult<Unit> = DataResult.Success(Unit)

        override suspend fun deleteProfileImage(
            accessToken: String,
            userId: String
        ): DataResult<Unit> = DataResult.Success(Unit)
    }

    override fun resetLocalPreviewIfApplicable() {
        demo.resetDemoData()
        localProfile = null
        localOrders.clear()
        localReviews.clear()
        localNotifications.clear()
        localAiConversations.clear()
        localAiMessages.clear()
    }
}

/** Single factory deciding whether the app talks to live Supabase or local preview repositories. */
object KalakrutiDataLayerFactory {
    fun create(tokenProvider: SessionTokenProvider): KalakrutiDataLayer =
        if (SupabaseConfig.isConfigured) {
            SupabaseKalakrutiDataLayer(tokenProvider)
        } else {
            LocalPreviewDataLayer()
        }
}
