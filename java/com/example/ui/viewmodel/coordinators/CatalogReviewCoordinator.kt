package com.example.ui.viewmodel.coordinators

import com.example.data.repository.CloudUrlPolicy
import com.example.domain.model.Product
import com.example.domain.model.ProductReview

/**
 * Pure coordinator handling product gallery resolution, review validation, deduplication,
 * and rating enrichment across remote Supabase rows and on-device fallbacks.
 */
object CatalogReviewCoordinator {

    const val MIN_REVIEW_COMMENT_LENGTH = 4

    fun validateReviewComment(comment: String): String? {
        val trimmed = comment.trim()
        return if (trimmed.length < MIN_REVIEW_COMMENT_LENGTH) {
            "Please share at least a short note about the craft."
        } else {
            null
        }
    }

    /**
     * Merges remote and local reviews, deduplicating by (productId, reviewerId) so each
     * buyer keeps a single latest review per product without duplicating entries on sync.
     */
    fun mergeReviews(
        local: List<ProductReview>,
        remote: List<ProductReview>
    ): List<ProductReview> {
        val merged = linkedMapOf<Pair<String, String>, ProductReview>()
        // Remote entries win when both exist; preserve local avatar enrichment if remote omits it.
        remote.forEach { r ->
            val key = r.productId to r.reviewerId
            val matchingLocal = local.firstOrNull { it.productId == r.productId && it.reviewerId == r.reviewerId }
            merged[key] = r.copy(
                reviewerAvatarUrl = r.reviewerAvatarUrl ?: matchingLocal?.reviewerAvatarUrl,
                isVerifiedBuyer = r.isVerifiedBuyer || (matchingLocal?.isVerifiedBuyer == true)
            )
        }
        // Keep local reviews that haven't reached remote yet.
        local.forEach { l ->
            val key = l.productId to l.reviewerId
            if (key !in merged) {
                merged[key] = l
            }
        }
        return merged.values.toList()
    }

    /**
     * Resolves gallery URIs preferring synced cloud URLs when present on the product while
     * keeping local gallery backups for newly saved or offline listings.
     */
    fun resolveGalleryUris(
        product: Product,
        localGalleryMap: Map<String, List<String>>
    ): List<String> {
        val remoteCloud = product.additionalImageUris.filter { CloudUrlPolicy.isPermanentCloudUrl(it) }
        val localSaved = localGalleryMap[product.id].orEmpty()
        return when {
            remoteCloud.isNotEmpty() -> {
                val localOnlyPending = localSaved.filterNot { CloudUrlPolicy.isPermanentCloudUrl(it) }
                (remoteCloud + localOnlyPending).distinct()
            }
            localSaved.isNotEmpty() -> localSaved.distinct()
            else -> product.additionalImageUris.distinct()
        }
    }

    fun enrichProduct(
        product: Product,
        localGalleryMap: Map<String, List<String>>,
        allReviews: List<ProductReview>,
        resolvedSellerAvatarUrl: String?
    ): Product {
        val extraUris = resolveGalleryUris(product, localGalleryMap)
        val productReviews = allReviews.filter { it.productId == product.id }
        val avg = if (productReviews.isEmpty()) 0.0 else productReviews.map { it.rating }.average()
        return product.copy(
            additionalImageUris = extraUris,
            averageRating = avg,
            reviewCount = productReviews.size,
            sellerAvatarUrl = resolvedSellerAvatarUrl
        )
    }
}
