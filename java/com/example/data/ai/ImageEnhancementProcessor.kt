package com.example.data.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import com.example.domain.model.ImageEnhancementPreset
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Pure on-device studio photo enhancement engine for Kalakruti craft listings.
 *
 * Replaces basic flat ColorMatrix shifts and milky haze overlays with:
 * 1. Histogram percentile auto-levels & gentle gray-world white balance
 * 2. Smooth tonal S-curve & highlight-preserving shadow/midtone lift (256-entry LUT)
 * 3. Per-pixel color temperature grading & vibrance (protects already-saturated pigments)
 * 4. 3x3 luminance unsharp-mask detail sharpening with noise coring
 * 5. Optional subtle edge-only vignette for matte gallery polish
 */
object ImageEnhancementProcessor {

    const val PREVIEW_DIMENSION = 640
    const val FULL_RES_DIMENSION = 1600

    private data class PresetParams(
        val autoLevelsStrength: Float,
        val whiteBalanceStrength: Float,
        val gamma: Float,              // < 1 brightens midtones/shadows safely
        val contrast: Float,           // S-curve strength (0 = linear, 0.25 = strong)
        val shadowLift: Float,         // 0..255 subtle floor lift (for matte look)
        val saturation: Float,         // global saturation multiplier
        val vibrance: Float,           // extra boost for muted pixels
        val warmth: Float,             // -1 (cool daylight) .. +1 (golden heritage)
        val tint: Float,               // -1 (green) .. +1 (magenta)
        val sharpenAmount: Float,      // unsharp mask strength
        val sharpenThreshold: Int,     // noise coring threshold in luma levels (0..255)
        val vignetteStrength: Float,   // subtle edge-only darkening (0 = none)
        val highlightRollOff: Float    // 0..1 softens top highlights against clipping
    )

    private fun paramsFor(preset: ImageEnhancementPreset): PresetParams = when (preset) {
        ImageEnhancementPreset.ORIGINAL -> PresetParams(
            autoLevelsStrength = 0f, whiteBalanceStrength = 0f, gamma = 1f, contrast = 0f,
            shadowLift = 0f, saturation = 1f, vibrance = 0f, warmth = 0f, tint = 0f,
            sharpenAmount = 0f, sharpenThreshold = 8, vignetteStrength = 0f, highlightRollOff = 0f
        )
        ImageEnhancementPreset.STUDIO_LIGHT -> PresetParams(
            autoLevelsStrength = 0.65f,
            whiteBalanceStrength = 0.35f,
            gamma = 0.84f,
            contrast = 0.16f,
            shadowLift = 0f,
            saturation = 1.06f,
            vibrance = 0.20f,
            warmth = 0.04f,
            tint = 0f,
            sharpenAmount = 0.42f,
            sharpenThreshold = 6,
            vignetteStrength = 0.06f,
            highlightRollOff = 0.18f
        )
        ImageEnhancementPreset.WARM_HERITAGE -> PresetParams(
            autoLevelsStrength = 0.45f,
            whiteBalanceStrength = 0.15f,
            gamma = 0.90f,
            contrast = 0.22f,
            shadowLift = 0f,
            saturation = 1.14f,
            vibrance = 0.26f,
            warmth = 0.28f,
            tint = 0.04f,
            sharpenAmount = 0.36f,
            sharpenThreshold = 6,
            vignetteStrength = 0.14f,
            highlightRollOff = 0.14f
        )
        ImageEnhancementPreset.CRISP_CLARITY -> PresetParams(
            autoLevelsStrength = 0.72f,
            whiteBalanceStrength = 0.30f,
            gamma = 0.92f,
            contrast = 0.30f,
            shadowLift = 0f,
            saturation = 1.10f,
            vibrance = 0.24f,
            warmth = 0.0f,
            tint = 0f,
            sharpenAmount = 0.92f,
            sharpenThreshold = 4,
            vignetteStrength = 0.04f,
            highlightRollOff = 0.10f
        )
        ImageEnhancementPreset.IVORY_LIFT -> PresetParams(
            autoLevelsStrength = 0.55f,
            whiteBalanceStrength = 0.45f,
            gamma = 0.72f,
            contrast = 0.12f,
            shadowLift = 6f,
            saturation = 1.04f,
            vibrance = 0.18f,
            warmth = 0.03f,
            tint = 0f,
            sharpenAmount = 0.32f,
            sharpenThreshold = 7,
            vignetteStrength = 0f,
            highlightRollOff = 0.28f
        )
        ImageEnhancementPreset.GALLERY_MATTE -> PresetParams(
            autoLevelsStrength = 0.35f,
            whiteBalanceStrength = 0.20f,
            gamma = 0.93f,
            contrast = 0.18f,
            shadowLift = 16f,
            saturation = 0.92f,
            vibrance = 0.14f,
            warmth = 0.12f,
            tint = 0.03f,
            sharpenAmount = 0.28f,
            sharpenThreshold = 7,
            vignetteStrength = 0.22f,
            highlightRollOff = 0.26f
        )
        ImageEnhancementPreset.SOFT_DIFFUSED -> PresetParams(
            autoLevelsStrength = 0.50f,
            whiteBalanceStrength = 0.38f,
            gamma = 0.80f,
            contrast = 0.08f,
            shadowLift = 8f,
            saturation = 1.05f,
            vibrance = 0.22f,
            warmth = -0.10f,
            tint = -0.02f,
            sharpenAmount = 0.24f,
            sharpenThreshold = 7,
            vignetteStrength = 0.05f,
            highlightRollOff = 0.30f
        )
    }

    fun applyPreset(
        source: Bitmap,
        preset: ImageEnhancementPreset,
        maxDimension: Int = PREVIEW_DIMENSION
    ): Bitmap {
        if (preset == ImageEnhancementPreset.ORIGINAL) return source
        val working = ensureMutableArgb(source, maxDimension)
        val width = working.width
        val height = working.height
        if (width <= 0 || height <= 0) return working

        val pixelCount = width * height
        val pixels = IntArray(pixelCount)
        working.getPixels(pixels, 0, width, 0, 0, width, height)

        val params = paramsFor(preset)
        applyPixelPipeline(pixels, width, height, params)

        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        output.setPixels(pixels, 0, width, 0, 0, width, height)

        if (params.vignetteStrength > 0.01f && width >= 16 && height >= 16) {
            drawSubtleEdgeVignette(output, params.vignetteStrength)
        }

        if (working !== source && !working.isRecycled) {
            working.recycle()
        }
        return output
    }

    /** Exposed internally for fast JVM/Robolectric pixel-level unit verification. */
    internal fun applyPixelPipeline(
        pixels: IntArray,
        width: Int,
        height: Int,
        preset: ImageEnhancementPreset
    ) {
        if (preset == ImageEnhancementPreset.ORIGINAL || pixels.isEmpty()) return
        applyPixelPipeline(pixels, width, height, paramsFor(preset))
    }

    private fun ensureMutableArgb(source: Bitmap, maxDimension: Int = PREVIEW_DIMENSION): Bitmap {
        val scaled = if (source.width > maxDimension || source.height > maxDimension) {
            val ratio = source.width.toFloat() / source.height.toFloat().coerceAtLeast(1f)
            val (tw, th) = if (source.width >= source.height) {
                maxDimension to (maxDimension / ratio).roundToInt().coerceAtLeast(1)
            } else {
                (maxDimension * ratio).roundToInt().coerceAtLeast(1) to maxDimension
            }
            Bitmap.createScaledBitmap(source, tw, th, true)
        } else {
            source
        }
        if (scaled.config == Bitmap.Config.ARGB_8888) return scaled
        // Hardware bitmaps (and RGB_565) cannot call getPixels directly; copy cleanly to ARGB_8888.
        val converted = scaled.copy(Bitmap.Config.ARGB_8888, false)
        if (scaled !== source && !scaled.isRecycled) scaled.recycle()
        return converted
    }

    private fun applyPixelPipeline(
        pixels: IntArray,
        width: Int,
        height: Int,
        params: PresetParams
    ) {
        val count = pixels.size
        // Sample up to ~20,000 evenly spaced pixels for instant histogram & white-balance analysis.
        val stride = max(1, count / 20_000)
        val lumaHist = IntArray(256)
        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        var sampleCount = 0

        var i = 0
        while (i < count) {
            val c = pixels[i]
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            val y = ((77 * r + 150 * g + 29 * b) ushr 8).coerceIn(0, 255)
            lumaHist[y]++
            sumR += r
            sumG += g
            sumB += b
            sampleCount++
            i += stride
        }

        val lowPct = percentileFromHistogram(lumaHist, sampleCount, 0.02f)
        val highPct = percentileFromHistogram(lumaHist, sampleCount, 0.985f)

        // Smart adaptive exposure adjustment for dim indoor craft photos.
        val medianPct = percentileFromHistogram(lumaHist, sampleCount, 0.50f)
        val isUnderexposed = medianPct < 115
        val effectiveBlackStrength = if (isUnderexposed) {
            params.autoLevelsStrength * 0.22f
        } else {
            params.autoLevelsStrength
        }
        val targetBlack = (lowPct * effectiveBlackStrength).coerceIn(0f, if (isUnderexposed) 18f else 36f)
        val maxLiftHigh = max(targetBlack + 110f, 255f - (255f - highPct) * params.autoLevelsStrength)
        val targetWhite = maxLiftHigh.coerceIn(175f, 255f)
        val span = max(1f, targetWhite - targetBlack)

        val autoExposureBoost = if (isUnderexposed) {
            ((115f - medianPct) / 195f).coerceIn(0f, 0.34f)
        } else {
            0f
        }
        val effectiveGamma = (params.gamma - autoExposureBoost * params.autoLevelsStrength.coerceAtLeast(0.45f))
            .coerceIn(0.55f, 1.12f)

        // Gentle gray-world white balance gains, clamped tightly to keep heritage hues authentic.
        val avgR = (sumR / sampleCount.coerceAtLeast(1)).toFloat().coerceAtLeast(1f)
        val avgG = (sumG / sampleCount.coerceAtLeast(1)).toFloat().coerceAtLeast(1f)
        val avgB = (sumB / sampleCount.coerceAtLeast(1)).toFloat().coerceAtLeast(1f)
        val avgGray = (avgR + avgG + avgB) / 3f
        val wbR = lerp(1f, (avgGray / avgR).coerceIn(0.86f, 1.16f), params.whiteBalanceStrength)
        val wbG = lerp(1f, (avgGray / avgG).coerceIn(0.90f, 1.10f), params.whiteBalanceStrength)
        val wbB = lerp(1f, (avgGray / avgB).coerceIn(0.86f, 1.16f), params.whiteBalanceStrength)

        // Combine white balance with intentional preset warmth & tint.
        val gainR = wbR * (1f + params.warmth * 0.16f + params.tint * 0.05f)
        val gainG = wbG * (1f + params.warmth * 0.03f - params.tint * 0.06f)
        val gainB = wbB * (1f - params.warmth * 0.18f + params.tint * 0.05f)

        // Build fast 256-entry tonal LUT: levels -> gamma -> S-curve -> roll-off -> shadow floor.
        val lut = IntArray(256)
        for (v in 0..255) {
            var x = ((v - targetBlack) / span).coerceIn(0f, 1f)
            if (effectiveGamma != 1f) {
                x = x.pow(effectiveGamma)
            }
            if (params.contrast > 0f) {
                val sCurve = x * x * (3f - 2f * x)
                x = lerp(x, sCurve, params.contrast)
            }
            if (params.highlightRollOff > 0f && x > 0.72f) {
                val t = (x - 0.72f) / 0.28f
                val compressed = 0.72f + 0.28f * (1f - (1f - t).pow(1f + params.highlightRollOff * 0.9f))
                // Slightly pull extreme whites back for creamy highlight retention.
                x = lerp(x, min(compressed, 0.975f), params.highlightRollOff * 0.55f)
            }
            val lifted = params.shadowLift + x * (255f - params.shadowLift)
            lut[v] = lifted.roundToInt().coerceIn(0, 255)
        }

        // Apply tone LUT, color balance, saturation, and vibrance.
        for (idx in 0 until count) {
            val c = pixels[idx]
            val a = c ushr 24
            var r = lut[(c ushr 16) and 0xFF] * gainR
            var g = lut[(c ushr 8) and 0xFF] * gainG
            var b = lut[c and 0xFF] * gainB

            r = r.coerceIn(0f, 255f)
            g = g.coerceIn(0f, 255f)
            b = b.coerceIn(0f, 255f)

            val luma = 0.299f * r + 0.587f * g + 0.114f * b
            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            val satEst = (maxC - minC) / 255f
            val effectiveSat = params.saturation + params.vibrance * (1f - satEst)

            r = (luma + (r - luma) * effectiveSat).coerceIn(0f, 255f)
            g = (luma + (g - luma) * effectiveSat).coerceIn(0f, 255f)
            b = (luma + (b - luma) * effectiveSat).coerceIn(0f, 255f)

            pixels[idx] = (a shl 24) or (r.roundToInt() shl 16) or (g.roundToInt() shl 8) or b.roundToInt()
        }

        // Real 3x3 luminance unsharp mask for tactile weaving, pottery glaze & metalwork detail.
        if (params.sharpenAmount > 0.01f && width >= 3 && height >= 3) {
            applyUnsharpMaskLuma(
                pixels = pixels,
                width = width,
                height = height,
                amount = params.sharpenAmount,
                threshold = params.sharpenThreshold,
                shadowFloor = params.shadowLift.roundToInt().coerceIn(0, 40)
            )
        }
    }

    private fun applyUnsharpMaskLuma(
        pixels: IntArray,
        width: Int,
        height: Int,
        amount: Float,
        threshold: Int,
        shadowFloor: Int
    ) {
        val count = width * height
        val luma = IntArray(count)
        for (i in 0 until count) {
            val c = pixels[i]
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            luma[i] = (77 * r + 150 * g + 29 * b) ushr 8
        }

        for (y in 1 until height - 1) {
            val row = y * width
            for (x in 1 until width - 1) {
                val idx = row + x
                val center = luma[idx]
                // Smooth 3x3 Gaussian-weighted neighborhood average.
                val blur = (
                    luma[idx - width - 1] + (luma[idx - width] shl 1) + luma[idx - width + 1] +
                        (luma[idx - 1] shl 1) + (center shl 2) + (luma[idx + 1] shl 1) +
                        luma[idx + width - 1] + (luma[idx + width] shl 1) + luma[idx + width + 1]
                    ) ushr 4
                val diff = center - blur
                if (abs(diff) <= threshold) continue

                val delta = (diff * amount).roundToInt().coerceIn(-36, 36)
                val c = pixels[idx]
                val a = c ushr 24
                val r = (((c ushr 16) and 0xFF) + delta).coerceIn(shadowFloor, 255)
                val g = (((c ushr 8) and 0xFF) + delta).coerceIn(shadowFloor, 255)
                val b = ((c and 0xFF) + delta).coerceIn(shadowFloor, 255)
                pixels[idx] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
    }

    private fun drawSubtleEdgeVignette(bitmap: Bitmap, strength: Float) {
        val canvas = Canvas(bitmap)
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        val radius = sqrt(w * w + h * h) * 0.56f
        val edgeAlpha = (strength * 145f).roundToInt().coerceIn(0, 90)
        val midAlpha = (edgeAlpha * 0.30f).roundToInt()
        val shader = RadialGradient(
            w * 0.5f,
            h * 0.48f,
            radius,
            intArrayOf(
                android.graphics.Color.argb(0, 24, 18, 14),
                android.graphics.Color.argb(midAlpha, 24, 18, 14),
                android.graphics.Color.argb(edgeAlpha, 20, 14, 10)
            ),
            floatArrayOf(0.55f, 0.84f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader })
    }

    private fun percentileFromHistogram(hist: IntArray, total: Int, fraction: Float): Int {
        if (total <= 0) return 0
        val target = (total * fraction).roundToInt().coerceIn(1, total)
        var acc = 0
        for (i in 0..255) {
            acc += hist[i]
            if (acc >= target) return i
        }
        return 255
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
