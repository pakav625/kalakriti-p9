package com.example.ui.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

/**
 * Validates, copies, and prepares chat image attachments (JPG, PNG, WEBP, GIF; max 5 MB)
 * while preserving original file bytes (including animated GIF frames and PNG/WEBP alpha).
 */
object ChatImageHelper {
    const val MAX_IMAGE_SIZE_BYTES: Long = 5L * 1024L * 1024L

    val SUPPORTED_MIME_TYPES = setOf(
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/webp",
        "image/gif"
    )

    private val EXTENSION_BY_MIME = mapOf(
        "image/jpeg" to "jpg",
        "image/jpg" to "jpg",
        "image/png" to "png",
        "image/webp" to "webp",
        "image/gif" to "gif"
    )

    private val MIME_BY_EXTENSION = mapOf(
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "webp" to "image/webp",
        "gif" to "image/gif"
    )

    sealed interface ValidationResult {
        data class Valid(
            val localUri: String,
            val mimeType: String,
            val formatLabel: String,
            val sizeBytes: Long
        ) : ValidationResult

        data class Invalid(val errorMessage: String) : ValidationResult
    }

    fun formatByteSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
        return String.format(Locale.US, "%.1f MB", kb / 1024.0)
    }

    fun extensionForMime(mimeType: String?): String =
        EXTENSION_BY_MIME[mimeType?.lowercase(Locale.US)] ?: "jpg"

    fun createCameraCaptureUri(context: Context): Uri {
        val dir = File(context.cacheDir, "chat_images").apply { mkdirs() }
        val file = File(dir, "capture_${UUID.randomUUID()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun validateAndCacheImage(context: Context, uri: Uri): ValidationResult {
        val resolver = context.contentResolver
        val rawMime = resolver.getType(uri)?.lowercase(Locale.US)
        val extFromMime = rawMime?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
        val extFromPath = uri.lastPathSegment
            ?.substringAfterLast('.', "")
            ?.lowercase(Locale.US)
            ?.takeIf { it.isNotBlank() }

        val resolvedMime = when {
            rawMime in SUPPORTED_MIME_TYPES -> rawMime!!
            extFromMime in MIME_BY_EXTENSION -> MIME_BY_EXTENSION[extFromMime]!!
            extFromPath in MIME_BY_EXTENSION -> MIME_BY_EXTENSION[extFromPath]!!
            else -> return ValidationResult.Invalid(
                "Unsupported image format. Please pick a JPG, PNG, WEBP, or GIF image."
            )
        }

        val normalizedMime = if (resolvedMime == "image/jpg") "image/jpeg" else resolvedMime
        val ext = extensionForMime(normalizedMime)
        val formatLabel = ext.uppercase(Locale.US)

        // Check declared metadata size first when available
        val declaredSize = runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx) else -1L
                } else -1L
            } ?: -1L
        }.getOrDefault(-1L)

        if (declaredSize > MAX_IMAGE_SIZE_BYTES) {
            return ValidationResult.Invalid(
                "Image is ${formatByteSize(declaredSize)}. Please choose an image under 5 MB."
            )
        }

        // Stream bytes with a hard 5 MB + 1 guard so missing/inaccurate metadata cannot bypass validation
        val bytes = try {
            resolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    total += read
                    if (total > MAX_IMAGE_SIZE_BYTES) {
                        return ValidationResult.Invalid(
                            "Image exceeds the 5 MB limit. Please choose a smaller photo."
                        )
                    }
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            }
        } catch (e: Exception) {
            return ValidationResult.Invalid("Could not read the selected image. Please try again.")
        }

        if (bytes == null || bytes.isEmpty()) {
            return ValidationResult.Invalid("Selected image file is empty. Please choose another photo.")
        }

        val dir = File(context.filesDir, "pending_media/chat_images").apply { mkdirs() }
        val target = File(dir, "msg_${UUID.randomUUID()}.$ext")
        return try {
            FileOutputStream(target).use { it.write(bytes) }
            ValidationResult.Valid(
                localUri = Uri.fromFile(target).toString(),
                mimeType = normalizedMime,
                formatLabel = formatLabel,
                sizeBytes = bytes.size.toLong()
            )
        } catch (e: Exception) {
            ValidationResult.Invalid("Failed to prepare image attachment. Please try again.")
        }
    }

    /** Saves a durable copy of a selected avatar photo into app-private filesDir so it survives restarts until uploaded. */
    fun saveDurableAvatar(context: Context, userId: String, uri: Uri): File? = runCatching {
        val safeUser = userId.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.ifBlank { "user" }
        val dir = File(context.filesDir, "pending_media/avatars").apply { mkdirs() }
        val target = File(dir, "avatar_$safeUser.jpg")
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching null
        if (bytes.isEmpty()) return@runCatching null
        FileOutputStream(target).use { it.write(bytes) }
        target
    }.getOrNull()

    fun deleteLocalPendingFile(uriOrPath: String?) {
        if (uriOrPath.isNullOrBlank()) return
        runCatching {
            val path = if (uriOrPath.startsWith("file://")) Uri.parse(uriOrPath).path else uriOrPath
            if (!path.isNullOrBlank() && path.contains("pending_media")) {
                File(path).takeIf { it.exists() }?.delete()
            }
        }
    }

    fun readBytes(context: Context, uriString: String): ByteArray? = runCatching {
        val uri = Uri.parse(uriString)
        when {
            uri.scheme == "file" && uri.path != null -> File(uri.path!!).takeIf { it.exists() }?.readBytes()
            uri.scheme == null && uriString.startsWith("/") -> File(uriString).takeIf { it.exists() }?.readBytes()
            else -> context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }
    }.getOrNull()
}
