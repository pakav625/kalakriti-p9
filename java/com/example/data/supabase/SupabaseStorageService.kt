package com.example.data.supabase

import android.graphics.Bitmap
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream

private const val TAG = "SupabaseStorageService"
private val JPEG_MEDIA_TYPE = "image/jpeg".toMediaType()

/** Typed exception carrying exact Supabase Storage HTTP and JSON error metadata. */
class StorageHttpException(
    val httpCode: Int,
    val serverCode: String,
    val errorLabel: String,
    val serverMessage: String,
    override val message: String
) : IllegalStateException(message)

/**
 * Typed specification for each Kalakruti Supabase Storage bucket.
 * Every object is stored strictly under `<firebase_uid>/<object_key>.jpg`
 * to match Storage RLS policies `(storage.foldername(name))[1] = (auth.jwt() ->> 'sub')`.
 */
enum class StorageBucket(
    val bucketId: String,
    val maxDimensionPx: Int,
    val jpegQuality: Int,
    val maxFileSizeBytes: Long
) {
    PRODUCT_IMAGES(
        bucketId = SupabaseConfig.PRODUCT_IMAGES_BUCKET,
        maxDimensionPx = 1280,
        jpegQuality = 85,
        maxFileSizeBytes = 10L * 1024L * 1024L
    ),
    PROFILE_IMAGES(
        bucketId = SupabaseConfig.PROFILE_IMAGES_BUCKET,
        maxDimensionPx = 512,
        jpegQuality = 85,
        maxFileSizeBytes = 5L * 1024L * 1024L
    ),
    ENHANCED_IMAGES(
        bucketId = SupabaseConfig.ENHANCED_IMAGES_BUCKET,
        maxDimensionPx = 1280,
        jpegQuality = 88,
        maxFileSizeBytes = 10L * 1024L * 1024L
    )
}

/**
 * Handles uploads and deletions for Kalakruti's 3 Supabase Storage buckets:
 * - `product-images` (`<firebase_uid>/<product_id>.jpg`)
 * - `profile-images` (`<firebase_uid>/avatar.jpg`)
 * - `enhanced-images` (`<firebase_uid>/<product_id>.jpg`)
 */
class SupabaseStorageService {

    suspend fun uploadProductImage(
        accessToken: String,
        userId: String,
        productId: String,
        bitmap: Bitmap
    ): Result<String> = uploadToBucket(
        bucket = StorageBucket.PRODUCT_IMAGES,
        accessToken = accessToken,
        userId = userId,
        objectKey = productId,
        bitmap = bitmap
    )

    suspend fun uploadProductGalleryImage(
        accessToken: String,
        userId: String,
        productId: String,
        imageKey: String,
        bitmap: Bitmap
    ): Result<String> = uploadToBucket(
        bucket = StorageBucket.PRODUCT_IMAGES,
        accessToken = accessToken,
        userId = userId,
        objectKey = "${productId}_gallery_$imageKey",
        bitmap = bitmap
    )

    suspend fun uploadProfileImage(
        accessToken: String,
        userId: String,
        bitmap: Bitmap
    ): Result<String> = uploadToBucket(
        bucket = StorageBucket.PROFILE_IMAGES,
        accessToken = accessToken,
        userId = userId,
        objectKey = "avatar",
        bitmap = bitmap
    )

    suspend fun uploadEnhancedImage(
        accessToken: String,
        userId: String,
        productId: String,
        bitmap: Bitmap
    ): Result<String> = uploadToBucket(
        bucket = StorageBucket.ENHANCED_IMAGES,
        accessToken = accessToken,
        userId = userId,
        objectKey = productId,
        bitmap = bitmap
    )

    suspend fun uploadChatImage(
        accessToken: String,
        userId: String,
        messageId: String,
        bytes: ByteArray,
        mimeType: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val maxChatBytes = 5L * 1024L * 1024L
            require(bytes.isNotEmpty()) { "Selected image file is empty." }
            require(bytes.size <= maxChatBytes) { "Image exceeds the 5 MB limit." }
            val normalizedMime = when (mimeType.lowercase()) {
                "image/png" -> "image/png"
                "image/webp" -> "image/webp"
                "image/gif" -> "image/gif"
                else -> "image/jpeg"
            }
            val ext = when (normalizedMime) {
                "image/png" -> "png"
                "image/webp" -> "webp"
                "image/gif" -> "gif"
                else -> "jpg"
            }
            val safeUser = SupabaseConfig.sanitizeStorageSegment(userId)
            val safeKey = SupabaseConfig.sanitizeStorageSegment("chat_$messageId")
            val objectPath = "$safeUser/$safeKey.$ext"
            val bucketId = StorageBucket.PRODUCT_IMAGES.bucketId
            val uploadUrl = "${SupabaseConfig.url}/storage/v1/object/$bucketId/$objectPath"
            val mediaType = normalizedMime.toMediaType()
            val req = Request.Builder()
                .url(uploadUrl)
                .header("apikey", SupabaseConfig.publishableKey)
                .header("Authorization", "Bearer $accessToken")
                .header("x-upsert", "true")
                .header("Content-Type", normalizedMime)
                .post(bytes.toRequestBody(mediaType))
                .build()

            SupabaseConfig.httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val rawError = resp.body?.string().orEmpty()
                    throw buildStorageException(resp.code, rawError, bucketId, objectPath)
                }
                Log.d(TAG, "Chat image upload succeeded: HTTP ${resp.code} bucket=$bucketId path=$objectPath")
            }
            val publicUrl = "${SupabaseConfig.url.trim().trimEnd('/')}/storage/v1/object/public/$bucketId/$objectPath"
            check(com.example.data.repository.CloudUrlPolicy.isPermanentCloudUrl(publicUrl)) {
                "Storage did not return a permanent cloud URL."
            }
            publicUrl
        }
    }

    suspend fun deleteProductImage(
        accessToken: String,
        userId: String,
        productId: String
    ): Result<Unit> = deleteFromBucket(
        bucket = StorageBucket.PRODUCT_IMAGES,
        accessToken = accessToken,
        userId = userId,
        objectKey = productId
    )

    suspend fun deleteEnhancedImage(
        accessToken: String,
        userId: String,
        productId: String
    ): Result<Unit> = deleteFromBucket(
        bucket = StorageBucket.ENHANCED_IMAGES,
        accessToken = accessToken,
        userId = userId,
        objectKey = productId
    )

    suspend fun deleteProfileImage(
        accessToken: String,
        userId: String
    ): Result<Unit> = deleteFromBucket(
        bucket = StorageBucket.PROFILE_IMAGES,
        accessToken = accessToken,
        userId = userId,
        objectKey = "avatar"
    )

    private suspend fun uploadToBucket(
        bucket: StorageBucket,
        accessToken: String,
        userId: String,
        objectKey: String,
        bitmap: Bitmap
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val objectPath = buildObjectPath(userId = userId, objectKey = objectKey)
            val bytes = compressToJpeg(
                source = bitmap,
                maxDimension = bucket.maxDimensionPx,
                quality = bucket.jpegQuality
            )
            require(bytes.size <= bucket.maxFileSizeBytes) {
                "Image exceeds the ${bucket.maxFileSizeBytes / (1024L * 1024L)} MB limit for ${bucket.bucketId}."
            }

            val uploadUrl = "${SupabaseConfig.url}/storage/v1/object/${bucket.bucketId}/$objectPath"
            val req = Request.Builder()
                .url(uploadUrl)
                .header("apikey", SupabaseConfig.publishableKey)
                .header("Authorization", "Bearer $accessToken")
                .header("x-upsert", "true")
                .header("Content-Type", "image/jpeg")
                .post(bytes.toRequestBody(JPEG_MEDIA_TYPE))
                .build()

            SupabaseConfig.httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val rawError = resp.body?.string().orEmpty()
                    throw buildStorageException(resp.code, rawError, bucket.bucketId, objectPath)
                }
                Log.d(TAG, "Storage upload succeeded: HTTP ${resp.code} bucket=${bucket.bucketId} path=$objectPath")
            }
            val publicUrl = buildPublicObjectUrl(
                baseUrl = SupabaseConfig.url,
                bucket = bucket,
                userId = userId,
                objectKey = objectKey
            )
            check(com.example.data.repository.CloudUrlPolicy.isPermanentCloudUrl(publicUrl)) {
                "Storage did not return a permanent cloud URL."
            }
            publicUrl
        }
    }

    private suspend fun deleteFromBucket(
        bucket: StorageBucket,
        accessToken: String,
        userId: String,
        objectKey: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val objectPath = buildObjectPath(userId = userId, objectKey = objectKey)
            val deleteUrl = "${SupabaseConfig.url}/storage/v1/object/${bucket.bucketId}/$objectPath"
            val req = Request.Builder()
                .url(deleteUrl)
                .header("apikey", SupabaseConfig.publishableKey)
                .header("Authorization", "Bearer $accessToken")
                .delete()
                .build()

            SupabaseConfig.httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 404) {
                    Log.w(TAG, "Storage delete from ${bucket.bucketId} returned HTTP ${resp.code}")
                }
            }
        }
    }

    private fun compressToJpeg(source: Bitmap, maxDimension: Int, quality: Int): ByteArray {
        val ratio = source.width.toFloat() / source.height.toFloat().coerceAtLeast(1f)
        val scaled = if (source.width > maxDimension || source.height > maxDimension) {
            val (w, h) = if (source.width >= source.height) {
                maxDimension to (maxDimension / ratio).toInt().coerceAtLeast(1)
            } else {
                (maxDimension * ratio).toInt().coerceAtLeast(1) to maxDimension
            }
            Bitmap.createScaledBitmap(source, w, h, true)
        } else {
            source
        }
        return ByteArrayOutputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            out.toByteArray()
        }
    }

    companion object {
        /** Builds the owner-scoped object path `<safe_uid>/<safe_key>.jpg`. */
        fun buildObjectPath(userId: String, objectKey: String): String {
            val safeUser = SupabaseConfig.sanitizeStorageSegment(userId)
            val safeKey = SupabaseConfig.sanitizeStorageSegment(objectKey)
            return "$safeUser/$safeKey.jpg"
        }

        /** Builds the public CDN/object URL for an image inside a Kalakruti Storage bucket. */
        fun buildPublicObjectUrl(
            baseUrl: String,
            bucket: StorageBucket,
            userId: String,
            objectKey: String
        ): String {
            val normalized = baseUrl.trim().trimEnd('/')
            val path = buildObjectPath(userId = userId, objectKey = objectKey)
            return "$normalized/storage/v1/object/public/${bucket.bucketId}/$path"
        }

        private fun buildStorageException(
            httpCode: Int,
            rawBody: String,
            bucketId: String,
            objectPath: String
        ): StorageHttpException {
            val json = runCatching {
                if (rawBody.isBlank()) null else org.json.JSONObject(rawBody)
            }.getOrNull()
            val statusCode = json?.optString("statusCode").orEmpty()
            val errorLabel = json?.optString("error").orEmpty()
            val message = json?.optString("message").orEmpty()
            Log.e(
                TAG,
                "Storage upload failed: HTTP $httpCode, bucket=$bucketId, path=$objectPath, statusCode=${statusCode.ifBlank { "none" }}, error=${errorLabel.ifBlank { "none" }}, msg=${message.take(180)}"
            )
            val resolvedCode = statusCode.toIntOrNull() ?: httpCode
            return StorageHttpException(
                httpCode = resolvedCode,
                serverCode = statusCode.ifBlank { errorLabel },
                errorLabel = errorLabel,
                serverMessage = message,
                message = parseStorageError(httpCode, rawBody, bucketId)
            )
        }

        /**
         * Translates Supabase Storage HTTP error payloads accurately.
         * Note: Supabase Storage often wraps 403/JWT/RLS failures inside HTTP 400 responses.
         */
        fun parseStorageError(httpCode: Int, rawBody: String, bucketId: String): String {
            val json = runCatching {
                if (rawBody.isBlank()) null else org.json.JSONObject(rawBody)
            }.getOrNull()
            val statusCode = json?.optString("statusCode").orEmpty()
            val errorLabel = json?.optString("error").orEmpty()
            val message = json?.optString("message").orEmpty()
            val codeDetail = if (statusCode.isNotBlank() && statusCode != httpCode.toString()) {
                "HTTP $httpCode/$statusCode"
            } else {
                "HTTP $httpCode"
            }

            val isAuthOrPolicyFailure = statusCode == "401" || statusCode == "403" ||
                httpCode == 401 || httpCode == 403 ||
                errorLabel.equals("Unauthorized", ignoreCase = true) ||
                message.contains("JWT", ignoreCase = true) ||
                message.contains("JWS", ignoreCase = true) ||
                message.contains("row-level security", ignoreCase = true) ||
                message.contains("AccessDenied", ignoreCase = true)

            val isBucketMissing = statusCode == "404" || httpCode == 404 ||
                message.contains("Bucket not found", ignoreCase = true)

            return when {
                isAuthOrPolicyFailure ->
                    "Supabase Storage rejected your Firebase login token ($codeDetail). Enable Firebase Third-Party Auth (gen-lang-client-0784315203) and run supabase/schema.sql."
                isBucketMissing ->
                    "Storage bucket '$bucketId' was not found ($codeDetail). Create it or run supabase/schema.sql in Supabase SQL Editor."
                statusCode == "413" || httpCode == 413 ->
                    "Image is too large for '$bucketId' ($codeDetail)."
                else ->
                    "Image upload failed ($codeDetail). Please try again."
            }
        }
    }
}
