package com.example.example.feature.diary.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.example.feature.diary.data.DiaryAiService
import com.example.example.feature.diary.data.DiaryDatabase
import com.example.example.feature.diary.data.DiaryEntry
import com.example.example.feature.diary.data.DiaryRepository
import com.example.example.feature.diary.data.Sentiment
import com.example.example.feature.diary.state.DiaryUiState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.util.UUID

class DiaryViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = DiaryRepository(DiaryDatabase.get(application).diaryDao())
    private val aiService = DiaryAiService()

    val entries: Flow<List<DiaryEntry>> = repository.observeEntries()
    var uiState by mutableStateOf(DiaryUiState())
        private set

    fun save(id: String?, title: String, content: String, audioPath: String?, imagePaths: List<String>) =
        viewModelScope.launch {
            if (content.isBlank()) {
                uiState = uiState.copy(message = "Escribe algo antes de guardar.")
                return@launch
            }
            uiState = uiState.copy(isBusy = true, message = null)
            try {
                val existing = if (id != null) repository.entryById(id) else null
                val entry = DiaryEntry(
                    id = id ?: UUID.randomUUID().toString(),
                    createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                    updatedAt = existing?.let { System.currentTimeMillis() },
                    title = title.trim(),
                    content = content.trim(),
                    audioPath = audioPath,
                    imagePaths = imagePaths.joinToString("|"),
                    sentiment = existing?.sentiment ?: Sentiment.NEUTRAL.name,
                    tags = existing?.tags.orEmpty(),
                    aiSummary = existing?.aiSummary,
                )
                repository.save(entry)
                try {
                    val analyzedEntry = aiService.analyze(entry)
                    if (repository.entryById(entry.id) == entry) repository.save(analyzedEntry)
                } catch (error: Exception) {
                    uiState = uiState.copy(message = "Entrada guardada, pero no se pudo completar el análisis de IA: ${error.localizedMessage}")
                }
            } catch (error: Exception) {
                uiState = uiState.copy(message = "No se pudo guardar: ${error.localizedMessage}")
            } finally {
                uiState = uiState.copy(isBusy = false)
            }
        }

    fun delete(id: String) = viewModelScope.launch { repository.delete(id) }

    fun answer(prompt: String, callback: (String) -> Unit) = viewModelScope.launch {
        uiState = uiState.copy(isBusy = true, message = null)
        try {
            callback(aiService.answer(prompt))
        } catch (error: Exception) {
            callback("No se pudo consultar Gemini: ${error.localizedMessage}")
        } finally {
            uiState = uiState.copy(isBusy = false)
        }
    }

    fun transcribe(path: String, callback: (String) -> Unit) = viewModelScope.launch {
        uiState = uiState.copy(isBusy = true, message = null)
        try {
            callback(aiService.transcribe(path))
        } catch (error: Exception) {
            uiState = uiState.copy(message = "No se pudo transcribir el audio: ${error.localizedMessage}")
        } finally {
            uiState = uiState.copy(isBusy = false)
        }
    }

    fun dismissMessage() {
        uiState = uiState.copy(message = null)
    }
}
