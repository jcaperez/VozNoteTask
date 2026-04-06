package com.voznote.app.ui.screen.map

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import com.voznote.app.data.local.entity.RecordingEntity
import com.voznote.app.util.AudioFileUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    onBack: () -> Unit,
    viewModel: MapViewModel = hiltViewModel()
) {
    val recordings by viewModel.recordings.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mapa de notas") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                }
            )
        }
    ) { padding ->
        val html = remember(recordings) { buildLeafletHtml(recordings) }

        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            factory = { context ->
                WebView(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    webViewClient = WebViewClient()
                    @SuppressLint("SetJavaScriptEnabled")
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    loadDataWithBaseURL(
                        "https://unpkg.com",
                        html,
                        "text/html",
                        "UTF-8",
                        null
                    )
                }
            },
            update = { webView ->
                webView.loadDataWithBaseURL(
                    "https://unpkg.com",
                    html,
                    "text/html",
                    "UTF-8",
                    null
                )
            }
        )
    }
}

private fun buildLeafletHtml(recordings: List<RecordingEntity>): String {
    val dateFormat = SimpleDateFormat("dd MMM yyyy HH:mm", Locale("es"))

    val mostRecent = recordings.maxByOrNull { it.createdAt }
    val centerLat = mostRecent?.latitude ?: -33.45
    val centerLng = mostRecent?.longitude ?: -70.65

    val markersJs = recordings.joinToString("\n") { rec ->
        val lat = rec.latitude ?: return@joinToString ""
        val lng = rec.longitude ?: return@joinToString ""
        val date = dateFormat.format(Date(rec.createdAt))
        val duration = AudioFileUtils.formatDuration(rec.durationMs)
        val transcriptionPreview = rec.transcription
            ?.take(50)
            ?.replace("\\", "\\\\")
            ?.replace("'", "\\'")
            ?.replace("\n", " ")
            ?.replace("\r", "")
            ?.let { if (rec.transcription.length > 50) "$it..." else it }
            ?: "Sin transcripcion"

        """
        L.marker([$lat, $lng]).addTo(map)
            .bindPopup('<b>$date</b><br>Duracion: $duration<br>$transcriptionPreview');
        """.trimIndent()
    }

    return """
    <!DOCTYPE html>
    <html>
    <head>
        <meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
        <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" />
        <style>
            html, body, #map { height: 100%; margin: 0; padding: 0; }
        </style>
    </head>
    <body>
        <div id="map"></div>
        <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
        <script>
            var map = L.map('map').setView([$centerLat, $centerLng], 13);
            L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
                maxZoom: 19,
                attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
            }).addTo(map);
            $markersJs
        </script>
    </body>
    </html>
    """.trimIndent()
}
