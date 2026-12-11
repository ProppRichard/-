package com.example.data.local

import com.example.model.WordAnalysisResult
import kotlinx.coroutines.flow.Flow

class VocabularyRepository(private val dao: VocabularyDao) {
    val allWords: Flow<List<VocabularyEntity>> = dao.observeAll()

    suspend fun isSaved(wordOrPhrase: String, targetLangCode: String): Boolean {
        val key = normalizeKey(wordOrPhrase)
        return dao.findByKeyAndTarget(key, targetLangCode) != null
    }

    suspend fun saveAnalysis(analysis: WordAnalysisResult): Long {
        val key = normalizeKey(analysis.selectedText)
        val existing = dao.findByKeyAndTarget(key, analysis.targetLangCode)
        val entity = VocabularyEntity(
            id = existing?.id ?: 0L,
            wordOrPhrase = analysis.selectedText.trim(),
            normalizedKey = key,
            lemma = analysis.lemma.trim(),
            partOfSpeech = analysis.partOfSpeech.trim(),
            translation = analysis.translation.trim(),
            definition = analysis.definition.trim(),
            contextualMeaning = analysis.contextualMeaning.trim(),
            sourceSentence = analysis.sentenceContext.trim(),
            sourceLangCode = analysis.sourceLangCode,
            targetLangCode = analysis.targetLangCode
        )
        return dao.insert(entity)
    }

    suspend fun removeAnalysis(wordOrPhrase: String, targetLangCode: String) {
        dao.deleteByKeyAndTarget(normalizeKey(wordOrPhrase), targetLangCode)
    }

    suspend fun deleteById(id: Long) {
        dao.deleteById(id)
    }

    companion object {
        fun normalizeKey(text: String): String =
            text.trim().lowercase().replace(Regex("\\s+"), " ")
    }
}
