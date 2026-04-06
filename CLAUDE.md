# VozNote - App Android de Notas de Voz Inteligentes

## Descripcion del Proyecto
App Android nativa que permite grabar notas de voz rapidamente mediante triple pulsacion del boton de bloqueo (power), incluso con la pantalla apagada. Las notas se transcriben automaticamente, se analizan con IA (Claude API / Gemini) para extraer tareas, y se sincronizan opcionalmente a Google Drive.

## Stack Tecnologico
- **Lenguaje:** Kotlin
- **UI:** Jetpack Compose + Material 3 + Dynamic Color
- **Arquitectura:** MVVM (Model-View-ViewModel)
- **DI:** Hilt (Dagger)
- **Base de datos:** Room
- **Background work:** WorkManager
- **Networking:** Retrofit + OkHttp + Kotlinx Serialization
- **Audio:** MediaRecorder (grabacion M4A/AAC), Media3 ExoPlayer (reproduccion)
- **Min SDK:** 31 (Android 12)
- **Target SDK:** 35

## Estructura del Proyecto
```
com.voznote.app/
├── VozNoteApplication.kt          # @HiltAndroidApp + WorkManager config
├── di/                             # Hilt modules (AppModule, DatabaseModule)
├── data/
│   ├── local/
│   │   ├── VozNoteDatabase.kt     # Room database
│   │   ├── dao/                   # RecordingDao, TaskDao
│   │   └── entity/                # RecordingEntity, TaskEntity
│   ├── remote/                    # (Fase futura) Claude API, Whisper API, Drive
│   └── repository/                # RecordingRepository
├── domain/model/                  # (Pendiente) Domain models
├── service/
│   ├── TriggerListenerService.kt  # Foreground Service principal (deteccion + grabacion)
│   └── VozNoteAccessibilityService.kt  # Trigger alternativo por boton volumen
├── receiver/
│   ├── ScreenStateReceiver.kt     # BroadcastReceiver SCREEN_OFF/ON
│   └── BootReceiver.kt           # Reinicia servicio tras reboot
├── worker/                        # (Pendiente) TranscriptionWorker, AiAnalysisWorker, DriveUploadWorker
├── ui/
│   ├── MainActivity.kt           # Entry point, permisos, inicia servicio
│   ├── theme/Theme.kt            # Material 3 theme
│   ├── navigation/NavGraph.kt    # Compose Navigation (home, detail, tasks)
│   └── screen/
│       ├── home/                  # Lista de grabaciones (swipe-to-delete)
│       ├── detail/                # Detalle: transcripcion + tareas extraidas
│       ├── tasks/                 # Vista global de tareas
│       └── settings/              # (Pendiente) Configuracion
└── util/
    ├── TriplePressDetector.kt     # Detecta N pulsaciones en ventana de tiempo
    └── AudioFileUtils.kt         # Naming, paths, formateo de duracion
```

## Mecanismo de Triple-Press (Funcionalidad Core)
### Metodo principal: SCREEN_OFF/ON
- Android NO permite interceptar el boton power directamente
- Se detecta indirectamente con BroadcastReceiver para ACTION_SCREEN_OFF / ACTION_SCREEN_ON
- 3 toggles de pantalla en < 1.5 segundos = triple-press detectado
- ACTION_SCREEN_OFF solo se dispara por pulsacion manual (no por timeout)
- El receiver DEBE ser dinamico (registerReceiver), no declarado en manifest

### Metodo alternativo: AccessibilityService
- VozNoteAccessibilityService intercepta KEYCODE_VOLUME_DOWN via onKeyEvent()
- Envia broadcast interno al TriggerListenerService
- Requiere que el usuario habilite manualmente en Ajustes > Accesibilidad

## Flujo de la App
1. Usuario abre app → se solicitan permisos (mic, notificaciones) → se inicia TriggerListenerService
2. TriggerListenerService corre como Foreground Service (tipo microphone) con notificacion persistente
3. Triple-press detectado → MediaRecorder inicia grabacion M4A/AAC → vibracion de confirmacion
4. Triple-press de nuevo → grabacion se detiene → se guarda en Room DB → doble vibracion
5. (Fase 2) WorkManager encadena: TranscriptionWorker → [AiAnalysisWorker + DriveUploadWorker]

## Estado Actual (Fase 1 completada)
- [x] Proyecto configurado (Gradle, Hilt, Room, Compose)
- [x] Deteccion de triple-press (SCREEN_OFF/ON + AccessibilityService)
- [x] Grabacion de audio (MediaRecorder M4A/AAC 128kbps 44.1kHz)
- [x] Base de datos Room (recordings + tasks)
- [x] UI basica (HomeScreen, DetailScreen, TasksScreen)
- [x] Notificaciones con cronometro + boton detener
- [x] Vibracion de confirmacion
- [x] WakeLock durante grabacion
- [x] BootReceiver para reiniciar servicio tras reboot

## Fases Pendientes
### Fase 2: Transcripcion
- TranscriptionWorker con SpeechRecognizer on-device (API 31+)
- Fallback cloud: OpenAI Whisper API

### Fase 3: Analisis IA + Tareas
- Claude API (Sonnet) o Gemini API para analizar transcripciones
- Extraccion automatica de tareas con prioridad, categoria, deadlines
- Actualizacion inteligente de tareas existentes

### Fase 4: Google Drive Sync
- Credential Manager + AuthorizationClient
- DriveUploadWorker via WorkManager
- Scope: DRIVE_FILE (solo archivos creados por la app)

### Fase 5: Settings + Polish
- Pantalla de configuracion (trigger, cuentas, modelo IA)
- Edge cases (llamada entrante, sin internet, permisos denegados)

## Comandos Utiles
```bash
# Compilar
./gradlew assembleDebug

# Instalar en dispositivo
./gradlew installDebug

# Limpiar
./gradlew clean
```

## Convenciones
- Idioma del codigo: ingles (nombres de clases, funciones, variables)
- Idioma de strings/UI: espanol
- Archivos de grabacion: `note_YYYYMMDD_HHmmss.m4a` en `context.filesDir/recordings/`
- API keys van en `local.properties` (no se commitean)
