package com.example.data.repository

import com.example.domain.model.OrderRequest
import com.example.domain.model.OrderStatus
import com.example.domain.model.Product
import com.example.domain.model.UserProfile

/**
 * Shared helpers for distinguishing permanent cloud URLs from temporary local/ephemeral URIs.
 */
object CloudUrlPolicy {
    fun isPermanentCloudUrl(url: String?): Boolean {
        val clean = url?.trim()?.takeIf { it.isNotBlank() } ?: return false
        return clean.startsWith("https://", ignoreCase = true) ||
            clean.startsWith("http://", ignoreCase = true)
    }

    fun isEphemeralLocalUrl(url: String?): Boolean {
        val clean = url?.trim()?.takeIf { it.isNotBlank() } ?: return false
        return clean.startsWith("blob:", ignoreCase = true) ||
            clean.startsWith("data:", ignoreCase = true) ||
            clean.startsWith("content:", ignoreCase = true) ||
            clean.startsWith("file:", ignoreCase = true)
    }

    /** Returns the URL only if it is a permanent http(s) URL suitable for cloud database storage. */
    fun sanitizeForCloud(url: String?): String? =
        url?.trim()?.takeIf { isPermanentCloudUrl(it) }
}

/**
 * Durable retry queue item persisted in [LocalMarketplaceStore] until a confirmed 2xx cloud sync response.
 */
sealed interface PendingSyncOperation {
    val id: String
    val createdAtMs: Long
    val lastError: String?

    data class UpsertProfile(
        override val id: String,
        val userId: String,
        val profile: UserProfile,
        override val createdAtMs: Long = System.currentTimeMillis(),
        override val lastError: String? = null
    ) : PendingSyncOperation

    data class UploadAvatar(
        override val id: String,
        val userId: String,
        val localFilePath: String,
        override val createdAtMs: Long = System.currentTimeMillis(),
        override val lastError: String? = null
    ) : PendingSyncOperation

    data class UpsertProduct(
        override val id: String,
        val productId: String,
        val product: Product,
        val localPrimaryImagePath: String? = null,
        val localEnhancedImagePath: String? = null,
        val primaryRotationDeg: Int = 0,
        val uploadedPrimaryImageUrl: String? = null,
        val uploadedEnhancedImageUrl: String? = null,
        override val createdAtMs: Long = System.currentTimeMillis(),
        override val lastError: String? = null
    ) : PendingSyncOperation

    data class CreateOrder(
        override val id: String,
        val orderId: String,
        val order: OrderRequest,
        override val createdAtMs: Long = System.currentTimeMillis(),
        override val lastError: String? = null
    ) : PendingSyncOperation

    data class UpdateOrderStatus(
        override val id: String,
        val orderId: String,
        val actorUserId: String,
        val status: OrderStatus,
        val trackingNote: String,
        override val createdAtMs: Long = System.currentTimeMillis(),
        override val lastError: String? = null
    ) : PendingSyncOperation
}
