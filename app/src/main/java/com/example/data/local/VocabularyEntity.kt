package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "vocabulary")
data class VocabularyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val wordOrPhrase: String,
    val normalizedKey: String,
    val lemma: String,
    val partOfSpeech: String,
    val translation: String,
    val definition: String,
    val contextualMeaning: String,
    val sourceSentence: String,
    val sourceLangCode: String,
    val targetLangCode: String,
    val createdAt: Long = System.currentTimeMillis()
)
