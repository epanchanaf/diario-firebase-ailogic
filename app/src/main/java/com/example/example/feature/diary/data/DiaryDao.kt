package com.example.example.feature.diary.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DiaryDao {
    @Query("SELECT * FROM entries ORDER BY createdAt DESC")
    fun observeEntries(): Flow<List<DiaryEntry>>

    @Query("SELECT * FROM entries WHERE id = :id LIMIT 1")
    suspend fun entryById(id: String): DiaryEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(entry: DiaryEntry)

    @Query("DELETE FROM entries WHERE id = :id")
    suspend fun delete(id: String)
}
