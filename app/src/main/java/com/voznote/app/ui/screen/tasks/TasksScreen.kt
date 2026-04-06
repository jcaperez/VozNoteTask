package com.voznote.app.ui.screen.tasks

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voznote.app.data.local.entity.CategoryEntity
import com.voznote.app.data.local.entity.TaskEntity
import com.voznote.app.data.local.entity.TaskPriority
import com.voznote.app.service.TriggerListenerService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(
    onBack: () -> Unit,
    onUpcomingClick: () -> Unit = {},
    onCalendarClick: () -> Unit = {},
    viewModel: TasksViewModel = hiltViewModel()
) {
    val tasks by viewModel.rootTasks.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tareas") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
                    }
                },
                actions = {
                    IconButton(onClick = onUpcomingClick) {
                        Icon(Icons.Default.Schedule, "Proximas a vencer")
                    }
                    IconButton(onClick = onCalendarClick) {
                        Icon(Icons.Default.CalendarMonth, "Calendario")
                    }
                }
            )
        }
    ) { padding ->
        if (tasks.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.TaskAlt, null, Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                    Spacer(Modifier.height(16.dp))
                    Text("No hay tareas aun.\nLas tareas se extraen automaticamente de tus notas de voz.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)
            ) {
                items(tasks, key = { it.id }) { task ->
                    TaskCardWithSubtasks(
                        task = task,
                        depth = 0,
                        categories = categories,
                        viewModel = viewModel
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskCardWithSubtasks(
    task: TaskEntity,
    depth: Int,
    categories: List<CategoryEntity>,
    viewModel: TasksViewModel
) {
    var expanded by remember { mutableStateOf(false) }
    var showAddSubtask by remember { mutableStateOf(false) }
    var showAddResource by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showCategoryPicker by remember { mutableStateOf(false) }
    val subTasks by viewModel.getSubTasks(task.id).collectAsState(initial = emptyList())
    val resources by viewModel.getResources(task.id).collectAsState(initial = emptyList())
    val progress = if (subTasks.isNotEmpty()) {
        subTasks.count { it.isCompleted }.toFloat() / subTasks.size
    } else null

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (depth * 16).dp)
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = task.isCompleted,
                    onCheckedChange = { viewModel.toggleCompleted(task) })
                Column(Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.bodyLarge,
                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null
                    )
                    if (task.description != null) {
                        Text(task.description, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    // Category badge
                    val categoryEntity = categories.find { it.name.equals(task.category, ignoreCase = true) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (categoryEntity != null) {
                            Box(Modifier.size(8.dp).background(
                                parseColor(categoryEntity.color), MaterialTheme.shapes.extraSmall))
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(task.category, style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary)
                    }
                    // Dates
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(formatDateShort(task.startDate),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (task.endDate != null) {
                            Text(" → ", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val isOverdue = task.endDate < System.currentTimeMillis() && !task.isCompleted
                            Text(formatDateShort(task.endDate),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isOverdue) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    // Resources inline
                    if (resources.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.People, null, Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(4.dp))
                            Text(resources.joinToString(", ") { it.name },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                // Priority + context menu
                Column(horizontalAlignment = Alignment.End) {
                    val priorityColor = when (task.priority) {
                        TaskPriority.HIGH -> MaterialTheme.colorScheme.error
                        TaskPriority.MEDIUM -> MaterialTheme.colorScheme.tertiary
                        TaskPriority.LOW -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Text(task.priority.name, style = MaterialTheme.typography.labelMedium, color = priorityColor)
                    Box {
                        IconButton(onClick = { showMenu = true }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.MoreVert, "Opciones", Modifier.size(18.dp))
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Asignar categoria") },
                                onClick = { showMenu = false; showCategoryPicker = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Eliminar", color = MaterialTheme.colorScheme.error) },
                                onClick = { showMenu = false; viewModel.deleteTask(task) }
                            )
                        }
                    }
                }
            }

            // Progress bar
            if (progress != null) {
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.weight(1f).height(6.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                }
            }

            // Action row - compact
            Row(verticalAlignment = Alignment.CenterVertically) {
                val context = LocalContext.current
                val isRecording by TriggerListenerService.isRecordingFlow.collectAsStateWithLifecycle()

                // Mic button
                if (depth < 3) {
                    FilledIconButton(
                        onClick = {
                            val intent = Intent(context, TriggerListenerService::class.java).apply {
                                action = if (isRecording) TriggerListenerService.ACTION_STOP_RECORDING
                                else TriggerListenerService.ACTION_START_RECORDING
                                putExtra(TriggerListenerService.EXTRA_PARENT_TASK_ID, task.id)
                            }
                            context.startForegroundService(intent)
                        },
                        modifier = Modifier.size(32.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(
                            if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                            null, Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onError
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                }

                if (subTasks.isNotEmpty()) {
                    TextButton(onClick = { expanded = !expanded }) {
                        Icon(
                            if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            null, Modifier.size(16.dp))
                        Text("${subTasks.size} ST")
                    }
                }
                if (depth < 3) {
                    IconButton(onClick = { showAddSubtask = true }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Add, "Agregar sub-tarea", Modifier.size(18.dp))
                    }
                }
                IconButton(onClick = { showAddResource = true }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.People, "Agregar recurso", Modifier.size(18.dp))
                }
            }
        }
    }

    // Sub-tasks
    if (expanded && subTasks.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            subTasks.forEach { subTask ->
                TaskCardWithSubtasks(task = subTask, depth = depth + 1,
                    categories = categories, viewModel = viewModel)
            }
        }
    }

    if (showAddSubtask) {
        AddItemDialog(title = "Agregar sub-tarea", label = "Titulo",
            onDismiss = { showAddSubtask = false },
            onConfirm = { viewModel.addSubTask(task.id, task.recordingId, it); showAddSubtask = false })
    }
    if (showAddResource) {
        AddItemDialog(title = "Agregar recurso", label = "Nombre del recurso",
            onDismiss = { showAddResource = false },
            onConfirm = { viewModel.addResource(task.id, it); showAddResource = false })
    }
    if (showCategoryPicker) {
        CategoryPickerDialog(
            categories = categories,
            currentCategory = task.category,
            onDismiss = { showCategoryPicker = false },
            onSelect = { viewModel.assignCategory(task.id, it); showCategoryPicker = false }
        )
    }
}

@Composable
private fun CategoryPickerDialog(
    categories: List<CategoryEntity>,
    currentCategory: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Asignar categoria") },
        text = {
            Column {
                categories.forEach { cat ->
                    TextButton(onClick = { onSelect(cat.name) }, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Box(Modifier.size(16.dp).background(
                                parseColor(cat.color), MaterialTheme.shapes.small))
                            Spacer(Modifier.width(12.dp))
                            Text(cat.name,
                                color = if (cat.name.equals(currentCategory, ignoreCase = true))
                                    MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun AddItemDialog(title: String, label: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(text, { text = it }, label = { Text(label) }, singleLine = true) },
        confirmButton = {
            TextButton(onClick = { if (text.isNotBlank()) onConfirm(text.trim()) },
                enabled = text.isNotBlank()) { Text("Agregar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

private fun parseColor(hex: String): Color {
    return try { Color(android.graphics.Color.parseColor(hex)) } catch (_: Exception) { Color.Gray }
}

private fun formatDateShort(timestamp: Long): String {
    if (timestamp == 0L) return ""
    val sdf = SimpleDateFormat("dd MMM", Locale.getDefault())
    return sdf.format(Date(timestamp))
}
