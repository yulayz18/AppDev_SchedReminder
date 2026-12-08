package com.uep.classhub.data

import android.content.Context

/** Local-only authentication backed by on-device SharedPreferences. */
class AuthRepository(context: Context) {

    private val prefs = UserPreferences(context)

    fun currentUser(): UserAccount? = prefs.currentUser()

    /** Stores the current account's profile picture path (or clears it when null). */
    fun setProfilePhotoPath(path: String?) {
        val email = prefs.currentUser()?.email ?: return
        prefs.setProfilePhotoPath(email, path)
    }

    suspend fun signUp(name: String, email: String, password: String): AuthResult =
        prefs.signUp(name, email, password)

    suspend fun login(email: String, password: String): AuthResult {
        if (email.isBlank() || password.isBlank()) {
            return AuthResult.error("Please enter your email and password.")
        }
        return prefs.login(email, password)
    }

    fun logout() = prefs.logout()
}
