package com.dailyplannerum.data.auth

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.tasks.await

sealed class AuthResult {
    data class Success(val uid: String) : AuthResult()
    data class Error(val message: String) : AuthResult()
}

class AuthRepository(
    private val firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    suspend fun signUp(email: String, password: String): AuthResult {
        return try {
            val result = firebaseAuth
                .createUserWithEmailAndPassword(email.trim(), password)
                .await()

            val uid = result.user?.uid
                ?: return AuthResult.Error("Account creation failed.")

            AuthResult.Success(uid)

        } catch (e: Exception) {
            AuthResult.Error(e.localizedMessage ?: "Unable to create account.")
        }
    }

    suspend fun signIn(email: String, password: String): AuthResult {
        return try {
            val result = firebaseAuth
                .signInWithEmailAndPassword(email.trim(), password)
                .await()

            val uid = result.user?.uid
                ?: return AuthResult.Error("Sign in failed.")

            AuthResult.Success(uid)

        } catch (e: Exception) {
            AuthResult.Error(e.localizedMessage ?: "Unable to sign in.")
        }
    }

    suspend fun resetPassword(email: String): AuthResult {
        return try {
            firebaseAuth.sendPasswordResetEmail(email.trim()).await()
            AuthResult.Success("")

        } catch (e: Exception) {
            AuthResult.Error(e.localizedMessage ?: "Unable to send reset email.")
        }
    }

    fun signOut() {
        firebaseAuth.signOut()
    }
}