package com.example.ui.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.domain.model.Product
import com.example.ui.components.formatInr
import java.io.File
import java.io.FileOutputStream

/**
 * Renders a shareable heritage-styled Kalakruti craft listing card (1080×1350)
 * and opens the Android Sharesheet via FileProvider.
 */
object ShareCardHelper {

    fun shareProductCard(context: Context, product: Product) {
        val bitmap = renderProductCard(context, product)
        val cacheDir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val file = File(cacheDir, "kalakruti_${product.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareText = buildString {
            append(product.title)
            append("\n")
            append(formatInr(product.priceInr))
            append(" • ")
            append(product.category.displayName)
            append("\nBy ")
            append(product.sellerName)
            if (product.sellerLocation.isNotBlank()) {
                append(", ")
                append(product.sellerLocation)
            }
            if (product.averageRating > 0.0 && product.reviewCount > 0) {
                append("\n★ ${"%.1f".format(product.averageRating)} (${product.reviewCount} reviews)")
            }
            append("\n\nDiscovered on Kalakriti — Authentic Indian Crafts")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, shareText)
            putExtra(Intent.EXTRA_SUBJECT, product.title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Craft Card"))
    }

    private fun renderProductCard(context: Context, product: Product): Bitmap {
        val width = 1080
        val height = 1350
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Warm Ivory canvas background
        canvas.drawColor(Color.parseColor("#FAF6F0"))

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E3D7C5")
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        canvas.drawRoundRect(RectF(36f, 36f, width - 36f, height - 36f), 40f, 40f, borderPaint)

        // Brand Header
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B242B")
            textSize = 44f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("KALAKRITI", width / 2f, 118f, brandPaint)

        val taglinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B08D57")
            textSize = 24f
            letterSpacing = 0.14f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("HANDCRAFTED IN INDIA", width / 2f, 158f, taglinePaint)

        // Product Image frame
        val imageRect = RectF(84f, 200f, width - 84f, 840f)
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F1E9DC")
        }
        canvas.drawRoundRect(imageRect, 32f, 32f, cardFill)

        val photo = loadProductBitmap(context, product)
        if (photo != null) {
            val path = android.graphics.Path().apply {
                addRoundRect(imageRect, 32f, 32f, android.graphics.Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(path)
            val srcRatio = photo.width.toFloat() / photo.height.coerceAtLeast(1)
            val dstRatio = imageRect.width() / imageRect.height()
            val dstRect = if (srcRatio > dstRatio) {
                val scaledW = imageRect.height() * srcRatio
                val offsetX = (scaledW - imageRect.width()) / 2f
                RectF(imageRect.left - offsetX, imageRect.top, imageRect.right + offsetX, imageRect.bottom)
            } else {
                val scaledH = imageRect.width() / srcRatio
                val offsetY = (scaledH - imageRect.height()) / 2f
                RectF(imageRect.left, imageRect.top - offsetY, imageRect.right, imageRect.bottom + offsetY)
            }
            canvas.drawBitmap(photo, null, dstRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
        }

        // Category pill
        val chipText = product.category.displayName.uppercase()
        val chipTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#3E2C23")
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val chipWidth = chipTextPaint.measureText(chipText) + 48f
        val chipRect = RectF(84f, 882f, 84f + chipWidth, 934f)
        canvas.drawRoundRect(chipRect, 26f, 26f, cardFill)
        canvas.drawText(chipText, chipRect.left + 24f, chipRect.centerY() + 8f, chipTextPaint)

        // Title (wrapped cleanly)
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2B1B17")
            textSize = 54f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val titleLayout = StaticLayout.Builder
            .obtain(product.title, 0, product.title.length, titlePaint, width - 168)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(2)
            .build()
        canvas.save()
        canvas.translate(84f, 964f)
        titleLayout.draw(canvas)
        canvas.restore()

        val afterTitleY = 964f + titleLayout.height + 24f

        // Price
        val pricePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B242B")
            textSize = 58f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(formatInr(product.priceInr), 84f, afterTitleY + 46f, pricePaint)

        // Rating badge on right if rated
        if (product.averageRating > 0.0 && product.reviewCount > 0) {
            val ratingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#B08D57")
                textSize = 34f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(
                "★ ${"%.1f".format(product.averageRating)} (${product.reviewCount})",
                width - 84f,
                afterTitleY + 40f,
                ratingPaint
            )
        }

        // Seller row
        val sellerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6F5D52")
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val sellerLine = buildString {
            append("Crafted by ${product.sellerName}")
            if (product.sellerLocation.isNotBlank()) {
                append("  •  ${product.sellerLocation}")
            }
        }
        canvas.drawText(sellerLine, 84f, 1236f, sellerPaint)

        // Divider + Footer
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E3D7C5")
            strokeWidth = 2f
        }
        canvas.drawLine(84f, 1266f, width - 84f, 1266f, linePaint)

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8D7A6E")
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Authentic Artisan Marketplace • Kalakriti", width / 2f, 1304f, footerPaint)

        return bitmap
    }

    private fun loadProductBitmap(context: Context, product: Product): Bitmap? {
        product.localImageUri?.takeIf { it.isNotBlank() && !it.startsWith("http") }?.let { raw ->
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(raw))?.use { stream ->
                    return BitmapFactory.decodeStream(stream)
                }
            }
        }
        product.imageResId?.let { resId ->
            runCatching {
                return BitmapFactory.decodeResource(context.resources, resId)
            }
        }
        return null
    }
}
