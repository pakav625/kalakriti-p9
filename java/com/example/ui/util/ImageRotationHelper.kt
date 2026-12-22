package com.example.ui.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import com.example.data.repository.CloudUrlPolicy
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private const val TAG = "ImageRotationHelper"

/**
 * Handles EXIF auto-orientation, lossless 90° CW/CCW rotation baking,
 * durable app-private persistence for product drafts, and cache-busting cloud URLs.
 */
object ImageRotationHelper {
    const val DEFAULT_MAX_DIMENSION_PX = 1600

    /** Normalizes any angle to 0, 90, 180, or 270 degrees clockwise. */
    fun normalizeRotationDegrees(degrees: Int): Int {
        val mod = ((degrees % 360) + 360) % 360
        return when {
            mod in 45..134 -> 90
            mod in 135..224 -> 180
            mod in 225..314 -> 270
            else -> 0
        }
    }

    /** Appends or replaces a cache-busting `t=<version>` parameter on http(s) URLs. */
    fun withCacheBustQuery(url: String, versionToken: Long = System.currentTimeMillis()): String {
        val clean = url.trim()
        if (!CloudUrlPolicy.isPermanentCloudUrl(clean)) return clean
        val base = clean.substringBefore('#')
        val fragment = clean.substringAfter('#', missingDelimiterValue = "")
        val pathPart = base.substringBefore('?')
        val queryPart = base.substringAfter('?', missingDelimiterValue = "")
        val keptParams = queryPart
            .split('&')
            .filter { it.isNotBlank() && !it.startsWith("t=") }
        val newQuery = (keptParams + "t=$versionToken").joinToString("&")
        return buildString {
            append(pathPart)
            append('?')
            append(newQuery)
            if (fragment.isNotBlank()) {
                append('#')
                append(fragment)
            }
        }
    }

    /** Reads the raw ExifInterface orientation tag safely for content:// and file:// URIs. */
    fun readExifOrientation(context: Context, uri: Uri): Int = runCatching {
        when {
            uri.scheme == "file" && uri.path != null -> {
                ExifInterface(uri.path!!).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
            uri.scheme == null && uri.toString().startsWith("/") -> {
                ExifInterface(uri.toString()).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
            else -> {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            }
        }
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    /** Builds the Matrix transformation corresponding to an EXIF orientation tag. */
    fun exifOrientationToMatrix(exifOrientation: Int): Matrix? {
        val matrix = Matrix()
        when (exifOrientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return null
        }
        return matrix
    }

    /** Transforms [bitmap] using an EXIF orientation constant; returns original if normal. */
    fun applyExifMatrix(bitmap: Bitmap, exifOrientation: Int): Bitmap {
        val matrix = exifOrientationToMatrix(exifOrientation) ?: return bitmap
        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrDefault(bitmap)
    }

    /** Rotates [bitmap] clockwise by a normalized multiple of 90°. */
    fun rotateBitmap(bitmap: Bitmap, deltaDegrees: Int): Bitmap {
        val normalized = normalizeRotationDegrees(deltaDegrees)
        if (normalized == 0) return bitmap
        val matrix = Matrix().apply { postRotate(normalized.toFloat()) }
        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrDefault(bitmap)
    }

    /** Decodes a URI/file with safe subsampling and EXIF orientation baked into pixel order. */
    fun decodeAutoOrientedBitmap(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int = DEFAULT_MAX_DIMENSION_PX
    ): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openUriStream(context, uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx)
        val exifOrientation = readExifOrientation(context, uri)
        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = openUriStream(context, uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return@runCatching null

        val oriented = applyExifMatrix(decoded, exifOrientation)
        if (oriented !== decoded && !decoded.isRecycled) {
            decoded.recycle()
        }
        oriented
    }.onFailure { e ->
        Log.w(TAG, "Failed to decode auto-oriented bitmap: ${e.message}")
    }.getOrNull()

    /** Saves a JPEG bitmap durably inside `filesDir/pending_media/product_images/`. */
    fun saveDurableProductImage(
        context: Context,
        source: Bitmap,
        fileNamePrefix: String,
        quality: Int = 90
    ): File? = runCatching {
        val safePrefix = fileNamePrefix.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.ifBlank { "prod" }
        val dir = File(context.filesDir, "pending_media/product_images").apply { mkdirs() }
        val target = File(dir, "${safePrefix}_${UUID.randomUUID().toString().take(8)}_${System.currentTimeMillis()}.jpg")
        FileOutputStream(target).use { out ->
            source.compress(Bitmap.CompressFormat.JPEG, quality, out)
        }
        target
    }.onFailure { e ->
        Log.w(TAG, "Failed to save durable product image: ${e.message}")
    }.getOrNull()

    /**
     * Loads a local URI/file path (auto-applying EXIF), applies [rotationDegrees],
     * and writes a new upright JPEG file into durable app storage.
     */
    fun bakeRotationIntoDurableFile(
        context: Context,
        uriOrPath: String,
        rotationDegrees: Int,
        fileNamePrefix: String = "rot"
    ): File? {
        val uri = parseLocalUri(uriOrPath) ?: return null
        val upright = decodeAutoOrientedBitmap(context, uri) ?: return null
        val rotated = rotateBitmap(upright, rotationDegrees)
        val file = saveDurableProductImage(context, rotated, fileNamePrefix)
        if (rotated !== upright && !upright.isRecycled) {
            upright.recycle()
        }
        return file
    }

    /** Loads a Bitmap from a local file URI, absolute path, or content URI. */
    fun decodeLocalUriOrPath(context: Context, uriOrPath: String): Bitmap? {
        val uri = parseLocalUri(uriOrPath) ?: return null
        return decodeAutoOrientedBitmap(context, uri)
    }

    private fun parseLocalUri(uriOrPath: String): Uri? {
        val clean = uriOrPath.trim()
        if (clean.isBlank()) return null
        return when {
            clean.startsWith("/") -> Uri.fromFile(File(clean))
            else -> Uri.parse(clean)
        }
    }

    private fun openUriStream(context: Context, uri: Uri) = when {
        uri.scheme == "file" && uri.path != null -> File(uri.path!!).takeIf { it.exists() }?.inputStream()
        uri.scheme == null && uri.toString().startsWith("/") -> File(uri.toString()).takeIf { it.exists() }?.inputStream()
        else -> context.contentResolver.openInputStream(uri)
    }

    private fun calculateInSampleSize(rawWidth: Int, rawHeight: Int, maxDim: Int): Int {
        if (rawWidth <= 0 || rawHeight <= 0 || maxDim <= 0) return 1
        var sample = 1
        var halfW = rawWidth / 2
        var halfH = rawHeight / 2
        while (halfW / sample >= maxDim || halfH / sample >= maxDim) {
            sample *= 2
        }
        return sample.coerceAtLeast(1)
    }
}
