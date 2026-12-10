package com.lingua.ai.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "lingua_settings")

data class AppSettings(
    val sourceLang: String = "en",
    val targetLang: String = "ru",
    val ttsSpeed: Float = 1.0f,
    val isDarkTheme: Boolean = true,
    val autoSpeakVoice: Boolean = true,
    val saveHistory: Boolean = true,
    val uiLanguage: String = "ru"
)

@Singleton
class SettingsDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val SOURCE_LANG = stringPreferencesKey("source_lang")
        val TARGET_LANG = stringPreferencesKey("target_lang")
        val TTS_SPEED = floatPreferencesKey("tts_speed")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val AUTO_SPEAK_VOICE = booleanPreferencesKey("auto_speak_voice")
        val SAVE_HISTORY = booleanPreferencesKey("save_history")
        val UI_LANGUAGE = stringPreferencesKey("ui_language")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            AppSettings(
                sourceLang = prefs[Keys.SOURCE_LANG] ?: "en",
                targetLang = prefs[Keys.TARGET_LANG] ?: "ru",
                ttsSpeed = prefs[Keys.TTS_SPEED] ?: 1.0f,
                isDarkTheme = prefs[Keys.DARK_THEME] ?: true,
                autoSpeakVoice = prefs[Keys.AUTO_SPEAK_VOICE] ?: true,
                saveHistory = prefs[Keys.SAVE_HISTORY] ?: true,
                uiLanguage = prefs[Keys.UI_LANGUAGE] ?: "ru"
            )
        }

    suspend fun setSourceLang(langCode: String) {
        context.dataStore.edit { it[Keys.SOURCE_LANG] = langCode }
    }

    suspend fun setTargetLang(langCode: String) {
        context.dataStore.edit { it[Keys.TARGET_LANG] = langCode }
    }

    suspend fun swapLanguages() {
        context.dataStore.edit { prefs ->
            val currentSource = prefs[Keys.SOURCE_LANG] ?: "en"
            val currentTarget = prefs[Keys.TARGET_LANG] ?: "ru"
            prefs[Keys.SOURCE_LANG] = currentTarget
            prefs[Keys.TARGET_LANG] = currentSource
        }
    }

    suspend fun setTtsSpeed(speed: Float) {
        val clamped = if (speed <= 0.8f) 0.65f else 1.0f
        context.dataStore.edit { it[Keys.TTS_SPEED] = clamped }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setAutoSpeakVoice(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SPEAK_VOICE] = enabled }
    }

    suspend fun setUiLanguage(langCode: String) {
        context.dataStore.edit { it[Keys.UI_LANGUAGE] = langCode }
    }

    suspend fun setSaveHistory(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SAVE_HISTORY] = enabled }
    }
}