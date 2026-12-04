@file:OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)

package com.example.example.feature.live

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
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

enum class LivePhase { STOPPED, CONNECTING, LISTENING, INPUT_DETECTED, PROCESSING, RECEIVING, ERROR }

class LiveVoiceViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = DiaryRepository(DiaryDatabase.get(application).diaryDao())
    private val ai = DiaryAiService()
    private var session: LiveSession? = null
    private var connectionJob: Job? = null
    private var phaseJob: Job? = null
    var phase by mutableStateOf(LivePhase.STOPPED)
        private set
    @Volatile private var generation = 0
    var status by mutableStateOf("Inicia una conversación para hablar con el asistente.")
        private set
    var active by mutableStateOf(false)
        private set
    var connecting by mutableStateOf(false)
        private set
    var pendingDeletion by mutableStateOf<DiaryEntry?>(null)
        private set
    var requestedColor by mutableStateOf<String?>(null)
        private set
    var requestedA2ui by mutableStateOf<String?>(null)
        private set

    private fun declaration(name: String, description: String, parameters: Map<String, Schema>, optional: List<String> = emptyList()) =
        FunctionDeclaration(name, description, parameters, optional)

    private val model by lazy {
        val functions = listOf(
            declaration("createDiaryEntry", "Guarda una entrada en el diario", mapOf("content" to Schema.string("Contenido dictado"), "title" to Schema.string("Título breve")), listOf("title")),
            declaration("setAppColor", "Cambia el color principal de la aplicación", mapOf("color" to Schema.string("blue, red, green, purple, orange, pink, teal, indigo, brown o amber"))),
            declaration("getDiarySummary", "Consulta entradas del diario para resumirlas", mapOf("timeRange" to Schema.string("today, week, month o all"))),
            declaration("deleteEntry", "Solicita al usuario confirmar en pantalla la eliminación de una entrada", mapOf("target" to Schema.string("last para la más reciente; first para la más antigua"))),
            declaration("showDiaryA2ui", "Abre una vista generada de las entradas", mapOf("request" to Schema.string("Petición para la vista"))),
        )
        Firebase.ai(backend = GenerativeBackend.agentPlatform("us-central1")).liveModel(
            modelName = "gemini-live-2.5-flash-native-audio",
            generationConfig = liveGenerationConfig {
                responseModality = ResponseModality.AUDIO
                inputAudioTranscription = AudioTranscriptionConfig()
                outputAudioTranscription = AudioTranscriptionConfig()
            },
            systemInstruction = content { text("""
                Eres un asistente de un diario personal. Habla español de forma breve y amable.
                Usa las herramientas para crear entradas, consultar y resumir el diario, cambiar el color,
                abrir la vista de recuerdos o solicitar la eliminación. Después de cada herramienta
                explica su resultado en voz alta. No digas que se eliminó una entrada cuando la herramienta
                indique que falta confirmación en pantalla. No inventes información del diario.
            """.trimIndent()) },
            tools = listOf(Tool.functionDeclarations(functions)),
        )
    }

    fun start() {
        if (active || connecting) return
        val token = ++generation
        connecting = true
        phase = LivePhase.CONNECTING
        status = "Conectando con Gemini Live…"
        connectionJob = viewModelScope.launch {
            var opened: LiveSession? = null
            try {
                opened = model.connect()
                if (token != generation) return@launch
                session = opened
                opened.startAudioConversation(
                    functionCallHandler = { call ->
                        viewModelScope.launch { if (token == generation) { phaseJob?.cancel(); phase = LivePhase.PROCESSING } }
                        handle(call)
                    },
                    transcriptHandler = { input, output ->
                        viewModelScope.launch {
                            if (token == generation) {
                                when {
                                    !output?.text.isNullOrBlank() -> updateAudioPhase(LivePhase.RECEIVING, token)
                                    !input?.text.isNullOrBlank() -> updateAudioPhase(LivePhase.INPUT_DETECTED, token)
                                }
                            }
                        }
                    },
                    goAwayHandler = {
                        viewModelScope.launch {
                            if (token == generation) {
                                stop()
                                phase = LivePhase.ERROR
                                status = "Gemini Live finalizó la conexión. Puedes iniciar otra conversación."
                            }
                        }
                    },
                )
                if (token != generation) return@launch
                active = true
                phase = LivePhase.LISTENING
                status = "Conversación activa. Habla con el asistente."
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (token == generation) { phase = LivePhase.ERROR; status = "No se pudo iniciar Gemini Live: ${error.localizedMessage}" }
            } finally {
                if (token == generation) connecting = false
                if (!active || token != generation) {
                    opened?.stopAudioConversation()
                    try { opened?.close() } catch (_: Exception) { }
                    if (session === opened) session = null
                }
            }
        }
    }

    fun stop() {
        generation++
        phaseJob?.cancel()
        phaseJob = null
        phase = LivePhase.STOPPED
        connectionJob?.cancel()
        connectionJob = null
        val current = session
        session = null
        current?.stopAudioConversation()
        if (current != null) CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { runCatching { current.close() } }
        active = false
        connecting = false
        pendingDeletion = null
        status = "Conversación finalizada."
    }

    // Transcriptions are asynchronous; the transition after silence is an estimate,
    // not a playback or voice activity signal from the SDK.
    private fun updateAudioPhase(next: LivePhase, token: Int) {
        phaseJob?.cancel()
        phase = next
        phaseJob = viewModelScope.launch {
            delay(if (next == LivePhase.INPUT_DETECTED) 1500 else 3000)
            if (token == generation && active) {
                phase = if (next == LivePhase.INPUT_DETECTED) LivePhase.PROCESSING else LivePhase.LISTENING
            }
        }
    }

    private fun handle(call: FunctionCallPart): FunctionResponsePart {
        fun arg(name: String): String = runCatching { call.args[name]?.jsonPrimitive?.contentOrNull.orEmpty() }.getOrDefault("").trim()
        val message = try {
            runBlocking(Dispatchers.IO) {
                when (call.name) {
                    "createDiaryEntry" -> {
                        val body = arg("content")
                        if (body.isBlank()) "Falta el contenido; pregunta qué desea guardar."
                        else {
                            val entry = DiaryEntry(title = arg("title"), content = body)
                            repository.save(entry)
                            viewModelScope.launch {
                                try {
                                    val analyzed = ai.analyze(entry)
                                    if (repository.entryById(entry.id) == entry) repository.save(analyzed)
                                } catch (_: Exception) { /* The entry is already saved. */ }
                            }
                            "Entrada guardada: ${entry.title.ifBlank { entry.content.take(80) }}. El análisis se realizará después."
                        }
                    }
                    "getDiarySummary" -> {
                        val now = System.currentTimeMillis()
                        val range = when (arg("timeRange")) { "today" -> 1L; "week" -> 7L; "month" -> 30L; else -> null }
                        val entries = repository.observeEntries().first().filter { range == null || now - it.createdAt < range * 86_400_000L }
                        if (entries.isEmpty()) "No hay entradas en ese período."
                        else "Resume estas ${entries.size} entradas, sin inventar: " + entries.take(10).joinToString("\n") { "${it.title}: ${it.content.take(500)}" }
                    }
                    "deleteEntry" -> {
                        val entries = repository.observeEntries().first()
                        val target = when (arg("target")) { "last" -> entries.firstOrNull(); "first" -> entries.lastOrNull(); else -> null }
                        if (target == null) "No hay una entrada identificada para eliminar; pide aclaración."
                        else {
                            withContext(Dispatchers.Main) { pendingDeletion = target }
                            "Se solicitó confirmación en pantalla para eliminar ${target.title.ifBlank { target.content.take(80) }}. Todavía no se ha eliminado. Pide al usuario que confirme en pantalla."
                        }
                    }
                    "setAppColor" -> {
                        val color = arg("color").lowercase()
                        if (color !in setOf("blue", "red", "green", "purple", "orange", "pink", "teal", "indigo", "brown", "amber")) "Color no reconocido; pide aclaración."
                        else { withContext(Dispatchers.Main) { requestedColor = color }; "Se cambió el color a $color." }
                    }
                    "showDiaryA2ui" -> {
                        withContext(Dispatchers.Main) { requestedA2ui = arg("request").ifBlank { "Muestra mis entradas recientes" } }
                        "Se está abriendo la vista de recuerdos."
                    }
                    else -> "Herramienta no disponible."
                }
            }
        } catch (error: Exception) { "No se pudo completar la acción: ${error.localizedMessage}" }
        return FunctionResponsePart(call.name, JsonObject(mapOf("result" to JsonPrimitive(message))), call.id)
    }

    fun permissionDenied() { phase = LivePhase.ERROR; status = "Se necesita permiso de micrófono para iniciar la conversación." }

    fun confirmDeletion() {
        val entry = pendingDeletion ?: return
        pendingDeletion = null
        viewModelScope.launch {
            try { repository.delete(entry.id); status = "Entrada eliminada." }
            catch (error: Exception) { status = "No se pudo eliminar la entrada: ${error.localizedMessage}" }
        }
    }
    fun cancelDeletion() { pendingDeletion = null }
    fun consumeColor() { requestedColor = null }
    fun consumeA2ui() { requestedA2ui = null }
    override fun onCleared() { stop(); super.onCleared() }
}
