package com.example.data.supabase.repositories

import android.graphics.Bitmap
import com.example.data.repository.DataError
import com.example.data.repository.DataResult
import com.example.data.repository.MediaStorageRepository
import com.example.data.supabase.StorageHttpException
import com.example.data.supabase.SupabaseStorageService
import java.io.IOException

/** Repository adapter wrapping [SupabaseStorageService] with typed [DataResult]. */
class SupabaseStorageRepositoryImpl(
    private val service: SupabaseStorageService = SupabaseStorageService()
) : MediaStorageRepository {

    private fun mapStorageFailure(err: Throwable, fallback: String): DataError = when (err) {
        is StorageHttpException -> {
            val code = err.httpCode
            val serverCode = err.serverCode.ifBlank { err.errorLabel.ifBlank { null } }
            val msg = err.message
            when {
                code == 401 || err.errorLabel.equals("Unauthorized", ignoreCase = true) ->
                    DataError.Unauthorized(msg, err, httpStatusCode = code, serverErrorCode = serverCode)
                code == 403 || err.serverMessage.contains("row-level security", ignoreCase = true) ->
                    DataError.Forbidden(msg, err, httpStatusCode = code, serverErrorCode = serverCode)
                code == 404 ->
                    DataError.NotFound(msg, err, httpStatusCode = code, serverErrorCode = serverCode)
                code == 400 || code == 413 || code == 415 || code == 422 ->
                    DataError.Validation(msg, err, httpStatusCode = code, serverErrorCode = serverCode)
                else ->
                    DataError.Server(msg, err, httpStatusCode = code, serverErrorCode = serverCode)
            }
        }
        is IOException -> DataError.Network(
            message = "Network unavailable during image upload. Saved locally for retry.",
            cause = err,
            serverErrorCode = err.javaClass.simpleName
        )
        is IllegalArgumentException -> DataError.Validation(err.message ?: fallback, err)
        else -> DataError.Server(err.message ?: fallback, err)
    }

    override suspend fun uploadProductImage(
        accessToken: String,
        userId: String,
        productId: String,
        bitmap: Bitmap
    ): DataResult<String> = service.uploadProductImage(accessToken, userId, productId, bitmap).fold(
        onSuccess = { DataResult.Success(it) },
        onFailure = { DataResult.Error(mapStorageFailure(it, "Product image upload failed.")) }
    )

    override suspend fun uploadProductGalleryImage(
        accessToken: String,
        userId: String,
        productId: String,
        imageKey: String,
        bitmap: Bitmap
    ): DataResult<String> = service.uploadProductGalleryImage(
        accessToken = accessToken,
        userId = userId,
        productId = productId,
        imageKey = imageKey,
        bitmap = bitmap
    ).fold(
        onSuccess = { DataResult.Success(it) },
        onFailure = { DataResult.Error(mapStorageFailure(it, "Gallery image upload failed.")) }
    )

    override suspend fun uploadProfileImage(
        accessToken: String,
        userId: String,
        bitmap: Bitmap
    ): DataResult<String> = service.uploadProfileImage(accessToken, userId, bitmap).fold(
        onSuccess = { DataResult.Success(it) },
        onFailure = { DataResult.Error(mapStorageFailure(it, "Profile image upload failed.")) }
    )

    override suspend fun uploadEnhancedImage(
        accessToken: String,
        userId: String,
        productId: String,
        bitmap: Bitmap
    ): DataResult<String> = service.uploadEnhancedImage(accessToken, userId, productId, bitmap).fold(
        onSuccess = { DataResult.Success(it) },
        onFailure = { DataResult.Error(mapStorageFailure(it, "Enhanced image upload failed.")) }
    )

    override suspend fun uploadChatImage(
        accessToken: String,
        userId: String,
        messageId: String,
        bytes: ByteArray,
        mimeType: String
    ): DataResult<String> = service.uploadChatImage(accessToken, userId, messageId, bytes, mimeType).fold(
        onSuccess = { DataResult.Success(it) },
        onFailure = { DataResult.Error(mapStorageFailure(it, "Chat image upload failed.")) }
    )

    override suspend fun deleteProductImage(
        accessToken: String,
        userId: String,
        productId: String
    ): DataResult<Unit> = service.deleteProductImage(accessToken, userId, productId).fold(
        onSuccess = { DataResult.Success(Unit) },
        onFailure = { DataResult.Error(mapStorageFailure(it, "Product image delete failed.")) }
    )

    override suspend fun deleteEnhancedImage(
        accessToken: String,
        userId: String,
        productId: String
    ): DataResult<Unit> = service.deleteEnhancedImage(accessToken, userId, productId).fold(
        onSuccess = { DataResult.Success(Unit) },
        onFailure = { DataResult.Error(mapStorageFailure(it, "Enhanced image delete failed.")) }
    )

    override suspend fun deleteProfileImage(
        accessToken: String,
        userId: String
    ): DataResult<Unit> = service.deleteProfileImage(accessToken, userId).fold(
        onSuccess = { DataResult.Success(Unit) },
        onFailure = { DataResult.Error(mapStorageFailure(it, "Profile image delete failed.")) }
    )
}
