package com.example

import com.example.data.ai.ImageEnhancementProcessor
import com.example.domain.model.ImageEnhancementPreset
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ImageEnhancementProcessorTest {

    private fun pack(r: Int, g: Int, b: Int): Int =
        (0xFF shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

    private fun luma(argb: Int): Double {
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        return 0.299 * r + 0.587 * g + 0.114 * b
    }

    private fun buildUnderexposedCraftGrid(width: Int = 32, height: Int = 32): IntArray {
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val isPattern = (x in 10..21 && y in 10..21 && ((x + y) % 3 == 0))
                val base = if (isPattern) 92 else 48
                pixels[y * width + x] = pack(base + 4, base, base - 2)
            }
        }
        return pixels
    }

    private fun meanAbsDiff(a: IntArray, b: IntArray): Double {
        var total = 0.0
        for (i in a.indices) {
            total += abs(((a[i] ushr 16) and 0xFF) - ((b[i] ushr 16) and 0xFF))
            total += abs(((a[i] ushr 8) and 0xFF) - ((b[i] ushr 8) and 0xFF))
            total += abs((a[i] and 0xFF) - (b[i] and 0xFF))
        }
        return total / (a.size * 3.0)
    }

    private fun meanWarmth(pixels: IntArray): Double =
        pixels.sumOf { ((it ushr 16) and 0xFF) - (it and 0xFF) }.toDouble() / pixels.size

    @Test
    fun originalPresetLeavesPixelsUnchanged() {
        val original = buildUnderexposedCraftGrid()
        val copy = original.copyOf()
        ImageEnhancementProcessor.applyPixelPipeline(copy, 32, 32, ImageEnhancementPreset.ORIGINAL)
        assertArrayEquals(original, copy)
    }

    @Test
    fun allEnhancementPresetsProduceVisibleAdjustments() {
        val original = buildUnderexposedCraftGrid()
        for (preset in ImageEnhancementPreset.entries) {
            if (preset == ImageEnhancementPreset.ORIGINAL) continue
            val copy = original.copyOf()
            ImageEnhancementProcessor.applyPixelPipeline(copy, 32, 32, preset)
            val diff = meanAbsDiff(original, copy)
            assertTrue("Expected preset $preset to visibly adjust pixels (diff=$diff)", diff > 8.0)
        }
    }

    @Test
    fun studioAndIvoryLiftBrightenUnderexposedImages() {
        val original = buildUnderexposedCraftGrid()
        val baseLuma = original.map(::luma).average()

        val studio = original.copyOf()
        ImageEnhancementProcessor.applyPixelPipeline(studio, 32, 32, ImageEnhancementPreset.STUDIO_LIGHT)
        assertTrue(studio.map(::luma).average() > baseLuma + 12.0)

        val ivory = original.copyOf()
        ImageEnhancementProcessor.applyPixelPipeline(ivory, 32, 32, ImageEnhancementPreset.IVORY_LIFT)
        assertTrue(ivory.map(::luma).average() > studio.map(::luma).average() - 5.0)
    }

    @Test
    fun warmHeritageIsWarmerThanSoftDiffusedDaylight() {
        val neutral = IntArray(16 * 16) { pack(120, 120, 120) }
        val warm = neutral.copyOf()
        val daylight = neutral.copyOf()

        ImageEnhancementProcessor.applyPixelPipeline(warm, 16, 16, ImageEnhancementPreset.WARM_HERITAGE)
        ImageEnhancementProcessor.applyPixelPipeline(daylight, 16, 16, ImageEnhancementPreset.SOFT_DIFFUSED)

        assertTrue(
            "Expected WARM_HERITAGE warmth (${meanWarmth(warm)}) > SOFT_DIFFUSED (${meanWarmth(daylight)})",
            meanWarmth(warm) > meanWarmth(daylight) + 15.0
        )
    }

    @Test
    fun crispClarityIncreasesEdgeContrast() {
        val width = 16
        val height = 16
        val pixels = IntArray(width * height) { idx ->
            val x = idx % width
            if (x < width / 2) pack(90, 90, 90) else pack(150, 150, 150)
        }
        val origEdgeJump = abs(luma(pixels[8 * width + 8]) - luma(pixels[8 * width + 7]))
        ImageEnhancementProcessor.applyPixelPipeline(pixels, width, height, ImageEnhancementPreset.CRISP_CLARITY)
        val sharpEdgeJump = abs(luma(pixels[8 * width + 8]) - luma(pixels[8 * width + 7]))
        assertTrue("Expected edge jump $sharpEdgeJump > $origEdgeJump", sharpEdgeJump > origEdgeJump + 20.0)
    }

    @Test
    fun galleryMatteLiftsPureBlackFloor() {
        val dark = IntArray(16 * 16) { idx ->
            if (idx % 2 == 0) pack(0, 0, 0) else pack(200, 200, 200)
        }
        ImageEnhancementProcessor.applyPixelPipeline(dark, 16, 16, ImageEnhancementPreset.GALLERY_MATTE)
        val minLuma = dark.minOf(::luma)
        assertTrue("Expected GALLERY_MATTE shadow floor lift >= 10, got $minLuma", minLuma >= 10.0)
    }

    @Test
    fun handlesTinyBitmapsWithoutCrashing() {
        val single = intArrayOf(pack(80, 90, 100))
        ImageEnhancementProcessor.applyPixelPipeline(single, 1, 1, ImageEnhancementPreset.CRISP_CLARITY)
        assertTrue(single[0] ushr 24 == 0xFF)
    }
}
