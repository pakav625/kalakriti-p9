package com.example.data.supabase

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import com.example.BuildConfig
import java.util.concurrent.TimeUnit

/**
 * Central Supabase configuration reading strictly from BuildConfig (Secrets Gradle Plugin).
 * Uses ONLY the public project URL and publishable/anon key.
 * Authentication is handled exclusively by Firebase Auth (Google Sign-In via Credential Manager),
 * and Firebase ID tokens are forwarded as `Authorization: Bearer <id_token>` for Supabase RLS,
 * Storage, and Realtime. Never embed a Supabase service_role key or secret in the Android client.
 */
object SupabaseConfig {
    const val PRODUCT_IMAGES_BUCKET = "product-images"
    const val PROFILE_IMAGES_BUCKET = "profile-images"
    const val ENHANCED_IMAGES_BUCKET = "enhanced-images"

    /** Tables subscribed to Supabase Realtime postgres_changes. */
    val REALTIME_TABLES: List<String> = listOf(
        "enquiries",
        "conversations",
        "notifications",
        "orders"
    )

    val url: String
        get() = BuildConfig.SUPABASE_URL.trim().trimEnd('/')

    val publishableKey: String
        get() = BuildConfig.SUPABASE_PUBLISHABLE_KEY.trim()

    val isConfigured: Boolean
        get() = isConfigured(url, publishableKey)

    fun isConfigured(rawUrl: String, rawKey: String): Boolean {
        val u = rawUrl.trim().trimEnd('/')
        val k = rawKey.trim()
        val validUrl = u.startsWith("https://") && !u.contains("YOUR_PROJECT_REF", ignoreCase = true)
        val validKey = k.length >= 20 && !k.contains("YOUR_SUPABASE_PUBLISHABLE_KEY", ignoreCase = true)
        return validUrl && validKey
    }

    /**
     * Builds the Supabase Realtime Phoenix Channels WebSocket endpoint URL:
     * `wss://<host>/realtime/v1/websocket?apikey=<key>&vsn=1.0.0`
     */
    fun buildRealtimeWebSocketUrl(
        baseUrl: String = url,
        apiKey: String = publishableKey
    ): String {
        val normalized = baseUrl.trim().trimEnd('/')
        require(normalized.startsWith("https://")) {
            "SUPABASE_URL must start with https:// to open a secure Realtime WebSocket."
        }
        require(apiKey.isNotBlank()) {
            "SUPABASE_PUBLISHABLE_KEY must not be blank for Realtime."
        }
        val httpUrl = "$normalized/realtime/v1/websocket".toHttpUrlOrNull()
            ?: error("Invalid Supabase URL for Realtime WebSocket.")
        val encoded = httpUrl.newBuilder()
            .addQueryParameter("apikey", apiKey.trim())
            .addQueryParameter("vsn", "1.0.0")
            .build()
            .toString()
        return encoded.replaceFirst("https://", "wss://")
    }

    /** Sanitizes an identifier used as a Storage folder or object key segment. */
    fun sanitizeStorageSegment(raw: String): String {
        val cleaned = raw.trim().filter { it.isLetterOrDigit() || it == '-' || it == '_' }
        require(cleaned.isNotEmpty()) { "Storage path segment must not be empty." }
        return cleaned
    }

    /** Deterministic public URL for a user's uploaded profile photo in `profile-images`. */
    fun publicAvatarUrl(userId: String): String? {
        if (!isConfigured || userId.isBlank()) return null
        if (userId.startsWith("seller_demo_") || userId.startsWith("buyer_demo_")) return null
        val safeUser = runCatching { sanitizeStorageSegment(userId) }.getOrNull() ?: return null
        return "$url/storage/v1/object/public/$PROFILE_IMAGES_BUCKET/$safeUser/avatar.jpg"
    }

    // Shared HTTP client without body logging so ID tokens and PII are never written to logcat.
    val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .pingInterval(25, TimeUnit.SECONDS)
            .build()
    }
}
