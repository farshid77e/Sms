package com.smsnova.messenger.util


import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * Shared preferences and per-app language helpers.
 *
 * The app ships Persian as the first language for Persian users, but the
 * language can be changed in Settings.
 */
object AppSettings {
    const val PREFS = "smsnova_prefs"
    const val KEY_LANGUAGE = "app_language"
    const val KEY_NOTIFICATIONS = "notifications_enabled"
    const val KEY_OTP_POPUP = "otp_popup_enabled"
    const val KEY_DEFAULT_FILTER = "default_filter"
    const val KEY_THEME_MODE = "theme_mode"
    const val KEY_PALETTE = "palette_index"
    const val KEY_LOCK = "lock_enabled"
    const val KEY_HIDDEN_PIN_HASH = "hidden_pin_hash"
    const val KEY_HIDDEN_PIN_SALT = "hidden_pin_salt"
    const val KEY_APP_PIN_HASH = "app_pin_hash"
    const val KEY_APP_PIN_SALT = "app_pin_salt"
    const val KEY_APP_PIN_ITERATIONS = "app_pin_iterations"
    const val KEY_APP_PIN_LENGTH = "app_pin_length"
    const val KEY_LOCK_TIMEOUT = "lock_timeout"
    const val KEY_LOCK_BIOMETRIC = "lock_biometric"
    const val KEY_LOCK_HIDE_RECENT = "lock_hide_recent"
    const val KEY_LOCK_PIN_MIGRATED = "app_pin_migrated"
    const val KEY_LAST_SYNC = "last_sync"
    const val KEY_SHOW_CONTACT_PHOTOS = "show_contact_photos"

    /** Fingerprint of the system SMS store, used to skip unchanged syncs. */
    const val KEY_SYNC_SIGNATURE = "sync_signature"
    const val KEY_BUBBLE_STYLE = "bubble_style"
    const val KEY_BUBBLE_COLOR = "bubble_color"
    const val KEY_CUSTOM_TABS = "custom_tabs"
    const val KEY_ONBOARDING_DONE = "onboarding_done"
    const val KEY_DELIVERY_REPORTS = "delivery_reports"
    const val KEY_DEFAULT_SIM = "default_sim"
    const val KEY_LONG_MESSAGE_MODE = "long_message_mode"
    /** Swipe on the inbox switches between tabs. */
    const val KEY_TAB_SWIPE = "tab_swipe_enabled"
    /** Last selected inbox tab key, restored after the app is closed. */
    const val KEY_LAST_TAB = "last_tab_key"
    const val KEY_PREWARM_TABS = "prewarm_tabs"
    const val KEY_WARMUP_START = "warmup_start"

    const val KEY_GESTURE_TAP = "gesture_tap"
    const val KEY_GESTURE_LONGPRESS = "gesture_longpress"
    const val KEY_GESTURE_DOUBLETAP = "gesture_doubletap"

    const val LANGUAGE_SYSTEM = "system"
    const val LANGUAGE_PERSIAN = "fa"
    const val LANGUAGE_ENGLISH = "en"

    fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Stored language tag. Persian is the default. */
    fun languageTag(context: Context): String =
        prefs(context).getString(KEY_LANGUAGE, LANGUAGE_PERSIAN) ?: LANGUAGE_PERSIAN

    /** Wraps a context with the selected app locale. */
    fun wrap(context: Context): Context {
        val tag = languageTag(context)
        if (tag == LANGUAGE_SYSTEM) return context
        return try {
            val locale = Locale.forLanguageTag(tag)
            Locale.setDefault(locale)
            val config = Configuration(context.resources.configuration)
            config.setLocale(locale)
            config.setLayoutDirection(locale)
            context.createConfigurationContext(config)
        } catch (e: Exception) {
            android.util.Log.e("SMSNova", "locale wrap failed", e)
            context
        }
    }

    fun notificationsEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_NOTIFICATIONS, true)

    fun otpPopupEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_OTP_POPUP, true)

    fun showContactPhotos(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SHOW_CONTACT_PHOTOS, true)

    fun defaultFilter(context: Context): Int =
        prefs(context).getInt(KEY_DEFAULT_FILTER, 0)
}
