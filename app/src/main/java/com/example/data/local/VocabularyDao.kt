package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VocabularyDao {
    @Query("SELECT * FROM vocabulary ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<VocabularyEntity>>

    @Query(
        "SELECT * FROM vocabulary " +
            "WHERE normalizedKey = :normalizedKey AND targetLangCode = :targetLangCode " +
            "LIMIT 1"
    )
    suspend fun findByKeyAndTarget(
        normalizedKey: String,
        targetLangCode: String
    ): VocabularyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: VocabularyEntity): Long

    @Query("DELETE FROM vocabulary WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query(
        "DELETE FROM vocabulary WHERE normalizedKey = :normalizedKey AND targetLangCode = :targetLangCode"
    )
    suspend fun deleteByKeyAndTarget(normalizedKey: String, targetLangCode: String)
}
