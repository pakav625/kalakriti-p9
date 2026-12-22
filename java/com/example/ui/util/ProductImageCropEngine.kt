package com.example.ui.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.net.Uri
import android.util.Log
import com.example.domain.model.CropAspectRatio
import com.example.domain.model.ImageCropState
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "ProductImageCropEngine"

/**
 * Pure geometry and high-resolution bitmap cropping engine for Kalakriti's
 * Product Image Crop & Frame Editor.
 *
 * Guarantees:
 * - Zero blank margins inside the crop frame (`zoom >= 1f`, focus clamped to cover bounds).
 * - Exact 1:1 WYSIWYG parity between the Compose preview frame and final saved JPEG pixels.
 * - Resolution-independent focus tracking `(focusX, focusY)` preserved across ratio/rotation changes.
 */
object ProductImageCropEngine {

    const val MIN_ZOOM = 1f
    const val MAX_ZOOM = 5f
    const val HIGH_RES_MAX_DIMENSION_PX = 2400
    private const val MIN_REQUIRED_STORAGE_BYTES = 2L * 1024L * 1024L

    private val SUPPORTED_MIME_TYPES = setOf(
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/webp"
    )

    private val SUPPORTED_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp")

    sealed interface CropExecutionResult {
        data class Success(val bitmap: Bitmap, val savedFile: File) : CropExecutionResult
        data class Failure(val message: String) : CropExecutionResult
    }

    data class PreviewGeometry(
        val cropWidthPx: Float,
        val cropHeightPx: Float,
        val scaledImageWidthPx: Float,
        val scaledImageHeightPx: Float,
        val offsetXPx: Float,
        val offsetYPx: Float,
        val clampedZoom: Float,
        val clampedFocusX: Float,
        val clampedFocusY: Float
    )

    /**
     * Validates that [uri] points to a readable JPG, JPEG, PNG, or WebP image.
     * Returns `null` when valid, or an actionable error message when invalid/unsupported.
     */
    fun validateImageUri(context: Context, uri: Uri): String? {
        val declaredMime = runCatching { context.contentResolver.getType(uri) }.getOrNull()?.lowercase()
        if (!declaredMime.isNullOrBlank() && declaredMime !in SUPPORTED_MIME_TYPES) {
            return "Unsupported image format ($declaredMime). Please select a JPG, PNG, or WebP photo."
        }
        val pathExt = uri.path?.substringAfterLast('.', "")?.lowercase()
        if (uri.scheme == "file" && !pathExt.isNullOrBlank() && pathExt !in SUPPORTED_EXTENSIONS) {
            return "Unsupported image format (.$pathExt). Please select a JPG, PNG, or WebP photo."
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val decodedBoundsOk = runCatching {
            openUriStream(context, uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            bounds.outWidth > 0 && bounds.outHeight > 0
        }.getOrDefault(false)

        if (!decodedBoundsOk) {
            return "Could not load this image. The file may be missing or corrupted."
        }

        val detectedMime = bounds.outMimeType?.lowercase()
        if (!detectedMime.isNullOrBlank() && detectedMime !in SUPPORTED_MIME_TYPES) {
            return "Unsupported image format ($detectedMime). Please choose a JPG, PNG, or WebP image."
        }
        return null
    }

    fun resolveTargetAspect(
        aspectRatio: CropAspectRatio,
        rotatedWidth: Float,
        rotatedHeight: Float
    ): Float {
        val raw = aspectRatio.ratio
        if (raw != null && raw > 0f) return raw
        return (rotatedWidth / rotatedHeight.coerceAtLeast(1f)).coerceIn(0.1f, 10f)
    }

    /**
     * Fraction `(fracW, fracH)` of the rotated image visible inside the crop frame at [zoom].
     * Always satisfies `(fracW * rotW) / (fracH * rotH) == targetAspect` and `fracW, fracH <= 1f`.
     */
    fun computeCropFractionInRotatedImage(
        rotWidth: Float,
        rotHeight: Float,
        targetAspect: Float,
        zoom: Float
    ): Pair<Float, Float> {
        val safeW = rotWidth.coerceAtLeast(1f)
        val safeH = rotHeight.coerceAtLeast(1f)
        val safeZoom = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val imgAspect = (safeW / safeH).coerceAtLeast(0.01f)
        val safeTarget = targetAspect.coerceAtLeast(0.01f)

        val baseFracW: Float
        val baseFracH: Float
        if (imgAspect >= safeTarget) {
            baseFracH = 1f
            baseFracW = (safeTarget / imgAspect).coerceIn(0.01f, 1f)
        } else {
            baseFracW = 1f
            baseFracH = (imgAspect / safeTarget).coerceIn(0.01f, 1f)
        }

        return (baseFracW / safeZoom).coerceIn(0.01f, 1f) to (baseFracH / safeZoom).coerceIn(0.01f, 1f)
    }

    fun clampFocus(
        focusX: Float,
        focusY: Float,
        rotWidth: Float,
        rotHeight: Float,
        targetAspect: Float,
        zoom: Float
    ): Pair<Float, Float> {
        val (fracW, fracH) = computeCropFractionInRotatedImage(rotWidth, rotHeight, targetAspect, zoom)
        val halfW = fracW / 2f
        val halfH = fracH / 2f
        val clampedX = focusX.coerceIn(halfW, (1f - halfW).coerceAtLeast(halfW))
        val clampedY = focusY.coerceIn(halfH, (1f - halfH).coerceAtLeast(halfH))
        return clampedX to clampedY
    }

    /**
     * Preserves the visual subject position `(focusX, focusY)` when rotating the image by [deltaDegrees].
     */
    fun transformFocusOnRotate(
        focusX: Float,
        focusY: Float,
        deltaDegrees: Int
    ): Pair<Float, Float> = when (ImageRotationHelper.normalizeRotationDegrees(deltaDegrees)) {
        90 -> (1f - focusY).coerceIn(0f, 1f) to focusX.coerceIn(0f, 1f)
        180 -> (1f - focusX).coerceIn(0f, 1f) to (1f - focusY).coerceIn(0f, 1f)
        270 -> focusY.coerceIn(0f, 1f) to (1f - focusX).coerceIn(0f, 1f)
        else -> focusX.coerceIn(0f, 1f) to focusY.coerceIn(0f, 1f)
    }

    /**
     * Computes viewport crop box size and image placement for Compose preview rendering.
     */
    fun computePreviewGeometry(
        viewportWidthPx: Float,
        viewportHeightPx: Float,
        rotWidth: Float,
        rotHeight: Float,
        state: ImageCropState,
        framePaddingPx: Float
    ): PreviewGeometry {
        val availW = (viewportWidthPx - framePaddingPx * 2f).coerceAtLeast(1f)
        val availH = (viewportHeightPx - framePaddingPx * 2f).coerceAtLeast(1f)
        val safeRotW = rotWidth.coerceAtLeast(1f)
        val safeRotH = rotHeight.coerceAtLeast(1f)
        val targetAspect = resolveTargetAspect(state.aspectRatio, safeRotW, safeRotH)

        val cropW: Float
        val cropH: Float
        if (availW / availH > targetAspect) {
            cropH = availH
            cropW = (cropH * targetAspect).coerceAtLeast(1f)
        } else {
            cropW = availW
            cropH = (cropW / targetAspect).coerceAtLeast(1f)
        }

        val clampedZoom = state.zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val baseScale = max(cropW / safeRotW, cropH / safeRotH)
        val totalScale = baseScale * clampedZoom
        val scaledW = safeRotW * totalScale
        val scaledH = safeRotH * totalScale

        val (clampedFx, clampedFy) = clampFocus(
            focusX = state.focusX,
            focusY = state.focusY,
            rotWidth = safeRotW,
            rotHeight = safeRotH,
            targetAspect = targetAspect,
            zoom = clampedZoom
        )

        val maxOffsetX = max(0f, (scaledW - cropW) / 2f)
        val maxOffsetY = max(0f, (scaledH - cropH) / 2f)
        val offsetX = ((0.5f - clampedFx) * scaledW).coerceIn(-maxOffsetX, maxOffsetX)
        val offsetY = ((0.5f - clampedFy) * scaledH).coerceIn(-maxOffsetY, maxOffsetY)

        return PreviewGeometry(
            cropWidthPx = cropW,
            cropHeightPx = cropH,
            scaledImageWidthPx = scaledW,
            scaledImageHeightPx = scaledH,
            offsetXPx = offsetX,
            offsetYPx = offsetY,
            clampedZoom = clampedZoom,
            clampedFocusX = clampedFx,
            clampedFocusY = clampedFy
        )
    }

    /**
     * Converts a screen-space drag delta `(dragDx, dragDy)` into updated normalized `(focusX, focusY)`
     * clamped so the image never leaves blank pixels inside the crop frame.
     */
    fun applyDragDelta(
        state: ImageCropState,
        dragDxPx: Float,
        dragDyPx: Float,
        geometry: PreviewGeometry,
        rotWidth: Float,
        rotHeight: Float
    ): Pair<Float, Float> {
        val nextFx = state.focusX - (dragDxPx / geometry.scaledImageWidthPx.coerceAtLeast(1f))
        val nextFy = state.focusY - (dragDyPx / geometry.scaledImageHeightPx.coerceAtLeast(1f))
        val targetAspect = resolveTargetAspect(state.aspectRatio, rotWidth, rotHeight)
        return clampFocus(nextFx, nextFy, rotWidth, rotHeight, targetAspect, geometry.clampedZoom)
    }

    /**
     * Computes exact pixel crop bounds inside a rotated image of size [rotWidth] × [rotHeight].
     */
    fun computeCropRectPx(
        rotWidth: Int,
        rotHeight: Int,
        state: ImageCropState
    ): Rect {
        val safeW = rotWidth.coerceAtLeast(1)
        val safeH = rotHeight.coerceAtLeast(1)
        val targetAspect = resolveTargetAspect(state.aspectRatio, safeW.toFloat(), safeH.toFloat())
        val clampedZoom = state.zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val (fracW, fracH) = computeCropFractionInRotatedImage(
            safeW.toFloat(),
            safeH.toFloat(),
            targetAspect,
            clampedZoom
        )
        val (fx, fy) = clampFocus(
            state.focusX,
            state.focusY,
            safeW.toFloat(),
            safeH.toFloat(),
            targetAspect,
            clampedZoom
        )

        val cropW = (fracW * safeW).roundToInt().coerceIn(1, safeW)
        val cropH = (fracH * safeH).roundToInt().coerceIn(1, safeH)
        val left = ((fx - fracW / 2f) * safeW).roundToInt().coerceIn(0, (safeW - cropW).coerceAtLeast(0))
        val top = ((fy - fracH / 2f) * safeH).roundToInt().coerceIn(0, (safeH - cropH).coerceAtLeast(0))

        return Rect(left, top, left + cropW, top + cropH)
    }

    /**
     * Applies rotation + crop to [source] directly in memory.
     */
    fun cropRotatedBitmap(
        source: Bitmap,
        state: ImageCropState
    ): Bitmap {
        val rotated = ImageRotationHelper.rotateBitmap(source, state.rotationDegrees)
        val rect = computeCropRectPx(rotated.width, rotated.height, state)
        val isFullFrame = rect.left == 0 && rect.top == 0 &&
            rect.width() == rotated.width && rect.height() == rotated.height
        val cropped = if (isFullFrame) {
            rotated
        } else {
            Bitmap.createBitmap(rotated, rect.left, rect.top, rect.width(), rect.height())
        }
        if (rotated !== source && cropped !== rotated && !rotated.isRecycled) {
            rotated.recycle()
        }
        return cropped
    }

    /**
     * Decodes the original source image at high resolution, applies rotation + crop,
     * verifies storage space, writes a durable JPEG file, and returns both preview bitmap & file.
     */
    fun renderAndSaveCroppedImage(
        context: Context,
        state: ImageCropState,
        fileNamePrefix: String = "crop"
    ): CropExecutionResult {
        return try {
            val dir = File(context.filesDir, "pending_media/product_images").apply { mkdirs() }
            if (dir.usableSpace in 1L until MIN_REQUIRED_STORAGE_BYTES) {
                return CropExecutionResult.Failure(
                    "Insufficient device storage to save the adjusted image. Free up a little space and try again."
                )
            }

            val baseBitmap = decodeSourceHighRes(context, state)
                ?: return CropExecutionResult.Failure(
                    "Could not load the source photo for cropping. Your original image was kept safely."
                )

            val cropped = cropRotatedBitmap(baseBitmap, state)
            if (cropped !== baseBitmap && !baseBitmap.isRecycled) {
                baseBitmap.recycle()
            }

            val safePrefix = fileNamePrefix
                .filter { it.isLetterOrDigit() || it == '_' || it == '-' }
                .ifBlank { "crop" }
            val targetFile = File(
                dir,
                "${safePrefix}_${UUID.randomUUID().toString().take(8)}_${System.currentTimeMillis()}.jpg"
            )

            val compressedOk = FileOutputStream(targetFile).use { out ->
                cropped.compress(Bitmap.CompressFormat.JPEG, 94, out)
            }
            if (!compressedOk || !targetFile.exists() || targetFile.length() <= 0L) {
                runCatching { targetFile.delete() }
                return CropExecutionResult.Failure("Failed to save the cropped image. Please try again.")
            }

            // Keep a display-sized preview copy in memory so Compose UI stays fast & OOM-safe.
            val displayBitmap = downscaleIfNeeded(cropped, ImageRotationHelper.DEFAULT_MAX_DIMENSION_PX)
            if (displayBitmap !== cropped && !cropped.isRecycled) {
                cropped.recycle()
            }

            CropExecutionResult.Success(bitmap = displayBitmap, savedFile = targetFile)
        } catch (oom: OutOfMemoryError) {
            Log.e(TAG, "OutOfMemory while cropping image", oom)
            CropExecutionResult.Failure("Image is too large for available memory. Try zooming less or choosing a smaller photo.")
        } catch (io: IOException) {
            Log.e(TAG, "IO failure while saving cropped image", io)
            val msg = if (io.message?.contains("ENOSPC", ignoreCase = true) == true) {
                "Insufficient storage space to save the cropped photo."
            } else {
                "Could not save adjusted image (${io.message ?: "storage error"})."
            }
            CropExecutionResult.Failure(msg)
        } catch (sec: SecurityException) {
            Log.e(TAG, "Security error reading source photo", sec)
            CropExecutionResult.Failure("Permission lost to read this photo. Please re-pick it from your gallery.")
        } catch (t: Throwable) {
            Log.e(TAG, "Unexpected crop error", t)
            CropExecutionResult.Failure("Image adjustment failed. Your original photo was preserved.")
        }
    }

    /** Loads a preview bitmap for the editor from either local URI or fallback drawable resource. */
    fun loadEditorPreviewBitmap(context: Context, state: ImageCropState): Bitmap? {
        return when {
            state.sourceUri.isNotBlank() -> {
                val uri = parseUri(state.sourceUri) ?: return null
                ImageRotationHelper.decodeAutoOrientedBitmap(
                    context = context,
                    uri = uri,
                    maxDimensionPx = ImageRotationHelper.DEFAULT_MAX_DIMENSION_PX
                )
            }
            state.fallbackResId != null -> {
                BitmapFactory.decodeResource(context.resources, state.fallbackResId)
            }
            else -> null
        }
    }

    private fun decodeSourceHighRes(context: Context, state: ImageCropState): Bitmap? {
        return when {
            state.sourceUri.isNotBlank() -> {
                val uri = parseUri(state.sourceUri) ?: return null
                ImageRotationHelper.decodeAutoOrientedBitmap(
                    context = context,
                    uri = uri,
                    maxDimensionPx = HIGH_RES_MAX_DIMENSION_PX
                )
            }
            state.fallbackResId != null -> {
                BitmapFactory.decodeResource(context.resources, state.fallbackResId)
            }
            else -> null
        }
    }

    private fun downscaleIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        if (bitmap.width <= maxDim && bitmap.height <= maxDim) return bitmap
        val ratio = bitmap.width.toFloat() / bitmap.height.toFloat().coerceAtLeast(1f)
        val (tw, th) = if (bitmap.width >= bitmap.height) {
            maxDim to (maxDim / ratio).roundToInt().coerceAtLeast(1)
        } else {
            (maxDim * ratio).roundToInt().coerceAtLeast(1) to maxDim
        }
        return Bitmap.createScaledBitmap(bitmap, tw, th, true)
    }

    private fun parseUri(raw: String): Uri? {
        val clean = raw.trim()
        if (clean.isBlank()) return null
        return if (clean.startsWith("/")) Uri.fromFile(File(clean)) else Uri.parse(clean)
    }

    private fun openUriStream(context: Context, uri: Uri) = when {
        uri.scheme == "file" && uri.path != null -> File(uri.path!!).takeIf { it.exists() }?.inputStream()
        uri.scheme == null && uri.toString().startsWith("/") -> File(uri.toString()).takeIf { it.exists() }?.inputStream()
        else -> context.contentResolver.openInputStream(uri)
    }
}
