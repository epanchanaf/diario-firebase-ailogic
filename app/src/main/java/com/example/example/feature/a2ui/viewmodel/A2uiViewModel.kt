package com.example.example.feature.a2ui.viewmodel

import android.app.Application
import androidx.a2ui.compose.runtime.A2uiMessageParser
import androidx.a2ui.compose.ui.A2uiMessageProcessor
import androidx.a2ui.compose.ui.catalog.A2uiBasicCatalogV1
import androidx.a2ui.model.protocol.*
import androidx.compose.material3.a2ui.catalog.MaterialA2uiBasicCatalogV1Defaults
import androidx.compose.material3.a2ui.catalog.materialA2uiBasicCatalogV1
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.example.feature.a2ui.data.A2uiRepository
import com.example.example.feature.a2ui.state.A2uiUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class A2uiViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = A2uiRepository()
    private val parser = A2uiMessageParser()
    private val catalog = materialA2uiBasicCatalogV1(
        image = MaterialA2uiBasicCatalogV1Defaults.image { _, _, _, _, _ -> },
        video = MaterialA2uiBasicCatalogV1Defaults.video { _, _, _ -> },
        audioPlayer = MaterialA2uiBasicCatalogV1Defaults.audioPlayer { _, _, _, _ -> },
        functions = object : A2uiBasicCatalogV1.Functions {
            override fun openUrl(url: String, executionContext: A2uiExecutionContext) { }
        },
    )
    private val processor = A2uiMessageProcessor(listOf(catalog))
    val surfaces = processor.activeSurfaces
    var uiState by mutableStateOf(A2uiUiState())
        private set
    private var currentMemories = "[]"
    private var job: Job? = null
    private var sequence = 0
    private var surfaceCreated = false

    init {
        viewModelScope.launch(Dispatchers.Default) { processor.collectMessages() }
        viewModelScope.launch {
            processor.outboundEvents.collect { event ->
                when (event) {
                    is A2uiClientEventMessage -> {
                        val data = JSONObject().put("nombre", event.type)
                            .put("componente", event.componentId).put("contexto", JSONObject(event.context)).toString()
                        generate(currentMemories, data)
                    }
                    is A2uiClientErrorMessage -> uiState = uiState.copy(error = "Error A2UI: ${event.message}")
                }
            }
        }
    }

    fun updatePrompt(prompt: String) { uiState = uiState.copy(prompt = prompt) }

    fun generate(memories: String, event: String? = null) {
        currentMemories = memories
        val turn = ++sequence
        job?.cancel()
        val prompt = uiState.prompt
        uiState = uiState.copy(isLoading = true, error = null)
        job = viewModelScope.launch {
            try {
                val messages = repository.generate(prompt, memories, event)
                val parsed = parseMessages(messages)
                if (turn != sequence) return@launch
                if (surfaceCreated) processor.processMessage(A2uiDeleteSurfaceMessage("diary"))
                processor.processMessage(A2uiCreateSurfaceMessage("diary", catalog.id))
                surfaceCreated = true
                parsed.forEach(processor::processMessage)
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                if (turn == sequence) uiState = uiState.copy(error = "No se pudo generar la vista: ${error.localizedMessage}")
            } finally {
                if (turn == sequence) uiState = uiState.copy(isLoading = false)
            }
        }
    }

    private fun parseMessages(messages: JSONArray): List<A2uiServerToClientMessage> {
        require(messages.length() in 1..10) { "Cantidad de mensajes no válida." }
        var hasRoot = false
        val allowed = setOf("Column", "Row", "Card", "Text", "Button", "TextField", "CheckBox", "Divider", "Slider", "ChoicePicker")
        return (0 until messages.length()).map { index ->
            val msg = parser.parse(messages.getJSONObject(index).toString())
            require(msg.surfaceId == "diary") { "Superficie no permitida." }
            when (msg) {
                is A2uiUpdateComponentsMessage -> {
                    require(msg.components.size <= 100)
                    require(msg.components.all { it.type in allowed && it.id.length <= 80 })
                    hasRoot = hasRoot || msg.components.any { it.id == "root" }
                }
                is A2uiUpdateDataModelMessage -> Unit
                else -> error("Tipo de mensaje no permitido.")
            }
            msg
        }.also { require(hasRoot) { "Falta el componente raíz." } }
    }

}
