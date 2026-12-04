package com.example.example.feature.diary.data

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

class DiaryAiService {
    private val model by lazy {
        Firebase.ai(backend = GenerativeBackend.agentPlatform("us-central1")).generativeModel("gemini-2.5-flash")
    }

    suspend fun analyze(entry: DiaryEntry): DiaryEntry {
        val images = withContext(Dispatchers.IO) {
            entry.imagePaths.split('|').filter(String::isNotBlank).take(3).mapNotNull { path ->
                runCatching {
                    val file = File(path)
                    if (!file.isFile || file.length() > 5 * 1024 * 1024) null
                    else file.readBytes()
                }.getOrNull()
            }
        }
        val request = content {
            text("""
                Analiza esta entrada de diario. Considera las imágenes adjuntas cuando existan.
                Devuelve solo JSON con sentiment (VERY_POSITIVE, POSITIVE, NEUTRAL, NEGATIVE,
                VERY_NEGATIVE o MIXED), tags (lista de 2 a 5 etiquetas) y summary
                (resumen breve si el texto tiene al menos 300 caracteres; en otro caso null).
                Título: ${entry.title}
                Texto: ${entry.content}
            """.trimIndent())
            images.forEach { inlineData(it, imageMimeType(it)) }
        }
        val raw = model.generateContent(request).text.orEmpty().trim()
            .removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val result = JSONObject(raw)
        val tags = result.optJSONArray("tags")
        return entry.copy(
            sentiment = Sentiment.parse(result.optString("sentiment")).name,
            tags = (0 until (tags?.length() ?: 0)).mapNotNull { tags?.optString(it)?.trim() }
                .filter { it.isNotBlank() && it.length <= 30 }.take(5).joinToString(","),
            aiSummary = if (entry.content.length < 300 || result.isNull("summary")) null
                else result.optString("summary").ifBlank { null },
        )
    }

    suspend fun transcribe(audioPath: String): String {
        val file = File(audioPath)
        val bytes = withContext(Dispatchers.IO) {
            require(file.isFile && file.length() in 1..(15L * 1024 * 1024)) {
                "El audio no existe, está vacío o supera los 15 MB."
            }
            file.readBytes()
        }
        val mime = when (file.extension.lowercase()) {
            "wav" -> "audio/wav"
            "mp3" -> "audio/mpeg"
            else -> "audio/mp4"
        }
        return model.generateContent(content {
            text("Transcribe lo que se dice en este audio. Usa puntuación y no inventes lo que no entiendas. Responde solo con la transcripción.")
            inlineData(bytes, mime)
        }).text?.trim()?.takeIf { it.isNotBlank() } ?: error("La transcripción está vacía.")
    }

    suspend fun answer(prompt: String): String =
        model.generateContent(prompt).text ?: "No hubo respuesta."

    private fun imageMimeType(bytes: ByteArray): String = when {
        bytes.size >= 8 && bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() -> "image/png"
        bytes.size >= 12 && String(bytes, 8, 4, Charsets.US_ASCII) == "WEBP" -> "image/webp"
        else -> "image/jpeg"
    }
}
