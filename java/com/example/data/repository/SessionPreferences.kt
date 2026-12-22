package com.example.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AuthMethod
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.kalakrutiDataStore by preferencesDataStore(name = "kalakruti_session")

data class StoredSession(
    val isAuthenticated: Boolean = false,
    val userId: String = "",
    val role: UserRole? = null,
    val isOnboarded: Boolean = false,
    val fullName: String = "",
    val phoneNumber: String = "",
    val email: String = "",
    val avatarUrl: String? = null,
    val studioOrCity: String = "",
    val bio: String = "",
    val craftSpecialty: String = "",
    val authMethod: AuthMethod = AuthMethod.GOOGLE,
    val appLanguageCode: String = "en",
    val shippingAddress: String = "",
    val city: String = "",
    val state: String = "",
    val pinCode: String = ""
)

/**
 * Local DataStore cache for returning-user role memory and display metadata.
 * Authentication tokens are managed exclusively by Firebase Auth (never stored here).
 */
class SessionPreferences(private val context: Context) {
    private object Keys {
        val IS_AUTHENTICATED = booleanPreferencesKey("is_authenticated")
        val USER_ID = stringPreferencesKey("user_id")
        val ROLE = stringPreferencesKey("role")
        val IS_ONBOARDED = booleanPreferencesKey("is_onboarded")
        val FULL_NAME = stringPreferencesKey("full_name")
        val PHONE = stringPreferencesKey("phone")
        val EMAIL = stringPreferencesKey("email")
        val AVATAR_URL = stringPreferencesKey("avatar_url")
        val STUDIO_OR_CITY = stringPreferencesKey("studio_or_city")
        val BIO = stringPreferencesKey("bio")
        val SPECIALTY = stringPreferencesKey("specialty")
        val SHIPPING_ADDRESS = stringPreferencesKey("shipping_address")
        val CITY = stringPreferencesKey("city")
        val STATE = stringPreferencesKey("state")
        val PIN_CODE = stringPreferencesKey("pin_code")
        val AUTH_METHOD = stringPreferencesKey("auth_method")
        val APP_LANGUAGE = stringPreferencesKey("app_language")

        // Legacy Supabase OAuth keys removed on write/sign-out for clean upgrades.
        val LEGACY_ACCESS_TOKEN = stringPreferencesKey("supabase_access_token")
        val LEGACY_REFRESH_TOKEN = stringPreferencesKey("supabase_refresh_token")
        val LEGACY_PKCE_VERIFIER = stringPreferencesKey("oauth_pkce_verifier")
        val LEGACY_OAUTH_STATE = stringPreferencesKey("oauth_state")
    }

    val sessionFlow: Flow<StoredSession> = context.kalakrutiDataStore.data.map { prefs ->
        val roleStr = prefs[Keys.ROLE]
        val role = roleStr?.let { runCatching { UserRole.valueOf(it) }.getOrNull() }
        StoredSession(
            isAuthenticated = prefs[Keys.IS_AUTHENTICATED] ?: false,
            userId = prefs[Keys.USER_ID].orEmpty(),
            role = role,
            isOnboarded = prefs[Keys.IS_ONBOARDED] ?: false,
            fullName = prefs[Keys.FULL_NAME].orEmpty(),
            phoneNumber = prefs[Keys.PHONE].orEmpty(),
            email = prefs[Keys.EMAIL].orEmpty(),
            avatarUrl = prefs[Keys.AVATAR_URL]?.takeIf { it.isNotBlank() },
            studioOrCity = prefs[Keys.STUDIO_OR_CITY].orEmpty(),
            bio = prefs[Keys.BIO].orEmpty(),
            craftSpecialty = prefs[Keys.SPECIALTY].orEmpty(),
            authMethod = AuthMethod.GOOGLE,
            appLanguageCode = prefs[Keys.APP_LANGUAGE] ?: "en",
            shippingAddress = prefs[Keys.SHIPPING_ADDRESS].orEmpty(),
            city = prefs[Keys.CITY].orEmpty(),
            state = prefs[Keys.STATE].orEmpty(),
            pinCode = prefs[Keys.PIN_CODE].orEmpty()
        )
    }

    suspend fun saveProfile(profile: UserProfile) {
        context.kalakrutiDataStore.edit { prefs ->
            val sameUser = prefs[Keys.USER_ID].orEmpty() == profile.id
            prefs[Keys.IS_AUTHENTICATED] = true
            prefs[Keys.USER_ID] = profile.id
            prefs[Keys.ROLE] = profile.role.name
            prefs[Keys.IS_ONBOARDED] = profile.hasCompleteOnboarding()

            val nextFullName = profile.fullName.takeIf { it.isNotBlank() }
                ?: if (sameUser) prefs[Keys.FULL_NAME].orEmpty() else ""
            val nextPhone = profile.phoneNumber.takeIf { it.isNotBlank() }
                ?: if (sameUser) prefs[Keys.PHONE].orEmpty() else ""
            val nextEmail = profile.email.takeIf { it.isNotBlank() }
                ?: if (sameUser) prefs[Keys.EMAIL].orEmpty() else ""
            val nextCity = profile.studioOrCity.takeIf { it.isNotBlank() }
                ?: if (sameUser) prefs[Keys.STUDIO_OR_CITY].orEmpty() else ""
            val nextBio = profile.bio.takeIf { it.isNotBlank() }
                ?: if (sameUser) prefs[Keys.BIO].orEmpty() else ""
            val nextSpecialty = profile.craftSpecialty.takeIf { it.isNotBlank() }
                ?: if (sameUser) prefs[Keys.SPECIALTY].orEmpty() else ""
            val nextShippingAddress = profile.shippingAddress.takeIf { it.isNotBlank() }
                ?: if (sameUser) prefs[Keys.SHIPPING_ADDRESS].orEmpty() else ""
            val nextAddrCity = profile.city.takeIf { it.isNotBlank() }
                ?: if (sameUser) prefs[Keys.CITY].orEmpty() else ""
            val nextState = profile.state.takeIf { it.isNotBlank() }
                ?: if (sameUser) prefs[Keys.STATE].orEmpty() else ""
            val nextPin = profile.pinCode.takeIf { it.isNotBlank() }
                ?: if (sameUser) prefs[Keys.PIN_CODE].orEmpty() else ""

            prefs[Keys.FULL_NAME] = nextFullName
            prefs[Keys.PHONE] = nextPhone
            prefs[Keys.EMAIL] = nextEmail
            prefs[Keys.STUDIO_OR_CITY] = nextCity
            prefs[Keys.BIO] = nextBio
            prefs[Keys.SPECIALTY] = nextSpecialty
            prefs[Keys.SHIPPING_ADDRESS] = nextShippingAddress
            prefs[Keys.CITY] = nextAddrCity
            prefs[Keys.STATE] = nextState
            prefs[Keys.PIN_CODE] = nextPin

            // Never erase a stored permanent cloud avatar URL with null/blank or a temporary content/blob/data URI.
            val incomingAvatar = profile.avatarUrl?.trim()?.takeIf { it.isNotBlank() }
            val existingAvatar = if (sameUser) prefs[Keys.AVATAR_URL]?.trim()?.takeIf { it.isNotBlank() } else null
            val resolvedAvatar = when {
                incomingAvatar != null && isPermanentHttpUrl(incomingAvatar) -> incomingAvatar
                existingAvatar != null && isPermanentHttpUrl(existingAvatar) -> existingAvatar
                incomingAvatar != null && !isEphemeralUrl(incomingAvatar) -> incomingAvatar
                existingAvatar != null && !isEphemeralUrl(existingAvatar) -> existingAvatar
                else -> existingAvatar ?: incomingAvatar
            }
            if (!resolvedAvatar.isNullOrBlank()) {
                prefs[Keys.AVATAR_URL] = resolvedAvatar
            }

            prefs[Keys.AUTH_METHOD] = AuthMethod.GOOGLE.name
            prefs.remove(Keys.LEGACY_ACCESS_TOKEN)
            prefs.remove(Keys.LEGACY_REFRESH_TOKEN)
            prefs.remove(Keys.LEGACY_PKCE_VERIFIER)
            prefs.remove(Keys.LEGACY_OAUTH_STATE)
        }
    }

    private fun isPermanentHttpUrl(url: String): Boolean =
        url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)

    private fun isEphemeralUrl(url: String): Boolean =
        url.startsWith("blob:", ignoreCase = true) ||
            url.startsWith("data:", ignoreCase = true) ||
            url.startsWith("content:", ignoreCase = true)

    suspend fun signOutKeepingRole() {
        context.kalakrutiDataStore.edit { prefs ->
            prefs[Keys.IS_AUTHENTICATED] = false
            prefs.remove(Keys.LEGACY_ACCESS_TOKEN)
            prefs.remove(Keys.LEGACY_REFRESH_TOKEN)
            prefs.remove(Keys.LEGACY_PKCE_VERIFIER)
            prefs.remove(Keys.LEGACY_OAUTH_STATE)
        }
    }

    suspend fun saveLanguage(code: String) {
        context.kalakrutiDataStore.edit { prefs ->
            prefs[Keys.APP_LANGUAGE] = code
        }
    }

    suspend fun clearAll() {
        context.kalakrutiDataStore.edit { it.clear() }
    }
}
