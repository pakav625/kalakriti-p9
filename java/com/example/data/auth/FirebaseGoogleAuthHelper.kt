package com.example.data.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "FirebaseGoogleAuth"

/** Unwraps nested [ContextWrapper]s safely to locate the hosting [Activity] required by Credential Manager. */
tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

data class AuthenticatedIdentity(
    val uid: String,
    val email: String,
    val fullName: String,
    val avatarUrl: String?
)

sealed interface FirebaseGoogleSignInResult {
    data class Success(val identity: AuthenticatedIdentity) : FirebaseGoogleSignInResult
    data object Cancelled : FirebaseGoogleSignInResult
    data object Unavailable : FirebaseGoogleSignInResult
    data class Error(val message: String) : FirebaseGoogleSignInResult
}

/**
 * Handles Google Sign-In exclusively via Jetpack Credential Manager + Firebase Auth.
 * - Interactive sign-in uses [GetSignInWithGoogleOption] (single option per request).
 * - Silent startup sign-in uses [GetGoogleIdOption] filtered to authorized accounts.
 * - Web Client ID is resolved from `R.string.default_web_client_id` generated from `google-services.json`.
 * - Never logs ID tokens, and never uses anonymous or email/password authentication.
 */
class FirebaseGoogleAuthHelper(private val appContext: Context) {

    val currentUser: FirebaseUser?
        get() = runCatching { Firebase.auth.currentUser }.getOrNull()

    fun currentIdentity(): AuthenticatedIdentity? =
        currentUser?.toIdentity()

    private fun resolveWebClientId(): String? {
        val raw = runCatching { appContext.getString(R.string.default_web_client_id) }.getOrNull()
        return raw?.trim()?.takeIf { it.isNotBlank() }
    }

    /**
     * Launches the interactive Google Sign-In bottom sheet / dialog for the given UI [context].
     */
    suspend fun signInInteractive(context: Context): FirebaseGoogleSignInResult {
        val webClientId = resolveWebClientId()
            ?: return FirebaseGoogleSignInResult.Error(
                "Google Sign-In is not configured yet for this build."
            )
        val activity = context.findActivity()
            ?: return FirebaseGoogleSignInResult.Error(
                "Unable to open the Google account chooser right now. Please try again."
            )

        val credentialManager = CredentialManager.create(activity)
        val option = GetSignInWithGoogleOption.Builder(webClientId)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()

        return try {
            val response = credentialManager.getCredential(
                context = activity,
                request = request
            )
            exchangeGoogleCredential(response.credential)
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Interactive Google sign-in cancelled by user.")
            FirebaseGoogleSignInResult.Cancelled
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credential available on device.")
            FirebaseGoogleSignInResult.Unavailable
        } catch (e: GetCredentialException) {
            Log.w(TAG, "Credential Manager sign-in failed: ${e.type}")
            FirebaseGoogleSignInResult.Error("Could not complete Google sign-in. Please try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase Google sign-in failed.", e)
            FirebaseGoogleSignInResult.Error(
                e.localizedMessage ?: "Google sign-in failed. Please try again."
            )
        }
    }

    /**
     * Silent startup attempt to restore a previously authorized Google account without blocking UI.
     */
    suspend fun attemptSilentSignIn(context: Context): AuthenticatedIdentity? {
        currentIdentity()?.let { return it }
        val webClientId = resolveWebClientId() ?: return null
        val activity = context.findActivity() ?: return null

        val credentialManager = CredentialManager.create(activity)
        val option = GetGoogleIdOption.Builder()
            .setServerClientId(webClientId)
            .setFilterByAuthorizedAccounts(true)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()

        return try {
            val response = credentialManager.getCredential(
                context = activity,
                request = request
            )
            when (val res = exchangeGoogleCredential(response.credential)) {
                is FirebaseGoogleSignInResult.Success -> res.identity
                else -> null
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Silent Google sign-in dismissed.")
            null
        } catch (e: NoCredentialException) {
            null
        } catch (e: GetCredentialException) {
            Log.w(TAG, "Silent Google sign-in skipped: ${e.type}")
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Silent Google sign-in error.", e)
            null
        }
    }

    private suspend fun exchangeGoogleCredential(
        credential: androidx.credentials.Credential
    ): FirebaseGoogleSignInResult {
        val googleIdTokenCredential = runCatching {
            GoogleIdTokenCredential.createFrom(credential.data)
        }.getOrElse {
            return FirebaseGoogleSignInResult.Error("Invalid Google credential received.")
        }
        val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
        val authResult = Firebase.auth.signInWithCredential(firebaseCredential).await()
        val user = authResult.user
            ?: return FirebaseGoogleSignInResult.Error("Firebase did not return a signed-in user.")
        return FirebaseGoogleSignInResult.Success(user.toIdentity())
    }

    /** Returns the current Firebase Auth ID token for Supabase RLS, Storage, and Realtime. */
    suspend fun getIdToken(forceRefresh: Boolean = false): String? {
        val user = currentUser ?: return null
        return try {
            user.getIdToken(forceRefresh).await()?.token
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not fetch Firebase ID token.")
            null
        }
    }

    /** Clears Credential Manager state and signs out of Firebase Auth safely inside [NonCancellable]. */
    suspend fun signOut() {
        withContext(NonCancellable) {
            runCatching {
                val cm = CredentialManager.create(appContext)
                cm.clearCredentialState(ClearCredentialStateRequest())
            }.onFailure {
                Log.w(TAG, "Credential Manager clear state skipped.")
            }
            runCatching {
                Firebase.auth.signOut()
            }.onFailure {
                Log.w(TAG, "Firebase signOut encountered an error.")
            }
        }
    }

    private fun FirebaseUser.toIdentity(): AuthenticatedIdentity = AuthenticatedIdentity(
        uid = uid,
        email = email.orEmpty(),
        fullName = displayName.orEmpty(),
        avatarUrl = photoUrl?.toString()?.takeIf { it.isNotBlank() }
    )
}
