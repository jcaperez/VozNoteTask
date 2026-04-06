package com.voznote.app.ui.screen.home

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.voznote.app.R
import com.voznote.app.data.local.entity.CategoryEntity
import com.voznote.app.data.local.entity.RecordingEntity
import com.voznote.app.data.local.entity.TranscriptionStatus
import com.voznote.app.service.TriggerListenerService
import com.voznote.app.util.AudioFileUtils
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onRecordingClick: (Long) -> Unit,
    onTasksClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onMapClick: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val recordings by viewModel.recordings.collectAsStateWithLifecycle()
    val isRecording by TriggerListenerService.isRecordingFlow.collectAsStateWithLifecycle()
    val sortOrder by viewModel.sortOrder.collectAsStateWithLifecycle()
    val filterMode by viewModel.filterMode.collectAsStateWithLifecycle()
    val selectedTag by viewModel.selectedTag.collectAsStateWithLifecycle()
    val allTags by viewModel.allTags.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val selectedIds by viewModel.selectedIds.collectAsStateWithLifecycle()
    val isSelectionMode by viewModel.isSelectionMode.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var playingRecordingId by remember { mutableStateOf<Long?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            if (isSelectionMode) {
                TopAppBar(
                    title = { Text("${selectedIds.size} seleccionadas") },
                    navigationIcon = {
                        IconButton(onClick = { viewModel.clearSelection() }) {
                            Icon(Icons.Default.Close, "Cancelar seleccion")
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.selectAll() }) {
                            Icon(Icons.Default.SelectAll, "Seleccionar todas")
                        }
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Default.Delete, "Eliminar seleccionadas")
                        }
                    }
                )
            } else {
                TopAppBar(
                    title = { Text(stringResource(R.string.home_title)) },
                    actions = {
                        IconButton(onClick = { viewModel.toggleSortOrder() }) {
                            Icon(Icons.Default.SortByAlpha, "Ordenar")
                        }
                        IconButton(onClick = onMapClick) {
                            Icon(Icons.Default.Map, "Mapa")
                        }
                        IconButton(onClick = onTasksClick) {
                            Icon(Icons.Default.TaskAlt, "Tareas")
                        }
                        IconButton(onClick = onSettingsClick) {
                            Icon(Icons.Default.Settings, "Configuracion")
                        }
                    }
                )
            }
        },
        floatingActionButton = {
            if (!isSelectionMode) {
                LargeFloatingActionButton(
                    onClick = {
                        val intent = Intent(context, TriggerListenerService::class.java).apply {
                            action = if (isRecording) TriggerListenerService.ACTION_STOP_RECORDING
                            else TriggerListenerService.ACTION_START_RECORDING
                        }
                        context.startForegroundService(intent)
                    },
                    containerColor = if (isRecording) Color(0xFF81C784)
                    else Color(0xFF43A047)
                ) {
                    Icon(
                        imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(36.dp),
                        tint = Color.White
                    )
                }
            }
        },
        floatingActionButtonPosition = androidx.compose.material3.FabPosition.Start
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            AnimatedVisibility(visible = isRecording) {
                RecordingBanner()
            }

            if (allTags.isNotEmpty() || categories.isNotEmpty() || recordings.any { it.isFavorite }) {
                FilterBar(
                    filterMode = filterMode,
                    selectedTag = selectedTag,
                    allTags = allTags,
                    categories = categories,
                    selectedCategoryId = viewModel.selectedCategoryId.collectAsStateWithLifecycle().value,
                    onFilterChange = { mode, tag, catId -> viewModel.setFilter(mode, tag, catId) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = when {
                        filterMode == FilterMode.FAVORITES -> "Favoritas"
                        filterMode == FilterMode.TAG && selectedTag != null -> "Etiqueta: $selectedTag"
                        filterMode == FilterMode.CATEGORY -> "Categoria"
                        else -> "Todas las notas"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (sortOrder == SortOrder.NEWEST_FIRST) "Recientes primero" else "Antiguas primero",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (recordings.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Mic, null, Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                        Spacer(Modifier.height(16.dp))
                        Text(
                            if (filterMode != FilterMode.ALL) "No hay notas con este filtro"
                            else stringResource(R.string.home_empty),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp)
                ) {
                    items(items = recordings, key = { it.id }) { recording ->
                        RecordingCard(
                            recording = recording,
                            isPlaying = playingRecordingId == recording.id,
                            isSelected = recording.id in selectedIds,
                            isSelectionMode = isSelectionMode,
                            categories = categories,
                            onClick = {
                                if (isSelectionMode) viewModel.toggleSelection(recording.id)
                                else onRecordingClick(recording.id)
                            },
                            onLongClick = { viewModel.toggleSelection(recording.id) },
                            onDelete = { viewModel.deleteRecording(recording) },
                            onToggleFavorite = { viewModel.toggleFavorite(recording) },
                            onPlayToggle = { playing ->
                                playingRecordingId = if (playing) recording.id else null
                            },
                            onAddTag = { tag -> viewModel.addTag(recording.id, recording.tags, tag) },
                            onRemoveTag = { tag -> viewModel.removeTag(recording.id, recording.tags, tag) },
                            onAssignCategory = { catId -> viewModel.assignCategory(recording.id, catId) }
                        )
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Eliminar notas") },
            text = { Text("Se eliminaran ${selectedIds.size} notas de voz. Esta accion no se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteSelected()
                    showDeleteConfirm = false
                }) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun RecordingBanner() {
    val recordingStartTime by TriggerListenerService.recordingStartTimeFlow.collectAsStateWithLifecycle()
    var elapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(recordingStartTime) {
        while (true) {
            elapsed = if (recordingStartTime > 0) System.currentTimeMillis() - recordingStartTime else 0L
            delay(500L)
        }
    }
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val alpha by infiniteTransition.animateFloat(1f, 0.4f,
        infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "alpha")

    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Default.Mic, null, Modifier.size(20.dp).alpha(alpha),
                tint = MaterialTheme.colorScheme.error)
            Spacer(Modifier.width(12.dp))
            Text("Grabando...", style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onErrorContainer)
            Spacer(Modifier.width(12.dp))
            Text(AudioFileUtils.formatDuration(elapsed), style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun FilterBar(
    filterMode: FilterMode,
    selectedTag: String?,
    allTags: List<String>,
    categories: List<CategoryEntity>,
    selectedCategoryId: Long?,
    onFilterChange: (FilterMode, String?, Long?) -> Unit
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            FilterChip(selected = filterMode == FilterMode.ALL,
                onClick = { onFilterChange(FilterMode.ALL, null, null) },
                label = { Text("Todas") })
        }
        item {
            FilterChip(selected = filterMode == FilterMode.FAVORITES,
                onClick = { onFilterChange(FilterMode.FAVORITES, null, null) },
                label = { Text("Favoritas") },
                leadingIcon = { Icon(Icons.Default.Favorite, null, Modifier.size(16.dp)) })
        }
        items(categories) { cat ->
            FilterChip(
                selected = filterMode == FilterMode.CATEGORY && selectedCategoryId == cat.id,
                onClick = { onFilterChange(FilterMode.CATEGORY, null, cat.id) },
                label = { Text(cat.name) }
            )
        }
        items(allTags) { tag ->
            FilterChip(selected = filterMode == FilterMode.TAG && selectedTag == tag,
                onClick = { onFilterChange(FilterMode.TAG, tag, null) },
                label = { Text(tag) })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun RecordingCard(
    recording: RecordingEntity,
    isPlaying: Boolean,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    categories: List<CategoryEntity>,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDelete: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayToggle: (Boolean) -> Unit,
    onAddTag: (String) -> Unit,
    onRemoveTag: (String) -> Unit,
    onAssignCategory: (Long?) -> Unit
) {
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }
    var showTagDialog by remember { mutableStateOf(false) }
    var showCategoryDialog by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = if (isSelected) CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ) else CardDefaults.cardColors()
    ) {
        Column(Modifier.padding(16.dp)) {
            // Header: checkbox/date + favorite + 3-dot menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    if (isSelectionMode) {
                        Checkbox(
                            checked = isSelected,
                            onCheckedChange = { onClick() },
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(formatDate(recording.createdAt), style = MaterialTheme.typography.titleMedium)
                }
                Row {
                    // Category badge
                    val category = categories.find { it.id == recording.categoryId }
                    if (category != null) {
                        Text(
                            category.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 8.dp).align(Alignment.CenterVertically)
                        )
                    }
                    IconButton(onClick = onToggleFavorite, modifier = Modifier.size(32.dp)) {
                        Icon(
                            if (recording.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            null,
                            tint = if (recording.isFavorite) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.MoreVert, "Opciones", Modifier.size(20.dp))
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Asignar categoria") },
                                onClick = { showMenu = false; showCategoryDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Compartir") },
                                leadingIcon = { Icon(Icons.Default.Share, null) },
                                onClick = {
                                    showMenu = false
                                    val file = File(recording.filePath)
                                    if (file.exists()) {
                                        val uri = FileProvider.getUriForFile(
                                            context, "${context.packageName}.fileprovider", file
                                        )
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "audio/mp4"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Compartir nota"))
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Eliminar", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                onClick = { showMenu = false; onDelete() }
                            )
                        }
                    }
                }
            }

            // Play button + duration
            Spacer(Modifier.height(8.dp))
            MiniPlayer(filePath = recording.filePath, durationMs = recording.durationMs,
                isPlaying = isPlaying, onPlayToggle = onPlayToggle)

            // Transcription preview
            if (recording.transcription != null) {
                Spacer(Modifier.height(8.dp))
                Text(recording.transcription, style = MaterialTheme.typography.bodySmall,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // Status
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val (statusIcon, statusColor, statusText) = when (recording.transcriptionStatus) {
                    TranscriptionStatus.COMPLETED -> Triple(Icons.Default.CheckCircle,
                        MaterialTheme.colorScheme.tertiary, "Transcrita")
                    TranscriptionStatus.IN_PROGRESS -> Triple(Icons.Default.Mic,
                        MaterialTheme.colorScheme.primary, "Transcribiendo...")
                    TranscriptionStatus.FAILED -> Triple(Icons.Default.MicOff,
                        MaterialTheme.colorScheme.error, "Error")
                    TranscriptionStatus.PENDING -> Triple(Icons.Default.Mic,
                        MaterialTheme.colorScheme.onSurfaceVariant, "Pendiente")
                }
                Icon(statusIcon, null, Modifier.size(14.dp), tint = statusColor)
                Spacer(Modifier.width(4.dp))
                Text(statusText, style = MaterialTheme.typography.labelSmall, color = statusColor)
            }

            // Tags
            val tagList = recording.tags?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                tagList.forEach { tag ->
                    AssistChip(onClick = { onRemoveTag(tag) },
                        label = { Text(tag, style = MaterialTheme.typography.labelSmall) },
                        trailingIcon = { Icon(Icons.Default.Close, null, Modifier.size(14.dp)) })
                }
                AssistChip(onClick = { showTagDialog = true },
                    label = { Text("Etiqueta", style = MaterialTheme.typography.labelSmall) },
                    leadingIcon = { Icon(Icons.Default.Add, null, Modifier.size(14.dp)) })
            }
        }
    }

    if (showTagDialog) {
        AddTagDialog(onDismiss = { showTagDialog = false },
            onConfirm = { showTagDialog = false; onAddTag(it) })
    }
    if (showCategoryDialog) {
        CategoryPickerDialog(
            categories = categories,
            currentCategoryId = recording.categoryId,
            onDismiss = { showCategoryDialog = false },
            onSelect = { showCategoryDialog = false; onAssignCategory(it) }
        )
    }
}

@Composable
private fun MiniPlayer(filePath: String, durationMs: Long, isPlaying: Boolean, onPlayToggle: (Boolean) -> Unit) {
    val context = LocalContext.current
    var playerIsPlaying by remember { mutableStateOf(false) }
    var currentPosition by remember { mutableLongStateOf(0L) }
    val player = remember(filePath) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(filePath)); prepare()
        }
    }
    DisposableEffect(filePath) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                playerIsPlaying = playing
                if (!playing && player.playbackState == Player.STATE_ENDED) {
                    player.seekTo(0); player.pause(); currentPosition = 0L; onPlayToggle(false)
                }
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener); player.release() }
    }
    LaunchedEffect(isPlaying) {
        if (!isPlaying && playerIsPlaying) { player.pause(); player.seekTo(0); currentPosition = 0L }
    }
    LaunchedEffect(playerIsPlaying) {
        while (playerIsPlaying) { currentPosition = player.currentPosition.coerceAtLeast(0L); delay(200L) }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        IconButton(onClick = {
            if (playerIsPlaying) { player.pause(); onPlayToggle(false) }
            else { player.play(); onPlayToggle(true) }
        }, modifier = Modifier.size(36.dp)) {
            Icon(if (playerIsPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, null,
                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        }
        Text(
            if (playerIsPlaying) "${AudioFileUtils.formatDuration(currentPosition)} / ${AudioFileUtils.formatDuration(durationMs)}"
            else AudioFileUtils.formatDuration(durationMs),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AddTagDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Agregar etiqueta") },
        text = { OutlinedTextField(text, { text = it }, label = { Text("Nombre") }, singleLine = true) },
        confirmButton = {
            TextButton(onClick = { if (text.isNotBlank()) onConfirm(text.trim()) },
                enabled = text.isNotBlank()) { Text("Agregar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } })
}

@Composable
private fun CategoryPickerDialog(
    categories: List<CategoryEntity>,
    currentCategoryId: Long?,
    onDismiss: () -> Unit,
    onSelect: (Long?) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Asignar categoria") },
        text = {
            Column {
                // Option to remove category
                TextButton(onClick = { onSelect(null) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Sin categoria", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                categories.forEach { cat ->
                    TextButton(
                        onClick = { onSelect(cat.id) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Box(Modifier.size(16.dp).background(
                                parseColor(cat.color), MaterialTheme.shapes.small))
                            Spacer(Modifier.width(12.dp))
                            Text(
                                cat.name,
                                color = if (cat.id == currentCategoryId) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

private fun parseColor(hex: String): Color {
    return try { Color(android.graphics.Color.parseColor(hex)) } catch (_: Exception) { Color.Gray }
}

private fun formatDate(timestamp: Long): String {
    val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
    return sdf.format(Date(timestamp))
}
