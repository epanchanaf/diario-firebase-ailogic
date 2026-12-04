package com.example.example.feature.diary.ui

import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.example.feature.live.LiveVoiceViewModel
import com.example.example.feature.live.LivePhase
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.example.feature.a2ui.ui.A2uiScreen
import com.example.example.feature.diary.data.DiaryEntry
import com.example.example.feature.diary.data.Sentiment
import com.example.example.feature.diary.viewmodel.DiaryViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private object DiaryRoute {
    const val LIST = "entries"
    const val EDIT = "editor"
    const val A2UI = "a2ui"
    const val entryIdArgument = "entryId"
    const val EDIT_WITH_ID = "$EDIT?$entryIdArgument={$entryIdArgument}"

    fun edit(entryId: String? = null) = if (entryId == null) EDIT else "$EDIT?$entryIdArgument=$entryId"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiaryApp(viewModel: DiaryViewModel = viewModel(), live: LiveVoiceViewModel = viewModel(), onColorChanged: (Color) -> Unit = {}) {
    val entries by viewModel.entries.collectAsState(initial = emptyList())
    val navController = rememberNavController()
    var search by remember { mutableStateOf<String?>(null) }
    var deleteTarget by remember { mutableStateOf<DiaryEntry?>(null) }
    var showLive by remember { mutableStateOf(false) }
    var a2uiRequest by remember { mutableStateOf<String?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, live) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) live.stop() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); live.stop() }
    }
    LaunchedEffect(live.requestedColor) {
        live.requestedColor?.let { color ->
            onColorChanged(when (color) {
                "red" -> Color(0xFFB3261E); "green" -> Color(0xFF2E7D32)
                "purple" -> Color(0xFF7B1FA2); "orange" -> Color(0xFFEF6C00)
                "pink" -> Color(0xFFC2185B); "teal" -> Color(0xFF00796B)
                "indigo" -> Color(0xFF303F9F); "brown" -> Color(0xFF795548)
                "amber" -> Color(0xFFFF8F00); else -> Color(0xFF1565C0)
            })
            live.consumeColor()
        }
    }
    LaunchedEffect(live.requestedA2ui) {
        live.requestedA2ui?.let { request ->
            a2uiRequest = request
            navController.navigate(DiaryRoute.A2UI)
            showLive = false
            live.stop()
            live.consumeA2ui()
        }
    }
    var feedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(viewModel.uiState.message) {
        viewModel.uiState.message?.let {
            feedback = it
            viewModel.dismissMessage()
        }
    }
    Box(Modifier.fillMaxSize()) {
    DiaryNavHost(
        navController = navController,
        entries = entries,
        viewModel = viewModel,
        live = live,
        search = search,
        onSearchChange = { search = it },
        onSearchToggle = { search = if (search == null) "" else null },
        onShowLive = { showLive = true },
        onOpenA2ui = { a2uiRequest = null; navController.navigate(DiaryRoute.A2UI) },
        initialA2uiRequest = a2uiRequest,
        onDelete = { deleteTarget = it },
    )
    if (showLive) LiveVoiceDialog(live, onClose = { showLive = false; live.stop() }, modifier = Modifier.align(Alignment.BottomCenter))
    }
    live.pendingDeletion?.let { entry ->
        AlertDialog(
            onDismissRequest = live::cancelDeletion,
            title = { Text("Confirmar eliminación") },
            text = { Text("¿Eliminar la entrada «${entry.title.ifBlank { entry.content.take(80) }}»?") },
            confirmButton = { TextButton(onClick = live::confirmDeletion) { Text("Eliminar") } },
            dismissButton = { TextButton(onClick = live::cancelDeletion) { Text("Cancelar") } },
        )
    }
    deleteTarget?.let { entry ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Eliminar entrada") },
            text = { Text("¿Quieres eliminar esta entrada del diario?") },
            confirmButton = { TextButton(onClick = { viewModel.delete(entry.id); deleteTarget = null }) { Text("Eliminar") } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancelar") } },
        )
    }
    feedback?.let { message ->
        AlertDialog(
            onDismissRequest = { feedback = null },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { feedback = null }) { Text("Cerrar") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DiaryNavHost(
    navController: NavHostController,
    entries: List<DiaryEntry>,
    viewModel: DiaryViewModel,
    live: LiveVoiceViewModel,
    search: String?,
    onSearchChange: (String) -> Unit,
    onSearchToggle: () -> Unit,
    onShowLive: () -> Unit,
    onOpenA2ui: () -> Unit,
    initialA2uiRequest: String?,
    onDelete: (DiaryEntry) -> Unit,
) {
    NavHost(navController = navController, startDestination = DiaryRoute.LIST) {
        composable(DiaryRoute.LIST) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("Mi Diario", fontWeight = FontWeight.Light) },
                        actions = {
                            IconButton(onClick = onOpenA2ui) { Icon(Icons.Default.AutoAwesome, "Demo A2UI") }
                            IconButton(onClick = { navController.navigate(DiaryRoute.edit()) }) { Icon(Icons.Default.Add, "Nueva entrada") }
                            IconButton(onClick = onSearchToggle) { Icon(Icons.Default.Search, "Buscar") }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                    )
                },
                floatingActionButton = { FloatingActionButton(onClick = onShowLive) { Icon(Icons.Default.Mic, "Asistente de voz en vivo: ${livePhaseTitle(live.phase)}", tint = livePhaseColor(live.phase)) } },
            ) { padding ->
                DiaryList(
                    entries = entries,
                    search = search,
                    onSearchChange = onSearchChange,
                    modifier = Modifier.padding(padding),
                    onCreate = { navController.navigate(DiaryRoute.edit()) },
                    onEdit = { navController.navigate(DiaryRoute.edit(it.id)) },
                    onDelete = onDelete,
                )
            }
        }
        composable(
            route = DiaryRoute.EDIT_WITH_ID,
            arguments = listOf(navArgument(DiaryRoute.entryIdArgument) { nullable = true; defaultValue = null }),
        ) { backStackEntry ->
            val entry = entries.firstOrNull { it.id == backStackEntry.arguments?.getString(DiaryRoute.entryIdArgument) }
            EntryEditor(
                entry = entry,
                busy = viewModel.uiState.isBusy,
                onNavigateUp = navController::navigateUp,
                onTranscribe = viewModel::transcribe,
                onSave = { title, content, audioPath, imagePaths ->
                    viewModel.save(entry?.id, title, content, audioPath, imagePaths)
                    navController.navigateUp()
                },
            )
        }
        composable(DiaryRoute.A2UI) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("Recuerdos", fontWeight = FontWeight.Light) },
                        navigationIcon = { IconButton(onClick = navController::navigateUp) { Icon(Icons.Default.ArrowBack, "Volver") } },
                    )
                },
            ) { padding -> Box(Modifier.padding(padding)) { A2uiScreen(entries, initialRequest = initialA2uiRequest) } }
        }
    }
}

@Composable
private fun DiaryList(
    entries: List<DiaryEntry>,
    search: String?,
    onSearchChange: (String) -> Unit,
    modifier: Modifier,
    onCreate: () -> Unit,
    onEdit: (DiaryEntry) -> Unit,
    onDelete: (DiaryEntry) -> Unit,
) {
    val filtered = entries.filter { entry ->
        search == null || entry.title.contains(search, true) || entry.content.contains(search, true) || entry.tags.contains(search, true)
    }
    Column(modifier.fillMaxSize()) {
        if (search != null) OutlinedTextField(
            value = search,
            onValueChange = onSearchChange,
            label = { Text("Buscar en el diario") },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        if (filtered.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text("Tu diario comienza aquí", style = MaterialTheme.typography.headlineSmall)
                Text("Guarda tus momentos y reflexiones.", Modifier.padding(top = 8.dp))
                OutlinedButton(onClick = onCreate, modifier = Modifier.padding(top = 16.dp)) { Text("Primera entrada") }
            }
        } else LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(filtered, key = { it.id }) { entry ->
                EntryCard(entry, onEdit = { onEdit(entry) }, onDelete = { onDelete(entry) })
            }
        }
    }
}

@Composable
private fun EntryCard(entry: DiaryEntry, onEdit: () -> Unit, onDelete: () -> Unit) {
    val sentiment = Sentiment.parse(entry.sentiment)
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).clickable(onClick = onEdit),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(sentiment.emoji, style = MaterialTheme.typography.titleLarge)
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(entry.title.ifBlank { "Sin título" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(formatDate(entry.createdAt), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, "Editar") }
                IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, "Eliminar") }
            }
            Spacer(Modifier.height(10.dp))
            Text(entry.content.lines().take(3).joinToString("\n") + if (entry.content.lines().size > 3) "…" else "")
            if (entry.tags.isNotBlank()) Text(entry.tags.split(',').joinToString("  ·  "), Modifier.padding(top = 10.dp), color = MaterialTheme.colorScheme.primary)
            entry.aiSummary?.let { Text("Resumen IA: $it", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntryEditor(
    entry: DiaryEntry?,
    busy: Boolean,
    onNavigateUp: () -> Unit,
    onSave: (String, String, String?, List<String>) -> Unit,
    onTranscribe: (String, (String) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    var title by remember(entry?.id) { mutableStateOf(entry?.title.orEmpty()) }
    var content by remember(entry?.id) { mutableStateOf(entry?.content.orEmpty()) }
    var audioPath by remember(entry?.id) { mutableStateOf(entry?.audioPath) }
    var imagePaths by remember(entry?.id) { mutableStateOf(entry?.imagePaths?.split('|')?.filter(String::isNotBlank).orEmpty()) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    val startRecording = {
        val destination = createAudioFile(context)
        recorder = MediaRecorder().apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setOutputFile(destination)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            prepare()
            start()
        }
        audioPath = destination
        isRecording = true
    }
    val audioPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) startRecording() }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        imagePaths = imagePaths + uris.mapNotNull { copyImageToAppStorage(context, it) }
    }
    DisposableEffect(recorder) {
        onDispose {
            recorder?.runCatching { stop() }
            recorder?.release()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (entry == null) "Nueva entrada" else "Editar entrada", fontWeight = FontWeight.SemiBold) },
                navigationIcon = { IconButton(onClick = onNavigateUp) { Icon(Icons.Default.ArrowBack, "Volver") } },
                actions = {
                    TextButton(
                        enabled = !busy && !isRecording && content.isNotBlank(),
                        onClick = { onSave(title, content, audioPath, imagePaths) },
                    ) { Text(if (busy) "Guardando…" else "Guardar", fontWeight = FontWeight.SemiBold) }
                },
            )
        },
        bottomBar = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Button(
                    onClick = { onSave(title, content, audioPath, imagePaths) },
                    enabled = !busy && !isRecording && content.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = ButtonDefaults.ContentPadding,
                ) { Text(if (busy) "Guardando y analizando…" else "Guardar entrada") }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                if (entry == null) "Un momento para ti" else "Actualiza lo que quieres recordar",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                formatDate(entry?.createdAt ?: System.currentTimeMillis()),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Título") },
                placeholder = { Text("Ponle un nombre a este recuerdo") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.titleMedium,
                shape = RoundedCornerShape(16.dp),
            )
            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                label = { Text("Tu entrada") },
                placeholder = { Text("¿Qué pasó hoy? Escribe con libertad.") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 8,
                shape = RoundedCornerShape(16.dp),
            )
            Text("Añade contexto", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = {
                    if (isRecording) {
                        recorder?.stop(); recorder?.release(); recorder = null; isRecording = false
                    } else if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        startRecording()
                    } else audioPermission.launch(android.Manifest.permission.RECORD_AUDIO)
                }, shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Default.Mic, null)
                    Text(if (isRecording) " Detener" else " Grabar")
                }
                OutlinedButton(
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Default.Image, null)
                    Text(" Imagen")
                }
            }
            if (audioPath != null || imagePaths.isNotEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        audioPath?.let {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Mic, null)
                                Text(" Audio adjunto", modifier = Modifier.weight(1f))
                                TextButton(enabled = !busy && !isRecording, onClick = {
                                    onTranscribe(it) { transcription ->
                                        content = listOf(content.trim(), transcription).filter(String::isNotBlank).joinToString("\n\n")
                                    }
                                }) { Text(if (busy) "Transcribiendo…" else "Transcribir") }
                            }
                        }
                        if (imagePaths.isNotEmpty()) Text("${imagePaths.size} imagen(es) adjunta(s)")
                    }
                }
            }
        }
    }
}

private fun createAudioFile(context: Context): String =
    File(context.filesDir, "audio").apply { mkdirs() }
        .let { File(it, "entry_${System.currentTimeMillis()}.m4a").absolutePath }

private fun copyImageToAppStorage(context: Context, uri: Uri): String? = runCatching {
    val directory = File(context.filesDir, "images").apply { mkdirs() }
    val destination = File(directory, "image_${System.currentTimeMillis()}_${UUID.randomUUID()}.jpg")
    context.contentResolver.openInputStream(uri)?.use { input -> destination.outputStream().use(input::copyTo) }
    destination.takeIf { it.exists() && it.length() > 0 }?.absolutePath
}.getOrNull()

private fun formatDate(time: Long): String {
    val delta = System.currentTimeMillis() - time
    val date = Date(time)
    return when {
        delta < 86_400_000 -> "Hoy ${SimpleDateFormat("HH:mm", Locale("es", "EC")).format(date)}"
        delta < 172_800_000 -> "Ayer ${SimpleDateFormat("HH:mm", Locale("es", "EC")).format(date)}"
        else -> SimpleDateFormat("EEE d MMM, HH:mm", Locale("es", "EC")).format(date)
    }
}

@Composable
private fun LiveVoiceDialog(live: LiveVoiceViewModel, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var showCommands by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) live.start() else live.permissionDenied()
    }
    BackHandler(onBack = onClose)
    Card(modifier = modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text("Asistente en vivo", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(16.dp).background(livePhaseColor(live.phase), CircleShape))
                Column(Modifier.padding(start = 12.dp)) {
                    Text(livePhaseTitle(live.phase), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(livePhaseDescription(live.phase), style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (live.phase == LivePhase.ERROR) Text(live.status, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 12.dp))
            Text("Puedes pedirle que cree o resuma entradas, cambie el color o abra tus recuerdos.", Modifier.padding(top = 16.dp))
            TextButton(onClick = { showCommands = true }) { Text("Ver comandos de voz") }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = onClose) { Text("Cerrar") }
        TextButton(enabled = !live.connecting, onClick = {
            if (live.active) live.stop()
            else if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) live.start()
            else permission.launch(android.Manifest.permission.RECORD_AUDIO)
        }) { Text(if (live.active) "Finalizar" else "Iniciar") }
        }
        }
    }
    if (showCommands) AlertDialog(
        onDismissRequest = { showCommands = false },
        title = { Text("Comandos de voz") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                VoiceCommandExample("Crear una entrada", "Anota en mi diario que hoy terminé mi proyecto.")
                VoiceCommandExample("Resumir entradas", "Resume mis entradas de hoy, de esta semana o de este mes.")
                VoiceCommandExample("Cambiar el color", "Cambia el color de la aplicación a morado.")
                VoiceCommandExample("Ver recuerdos", "Muéstrame mis entradas recientes en A2UI.")
                VoiceCommandExample("Eliminar una entrada", "Elimina la última entrada de mi diario.")
                Text("Para eliminar una entrada, confirma la acción en pantalla.", style = MaterialTheme.typography.bodySmall)
                Text("También puedes hacerle preguntas generales a Gemini.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { showCommands = false }) { Text("Entendido") } },
    )
}

@Composable
private fun VoiceCommandExample(title: String, example: String) {
    Column {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text("“$example”", style = MaterialTheme.typography.bodyMedium)
    }
}

private fun livePhaseColor(phase: LivePhase): Color = when (phase) {
    LivePhase.STOPPED -> Color(0xFF70757A)
    LivePhase.CONNECTING -> Color(0xFF856100)
    LivePhase.LISTENING -> Color(0xFF196C32)
    LivePhase.INPUT_DETECTED -> Color(0xFF008060)
    LivePhase.PROCESSING -> Color(0xFF8A4A00)
    LivePhase.RECEIVING -> Color(0xFF3655A3)
    LivePhase.ERROR -> Color(0xFFB3261E)
}

private fun livePhaseTitle(phase: LivePhase): String = when (phase) {
    LivePhase.STOPPED -> "Conversación detenida"
    LivePhase.CONNECTING -> "Conectando"
    LivePhase.LISTENING -> "Conversación activa"
    LivePhase.INPUT_DETECTED -> "Voz detectada"
    LivePhase.PROCESSING -> "Procesando solicitud"
    LivePhase.RECEIVING -> "Recibiendo respuesta"
    LivePhase.ERROR -> "No disponible"
}

private fun livePhaseDescription(phase: LivePhase): String = when (phase) {
    LivePhase.STOPPED -> "El micrófono de Gemini Live está apagado."
    LivePhase.CONNECTING -> "Preparando la sesión de voz."
    LivePhase.LISTENING -> "Puedes hablar con Gemini."
    LivePhase.INPUT_DETECTED -> "Gemini ha recibido parte de lo que dijiste."
    LivePhase.PROCESSING -> "Esperando la respuesta de Gemini."
    LivePhase.RECEIVING -> "Gemini está enviando su respuesta."
    LivePhase.ERROR -> "Revisa el mensaje e inténtalo de nuevo."
}
