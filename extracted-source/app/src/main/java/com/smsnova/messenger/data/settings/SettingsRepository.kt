package com.smsnova.messenger.data.settings


import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import com.smsnova.messenger.ui.theme.NovaBubbleColors
import com.smsnova.messenger.util.AppSettings as LegacyAppSettings

val Context.settingsDataStore by preferencesDataStore(name = "nova_settings")

class SettingsRepository private constructor(private val context: Context) {

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        runBlocking(Dispatchers.IO) {
            val loaded = loadFromStore()
            _settings.value = loaded
            migrateLegacyIfNeeded(loaded)
        }
    }

    private fun loadFromStore(): AppSettings {
        return try {
            runBlocking {
                val prefs = context.settingsDataStore.data.first()
                val key = stringPreferencesKey("nova_settings_json")
                AppSettings.fromJson(prefs[key])
            }
        } catch (e: Exception) {
            android.util.Log.e("SMSNova", "settings load failed", e)
            AppSettings()
        }
    }

    private suspend fun migrateLegacyIfNeeded(current: AppSettings) {
        val prefs = LegacyAppSettings.prefs(context)
        val hasLegacy = prefs.contains(LegacyAppSettings.KEY_BUBBLE_STYLE) ||
            prefs.contains(LegacyAppSettings.KEY_BUBBLE_COLOR) ||
            prefs.contains(LegacyAppSettings.KEY_PALETTE) ||
            prefs.contains(LegacyAppSettings.KEY_THEME_MODE) ||
            prefs.contains(LegacyAppSettings.KEY_TAB_SWIPE)
        if (!hasLegacy) return
        try {
            val migrated = current.copy(
                bubbleShape = prefs.getInt(LegacyAppSettings.KEY_BUBBLE_STYLE, current.bubbleShape),
                paletteIndex = prefs.getInt(LegacyAppSettings.KEY_PALETTE, current.paletteIndex),
                darkMode = when (prefs.getInt(LegacyAppSettings.KEY_THEME_MODE, 0)) {
                    1 -> 1; 2 -> 2; else -> 0
                },
                tabSwipe = prefs.getBoolean(LegacyAppSettings.KEY_TAB_SWIPE, current.tabSwipe),
            )
            // map bubble_color index -> color
            val colorIndex = prefs.getInt(LegacyAppSettings.KEY_BUBBLE_COLOR, -1)
            val finalSettings = if (colorIndex in NovaBubbleColors.indices) {
                migrated.copy(sentBubbleColor = NovaBubbleColors[colorIndex].value.toLong())
            } else migrated
            save(finalSettings)
            _settings.value = finalSettings
            // delete legacy keys
            prefs.edit()
                .remove(LegacyAppSettings.KEY_BUBBLE_STYLE)
                .remove(LegacyAppSettings.KEY_BUBBLE_COLOR)
                .remove(LegacyAppSettings.KEY_PALETTE)
                .remove(LegacyAppSettings.KEY_THEME_MODE)
                .remove(LegacyAppSettings.KEY_TAB_SWIPE)
                .apply()
            android.util.Log.d("SMSNova", "legacy settings migrated and keys deleted")
        } catch (e: Exception) {
            android.util.Log.e("SMSNova", "migration failed", e)
        }
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        save(next)
    }

    private suspend fun save(settings: AppSettings) {
        context.settingsDataStore.edit { it[stringPreferencesKey("nova_settings_json")] = settings.toJson() }
    }

    companion object {
        @Volatile private var instance: SettingsRepository? = null
        fun get(context: Context): SettingsRepository =
            instance ?: synchronized(this) {
                instance ?: SettingsRepository(context.applicationContext).also { instance = it }
            }
    }
}