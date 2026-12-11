package com.example.util

import com.example.model.TextLanguage
import java.text.BreakIterator
import java.util.Locale

data class TextToken(
    val index: Int,
    val rawText: String,
    val isWord: Boolean,
    val sentenceIndex: Int
)

data class TokenizedDocument(
    val tokens: List<TextToken>,
    val sentences: List<String>
) {
    fun sentenceForRange(startIndex: Int, endIndex: Int): String {
        if (tokens.isEmpty() || sentences.isEmpty()) return ""
        val minIdx = minOf(startIndex, endIndex).coerceIn(0, tokens.lastIndex)
        val maxIdx = maxOf(startIndex, endIndex).coerceIn(0, tokens.lastIndex)
        val firstSentence = tokens[minIdx].sentenceIndex
        val lastSentence = tokens[maxIdx].sentenceIndex
        return (firstSentence..lastSentence)
            .mapNotNull { sentences.getOrNull(it)?.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ")
    }

    fun textForRange(startIndex: Int, endIndex: Int): String {
        if (tokens.isEmpty()) return ""
        val minIdx = minOf(startIndex, endIndex).coerceIn(0, tokens.lastIndex)
        val maxIdx = maxOf(startIndex, endIndex).coerceIn(0, tokens.lastIndex)
        return tokens.subList(minIdx, maxIdx + 1)
            .joinToString(separator = "") { it.rawText }
            .trim()
    }
}

object TextTokenizer {
    fun tokenize(text: String, language: TextLanguage): TokenizedDocument {
        if (text.isEmpty()) {
            return TokenizedDocument(emptyList(), emptyList())
        }

        val locale = language.locale ?: Locale.getDefault()

        val sentenceIterator = BreakIterator.getSentenceInstance(locale)
        sentenceIterator.setText(text)
        val sentenceRanges = mutableListOf<IntRange>()
        val sentences = mutableListOf<String>()

        var sStart = sentenceIterator.first()
        var sEnd = sentenceIterator.next()
        while (sEnd != BreakIterator.DONE) {
            val sub = text.substring(sStart, sEnd)
            if (sub.isNotBlank()) {
                sentenceRanges.add(sStart until sEnd)
                sentences.add(sub.trim())
            }
            sStart = sEnd
            sEnd = sentenceIterator.next()
        }
        if (sentences.isEmpty()) {
            sentenceRanges.add(text.indices)
            sentences.add(text.trim())
        }

        val wordIterator = BreakIterator.getWordInstance(locale)
        wordIterator.setText(text)
        val tokens = mutableListOf<TextToken>()

        var wStart = wordIterator.first()
        var wEnd = wordIterator.next()
        var tokenIndex = 0
        var activeSentencePtr = 0

        while (wEnd != BreakIterator.DONE) {
            val raw = text.substring(wStart, wEnd)
            if (raw.isNotEmpty()) {
                while (
                    activeSentencePtr < sentenceRanges.lastIndex &&
                    wStart > sentenceRanges[activeSentencePtr].last
                ) {
                    activeSentencePtr++
                }
                val hasLetterOrDigit = raw.any { it.isLetterOrDigit() }
                tokens.add(
                    TextToken(
                        index = tokenIndex++,
                        rawText = raw,
                        isWord = hasLetterOrDigit,
                        sentenceIndex = activeSentencePtr
                    )
                )
            }
            wStart = wEnd
            wEnd = wordIterator.next()
        }

        return TokenizedDocument(tokens = tokens, sentences = sentences)
    }
}
