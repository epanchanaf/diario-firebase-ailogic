package com.example.example.feature.a2ui.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.a2ui.A2uiSurface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.example.feature.a2ui.viewmodel.A2uiViewModel
import com.example.example.feature.diary.data.DiaryEntry
import com.example.example.feature.diary.data.Sentiment
import org.json.JSONArray
import org.json.JSONObject
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun A2uiScreen(entries: List<DiaryEntry>, viewModel: A2uiViewModel = viewModel(), initialRequest: String? = null) {
    val state = viewModel.uiState
    val surfaces by viewModel.surfaces.collectAsState()
    var editingRequest by remember { mutableStateOf(initialRequest == null) }
    val dateFormat = remember { DateFormat.getDateInstance(DateFormat.LONG, Locale.forLanguageTag("es-EC")) }
    val memories = JSONArray().apply {
        entries.take(20).forEach { entry -> put(JSONObject().apply {
            put("id", entry.id); put("titulo", entry.title); put("contenido", entry.content)
            put("fecha", dateFormat.format(Date(entry.createdAt)))
            put("sentimiento", Sentiment.parse(entry.sentiment).label)
        }) }
    }.toString()
    LaunchedEffect(initialRequest) {
        if (initialRequest != null) { viewModel.updatePrompt(initialRequest); viewModel.generate(memories) }
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            MemoriesHero(entryCount = entries.size)
            if (editingRequest) Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = state.prompt,
                        onValueChange = viewModel::updatePrompt,
                        label = { Text("¿Qué recuerdos quieres ver?") },
                        modifier = Modifier.fillMaxWidth(), minLines = 1, maxLines = 2,
                    )
                    OutlinedButton(enabled = !state.isLoading, onClick = { viewModel.generate(memories); editingRequest = false }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (state.isLoading) "Preparando tus recuerdos…" else "Actualizar vista")
                    }
                }
            } else TextButton(onClick = { editingRequest = true }) { Text("Cambiar búsqueda") }
            if (state.isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text("Organizando tus recuerdos", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            state.error?.let { message ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Text(message, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
            surfaces.forEach { surface -> androidx.compose.runtime.key(surface.id) {
                val typography = MaterialTheme.typography
                val colors = MaterialTheme.colorScheme
                MaterialTheme(
                    typography = typography.copy(
                        titleLarge = typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = colors.onSurface),
                        titleMedium = typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = colors.onSurface),
                        labelMedium = typography.labelMedium.copy(fontWeight = FontWeight.Medium, color = colors.primary),
                        bodyLarge = typography.bodyLarge.copy(color = colors.onSurfaceVariant),
                    ),
                ) {
                    A2uiSurface(surfaceModel = surface, modifier = Modifier.fillMaxWidth())
                }
            } }
        }
    }
}

@Composable
private fun MemoriesHero(entryCount: Int) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), shape = MaterialTheme.shapes.extraLarge) {
        Row(
            modifier = Modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary, shape = MaterialTheme.shapes.large) {
                Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.padding(12.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Tus recuerdos", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(if (entryCount == 1) "1 entrada lista para explorar" else "$entryCount entradas listas para explorar", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
    }
}
