package com.smsnova.messenger.util

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import com.smsnova.messenger.util.AppSettings
import java.security.MessageDigest
import java.util.Base64

object HiddenLock {
    val unlocked = mutableStateOf(false)
    fun hasPin(context: Context): Boolean {
        return AppSettings.prefs(context).getString(AppSettings.KEY_HIDDEN_PIN_HASH, null) != null
    }
    fun lock() { unlocked.value = false }
    fun unlock() { unlocked.value = true }
    fun sha256(s: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        return Base64.getEncoder().encodeToString(md.digest(s.toByteArray()))
    }
    fun verify(context: Context, input: String): Boolean {
        val prefs = AppSettings.prefs(context)
        val hash = prefs.getString(AppSettings.KEY_HIDDEN_PIN_HASH, null) ?: return true
        val salt = prefs.getString(AppSettings.KEY_HIDDEN_PIN_SALT, null) ?: ""
        return sha256(salt + input) == hash
    }
    fun createPin(context: Context, pin: String): Boolean {
        if (pin.length !in 4..8 || !pin.all { it.isDigit() }) return false
        val salt = Base64.getEncoder().encodeToString(ByteArray(16).also { java.security.SecureRandom().nextBytes(it) })
        val hash = sha256(salt + pin)
        AppSettings.prefs(context).edit().putString(AppSettings.KEY_HIDDEN_PIN_SALT, salt).putString(AppSettings.KEY_HIDDEN_PIN_HASH, hash).apply()
        unlocked.value = true
        return true
    }
}
