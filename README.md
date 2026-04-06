# VozNote

App Android nativa para grabar notas de voz inteligentes. Graba, transcribe automaticamente con IA, extrae tareas y sincroniza con Google Tasks y Google Drive.

[![Descargar APK](https://img.shields.io/github/v/release/jcaperez/VozNoteTask?label=Descargar%20APK&style=for-the-badge)](https://github.com/jcaperez/VozNoteTask/releases/latest/download/app-debug.apk)

## Funcionalidades

**Grabacion**
- Grabacion rapida desde la app (FAB), notificacion, Quick Settings Tile o triple-press del boton de bloqueo
- Formato M4A/AAC a 128kbps 44.1kHz
- Geolocalizacion automatica de cada grabacion
- Reproduccion inline desde la lista de notas

**Transcripcion y Analisis IA**
- Transcripcion automatica via OpenAI Whisper API
- Analisis con Claude API: resumen, categoria, tags y extraccion de tareas
- Boton para forzar re-transcripcion manual

**Gestion de Tareas**
- Tareas extraidas automaticamente de las notas de voz
- Sub-tareas hasta 4 niveles de profundidad con porcentaje de avance
- Recursos externos asignables a cada tarea (personas/dependencias)
- Fechas de inicio y fin con vista de tareas proximas a vencer
- Vista de calendario mensual
- Sincronizacion automatica con Google Tasks

**Organizacion**
- Categorias con colores (administrador CRUD incluido)
- Etiquetas libres por nota
- Favoritos
- Filtros por categoria, etiqueta o favoritos
- Ordenamiento por fecha (mas nuevas/antiguas)
- Eliminacion individual y masiva
- Menu contextual (3 puntos + long press): asignar categoria, compartir, eliminar

**Google Integration**
- Google Sign-In con OAuth 2.0
- Sincronizacion de tareas a Google Tasks (lista "VozNote")
- Subida de grabaciones a Google Drive (carpeta "VozNote")
- Token refresh automatico

**Android Auto**
- Interfaz optimizada para conduccion con Car App Library
- Grabar notas con un toque desde la pantalla del auto
- Ver notas recientes y tareas pendientes

**Mapa**
- Visualizacion de notas en mapa con OpenStreetMap/Leaflet
- Marcadores con fecha, duracion y preview de transcripcion

**Extras**
- Sistema de logs de depuracion (JSON Lines) activable desde Settings, compartible via WhatsApp
- Redaccion automatica de datos sensibles en logs
- Almacenamiento cifrado de credenciales (EncryptedSharedPreferences AES-256)

## Stack Tecnologico

| Componente | Tecnologia |
|-----------|------------|
| Lenguaje | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Arquitectura | MVVM |
| DI | Hilt (Dagger) |
| Base de datos | Room |
| Background | WorkManager |
| Networking | OkHttp + Kotlinx Serialization |
| Audio | MediaRecorder (grabacion) + Media3 ExoPlayer (reproduccion) |
| Auth | Google Sign-In + EncryptedSharedPreferences |
| Auto | Car App Library |
| Min SDK | 31 (Android 12) |
| Target SDK | 35 |

## Configuracion

1. Clonar el repositorio
2. Copiar `local.properties.example` a `local.properties`
3. Configurar las credenciales de Google OAuth en `local.properties`:
   ```properties
   google.client.id=TU_CLIENT_ID.apps.googleusercontent.com
   google.client.secret=GOCSPX-TU_SECRET
   ```
4. Abrir en Android Studio y ejecutar

### APIs necesarias

| Servicio | Donde obtenerla |
|----------|----------------|
| OpenAI (Whisper) | https://platform.openai.com/api-keys |
| Anthropic (Claude) | https://console.anthropic.com/settings/keys |
| Google OAuth | Google Cloud Console (Tasks API + Drive API habilitadas) |

Las API keys de Whisper y Claude se configuran dentro de la app en Settings.

## Compilar

```bash
./gradlew assembleDebug
./gradlew installDebug
```

## Licencia

Este proyecto esta licenciado bajo la GNU General Public License v3.0. Ver el archivo [LICENSE](LICENSE) para mas detalles.
