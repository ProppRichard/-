package com.example

import com.example.model.TextLanguage
import com.example.util.TextTokenizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextTokenizerTest {
    @Test
    fun tokenizeEnglish_extractsWordsAndSentenceContext() {
        val text = "Hello world! Reading books is fun."
        val doc = TextTokenizer.tokenize(text, TextLanguage.EN)

        val words = doc.tokens.filter { it.isWord }
        assertEquals(listOf("Hello", "world", "Reading", "books", "is", "fun"), words.map { it.rawText })

        val readingIdx = words[2].index
        val booksIdx = words[3].index
        assertEquals("Reading books", doc.textForRange(readingIdx, booksIdx))
        assertEquals("Reading books is fun.", doc.sentenceForRange(readingIdx, booksIdx))
    }

    @Test
    fun tokenizeJapanese_segmentsWithoutSpaces() {
        val text = "今日はいい天気です。"
        val doc = TextTokenizer.tokenize(text, TextLanguage.JA)

        val words = doc.tokens.filter { it.isWord }
        assertTrue(words.size >= 3)
        assertEquals("今日はいい天気です。", doc.sentenceForRange(words.first().index, words.last().index))
    }
}
