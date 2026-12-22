package com.example.data.repository

import android.content.Context
import com.example.data.auth.AuthenticatedIdentity
import com.example.data.auth.FirebaseGoogleAuthHelper
import com.example.data.auth.FirebaseGoogleSignInResult

/**
 * Centralized Google-only authentication repository backed strictly by
 * Firebase Auth + Jetpack Credential Manager (`GetSignInWithGoogleOption`).
 * No Supabase Auth, no phone/OTP, no email/password, and no anonymous sign-in.
 */
class AuthRepository(
    private val sessionPreferences: SessionPreferences,
    private val firebaseAuth: FirebaseGoogleAuthHelper
) {
    fun currentIdentity(): AuthenticatedIdentity? = firebaseAuth.currentIdentity()

    suspend fun signInWithGoogle(context: Context): FirebaseGoogleSignInResult =
        firebaseAuth.signInInteractive(context)

    suspend fun attemptSilentSignIn(context: Context): AuthenticatedIdentity? =
        firebaseAuth.attemptSilentSignIn(context)

    suspend fun getIdToken(forceRefresh: Boolean = false): String? =
        firebaseAuth.getIdToken(forceRefresh)

    suspend fun signOut() {
        firebaseAuth.signOut()
        sessionPreferences.signOutKeepingRole()
    }

    suspend fun clearAllSession() {
        firebaseAuth.signOut()
        sessionPreferences.clearAll()
    }
}
