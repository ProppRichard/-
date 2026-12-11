package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.TextLanguage
import com.example.model.ThemeMode
import com.example.model.UiLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.readerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "reader_preferences"
)

data class ReaderPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val uiLanguage: UiLanguage = UiLanguage.RU,
    val targetLanguage: TextLanguage = TextLanguage.RU,
    val sourceLanguage: TextLanguage = TextLanguage.AUTO,
    val detectedSourceCode: String = "en",
    val lastReaderText: String = ""
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val UI_LANGUAGE = stringPreferencesKey("ui_language")
        val TARGET_LANGUAGE = stringPreferencesKey("target_language")
        val SOURCE_LANGUAGE = stringPreferencesKey("source_language")
        val DETECTED_SOURCE_CODE = stringPreferencesKey("detected_source_code")
        val LAST_READER_TEXT = stringPreferencesKey("last_reader_text")
    }

    val preferences: Flow<ReaderPreferences> = context.readerDataStore.data.map { prefs ->
        ReaderPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { name ->
                ThemeMode.entries.firstOrNull { it.name == name }
            } ?: ThemeMode.SYSTEM,
            uiLanguage = prefs[Keys.UI_LANGUAGE]?.let { code ->
                UiLanguage.entries.firstOrNull { it.code == code }
            } ?: UiLanguage.RU,
            targetLanguage = prefs[Keys.TARGET_LANGUAGE]?.let { code ->
                TextLanguage.fromCode(code).takeIf { it != TextLanguage.AUTO }
            } ?: TextLanguage.RU,
            sourceLanguage = prefs[Keys.SOURCE_LANGUAGE]?.let { code ->
                TextLanguage.fromCode(code)
            } ?: TextLanguage.AUTO,
            detectedSourceCode = prefs[Keys.DETECTED_SOURCE_CODE] ?: "en",
            lastReaderText = prefs[Keys.LAST_READER_TEXT].orEmpty()
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.readerDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setUiLanguage(language: UiLanguage) {
        context.readerDataStore.edit { it[Keys.UI_LANGUAGE] = language.code }
    }

    suspend fun setTargetLanguage(language: TextLanguage) {
        val safeTarget = if (language == TextLanguage.AUTO) TextLanguage.RU else language
        context.readerDataStore.edit { it[Keys.TARGET_LANGUAGE] = safeTarget.code }
    }

    suspend fun setSourceLanguage(language: TextLanguage) {
        context.readerDataStore.edit { it[Keys.SOURCE_LANGUAGE] = language.code }
    }

    suspend fun saveReaderDocument(text: String, sourceLang: TextLanguage, detectedCode: String) {
        context.readerDataStore.edit {
            it[Keys.LAST_READER_TEXT] = text
            it[Keys.SOURCE_LANGUAGE] = sourceLang.code
            it[Keys.DETECTED_SOURCE_CODE] = detectedCode
        }
    }
}
