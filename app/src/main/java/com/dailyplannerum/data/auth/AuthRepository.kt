package com.dailyplannerum.data.auth

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.tasks.await

sealed class AuthResult {
    data class Success(val uid: String) : AuthResult()
    data class Error(val message: String) : AuthResult()
}

class AuthRepository(
    private val authProvider: () -> FirebaseAuth = { FirebaseAuth.getInstance() }
) {
    constructor(firebaseAuth: FirebaseAuth) : this({ firebaseAuth })

    suspend fun signUp(email: String, password: String): AuthResult {
        return try {
            val result = authProvider()
                .createUserWithEmailAndPassword(email.trim(), password)
                .await()

            val uid = result.user?.uid
                ?: return AuthResult.Error("Account creation failed.")

            AuthResult.Success(uid)
        } catch (e: IllegalStateException) {
            AuthResult.Error("Firebase is not configured on this build (missing app/google-services.json).")
        } catch (e: Exception) {
            AuthResult.Error(e.localizedMessage ?: "Unable to create account.")
        }
    }

    suspend fun signIn(email: String, password: String): AuthResult {
        return try {
            val result = authProvider()
                .signInWithEmailAndPassword(email.trim(), password)
                .await()

            val uid = result.user?.uid
                ?: return AuthResult.Error("Sign in failed.")

            AuthResult.Success(uid)
        } catch (e: IllegalStateException) {
            AuthResult.Error("Firebase is not configured on this build (missing app/google-services.json).")
        } catch (e: Exception) {
            AuthResult.Error(e.localizedMessage ?: "Unable to sign in.")
        }
    }

    suspend fun resetPassword(email: String): AuthResult {
        return try {
            authProvider().sendPasswordResetEmail(email.trim()).await()
            AuthResult.Success("")
        } catch (e: IllegalStateException) {
            AuthResult.Error("Firebase is not configured on this build (missing app/google-services.json).")
        } catch (e: Exception) {
            AuthResult.Error(e.localizedMessage ?: "Unable to send reset email.")
        }
    }

    fun signOut() {
        runCatching { authProvider().signOut() }
    }
}
