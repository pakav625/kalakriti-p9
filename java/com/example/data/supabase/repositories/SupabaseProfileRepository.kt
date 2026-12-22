package com.example.data.supabase.repositories

import com.example.data.repository.DataError
import com.example.data.repository.DataResult
import com.example.data.repository.ProfileRepository
import com.example.data.supabase.SupabaseRestClient
import com.example.data.supabase.repositories.SupabaseMappers.toProfileJson
import com.example.data.supabase.repositories.SupabaseMappers.toUserProfile
import com.example.domain.model.UserProfile
import org.json.JSONObject
import java.util.UUID

private const val TABLE_PROFILES = "profiles"
private const val TABLE_NOTIFICATIONS = "notifications"
private const val PROFILE_META_TYPE = "PROFILE_META"
private const val PROFILE_META_ADDRESS_REF = "SHIPPING_ADDRESS_V1"

private data class SavedAddressMeta(
    val shippingAddress: String = "",
    val city: String = "",
    val state: String = "",
    val pinCode: String = ""
)

/** Supabase PostgreSQL repository for `public.profiles`. */
class SupabaseProfileRepository(
    private val client: SupabaseRestClient
) : ProfileRepository {

    @Volatile
    private var legacyAddressSchemaDetected: Boolean = false

    @Volatile
    private var sellerWhatsAppRpcUnavailable: Boolean = false

    fun resetRpcAvailability() {
        sellerWhatsAppRpcUnavailable = false
    }

    override suspend fun getProfile(userId: String): DataResult<UserProfile?> {
        if (userId.isBlank()) {
            return DataResult.Error(DataError.Validation("Invalid user ID."))
        }
        val profileRes = client.getSingleOrNull(
            table = TABLE_PROFILES,
            queryParams = listOf(
                "id" to "eq.$userId",
                "select" to "*"
            )
        ).map { json ->
            if (json != null) {
                legacyAddressSchemaDetected = !(json.has("shipping_address") &&
                    json.has("city") &&
                    json.has("state") &&
                    json.has("pin_code"))
            }
            json?.toUserProfile()
        }
        if (profileRes !is DataResult.Success) return profileRes
        val loaded = profileRes.data ?: return DataResult.Success(null)
        val needsAddressRestore = legacyAddressSchemaDetected ||
            loaded.shippingAddress.isBlank() ||
            loaded.city.isBlank() ||
            loaded.state.isBlank() ||
            loaded.pinCode.isBlank()
        if (!needsAddressRestore) return DataResult.Success(loaded)

        val meta = loadSavedAddressMeta(userId) ?: return DataResult.Success(loaded)
        val restoredCity = loaded.city.ifBlank { meta.city }
        val restoredState = loaded.state.ifBlank { meta.state }
        val restoredStudio = loaded.studioOrCity.ifBlank {
            listOf(restoredCity, restoredState).filter { it.isNotBlank() }.joinToString(", ")
        }
        return DataResult.Success(
            loaded.copy(
                shippingAddress = loaded.shippingAddress.ifBlank { meta.shippingAddress },
                city = restoredCity,
                state = restoredState,
                pinCode = loaded.pinCode.ifBlank { meta.pinCode },
                studioOrCity = restoredStudio
            )
        )
    }

    override suspend fun getProfilesByIds(userIds: List<String>): DataResult<List<UserProfile>> {
        val cleanIds = userIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) {
            return DataResult.Success(emptyList())
        }
        return client.getArray(
            table = TABLE_PROFILES,
            queryParams = listOf(
                "id" to "in.(${cleanIds.joinToString(",") { "\"${it.replace("\"", "")}\"" }})",
                "select" to "id,full_name,role,studio_or_city,craft_specialty,avatar_url,is_onboarded,auth_method,years_of_experience"
            )
        ).map { arr -> (0 until arr.length()).map { arr.getJSONObject(it).toUserProfile() } }
    }

    override suspend fun getSellerWhatsAppNumber(sellerId: String): DataResult<String?> {
        val cleanId = sellerId.trim()
        if (cleanId.isBlank()) {
            return DataResult.Error(DataError.Validation("Seller ID is required."))
        }
        if (!sellerWhatsAppRpcUnavailable) {
            val rpcResult = client.rpcScalarText(
                functionName = "get_seller_whatsapp",
                payload = JSONObject().put("target_seller_id", cleanId),
                requireAuth = true
            )
            when (rpcResult) {
                is DataResult.Success -> return rpcResult
                is DataResult.Error -> {
                    if (SupabaseMappers.isMissingFunctionError(rpcResult.error)) {
                        sellerWhatsAppRpcUnavailable = true
                        android.util.Log.w(
                            "SupabaseProfileRepo",
                            "get_seller_whatsapp RPC unavailable (${rpcResult.error.serverErrorCode}); falling back to scoped profile query."
                        )
                    } else {
                        return rpcResult
                    }
                }
            }
        }
        return client.getSingleOrNull(
            table = TABLE_PROFILES,
            queryParams = listOf(
                "id" to "eq.$cleanId",
                "role" to "eq.SELLER",
                "select" to "phone_number"
            )
        ).map { json ->
            json?.optString("phone_number")
                ?.trim()
                ?.takeIf { it.isNotBlank() && it != "null" }
        }
    }

    override suspend fun upsertProfile(profile: UserProfile): DataResult<UserProfile> {
        if (profile.id.isBlank()) {
            return DataResult.Error(DataError.Validation("User ID is required to save profile."))
        }
        val includeExtended = !legacyAddressSchemaDetected
        val firstAttempt = client.upsertReturning(
            table = TABLE_PROFILES,
            payload = profile.toProfileJson(includeExtendedAddressFields = includeExtended),
            onConflict = "id"
        ).map { json -> mergeExtendedAddressIfMissing(json.toUserProfile(), profile) }

        val finalRes = if (includeExtended && firstAttempt is DataResult.Error && SupabaseMappers.isMissingColumnError(firstAttempt.error)) {
            legacyAddressSchemaDetected = true
            android.util.Log.w(
                "SupabaseProfileRepo",
                "profiles table missing extended address columns (${firstAttempt.error.serverErrorCode}); retrying with legacy schema."
            )
            client.upsertReturning(
                table = TABLE_PROFILES,
                payload = profile.toProfileJson(includeExtendedAddressFields = false),
                onConflict = "id"
            ).map { json -> mergeExtendedAddressIfMissing(json.toUserProfile(), profile) }
        } else {
            firstAttempt
        }

        if (finalRes is DataResult.Success && hasAddressFields(profile)) {
            saveAddressMeta(profile)
        }
        return finalRes
    }

    private fun hasAddressFields(profile: UserProfile): Boolean =
        profile.shippingAddress.isNotBlank() ||
            profile.city.isNotBlank() ||
            profile.state.isNotBlank() ||
            profile.pinCode.isNotBlank()

    private fun addressMetaRowId(userId: String): String =
        UUID.nameUUIDFromBytes("kalakruti_addr_meta_$userId".toByteArray(Charsets.UTF_8)).toString()

    private suspend fun loadSavedAddressMeta(userId: String): SavedAddressMeta? {
        val res = client.getSingleOrNull(
            table = TABLE_NOTIFICATIONS,
            queryParams = listOf(
                "user_id" to "eq.$userId",
                "type" to "eq.$PROFILE_META_TYPE",
                "reference_id" to "eq.$PROFILE_META_ADDRESS_REF",
                "select" to "body",
                "order" to "created_at.desc"
            )
        )
        val rawBody = res.getOrNull()?.optString("body")?.takeIf { it.isNotBlank() } ?: return null
        return runCatching {
            val obj = JSONObject(rawBody)
            SavedAddressMeta(
                shippingAddress = obj.optString("shippingAddress").trim(),
                city = obj.optString("city").trim(),
                state = obj.optString("state").trim(),
                pinCode = obj.optString("pinCode").trim()
            )
        }.getOrNull()
    }

    private suspend fun saveAddressMeta(profile: UserProfile) {
        val bodyJson = JSONObject()
            .put("shippingAddress", profile.shippingAddress.trim())
            .put("city", profile.city.trim())
            .put("state", profile.state.trim())
            .put("pinCode", profile.pinCode.trim())
            .toString()
        val payload = JSONObject()
            .put("id", addressMetaRowId(profile.id))
            .put("user_id", profile.id)
            .put("title", "Saved Address")
            .put("body", bodyJson)
            .put("type", PROFILE_META_TYPE)
            .put("reference_id", PROFILE_META_ADDRESS_REF)
            .put("is_read", true)
        val res = client.upsertReturning(
            table = TABLE_NOTIFICATIONS,
            payload = payload,
            onConflict = "id"
        )
        if (res is DataResult.Error) {
            android.util.Log.w(
                "SupabaseProfileRepo",
                "Could not mirror address metadata (${res.error.formatCodeLabel()}): ${res.error.userMessage}"
            )
        }
    }

    private fun mergeExtendedAddressIfMissing(remote: UserProfile, requested: UserProfile): UserProfile =
        remote.copy(
            shippingAddress = remote.shippingAddress.ifBlank { requested.shippingAddress.trim() },
            city = remote.city.ifBlank { requested.city.trim() },
            state = remote.state.ifBlank { requested.state.trim() },
            pinCode = remote.pinCode.ifBlank { requested.pinCode.trim() }
        )

    override suspend fun deleteProfile(userId: String): DataResult<Unit> {
        if (userId.isBlank()) {
            return DataResult.Error(DataError.Validation("Invalid user ID."))
        }
        return client.delete(
            table = TABLE_PROFILES,
            queryParams = listOf("id" to "eq.$userId")
        )
    }
}
