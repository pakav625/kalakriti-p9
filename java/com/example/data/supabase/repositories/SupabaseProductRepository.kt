package com.example.data.supabase.repositories

import com.example.data.repository.DataError
import com.example.data.repository.DataResult
import com.example.data.repository.ProductRepository
import com.example.data.supabase.SupabaseRestClient
import com.example.data.supabase.repositories.SupabaseMappers.toProduct
import com.example.data.supabase.repositories.SupabaseMappers.toProductJson
import com.example.domain.model.CraftCategory
import com.example.domain.model.Product
import org.json.JSONObject

private const val TABLE_PRODUCTS = "products"
private const val TABLE_SAVED_PRODUCTS = "saved_products"

/** Supabase PostgreSQL repository for `public.products` and `public.saved_products`. */
class SupabaseProductRepository(
    private val client: SupabaseRestClient
) : ProductRepository {

    @Volatile
    private var legacyGallerySchemaDetected: Boolean = false

    fun resetSchemaAvailability() {
        legacyGallerySchemaDetected = false
    }

    override suspend fun getAllProducts(): DataResult<List<Product>> =
        client.getArray(
            table = TABLE_PRODUCTS,
            queryParams = listOf(
                "select" to "*",
                "order" to "created_at.desc"
            ),
            requireAuth = false
        ).map { arr ->
            if (arr.length() > 0) {
                legacyGallerySchemaDetected = !arr.getJSONObject(0).has("additional_image_urls")
            }
            (0 until arr.length()).map { arr.getJSONObject(it).toProduct() }
        }

    override suspend fun getProductsBySeller(sellerId: String): DataResult<List<Product>> {
        if (sellerId.isBlank()) {
            return DataResult.Error(DataError.Validation("Seller ID is required."))
        }
        return client.getArray(
            table = TABLE_PRODUCTS,
            queryParams = listOf(
                "seller_id" to "eq.$sellerId",
                "select" to "*",
                "order" to "created_at.desc"
            )
        ).map { arr -> (0 until arr.length()).map { arr.getJSONObject(it).toProduct() } }
    }

    override suspend fun getProductsByCategory(category: CraftCategory): DataResult<List<Product>> =
        client.getArray(
            table = TABLE_PRODUCTS,
            queryParams = listOf(
                "category_id" to "eq.${category.name}",
                "status" to "eq.PUBLISHED",
                "select" to "*",
                "order" to "created_at.desc"
            ),
            requireAuth = false
        ).map { arr -> (0 until arr.length()).map { arr.getJSONObject(it).toProduct() } }

    override suspend fun upsertProduct(product: Product): DataResult<Product> {
        if (product.title.isBlank()) {
            return DataResult.Error(DataError.Validation("Product name is required."))
        }
        if (product.priceInr <= 0.0) {
            return DataResult.Error(DataError.Validation("Selling price must be greater than zero."))
        }
        if (product.availableQuantity < 0) {
            return DataResult.Error(DataError.Validation("Available quantity cannot be negative."))
        }
        val includeGallery = !legacyGallerySchemaDetected
        val firstAttempt = client.upsertReturning(
            table = TABLE_PRODUCTS,
            payload = product.toProductJson(includeGalleryField = includeGallery),
            onConflict = "id"
        ).map { json -> mergeGalleryIfMissing(json.toProduct(), product) }

        if (includeGallery && firstAttempt is DataResult.Error && SupabaseMappers.isMissingColumnError(firstAttempt.error)) {
            legacyGallerySchemaDetected = true
            android.util.Log.w(
                "SupabaseProductRepo",
                "products table missing additional_image_urls (${firstAttempt.error.serverErrorCode}); retrying with legacy schema."
            )
            return client.upsertReturning(
                table = TABLE_PRODUCTS,
                payload = product.toProductJson(includeGalleryField = false),
                onConflict = "id"
            ).map { json -> mergeGalleryIfMissing(json.toProduct(), product) }
        }
        return firstAttempt
    }

    private fun mergeGalleryIfMissing(remote: Product, requested: Product): Product =
        if (remote.additionalImageUris.isEmpty() && requested.additionalImageUris.isNotEmpty()) {
            remote.copy(additionalImageUris = requested.additionalImageUris)
        } else {
            remote
        }

    override suspend fun deleteProduct(productId: String): DataResult<Unit> {
        if (productId.isBlank()) {
            return DataResult.Error(DataError.Validation("Product ID is required."))
        }
        return client.delete(
            table = TABLE_PRODUCTS,
            queryParams = listOf("id" to "eq.$productId")
        )
    }

    override suspend fun getSavedProductIds(buyerId: String): DataResult<Set<String>> {
        if (buyerId.isBlank()) {
            return DataResult.Error(DataError.Validation("Buyer ID is required."))
        }
        return client.getArray(
            table = TABLE_SAVED_PRODUCTS,
            queryParams = listOf(
                "buyer_id" to "eq.$buyerId",
                "select" to "product_id"
            )
        ).map { arr ->
            (0 until arr.length()).map { arr.getJSONObject(it).getString("product_id") }.toSet()
        }
    }

    override suspend fun setProductSaved(
        buyerId: String,
        productId: String,
        save: Boolean
    ): DataResult<Unit> {
        if (buyerId.isBlank() || productId.isBlank()) {
            return DataResult.Error(DataError.Validation("Buyer and product IDs are required."))
        }
        return if (save) {
            client.insertIgnoreDuplicates(
                table = TABLE_SAVED_PRODUCTS,
                payload = JSONObject()
                    .put("buyer_id", buyerId)
                    .put("product_id", productId)
            )
        } else {
            client.delete(
                table = TABLE_SAVED_PRODUCTS,
                queryParams = listOf(
                    "buyer_id" to "eq.$buyerId",
                    "product_id" to "eq.$productId"
                )
            )
        }
    }
}
