package com.example.data.repository

import android.graphics.Bitmap
import com.example.domain.model.AiChatMessage
import com.example.domain.model.AiConversation
import com.example.domain.model.AppNotification
import com.example.domain.model.CraftCategory
import com.example.domain.model.OrderRequest
import com.example.domain.model.OrderStatus
import com.example.domain.model.Product
import com.example.domain.model.ProductReview
import com.example.domain.model.UserProfile

data class CategoryRecord(
    val category: CraftCategory,
    val displayName: String,
    val regionHint: String,
    val description: String,
    val sortOrder: Int = 0
)

/** Table repository for `public.profiles`. */
interface ProfileRepository {
    suspend fun getProfile(userId: String): DataResult<UserProfile?>
    suspend fun getProfilesByIds(userIds: List<String>): DataResult<List<UserProfile>>
    /** On-demand single-seller lookup triggered exclusively when a buyer initiates Order Now. */
    suspend fun getSellerWhatsAppNumber(sellerId: String): DataResult<String?>
    suspend fun upsertProfile(profile: UserProfile): DataResult<UserProfile>
    suspend fun deleteProfile(userId: String): DataResult<Unit>
}

/** Table repository for `public.categories`. */
interface CategoryRepository {
    suspend fun getCategories(): DataResult<List<CategoryRecord>>
}

/** Table repository for `public.products` and `public.saved_products`. */
interface ProductRepository {
    suspend fun getAllProducts(): DataResult<List<Product>>
    suspend fun getProductsBySeller(sellerId: String): DataResult<List<Product>>
    suspend fun getProductsByCategory(category: CraftCategory): DataResult<List<Product>>
    suspend fun upsertProduct(product: Product): DataResult<Product>
    suspend fun deleteProduct(productId: String): DataResult<Unit>
    suspend fun getSavedProductIds(buyerId: String): DataResult<Set<String>>
    suspend fun setProductSaved(buyerId: String, productId: String, save: Boolean): DataResult<Unit>
}

/** Table repository for `public.orders`. */
interface OrderRepository {
    suspend fun getOrders(): DataResult<List<OrderRequest>>
    suspend fun getOrdersForUser(userId: String?): DataResult<List<OrderRequest>> = getOrders()
    suspend fun createOrder(order: OrderRequest): DataResult<OrderRequest>
    suspend fun updateOrderStatus(orderId: String, status: OrderStatus, trackingNote: String): DataResult<OrderRequest?>
    suspend fun markOrderReviewed(orderId: String): DataResult<Unit>
}

/** Table repository for `public.ai_conversations` and `public.ai_messages` (SELLER only). */
interface AiAssistantRepository {
    suspend fun getOrCreateConversation(userId: String): DataResult<AiConversation>
    suspend fun getMessages(conversationId: String): DataResult<List<AiChatMessage>>
    suspend fun saveMessage(message: AiChatMessage): DataResult<AiChatMessage>
    suspend fun updateConversationPreview(conversationId: String, lastMessage: String): DataResult<Unit>
    suspend fun clearConversation(conversationId: String, userId: String): DataResult<Unit>
}

/** Table repository for `public.notifications`. */
interface NotificationRepository {
    suspend fun getNotifications(userId: String): DataResult<List<AppNotification>>
    suspend fun markAsRead(notificationId: String): DataResult<Unit>
}

/** Table repository for `public.product_reviews`. */
interface ReviewRepository {
    suspend fun getReviews(): DataResult<List<ProductReview>>
    suspend fun upsertReview(review: ProductReview): DataResult<ProductReview>
    suspend fun deleteReview(reviewId: String): DataResult<Unit>
}

/** Bucket repository for Supabase Storage (`product-images`, `profile-images`, `enhanced-images`). */
interface MediaStorageRepository {
    suspend fun uploadProductImage(
        accessToken: String,
        userId: String,
        productId: String,
        bitmap: Bitmap
    ): DataResult<String>

    suspend fun uploadProductGalleryImage(
        accessToken: String,
        userId: String,
        productId: String,
        imageKey: String,
        bitmap: Bitmap
    ): DataResult<String>

    suspend fun uploadProfileImage(
        accessToken: String,
        userId: String,
        bitmap: Bitmap
    ): DataResult<String>

    suspend fun uploadEnhancedImage(
        accessToken: String,
        userId: String,
        productId: String,
        bitmap: Bitmap
    ): DataResult<String>

    suspend fun uploadChatImage(
        accessToken: String,
        userId: String,
        messageId: String,
        bytes: ByteArray,
        mimeType: String
    ): DataResult<String>

    suspend fun deleteProductImage(
        accessToken: String,
        userId: String,
        productId: String
    ): DataResult<Unit>

    suspend fun deleteEnhancedImage(
        accessToken: String,
        userId: String,
        productId: String
    ): DataResult<Unit>

    suspend fun deleteProfileImage(
        accessToken: String,
        userId: String
    ): DataResult<Unit>
}
