package com.example.domain.model

import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/** Flat estimated shipping charge applied to every Kalakruti order request (INR). */
const val FLAT_SHIPPING_INR: Double = 99.0

data class OrderPriceBreakdown(
    val unitPriceInr: Double,
    val quantity: Int,
    val subtotalInr: Double,
    val shippingInr: Double,
    val grandTotalInr: Double
)

/**
 * Pure Kotlin validation & normalization rules for mandatory Google onboarding
 * and seller WhatsApp contact lookup.
 */
object OnboardingValidation {
    private val PIN_REGEX = Regex("^\\d{6}$")

    fun normalizeWhatsAppDigits(raw: String): String {
        val digitsOnly = raw.filter(Char::isDigit).trimStart('0')
        return when {
            digitsOnly.length == 10 -> "91$digitsOnly"
            digitsOnly.length in 11..15 -> digitsOnly
            else -> ""
        }
    }

    fun isValidWhatsAppNumber(raw: String): Boolean =
        normalizeWhatsAppDigits(raw).length in 11..15

    fun validateFullName(raw: String): String? =
        if (raw.trim().length < 2) "Please enter your full name." else null

    fun validateWhatsAppNumber(raw: String): String? = when {
        raw.trim().isEmpty() -> "Please enter your WhatsApp number."
        !isValidWhatsAppNumber(raw) -> "Enter a valid 10–15 digit WhatsApp number (e.g. +91 98765 43210)."
        else -> null
    }

    fun validateShippingAddress(raw: String): String? =
        if (raw.trim().length < 8) "Please enter your complete street/shipping address." else null

    fun validateCity(raw: String): String? =
        if (raw.trim().length < 2) "Please enter your city." else null

    fun validateState(raw: String): String? =
        if (raw.trim().length < 2) "Please enter your state." else null

    fun validatePinCode(raw: String): String? {
        val trimmed = raw.trim()
        return when {
            trimmed.isEmpty() -> "Please enter your 6-digit PIN code."
            !PIN_REGEX.matches(trimmed) -> "PIN code must be exactly 6 digits."
            else -> null
        }
    }

    fun isProfileComplete(profile: UserProfile?): Boolean {
        if (profile == null) return false
        return profile.isOnboarded &&
            validateFullName(profile.fullName) == null &&
            validateWhatsAppNumber(profile.phoneNumber) == null &&
            validateShippingAddress(profile.shippingAddress) == null &&
            validateCity(profile.city) == null &&
            validateState(profile.state) == null &&
            validatePinCode(profile.pinCode) == null
    }
}

/**
 * Pure Kotlin pricing & reference helpers for WhatsApp order requests.
 */
object OrderPricing {
    fun compute(unitPriceInr: Double, quantity: Int): OrderPriceBreakdown {
        val safeUnit = unitPriceInr.coerceAtLeast(0.0)
        val safeQty = quantity.coerceAtLeast(1)
        val subtotal = safeUnit * safeQty
        val shipping = FLAT_SHIPPING_INR
        return OrderPriceBreakdown(
            unitPriceInr = safeUnit,
            quantity = safeQty,
            subtotalInr = subtotal,
            shippingInr = shipping,
            grandTotalInr = subtotal + shipping
        )
    }

    fun validateQuantity(requestedQty: Int, availableStock: Int): String? = when {
        availableStock <= 0 -> "This item is currently out of stock."
        requestedQty < 1 -> "Quantity must be at least 1."
        requestedQty > availableStock -> "Only $availableStock item${if (availableStock == 1) "" else "s"} available."
        else -> null
    }

    fun generateOrderReference(
        nowMillis: Long = System.currentTimeMillis(),
        suffix: String = UUID.randomUUID().toString().replace("-", "").take(4).uppercase(Locale.US)
    ): String {
        val dateStamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(nowMillis))
        val cleanSuffix = suffix.filter { it.isLetterOrDigit() }.uppercase(Locale.US).padEnd(4, 'X').take(4)
        return "KK-$dateStamp-$cleanSuffix"
    }
}

/**
 * Safely formats and URL-encodes WhatsApp order request messages.
 * Never concatenates unescaped user text into URLs.
 */
object WhatsAppOrderFormatter {
    fun formatRupees(amount: Double): String {
        val nf = NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
            maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
            minimumFractionDigits = 0
        }
        return "₹${nf.format(amount)}"
    }

    fun buildOrderMessage(
        order: OrderRequest,
        buyerWhatsApp: String = ""
    ): String = buildString {
        appendLine("Namaste ${order.sellerName},")
        appendLine("I would like to place an order request on Kalakriti:")
        appendLine()
        appendLine("Order Ref: ${order.displayReference}")
        appendLine("Product: ${order.productTitle}")
        appendLine("Unit Price: ${formatRupees(order.unitPriceInr)}")
        appendLine("Quantity: ${order.quantity}")
        appendLine("Subtotal: ${formatRupees(order.subtotalInr)}")
        appendLine("Estimated Shipping: ${formatRupees(order.shippingInr)} (Flat)")
        appendLine("Estimated Grand Total: ${formatRupees(order.grandTotalInr)}")
        appendLine()
        appendLine("Buyer: ${order.buyerName}")
        if (buyerWhatsApp.isNotBlank()) {
            appendLine("Buyer WhatsApp: ${buyerWhatsApp.trim()}")
        }
        appendLine("Shipping Address: ${order.shippingAddress.trim()}")
        if (order.buyerNote.isNotBlank()) {
            appendLine("Note: ${order.buyerNote.trim()}")
        }
        appendLine()
        append("Status: Pending your confirmation. Please confirm availability & payment details.")
    }

    /**
     * Builds a safe, strictly encoded HTTPS WhatsApp handoff URL (`api.whatsapp.com/send`).
     * Returns null if the seller phone number is invalid.
     */
    fun buildWhatsAppUrl(
        rawSellerPhone: String,
        message: String
    ): String? {
        val normalizedPhone = OnboardingValidation.normalizeWhatsAppDigits(rawSellerPhone)
        if (normalizedPhone.isBlank()) return null
        val encodedText = URLEncoder.encode(message, StandardCharsets.UTF_8.name())
            .replace("+", "%20")
        return "https://api.whatsapp.com/send?phone=$normalizedPhone&text=$encodedText"
    }
}

/**
 * Formats polite, professional SMS text for order status updates between Indian artisans and buyers.
 */
object OrderSmsFormatter {
    fun buildSmsMessage(order: OrderRequest, sellerName: String): String = buildString {
        append("Namaste ${order.buyerName}, ")
        val studio = sellerName.ifBlank { order.sellerName }
        when (order.status) {
            OrderStatus.REQUESTED -> {
                append("this is $studio from Kalakriti regarding your order request ${order.displayReference} for \"${order.productTitle}\" (Qty: ${order.quantity}, Total: ${WhatsAppOrderFormatter.formatRupees(order.grandTotalInr)}). We have received your order request and are confirming availability.")
            }
            OrderStatus.CONFIRMED -> {
                append("your Kalakriti order ${order.displayReference} for \"${order.productTitle}\" has been CONFIRMED by $studio. We are carefully handcrafting and preparing your items.")
            }
            OrderStatus.PACKED -> {
                append("your Kalakriti order ${order.displayReference} for \"${order.productTitle}\" is now PACKED and prepared for courier dispatch by $studio.")
            }
            OrderStatus.SHIPPED -> {
                append("your Kalakriti order ${order.displayReference} for \"${order.productTitle}\" has been DISPATCHED by $studio.")
                if (order.trackingNote.isNotBlank()) {
                    append(" Tracking: ${order.trackingNote.trim()}.")
                }
            }
            OrderStatus.DELIVERED -> {
                append("your Kalakriti order ${order.displayReference} for \"${order.productTitle}\" has been DELIVERED. Thank you for supporting Indian artisans on Kalakriti!")
            }
            OrderStatus.CANCELLED -> {
                append("your Kalakriti order request ${order.displayReference} for \"${order.productTitle}\" has been cancelled by $studio.")
            }
        }
    }

    fun buildBuyerSmsMessage(order: OrderRequest): String = buildString {
        append("Namaste ${order.sellerName}, I have placed an order request on Kalakriti: ")
        append("Order Ref: ${order.displayReference}, ")
        append("Product: ${order.productTitle}, ")
        append("Qty: ${order.quantity}, ")
        append("Total: ${WhatsAppOrderFormatter.formatRupees(order.grandTotalInr)}, ")
        append("Address: ${order.shippingAddress.trim()}. ")
        append("Please confirm availability & payment details. Thank you!")
    }
}

