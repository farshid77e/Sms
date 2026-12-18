package com.smsnova.messenger.util

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object AppLock {
    val unlocked = mutableStateOf(true)
    val lockEnabledState = mutableStateOf(false)
    private const val ITERATIONS = 100000

    fun init(context: Context) {
        lockEnabledState.value = AppSettings.prefs(context).getBoolean(AppSettings.KEY_LOCK, false)
    }

    fun hasPin(context: Context): Boolean {
        val prefs = AppSettings.prefs(context)
        return prefs.getString(AppSettings.KEY_APP_PIN_HASH, null) != null ||
            prefs.getString(AppSettings.KEY_HIDDEN_PIN_HASH, null) != null
    }

    fun createPin(context: Context, pin: String): Boolean {
        if (pin.length !in 4..8 || !pin.all { it.isDigit() }) return false
        val saltBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val salt = Base64.getEncoder().encodeToString(saltBytes)
        val hash = hashPin(pin, salt, ITERATIONS)
        AppSettings.prefs(context).edit()
            .putString(AppSettings.KEY_APP_PIN_SALT, salt)
            .putString(AppSettings.KEY_APP_PIN_HASH, hash)
            .putInt(AppSettings.KEY_APP_PIN_ITERATIONS, ITERATIONS)
            .putInt(AppSettings.KEY_APP_PIN_LENGTH, pin.length)
            .putBoolean(AppSettings.KEY_LOCK_PIN_MIGRATED, true)
            .apply()
        unlocked.value = true
        return true
    }

    fun hashPin(pin: String, salt: String, iterations: Int): String {
        val spec = PBEKeySpec(pin.toCharArray(), Base64.getDecoder().decode(salt), iterations, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val key = factory.generateSecret(spec)
        return Base64.getEncoder().encodeToString(key.encoded)
    }

    fun verify(context: Context, input: String): Boolean {
        val prefs = AppSettings.prefs(context)
        val newHash = prefs.getString(AppSettings.KEY_APP_PIN_HASH, null)
        val newSalt = prefs.getString(AppSettings.KEY_APP_PIN_SALT, null)
        val iters = prefs.getInt(AppSettings.KEY_APP_PIN_ITERATIONS, ITERATIONS)
        if (newHash != null && newSalt != null) {
            val ok = hashPin(input, newSalt, iters) == newHash
            if (ok) unlocked.value = true
            return ok
        }
        // Fallback to legacy HiddenLock SHA-256.
        val legacyHash = prefs.getString(AppSettings.KEY_HIDDEN_PIN_HASH, null)
        if (legacyHash != null) {
            val salt = prefs.getString(AppSettings.KEY_HIDDEN_PIN_SALT, null) ?: ""
            val ok = HiddenLock.sha256(salt + input) == legacyHash
            if (ok) {
                // migrate to new format
                createPin(context, input)
            }
            if (ok) unlocked.value = true
            return ok
        }
        return true
    }

    fun lock() { unlocked.value = false }
    fun unlock() { unlocked.value = true }

    fun pinLength(context: Context): Int =
        AppSettings.prefs(context).getInt(AppSettings.KEY_APP_PIN_LENGTH, 4)

    fun lockEnabled(context: Context): Boolean = lockEnabledState.value

    fun setLockEnabled(context: Context, enabled: Boolean) {
        AppSettings.prefs(context).edit().putBoolean(AppSettings.KEY_LOCK, enabled).apply()
        lockEnabledState.value = enabled
    }
}
