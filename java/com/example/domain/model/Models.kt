package com.example.domain.model

import android.graphics.Bitmap
import androidx.annotation.DrawableRes

enum class UserRole(val label: String, val subtitle: String) {
    SELLER("Artist / Seller", "Showcase handmade crafts & grow your studio"),
    BUYER("Buyer", "Discover & enquire about authentic Indian art")
}

enum class AuthMethod {
    GOOGLE
}

enum class ProductStatus(val label: String) {
    PUBLISHED("Published"),
    DRAFT("Draft"),
    OUT_OF_STOCK("Out of stock")
}

enum class EnquiryStatus(val label: String) {
    PENDING("Pending"),
    REPLIED("Replied"),
    CLOSED("Closed")
}

enum class CraftCategory(
    val displayName: String,
    val regionHint: String,
    val description: String
) {
    POTTERY(
        "Pottery & Ceramics",
        "Jaipur & Khurja",
        "Blue pottery, terracotta vessels & wheel-thrown stoneware"
    ),
    HANDLOOM(
        "Handloom & Textiles",
        "Varanasi & Kutch",
        "Banarasi silk, block-printed cotton & zari weaves"
    ),
    METALCRAFT(
        "Brass & Metalcraft",
        "Moradabad & Bastar",
        "Dhokra figurines, carved diyas & heirloom brassware"
    ),
    WOODCRAFT(
        "Woodcraft & Carving",
        "Saharanpur & Channapatna",
        "Inlaid boxes, turned toys & sacred relief panels"
    ),
    PAINTING(
        "Folk Paintings",
        "Madhubani & Warli",
        "Natural-pigment canvas art & heritage scrolls"
    ),
    JEWELLERY(
        "Artisan Jewellery",
        "Jaipur & Bidar",
        "Meenakari enamel, silver filigree & beadwork"
    );

    companion object {
        fun fromLabel(raw: String): CraftCategory {
            val normalized = raw.lowercase()
            return entries.firstOrNull {
                it.displayName.lowercase() == normalized ||
                    normalized.contains(it.name.lowercase()) ||
                    normalized.contains(it.displayName.lowercase().substringBefore(" "))
            } ?: POTTERY
        }
    }
}

enum class ImageEnhancementPreset(val label: String, val subtitle: String) {
    ORIGINAL("Original", "No adjustments"),
    STUDIO_LIGHT("Studio Light", "Balanced key light"),
    WARM_HERITAGE("Warm Tone", "Gallery warmth"),
    CRISP_CLARITY("Crisp Detail", "Enhanced texture"),
    IVORY_LIFT("Bright Backdrop", "Clean ivory lift"),
    GALLERY_MATTE("Matte Backdrop", "Soft studio halo"),
    SOFT_DIFFUSED("Window Daylight", "Natural soft shadow")
}

enum class OrderStatus(val label: String, val stepIndex: Int) {
    REQUESTED("Requested", 0),
    CONFIRMED("Confirmed", 1),
    PACKED("Packed", 2),
    SHIPPED("Shipped", 3),
    DELIVERED("Delivered", 4),
    CANCELLED("Cancelled", -1)
}

enum class ProductSortOption(val label: String) {
    FEATURED("Featured"),
    PRICE_LOW_HIGH("Price: Low to High"),
    PRICE_HIGH_LOW("Price: High to Low"),
    TOP_RATED("Top Rated"),
    NEWEST("Newest")
}

data class RetryBannerState(
    val id: String,
    val message: String,
    val actionLabel: String = "Retry",
    val isWarning: Boolean = true,
    val isRetrying: Boolean = false,
    val errorCodeLabel: String? = null
)

/**
 * Mirrors planned Supabase `profiles` table schema.
 */
data class UserProfile(
    val id: String,
    val fullName: String,
    val phoneNumber: String,
    val email: String,
    val role: UserRole,
    val studioOrCity: String,
    val bio: String,
    val craftSpecialty: String = "",
    val avatarUrl: String? = null,
    val isOnboarded: Boolean = false,
    val authMethod: AuthMethod = AuthMethod.GOOGLE,
    val yearsOfExperience: Int = 0,
    val shippingAddress: String = "",
    val city: String = "",
    val state: String = "",
    val pinCode: String = ""
) {
    fun formattedShippingAddress(): String = listOf(
        shippingAddress.trim(),
        city.trim(),
        state.trim(),
        pinCode.trim()
    ).filter { it.isNotBlank() }.joinToString(", ")

    fun hasCompleteOnboarding(): Boolean = OnboardingValidation.isProfileComplete(this)
}

/**
 * Mirrors planned Supabase `products` table schema.
 */
data class Product(
    val id: String,
    val sellerId: String,
    val sellerName: String,
    val sellerLocation: String,
    val title: String,
    val category: CraftCategory,
    val description: String,
    val priceInr: Double,
    val availableQuantity: Int,
    val tags: List<String> = emptyList(),
    val status: ProductStatus = ProductStatus.PUBLISHED,
    @DrawableRes val imageResId: Int? = null,
    val localImageUri: String? = null,
    val enhancedImageUrl: String? = null,
    val createdAtLabel: String = "Just now",
    val isFeatured: Boolean = false,
    val isRecommended: Boolean = false,
    val createdWithAi: Boolean = false,
    val enhancementApplied: ImageEnhancementPreset = ImageEnhancementPreset.ORIGINAL,
    val materialsNote: String = "",
    val additionalImageUris: List<String> = emptyList(),
    val averageRating: Double = 0.0,
    val reviewCount: Int = 0,
    val sellerAvatarUrl: String? = null
)

/**
 * Optional buyer order request created directly from a craft listing or an enquiry.
 */
data class OrderRequest(
    val id: String,
    val productId: String,
    val productTitle: String,
    @DrawableRes val productImageResId: Int? = null,
    val productImageUri: String? = null,
    val buyerId: String,
    val buyerName: String,
    val sellerId: String,
    val sellerName: String,
    val quantity: Int,
    val unitPriceInr: Double,
    val totalPriceInr: Double,
    val shippingAddress: String,
    val buyerNote: String = "",
    val trackingNote: String = "",
    val status: OrderStatus = OrderStatus.REQUESTED,
    val createdAtLabel: String = "Just now",
    val updatedAtLabel: String = "Just now",
    val conversationId: String? = null,
    val hasReview: Boolean = false,
    val buyerAvatarUrl: String? = null,
    val sellerAvatarUrl: String? = null,
    val orderReference: String = "",
    val subtotalInr: Double = unitPriceInr * quantity.coerceAtLeast(1),
    val shippingInr: Double = FLAT_SHIPPING_INR,
    val grandTotalInr: Double = totalPriceInr.takeIf { it > 0.0 } ?: ((unitPriceInr * quantity.coerceAtLeast(1)) + FLAT_SHIPPING_INR),
    val buyerPhone: String = "",
    val sellerPhone: String = ""
) {
    val displayReference: String
        get() = orderReference.ifBlank { "KK-${id.takeLast(6).uppercase()}" }
}

/**
 * Verified buyer review and star rating for a handcrafted listing.
 */
data class ProductReview(
    val id: String,
    val productId: String,
    val reviewerId: String,
    val reviewerName: String,
    val rating: Int,
    val comment: String,
    val isVerifiedBuyer: Boolean = false,
    val createdAtLabel: String = "Just now",
    val reviewerAvatarUrl: String? = null
)

/**
 * Mirrors planned Supabase `enquiries` table schema.
 */
data class Enquiry(
    val id: String,
    val productId: String,
    val productTitle: String,
    @DrawableRes val productImageResId: Int?,
    val productImageUri: String?,
    val buyerId: String,
    val buyerName: String,
    val sellerId: String,
    val sellerName: String,
    val message: String,
    val requestedQuantity: Int,
    val status: EnquiryStatus,
    val createdAtLabel: String,
    val conversationId: String
)

/**
 * Mirrors planned Supabase `conversations` table schema.
 */
data class Conversation(
    val id: String,
    val buyerId: String,
    val buyerName: String,
    val sellerId: String,
    val sellerName: String,
    val sellerLocation: String,
    val productId: String?,
    val productTitle: String?,
    @DrawableRes val productImageResId: Int?,
    val productImageUri: String?,
    val lastMessage: String,
    val lastTimestamp: String,
    val unreadForBuyer: Boolean = false,
    val unreadForSeller: Boolean = false,
    val buyerAvatarUrl: String? = null,
    val sellerAvatarUrl: String? = null
)

/**
 * Mirrors planned Supabase `messages` table schema.
 */
data class ChatMessage(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val senderName: String,
    val body: String,
    val timestamp: String,
    val isFromCurrentRole: Boolean = false,
    val imageUri: String? = null,
    val imageMimeType: String? = null,
    val isUploading: Boolean = false,
    val uploadFailed: Boolean = false
)

/**
 * Mirrors Supabase `notifications` table schema.
 */
data class AppNotification(
    val id: String,
    val userId: String,
    val title: String,
    val body: String,
    val type: String = "GENERAL",
    val referenceId: String? = null,
    val isRead: Boolean = false,
    val createdAtLabel: String = "Just now"
)

enum class AiMessageRole {
    USER,
    ASSISTANT
}

/**
 * Mirrors Supabase `ai_conversations` table schema (strictly scoped to SELLER accounts).
 */
data class AiConversation(
    val id: String,
    val userId: String,
    val title: String = "Kalakriti AI",
    val lastMessage: String = "",
    val lastTimestamp: String = "Just now"
)

/**
 * Mirrors Supabase `ai_messages` table schema (strictly scoped to SELLER accounts).
 */
data class AiChatMessage(
    val id: String,
    val conversationId: String,
    val userId: String,
    val role: AiMessageRole,
    val content: String,
    val timestamp: String = "Just now",
    val imageUri: String? = null,
    val imageMimeType: String? = null,
    val isPending: Boolean = false,
    val sendFailed: Boolean = false
)

data class ActivityItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val timestamp: String
)

data class AiGeneratedListing(
    val productName: String,
    val category: CraftCategory,
    val description: String,
    val searchTags: List<String>,
    val suggestedPriceInr: Double? = null,
    val priceRangeMinInr: Double? = null,
    val priceRangeMaxInr: Double? = null,
    val pricingExplanation: String = ""
)

enum class CropAspectRatio(
    val label: String,
    val descriptor: String,
    val ratio: Float?
) {
    ORIGINAL("Original", "Original", null),
    SQUARE_1_1("1:1", "Square", 1f),
    LANDSCAPE_4_3("4:3", "Standard", 4f / 3f),
    LANDSCAPE_3_2("3:2", "Landscape", 3f / 2f),
    LANDSCAPE_16_9("16:9", "Landscape", 16f / 9f),
    PORTRAIT_3_4("3:4", "Portrait", 3f / 4f),
    PORTRAIT_2_3("2:3", "Portrait", 2f / 3f),
    PORTRAIT_9_16("9:16", "Portrait", 9f / 16f)
}

data class ImageCropState(
    val sourceUri: String = "",
    val fallbackResId: Int? = null,
    val aspectRatio: CropAspectRatio = CropAspectRatio.ORIGINAL,
    val rotationDegrees: Int = 0,
    val zoom: Float = 1f,
    val focusX: Float = 0.5f,
    val focusY: Float = 0.5f
)

data class ProductDraft(
    val editingProductId: String? = null,
    val title: String = "",
    val category: CraftCategory = CraftCategory.POTTERY,
    val description: String = "",
    val tags: List<String> = emptyList(),
    val priceText: String = "",
    val quantityText: String = "",
    val materialsNote: String = "",
    val localImageUri: String? = null,
    @DrawableRes val fallbackImageResId: Int? = null,
    val previewBitmap: Bitmap? = null,
    val enhancedBitmap: Bitmap? = null,
    val enhancementPreset: ImageEnhancementPreset = ImageEnhancementPreset.ORIGINAL,
    val createdWithAi: Boolean = false,
    val status: ProductStatus = ProductStatus.PUBLISHED,
    val additionalImageUris: List<String> = emptyList(),
    val primaryImageRotationDeg: Int = 0,
    val additionalImageRotations: Map<String, Int> = emptyMap(),
    val isEnhancingImage: Boolean = false,
    val primaryCropState: ImageCropState? = null,
    val additionalCropStates: Map<String, ImageCropState> = emptyMap(),
    val aiSuggestedPriceInr: Double? = null,
    val aiPriceRangeMinInr: Double? = null,
    val aiPriceRangeMaxInr: Double? = null,
    val aiPricingExplanation: String = ""
)
