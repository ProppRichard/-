package com.example.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ReaderAiRepository
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.local.ReaderPreferences
import com.example.data.local.VocabularyEntity
import com.example.data.local.VocabularyRepository
import com.example.model.AnalysisUiState
import com.example.model.AppStrings
import com.example.model.OcrUiState
import com.example.model.TextLanguage
import com.example.model.ThemeMode
import com.example.model.UiLanguage
import com.example.model.appStringsFor
import com.example.util.ImageUtils
import com.example.util.TextTokenizer
import com.example.util.TokenizedDocument
import com.example.util.TtsManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "ReaderViewModel"

class ReaderViewModel(application: Application) : AndroidViewModel(application) {
    private val preferencesRepo = PreferencesRepository(application)
    private val vocabularyRepo = VocabularyRepository(
        AppDatabase.getInstance(application).vocabularyDao()
    )
    private val aiRepo = ReaderAiRepository()
    private val ttsManager = TtsManager(application)

    val preferences: StateFlow<ReaderPreferences> = preferencesRepo.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = ReaderPreferences()
        )

    val vocabulary: StateFlow<List<VocabularyEntity>> = vocabularyRepo.allWords
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val isSpeaking: StateFlow<Boolean> = ttsManager.isSpeaking

    private val _tokenizedDoc = MutableStateFlow(TokenizedDocument(emptyList(), emptyList()))
    val tokenizedDoc: StateFlow<TokenizedDocument> = _tokenizedDoc.asStateFlow()

    private val _isPhraseMode = MutableStateFlow(false)
    val isPhraseMode: StateFlow<Boolean> = _isPhraseMode.asStateFlow()

    private val _selectionRange = MutableStateFlow<IntRange?>(null)
    val selectionRange: StateFlow<IntRange?> = _selectionRange.asStateFlow()

    private val _analysisState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
    val analysisState: StateFlow<AnalysisUiState> = _analysisState.asStateFlow()

    private val _ocrState = MutableStateFlow<OcrUiState>(OcrUiState.Idle)
    val ocrState: StateFlow<OcrUiState> = _ocrState.asStateFlow()

    private val _isAddTextSheetOpen = MutableStateFlow(false)
    val isAddTextSheetOpen: StateFlow<Boolean> = _isAddTextSheetOpen.asStateFlow()

    private val _pendingManualText = MutableStateFlow("")
    val pendingManualText: StateFlow<String> = _pendingManualText.asStateFlow()

    private val _pendingSourceLanguage = MutableStateFlow(TextLanguage.AUTO)
    val pendingSourceLanguage: StateFlow<TextLanguage> = _pendingSourceLanguage.asStateFlow()

    private val _dictionarySearchQuery = MutableStateFlow("")
    val dictionarySearchQuery: StateFlow<String> = _dictionarySearchQuery.asStateFlow()

    private val _dictionaryLangFilter = MutableStateFlow<String?>(null)
    val dictionaryLangFilter: StateFlow<String?> = _dictionaryLangFilter.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>()
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    val isCurrentAnalysisSaved: StateFlow<Boolean> = combine(
        _analysisState,
        vocabulary
    ) { state, savedList ->
        if (state is AnalysisUiState.Success) {
            val key = VocabularyRepository.normalizeKey(state.result.selectedText)
            savedList.any {
                it.normalizedKey == key && it.targetLangCode == state.result.targetLangCode
            }
        } else {
            false
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    val filteredVocabulary: StateFlow<List<VocabularyEntity>> = combine(
        vocabulary,
        _dictionarySearchQuery,
        _dictionaryLangFilter
    ) { items, query, langFilter ->
        val q = query.trim().lowercase()
        items.filter { item ->
            val matchesLang = langFilter == null || item.sourceLangCode.equals(langFilter, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                item.wordOrPhrase.lowercase().contains(q) ||
                item.lemma.lowercase().contains(q) ||
                item.translation.lowercase().contains(q) ||
                item.contextualMeaning.lowercase().contains(q)
            matchesLang && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private var lastAnalyzedRange: IntRange? = null

    init {
        viewModelScope.launch {
            preferences.collect { prefs ->
                val activeText = prefs.lastReaderText
                val currentReconstructed = _tokenizedDoc.value.tokens.joinToString("") { it.rawText }
                if (activeText != currentReconstructed) {
                    val tokLang = if (prefs.sourceLanguage == TextLanguage.AUTO) {
                        TextLanguage.fromCode(prefs.detectedSourceCode)
                    } else {
                        prefs.sourceLanguage
                    }
                    _tokenizedDoc.value = TextTokenizer.tokenize(activeText, tokLang)
                }
            }
        }
    }

    private fun currentStrings(): AppStrings = appStringsFor(preferences.value.uiLanguage)

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepo.setThemeMode(mode) }
    }

    fun toggleDarkTheme(currentlyDark: Boolean) {
        setThemeMode(if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK)
    }

    fun setUiLanguage(language: UiLanguage) {
        viewModelScope.launch { preferencesRepo.setUiLanguage(language) }
    }

    fun setTargetLanguage(language: TextLanguage) {
        viewModelScope.launch {
            preferencesRepo.setTargetLanguage(language)
            val activeAnalysis = _analysisState.value
            val range = lastAnalyzedRange
            if (activeAnalysis is AnalysisUiState.Success && range != null) {
                analyzeTokenRange(range.first, range.last, overrideTarget = language)
            }
        }
    }

    fun openAddTextSheet() {
        _pendingSourceLanguage.value = preferences.value.sourceLanguage
        _pendingManualText.value = preferences.value.lastReaderText
        _ocrState.value = OcrUiState.Idle
        _isAddTextSheetOpen.value = true
    }

    fun closeAddTextSheet() {
        _isAddTextSheetOpen.value = false
        _ocrState.value = OcrUiState.Idle
    }

    fun setPendingManualText(text: String) {
        _pendingManualText.value = text
    }

    fun setPendingSourceLanguage(language: TextLanguage) {
        _pendingSourceLanguage.value = language
    }

    fun applyManualText() {
        val cleaned = _pendingManualText.value.trim()
        val chosenLang = _pendingSourceLanguage.value
        val fallbackCode = if (chosenLang == TextLanguage.AUTO) "en" else chosenLang.code
        viewModelScope.launch {
            preferencesRepo.saveReaderDocument(cleaned, chosenLang, fallbackCode)
            val tokLang = if (chosenLang == TextLanguage.AUTO) {
                TextLanguage.fromCode(fallbackCode)
            } else {
                chosenLang
            }
            _tokenizedDoc.value = TextTokenizer.tokenize(cleaned, tokLang)
            _selectionRange.value = null
            _isPhraseMode.value = false
            _isAddTextSheetOpen.value = false
        }
    }

    fun clearReaderText() {
        viewModelScope.launch {
            preferencesRepo.saveReaderDocument("", preferences.value.sourceLanguage, "en")
            _tokenizedDoc.value = TokenizedDocument(emptyList(), emptyList())
            _selectionRange.value = null
            _isPhraseMode.value = false
            _analysisState.value = AnalysisUiState.Idle
        }
    }

    fun recognizeImageFromUri(uri: Uri) {
        val chosenLang = _pendingSourceLanguage.value
        viewModelScope.launch {
            _ocrState.value = OcrUiState.Processing
            try {
                val bitmap = ImageUtils.decodeScaledBitmap(getApplication(), uri)
                val ocrResult = aiRepo.extractTextFromImage(bitmap, chosenLang)
                val effectiveLang = if (chosenLang == TextLanguage.AUTO) {
                    TextLanguage.fromCode(ocrResult.detectedLanguageCode)
                } else {
                    chosenLang
                }
                preferencesRepo.saveReaderDocument(
                    text = ocrResult.extractedText,
                    sourceLang = chosenLang,
                    detectedCode = ocrResult.detectedLanguageCode
                )
                _tokenizedDoc.value = TextTokenizer.tokenize(ocrResult.extractedText, effectiveLang)
                _pendingManualText.value = ocrResult.extractedText
                _selectionRange.value = null
                _isPhraseMode.value = false
                _ocrState.value = OcrUiState.Idle
                _isAddTextSheetOpen.value = false
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "OCR timed out", e)
                _ocrState.value = OcrUiState.Error(
                    e.localizedMessage ?: "Timed out while recognizing text."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "OCR failed", e)
                _ocrState.value = OcrUiState.Error(
                    e.localizedMessage ?: "Failed to recognize text from image."
                )
            }
        }
    }

    fun togglePhraseSelectionMode() {
        val next = !_isPhraseMode.value
        _isPhraseMode.value = next
        if (!next) {
            _selectionRange.value = null
        }
    }

    fun onTokenTapped(tokenIndex: Int) {
        val doc = _tokenizedDoc.value
        val token = doc.tokens.getOrNull(tokenIndex) ?: return
        if (!token.isWord) return

        if (_isPhraseMode.value) {
            val current = _selectionRange.value
            _selectionRange.value = if (current == null || current.first != current.last) {
                tokenIndex..tokenIndex
            } else {
                minOf(current.first, tokenIndex)..maxOf(current.first, tokenIndex)
            }
        } else {
            _selectionRange.value = tokenIndex..tokenIndex
            analyzeTokenRange(tokenIndex, tokenIndex)
        }
    }

    fun onTokenLongPressed(tokenIndex: Int) {
        val doc = _tokenizedDoc.value
        val token = doc.tokens.getOrNull(tokenIndex) ?: return
        if (!token.isWord) return

        _isPhraseMode.value = true
        _selectionRange.value = tokenIndex..tokenIndex
    }

    fun clearSelection() {
        _selectionRange.value = null
    }

    fun analyzeCurrentSelection() {
        val range = _selectionRange.value ?: return
        analyzeTokenRange(range.first, range.last)
    }

    fun retryLastAnalysis() {
        val range = lastAnalyzedRange ?: return
        analyzeTokenRange(range.first, range.last)
    }

    private fun analyzeTokenRange(
        startIndex: Int,
        endIndex: Int,
        overrideTarget: TextLanguage? = null
    ) {
        val doc = _tokenizedDoc.value
        val selectedText = doc.textForRange(startIndex, endIndex)
        if (selectedText.isBlank()) return
        val sentence = doc.sentenceForRange(startIndex, endIndex).ifBlank { selectedText }

        lastAnalyzedRange = startIndex..endIndex
        val prefs = preferences.value
        val targetLang = overrideTarget ?: prefs.targetLanguage
        val sourceLang = if (prefs.sourceLanguage == TextLanguage.AUTO) {
            TextLanguage.fromCode(prefs.detectedSourceCode)
        } else {
            prefs.sourceLanguage
        }

        viewModelScope.launch {
            _analysisState.value = AnalysisUiState.Loading(selectedText)
            try {
                val result = aiRepo.analyzeSelection(
                    selectedText = selectedText,
                    sentenceContext = sentence,
                    sourceLanguage = if (prefs.sourceLanguage == TextLanguage.AUTO) {
                        TextLanguage.AUTO
                    } else {
                        sourceLang
                    },
                    targetLanguage = targetLang
                )
                _analysisState.value = AnalysisUiState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Analysis timed out", e)
                _analysisState.value = AnalysisUiState.Error(
                    query = selectedText,
                    message = e.localizedMessage ?: "Request timed out. Please retry."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Analysis failed", e)
                _analysisState.value = AnalysisUiState.Error(
                    query = selectedText,
                    message = e.localizedMessage ?: "Failed to analyze selection."
                )
            }
        }
    }

    fun dismissAnalysisSheet() {
        ttsManager.stop()
        _analysisState.value = AnalysisUiState.Idle
        if (!_isPhraseMode.value) {
            _selectionRange.value = null
        }
    }

    fun toggleSaveCurrentWord() {
        val state = _analysisState.value as? AnalysisUiState.Success ?: return
        viewModelScope.launch {
            val result = state.result
            val alreadySaved = vocabularyRepo.isSaved(result.selectedText, result.targetLangCode)
            if (alreadySaved) {
                vocabularyRepo.removeAnalysis(result.selectedText, result.targetLangCode)
            } else {
                vocabularyRepo.saveAnalysis(result)
            }
        }
    }

    fun speakText(text: String, langCode: String) {
        ttsManager.speak(text, langCode) {
            viewModelScope.launch {
                _snackbarEvents.emit(currentStrings().ttsUnavailableForLanguage)
            }
        }
    }

    fun notifyMessage(message: String) {
        viewModelScope.launch {
            _snackbarEvents.emit(message)
        }
    }

    fun setDictionarySearchQuery(query: String) {
        _dictionarySearchQuery.value = query
    }

    fun setDictionaryLangFilter(langCode: String?) {
        _dictionaryLangFilter.value = langCode
    }

    fun deleteVocabularyEntry(id: Long) {
        viewModelScope.launch {
            vocabularyRepo.deleteById(id)
        }
    }

    fun copyFilteredDictionaryToClipboard() {
        val items = filteredVocabulary.value
        if (items.isEmpty()) return

        val formatted = items.joinToString(separator = "\n\n") { entry ->
            buildString {
                append(entry.wordOrPhrase)
                if (entry.lemma.isNotBlank() && !entry.lemma.equals(entry.wordOrPhrase, ignoreCase = true)) {
                    append(" (")
                    append(entry.lemma)
                    append(")")
                }
                if (entry.partOfSpeech.isNotBlank()) {
                    append(" [")
                    append(entry.partOfSpeech)
                    append("]")
                }
                append(" — ")
                append(entry.translation)
                if (entry.contextualMeaning.isNotBlank()) {
                    append("\n  ")
                    append(entry.contextualMeaning)
                }
            }
        }

        val clipboard = getApplication<Application>()
            .getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Dictionary", formatted))

        viewModelScope.launch {
            _snackbarEvents.emit(currentStrings().dictionaryCopiedMessage)
        }
    }

    override fun onCleared() {
        ttsManager.shutdown()
        super.onCleared()
    }
}
