package com.example.model

import java.util.Locale

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class UiLanguage(val code: String, val nativeLabel: String) {
    RU("ru", "Русский"),
    EN("en", "English"),
    KK("kk", "Қазақша")
}

enum class TextLanguage(
    val code: String,
    val shortBadge: String,
    val englishName: String,
    val russianName: String,
    val kazakhName: String,
    val locale: Locale?
) {
    AUTO("auto", "AUTO", "Auto-detect", "Автоопределение", "Автоанықтау", null),
    EN("en", "EN", "English", "Английский", "Ағылшын", Locale.US),
    RU("ru", "RU", "Russian", "Русский", "Орыс", Locale("ru", "RU")),
    DE("de", "DE", "German", "Немецкий", "Неміс", Locale.GERMANY),
    FR("fr", "FR", "French", "Французский", "Француз", Locale.FRANCE),
    ES("es", "ES", "Spanish", "Испанский", "Испан", Locale("es", "ES")),
    JA("ja", "JA", "Japanese", "Японский", "Жапон", Locale.JAPAN),
    ZH("zh", "ZH", "Chinese", "Китайский", "Қытай", Locale.SIMPLIFIED_CHINESE),
    KK("kk", "KZ", "Kazakh", "Казахский", "Қазақ", Locale("kk", "KZ"));

    fun displayName(uiLanguage: UiLanguage): String = when (uiLanguage) {
        UiLanguage.RU -> russianName
        UiLanguage.EN -> englishName
        UiLanguage.KK -> kazakhName
    }

    companion object {
        val targetLanguages: List<TextLanguage> = entries.filter { it != AUTO }

        fun fromCode(code: String?): TextLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: EN
    }
}

data class WordAnalysisResult(
    val selectedText: String,
    val lemma: String,
    val partOfSpeech: String,
    val translation: String,
    val definition: String,
    val contextualMeaning: String,
    val sentenceContext: String,
    val sourceLangCode: String,
    val targetLangCode: String
)

sealed interface AnalysisUiState {
    data object Idle : AnalysisUiState
    data class Loading(val query: String) : AnalysisUiState
    data class Success(val result: WordAnalysisResult) : AnalysisUiState
    data class Error(val query: String, val message: String) : AnalysisUiState
}

sealed interface OcrUiState {
    data object Idle : OcrUiState
    data object Processing : OcrUiState
    data class Error(val message: String) : OcrUiState
}

data class OcrResult(
    val extractedText: String,
    val detectedLanguageCode: String
)
