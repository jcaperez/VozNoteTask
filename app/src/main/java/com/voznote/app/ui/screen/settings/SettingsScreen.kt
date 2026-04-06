package com.voznote.app.ui.screen.settings

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.voznote.app.data.remote.google.GoogleAuthManager
import com.voznote.app.util.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onCategoriesClick: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Refresh log size when screen is shown
    LaunchedEffect(Unit) { viewModel.refreshLogSize() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Configuracion") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(Modifier.height(4.dp))

            // ── Categorias ───────────────────────────────────────
            SectionHeader("Categorias")
            Button(
                onClick = onCategoriesClick,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Administrar categorias")
            }

            HorizontalDivider()

            // ── API Keys ──────────────────────────────────────────
            SectionHeader("API Keys")

            ApiKeyField(
                label = "OpenAI API Key (Whisper)",
                value = state.whisperApiKey,
                onValueChange = viewModel::setWhisperApiKey,
                placeholder = "sk-..."
            )

            ApiKeyField(
                label = "Anthropic API Key (Claude)",
                value = state.claudeApiKey,
                onValueChange = viewModel::setClaudeApiKey,
                placeholder = "sk-ant-..."
            )

            HorizontalDivider()

            // ── Cuenta de Google ─────────────────────────────────
            SectionHeader("Cuenta de Google (Tasks + Drive)")

            GoogleAccountSection(
                signedIn = state.googleSignedIn,
                email = state.googleEmail,
                clientId = state.googleClientId,
                clientSecret = state.googleClientSecret,
                onSetCredentials = viewModel::setGoogleClientCredentials,
                onAuthCode = viewModel::onGoogleAuthCode,
                onSignOut = viewModel::signOutGoogle
            )

            HorizontalDivider()

            // ── Metodo de activacion ──────────────────────────────
            SectionHeader("Metodo de activacion")

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    TriggerMethod.entries.forEach { method ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setTriggerMethod(method) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = state.triggerMethod == method,
                                onClick = { viewModel.setTriggerMethod(method) }
                            )
                            Text(
                                text = method.label,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            // ── Idioma de grabacion ───────────────────────────────
            SectionHeader("Idioma de transcripcion")

            LanguageSelector(
                selected = state.recordingLanguage,
                onSelect = viewModel::setRecordingLanguage
            )

            HorizontalDivider()

            // ── Logs de depuracion ───────────────────────────────
            SectionHeader("Logs de depuracion")

            LogSection(
                loggingEnabled = state.loggingEnabled,
                logSize = state.logSize,
                onToggleLogging = viewModel::setLoggingEnabled,
                onClearLogs = {
                    viewModel.clearLogs()
                }
            )

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun ApiKeyField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    var visible by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (visible) "Ocultar" else "Mostrar"
                )
            }
        }
    )
}

@Composable
private fun LanguageSelector(
    selected: String,
    onSelect: (String) -> Unit
) {
    val languages = listOf(
        "es" to "Español",
        "en" to "English",
        "pt" to "Português",
        "fr" to "Français",
        "de" to "Deutsch",
        "it" to "Italiano"
    )
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = languages.firstOrNull { it.first == selected }?.second ?: selected

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = true }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Idioma", style = MaterialTheme.typography.bodyMedium)
            Text(
                selectedLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            languages.forEach { (code, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        onSelect(code)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun GoogleAccountSection(
    signedIn: Boolean,
    email: String,
    clientId: String,
    clientSecret: String,
    onSetCredentials: (String, String) -> Unit,
    onAuthCode: (String, String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var editClientId by remember { mutableStateOf(clientId) }
    var editClientSecret by remember { mutableStateOf(clientSecret) }
    var signInError by remember { mutableStateOf<String?>(null) }

    // Google Sign-In launcher that requests server auth code
    val signInLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(com.google.android.gms.common.api.ApiException::class.java)
            val authCode = account?.serverAuthCode
            val userEmail = account?.email ?: ""
            if (authCode != null) {
                AppLogger.i("GoogleSignIn", "Got auth code", mapOf("email" to userEmail))
                onAuthCode(authCode, userEmail)
                signInError = null
            } else {
                signInError = "No se obtuvo codigo de autorizacion"
                AppLogger.e("GoogleSignIn", "No server auth code returned")
            }
        } catch (e: Exception) {
            signInError = "Error: ${e.message}"
            AppLogger.e("GoogleSignIn", "Sign-in failed", e)
        }
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            if (signedIn) {
                Text("Conectado", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(4.dp))
                Text(email, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Google Tasks y Drive sincronizaran automaticamente",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = {
                        GoogleSignIn.getClient(context, GoogleSignInOptions.DEFAULT_SIGN_IN).signOut()
                        onSignOut()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Cerrar sesion de Google")
                }
            } else {
                Text(
                    "Conecta tu cuenta de Google para sincronizar tareas a Google Tasks y archivos a Drive.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))

                Button(
                    onClick = {
                        val webClientId = clientId.ifBlank {
                            com.voznote.app.BuildConfig.GOOGLE_CLIENT_ID
                        }
                        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                            .requestServerAuthCode(webClientId)
                            .requestEmail()
                            .requestScopes(
                                Scope("https://www.googleapis.com/auth/tasks"),
                                Scope("https://www.googleapis.com/auth/drive.file")
                            )
                            .build()

                        val googleSignInClient = GoogleSignIn.getClient(context, gso)
                        // Sign out first to force account picker
                        googleSignInClient.signOut().addOnCompleteListener {
                            signInLauncher.launch(googleSignInClient.signInIntent)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Iniciar sesion con Google")
                }

                if (signInError != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(signInError!!, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun LogSection(
    loggingEnabled: Boolean,
    logSize: String,
    onToggleLogging: (Boolean) -> Unit,
    onClearLogs: () -> Unit
) {
    val context = LocalContext.current

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            // Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Activar logs", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Registra eventos para depuracion",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = loggingEnabled,
                    onCheckedChange = onToggleLogging
                )
            }

            Spacer(Modifier.height(12.dp))

            // Log size info
            Text(
                "Tamano del archivo: $logSize",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "Formato: JSON Lines (.jsonl)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(12.dp))

            // Action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Share button
                Button(
                    onClick = {
                        val logFile = AppLogger.getLogFile()
                        if (logFile != null && logFile.length() > 0) {
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                logFile
                            )
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/jsonl"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_SUBJECT, "VozNote Debug Logs")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Compartir logs"))
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Share, null)
                    Spacer(Modifier.width(4.dp))
                    Text("Compartir")
                }

                // Clear button
                OutlinedButton(
                    onClick = onClearLogs,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Icon(Icons.Default.Delete, null)
                    Spacer(Modifier.width(4.dp))
                    Text("Limpiar")
                }
            }
        }
    }
}
