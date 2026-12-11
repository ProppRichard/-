package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.model.OcrResult
import com.example.model.TextLanguage
import com.example.model.WordAnalysisResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "ReaderAiRepository"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class ReaderAiRepository {

    private val ocrSchema = Schema.obj(
        properties = mapOf(
            "extractedText" to Schema.string(
                description = "All readable text extracted verbatim from the image, preserving paragraphs and line breaks."
            ),
            "detectedLanguageCode" to Schema.enumeration(
                values = listOf("en", "ru", "de", "fr", "es", "ja", "zh", "kk"),
                description = "Primary ISO 639-1 language code of the extracted text."
            )
        )
    )

    private val analysisSchema = Schema.obj(
        properties = mapOf(
            "lemma" to Schema.string(
                description = "Dictionary base form (initial/canonical form) of the selected word or phrase in the source language."
            ),
            "partOfSpeech" to Schema.string(
                description = "Part of speech or grammatical category label written in the target translation language."
            ),
            "translation" to Schema.string(
                description = "Natural, accurate translation of the selected word or phrase into the target language."
            ),
            "definition" to Schema.string(
                description = "Clear, concise dictionary definition of the word or phrase written in the target language."
            ),
            "contextualMeaning" to Schema.string(
                description = "Explanation written in the target language describing the exact nuance and role of the word or phrase in the given sentence."
            ),
            "detectedSourceLangCode" to Schema.enumeration(
                values = listOf("en", "ru", "de", "fr", "es", "ja", "zh", "kk"),
                description = "ISO 639-1 language code of the source text."
            )
        )
    )

    private fun ocrConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = ocrSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun analysisConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = analysisSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryOcrModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = ocrConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackOcrModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = ocrConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryAnalysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = analysisConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackAnalysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = analysisConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun extractTextFromImage(
        bitmap: Bitmap,
        sourceLanguage: TextLanguage
    ): OcrResult {
        val langHint = if (sourceLanguage == TextLanguage.AUTO) {
            "Detect the primary language automatically."
        } else {
            "The text is expected to be in ${sourceLanguage.englishName} (${sourceLanguage.code})."
        }

        val prompt = content {
            image(bitmap)
            text(
                "Perform accurate OCR on this image. Extract all readable text verbatim, " +
                    "preserving paragraph structure and natural line breaks. Do not translate or summarize. " +
                    langHint
            )
        }

        val jsonString = runWithFallback(primaryOcrModel, fallbackOcrModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("OCR returned an empty response.")
        }

        val json = JSONObject(jsonString)
        val extracted = json.optString("extractedText", "").trim()
        val detected = json.optString(
            "detectedLanguageCode",
            if (sourceLanguage == TextLanguage.AUTO) "en" else sourceLanguage.code
        )
        if (extracted.isEmpty()) {
            throw IllegalStateException("No readable text was detected in the image.")
        }
        return OcrResult(
            extractedText = extracted,
            detectedLanguageCode = detected
        )
    }

    suspend fun analyzeSelection(
        selectedText: String,
        sentenceContext: String,
        sourceLanguage: TextLanguage,
        targetLanguage: TextLanguage
    ): WordAnalysisResult {
        val sourceHint = if (sourceLanguage == TextLanguage.AUTO) {
            "Auto-detect the source language of the sentence."
        } else {
            "Source language: ${sourceLanguage.englishName} (${sourceLanguage.code})."
        }

        val prompt = """
            Analyze the selected word or phrase for a language learner reading a text.
            $sourceHint
            Target language for all explanations (translation, partOfSpeech, definition, contextualMeaning): ${targetLanguage.englishName} (${targetLanguage.code}).
            
            Selected word or phrase: "$selectedText"
            Full sentence context: "$sentenceContext"
            
            Provide:
            1. lemma: The exact dictionary base/initial form of "$selectedText" in the source language (e.g., infinitive for verbs, nominative singular for nouns).
            2. partOfSpeech: Grammatical category written in ${targetLanguage.englishName}.
            3. translation: Direct, natural translation of "$selectedText" in ${targetLanguage.englishName}.
            4. definition: Brief general dictionary definition written in ${targetLanguage.englishName}.
            5. contextualMeaning: Clear explanation written in ${targetLanguage.englishName} of what "$selectedText" means specifically in this sentence context.
            6. detectedSourceLangCode: Two-letter code from [en, ru, de, fr, es, ja, zh, kk].
        """.trimIndent()

        val jsonString = runWithFallback(primaryAnalysisModel, fallbackAnalysisModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Model returned an empty analysis.")
        }

        val json = JSONObject(jsonString)
        val detectedSource = json.optString(
            "detectedSourceLangCode",
            if (sourceLanguage == TextLanguage.AUTO) "en" else sourceLanguage.code
        )
        return WordAnalysisResult(
            selectedText = selectedText,
            lemma = json.optString("lemma", selectedText).ifBlank { selectedText },
            partOfSpeech = json.optString("partOfSpeech", ""),
            translation = json.optString("translation", ""),
            definition = json.optString("definition", ""),
            contextualMeaning = json.optString("contextualMeaning", ""),
            sentenceContext = sentenceContext,
            sourceLangCode = detectedSource,
            targetLangCode = targetLanguage.code
        )
    }
}
