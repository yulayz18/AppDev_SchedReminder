package com.uep.classhub.data

import android.content.Context
import android.os.Build
import android.util.Base64
import androidx.core.content.edit
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Returns a stable, filesystem-safe key for per-user storage names. */
fun accountStorageKey(email: String): String {
    val normalized = email.trim().lowercase()
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(normalized.toByteArray())
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }
    return "u_${digest.take(16)}"
}

/**
 * Local account store. Accounts stay on this device.
 *
 * Passwords use PBKDF2 with a per-account random salt. Legacy unsalted SHA-256
 * hashes are still accepted once, then transparently upgraded on the next login.
 * Repeated failed logins are throttled locally.
 */
class UserPreferences(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isLoggedIn(): Boolean = prefs.getBoolean(KEY_LOGGED_IN, false)

    fun currentUser(): UserAccount? {
        val email = prefs.getString(KEY_CURRENT_EMAIL, null) ?: return null
        val name = nameFor(email) ?: email.substringBefore('@')
        return UserAccount(name = name, email = email, photoPath = profilePhotoPath(email))
    }

    fun signUp(name: String, email: String, password: String): AuthResult {
        val error = validate(name, email, password)
        if (error != null) return AuthResult.error(error)
        if (hasLocalAccount(email)) {
            return AuthResult.error("An account with this email already exists.")
        }
        storeLocalAccount(name, email, password)
        return AuthResult.ok()
    }

    fun login(email: String, password: String): AuthResult {
        val normalizedEmail = normalized(email)
        val lockUntil = prefs.getLong(lockKey(normalizedEmail), 0L)
        if (System.currentTimeMillis() < lockUntil) {
            val seconds = ((lockUntil - System.currentTimeMillis()) / 1000).coerceAtLeast(1)
            return AuthResult.error("Too many attempts. Try again in $seconds seconds.")
        }

        val storedHash = prefs.getString(passwordKey(normalizedEmail), null)
            ?: return AuthResult.error("No account found for this email.")

        val name = nameFor(normalizedEmail)
        if (name == null || !verify(normalizedEmail, password, storedHash)) {
            return registerFailure(normalizedEmail)
        }

        prefs.edit {
            remove(failedKey(normalizedEmail))
            remove(lockKey(normalizedEmail))
        }

        if (isLegacyHash(storedHash)) writeCredential(normalizedEmail, password)
        setCurrent(normalizedEmail, name)
        return AuthResult.ok()
    }

    fun storeLocalAccount(name: String, email: String, password: String) {
        val normalizedEmail = normalized(email)
        writeCredential(normalizedEmail, password)
        prefs.edit { putString(nameKey(normalizedEmail), name.trim()) }
        setCurrent(normalizedEmail, name.trim())
    }

    fun localAccountName(email: String, password: String): String? {
        val normalizedEmail = normalized(email)
        val storedHash = prefs.getString(passwordKey(normalizedEmail), null) ?: return null
        if (!verify(normalizedEmail, password, storedHash)) return null
        return prefs.getString(nameKey(normalizedEmail), null)
    }

    fun hasLocalAccount(email: String): Boolean =
        prefs.contains(passwordKey(normalized(email)))

    fun nameFor(email: String): String? =
        prefs.getString(nameKey(normalized(email)), null)

    fun profilePhotoPath(email: String): String? =
        prefs.getString(photoKey(normalized(email)), null)

    fun setProfilePhotoPath(email: String, path: String?) {
        val key = photoKey(normalized(email))
        prefs.edit {
            if (path.isNullOrBlank()) remove(key) else putString(key, path)
        }
    }

    fun markMigrated(email: String) {
        prefs.edit { putBoolean(migratedKey(normalized(email)), true) }
    }

    fun isMigrated(email: String): Boolean =
        prefs.getBoolean(migratedKey(normalized(email)), false)

    fun logout() {
        prefs.edit {
            putBoolean(KEY_LOGGED_IN, false)
            remove(KEY_CURRENT_EMAIL)
        }
    }

    private fun registerFailure(email: String): AuthResult {
        val attempts = prefs.getInt(failedKey(email), 0) + 1
        if (attempts >= MAX_ATTEMPTS) {
            prefs.edit {
                putInt(failedKey(email), 0)
                putLong(lockKey(email), System.currentTimeMillis() + LOCK_DURATION_MS)
            }
            return AuthResult.error("Too many attempts. Try again in ${LOCK_DURATION_MS / 1000} seconds.")
        }
        prefs.edit { putInt(failedKey(email), attempts) }
        return AuthResult.error("Incorrect password.")
    }

    private fun writeCredential(email: String, password: String) {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val algorithm = credentialAlgorithm()
        val hash = derive(password, salt, ITERATIONS, algorithm)
        prefs.edit {
            putString(saltKey(email), Base64.encodeToString(salt, Base64.NO_WRAP))
            putString(algorithmKey(email), algorithm)
            putInt(iterationsKey(email), ITERATIONS)
            putString(passwordKey(email), Base64.encodeToString(hash, Base64.NO_WRAP))
        }
    }

    private fun verify(email: String, password: String, storedHash: String): Boolean {
        val encodedSalt = prefs.getString(saltKey(email), null)
        if (encodedSalt == null) {
            // Legacy unsalted SHA-256 account.
            return isLegacyHash(storedHash) && constantTime(legacyHash(password), storedHash)
        }

        val salt = runCatching { Base64.decode(encodedSalt, Base64.NO_WRAP) }.getOrNull()
            ?: return false
        val algorithm = prefs.getString(algorithmKey(email), credentialAlgorithm())!!
        val iterations = prefs.getInt(iterationsKey(email), ITERATIONS)
        val derived = runCatching { derive(password, salt, iterations, algorithm) }.getOrNull()
            ?: return false
        val stored = runCatching { Base64.decode(storedHash, Base64.NO_WRAP) }.getOrNull()
            ?: return false
        return MessageDigest.isEqual(derived, stored)
    }

    private fun derive(password: String, salt: ByteArray, iterations: Int, algorithm: String): ByteArray =
        SecretKeyFactory.getInstance(algorithm)
            .generateSecret(PBEKeySpec(password.toCharArray(), salt, iterations, KEY_BITS))
            .encoded

    private fun credentialAlgorithm(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) "PBKDF2WithHmacSHA256"
        else "PBKDF2WithHmacSHA1"

    private fun constantTime(a: String, b: String): Boolean =
        MessageDigest.isEqual(a.toByteArray(), b.toByteArray())

    private fun isLegacyHash(value: String): Boolean = LEGACY_HASH.matches(value)

    private fun legacyHash(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray())
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }

    private fun setCurrent(email: String, name: String) {
        prefs.edit {
            putBoolean(KEY_LOGGED_IN, true)
            putString(KEY_CURRENT_EMAIL, email)
            putString(nameKey(email), name)
        }
    }

    private fun validate(name: String, email: String, password: String): String? = when {
        name.isBlank() -> "Please enter your name."
        !EMAIL_PATTERN.matches(email.trim()) -> "Please enter a valid email address."
        password.length < 6 -> "Password must be at least 6 characters."
        else -> null
    }

    private fun normalized(email: String) = email.trim().lowercase()

    private fun nameKey(email: String) = "${KEY_ACCOUNT}${email}:name"
    private fun photoKey(email: String) = "${KEY_ACCOUNT}${email}:photo"
    private fun passwordKey(email: String) = "${KEY_ACCOUNT}${email}:password"
    private fun saltKey(email: String) = "${KEY_ACCOUNT}${email}:salt"
    private fun algorithmKey(email: String) = "${KEY_ACCOUNT}${email}:algorithm"
    private fun iterationsKey(email: String) = "${KEY_ACCOUNT}${email}:iterations"
    private fun migratedKey(email: String) = "${KEY_ACCOUNT}${email}:migrated"
    private fun failedKey(email: String) = "${KEY_ACCOUNT}${email}:failed"
    private fun lockKey(email: String) = "${KEY_ACCOUNT}${email}:locked_until"

    private companion object {
        const val PREFS_NAME = "classhub_auth"
        const val KEY_LOGGED_IN = "logged_in"
        const val KEY_CURRENT_EMAIL = "current_email"
        const val KEY_ACCOUNT = "account_"

        const val SALT_BYTES = 16
        const val KEY_BITS = 256
        const val ITERATIONS = 65_000
        const val MAX_ATTEMPTS = 5
        const val LOCK_DURATION_MS = 60_000L

        val EMAIL_PATTERN = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
        val LEGACY_HASH = Regex("^[0-9a-f]{64}$")
    }
}
