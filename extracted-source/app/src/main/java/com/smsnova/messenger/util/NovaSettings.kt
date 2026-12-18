package com.smsnova.messenger.util


import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.smsnova.messenger.data.settings.AppSettings
import com.smsnova.messenger.data.settings.settingsDataStore

typealias NovaSettings = AppSettings

object NovaSettingsHolder {
    var current by mutableStateOf(AppSettings())
}

object NovaSettingsStore {
    private val KEY = stringPreferencesKey("nova_settings_json")

    fun load(context: Context): AppSettings {
        return try {
            runBlocking {
                val prefs = context.settingsDataStore.data.first()
                val sp = com.smsnova.messenger.util.AppSettings.prefs(context)
                val migrated = sp.getBoolean("otp_autocopy_migrated_v2", false)
                val base = AppSettings.fromJson(prefs[KEY])
                if (!migrated) {
                    val forced = base.copy(autoCopyOtp = false)
                    context.settingsDataStore.edit { it[KEY] = forced.toJson() }
                    sp.edit().putBoolean("otp_autocopy_migrated_v2", true).apply()
                    forced
                } else base
            }
        } catch (e: Exception) {
            AppSettings()
        }
    }

    suspend fun save(context: Context, settings: AppSettings) {
        context.settingsDataStore.edit { it[KEY] = settings.toJson() }
    }
}