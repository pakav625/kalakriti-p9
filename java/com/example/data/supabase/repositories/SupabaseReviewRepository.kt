package com.example.data.supabase.repositories

import com.example.data.repository.DataError
import com.example.data.repository.DataResult
import com.example.data.repository.ReviewRepository
import com.example.data.supabase.SupabaseRestClient
import com.example.data.supabase.repositories.SupabaseMappers.toProductReview
import com.example.data.supabase.repositories.SupabaseMappers.toProductReviewJson
import com.example.domain.model.ProductReview

private const val TABLE_PRODUCT_REVIEWS = "product_reviews"

/**
 * Supabase PostgreSQL repository for `public.product_reviews`.
 * Gracefully degrades to on-device persistence if the table has not been
 * provisioned in Supabase yet (HTTP 404 PGRST205).
 */
class SupabaseReviewRepository(
    private val client: SupabaseRestClient
) : ReviewRepository {

    @Volatile
    private var remoteSchemaUnavailable: Boolean = false

    fun resetSchemaAvailability() {
        remoteSchemaUnavailable = false
    }

    private fun isMissingReviewSchemaError(error: DataError): Boolean =
        error.serverErrorCode.equals("PGRST205", ignoreCase = true) ||
            (error.httpStatusCode == 404 && error.userMessage.contains("schema", ignoreCase = true))

    private fun missingSchemaResult(): DataResult.Error = DataResult.Error(
        DataError.Server(
            message = "Supabase product_reviews table is not yet provisioned (HTTP 404 PGRST205); using on-device persistence.",
            httpStatusCode = 404,
            serverErrorCode = "PGRST205"
        )
    )

    private fun <T> handleResult(res: DataResult<T>): DataResult<T> {
        if (res is DataResult.Error && isMissingReviewSchemaError(res.error)) {
            remoteSchemaUnavailable = true
        }
        return res
    }

    override suspend fun getReviews(): DataResult<List<ProductReview>> {
        if (remoteSchemaUnavailable) return missingSchemaResult()
        return handleResult(
            client.getArray(
                table = TABLE_PRODUCT_REVIEWS,
                queryParams = listOf(
                    "select" to "*",
                    "order" to "created_at.desc"
                ),
                requireAuth = false
            ).map { arr -> (0 until arr.length()).map { arr.getJSONObject(it).toProductReview() } }
        )
    }

    override suspend fun upsertReview(review: ProductReview): DataResult<ProductReview> {
        if (review.productId.isBlank() || review.reviewerId.isBlank()) {
            return DataResult.Error(DataError.Validation("Product and reviewer IDs are required."))
        }
        if (review.rating !in 1..5) {
            return DataResult.Error(DataError.Validation("Rating must be between 1 and 5 stars."))
        }
        if (review.comment.trim().length < 4) {
            return DataResult.Error(DataError.Validation("Please share a short note about the craft."))
        }
        if (remoteSchemaUnavailable) return missingSchemaResult()
        return handleResult(
            client.upsertReturning(
                table = TABLE_PRODUCT_REVIEWS,
                payload = review.toProductReviewJson(),
                onConflict = "product_id,reviewer_id"
            ).map { json -> json.toProductReview() }
        )
    }

    override suspend fun deleteReview(reviewId: String): DataResult<Unit> {
        if (reviewId.isBlank()) {
            return DataResult.Error(DataError.Validation("Review ID is required."))
        }
        if (remoteSchemaUnavailable) return missingSchemaResult()
        return handleResult(
            client.delete(
                table = TABLE_PRODUCT_REVIEWS,
                queryParams = listOf("id" to "eq.$reviewId")
            )
        )
    }
}
