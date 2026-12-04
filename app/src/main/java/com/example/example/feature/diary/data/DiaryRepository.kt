package com.example.example.feature.diary.data

import kotlinx.coroutines.flow.Flow

class DiaryRepository(private val dao: DiaryDao) {
    fun observeEntries(): Flow<List<DiaryEntry>> = dao.observeEntries()
    suspend fun entryById(id: String): DiaryEntry? = dao.entryById(id)
    suspend fun save(entry: DiaryEntry) = dao.save(entry)
    suspend fun delete(id: String) = dao.delete(id)
}
