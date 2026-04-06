# VozNote - Manual de Configuracion y Pruebas

## Indice
1. [Requisitos Previos](#1-requisitos-previos)
2. [Fase 2: Transcripcion (Whisper)](#2-fase-2-transcripcion-whisper)
3. [Fase 3: Analisis IA (Claude)](#3-fase-3-analisis-ia-claude)
4. [Fase 4: Google Drive Sync](#4-fase-4-google-drive-sync)
5. [Fase 5: Settings](#5-fase-5-settings)
6. [Pipeline Completo](#6-pipeline-completo-prueba-end-to-end)
7. [Solucion de Problemas](#7-solucion-de-problemas)

---

## 1. Requisitos Previos

### Obtener API Keys

| Servicio | Donde obtenerla | Formato |
|----------|----------------|---------|
| OpenAI (Whisper) | https://platform.openai.com/api-keys | `sk-...` |
| Anthropic (Claude) | https://console.anthropic.com/settings/keys | `sk-ant-...` |
| Google Drive | Ver seccion 4 (requiere OAuth) | Token OAuth 2.0 |

### Instalar la app
```bash
# Desde Android Studio o terminal
./gradlew installDebug
```

### Permisos necesarios
Al abrir la app por primera vez:
- Aceptar permiso de **microfono**
- Aceptar permiso de **notificaciones**
- Se recomienda aceptar la **exencion de optimizacion de bateria**

---

## 2. Fase 2: Transcripcion (Whisper)

### 2.1 Configuracion

1. Abrir la app → icono de **Configuracion** (engranaje, esquina superior derecha)
2. En la seccion **"API Keys"**, ingresar tu OpenAI API Key en el campo **"OpenAI API Key (Whisper)"**
   - Puedes tocar el icono del ojo para ver/ocultar la key
3. En **"Idioma de transcripcion"**, seleccionar el idioma en que grabaras las notas
   - Por defecto: Español (es)
   - Opciones: Español, English, Portugues, Frances, Aleman, Italiano

### 2.2 Prueba

1. Volver a la pantalla principal (Home)
2. Tocar el **boton grande de microfono** (FAB) para iniciar grabacion
3. Hablar claramente una frase de prueba, por ejemplo:
   > "Recordar comprar leche y pan manana. Tambien tengo reunion con el equipo a las tres de la tarde."
4. Tocar el **boton de stop** (FAB rojo) para detener
5. La nota aparecera en la lista con estado **"Pendiente"**

### 2.3 Validacion

**Que observar:**
- El estado de la nota debe cambiar: `Pendiente` → `Transcribiendo...` → `Transcrita`
- Al tocar la nota (DetailScreen), debe aparecer el texto transcrito
- El proceso tarda entre 5-30 segundos dependiendo de la duracion del audio

**Verificacion por logs (Android Studio Logcat):**
```
Filtrar por: "TranscriptionWorker"
```
Deberias ver:
- `Starting transcription for recording: {id}`
- `Transcription completed` (exito)
- O `Transcription failed: {error}` (fallo)

**Posibles errores:**
| Error | Causa | Solucion |
|-------|-------|----------|
| Estado queda en "Pendiente" | Sin API key configurada | Verificar en Settings |
| Estado queda en "Pendiente" | Sin conexion a internet | Verificar WiFi/datos. El worker reintentara automaticamente |
| "Error" en estado | API key invalida | Verificar que la key sea correcta en platform.openai.com |
| "Error" en estado | Credito agotado en OpenAI | Verificar saldo en https://platform.openai.com/usage |

---

## 3. Fase 3: Analisis IA (Claude)

### 3.1 Configuracion

1. Ir a **Configuracion** (engranaje)
2. Ingresar tu Anthropic API Key en el campo **"Anthropic API Key (Claude)"**
   - Formato esperado: `sk-ant-...`

> **Importante:** El analisis se ejecuta AUTOMATICAMENTE despues de una transcripcion exitosa. No requiere accion manual.

### 3.2 Prueba

1. Asegurarse de que **ambas API keys** estan configuradas (Whisper + Claude)
2. Grabar una nota que contenga tareas identificables, por ejemplo:
   > "Hoy en la reunion decidimos que Juan debe enviar el reporte de ventas antes del viernes. Yo tengo que revisar el presupuesto del proyecto nuevo. Tambien necesito llamar al dentista para agendar una cita la proxima semana."
3. Esperar a que la transcripcion termine
4. El analisis comenzara automaticamente despues

### 3.3 Validacion

**Que observar en DetailScreen (tocar la nota):**
- **Seccion "Transcripcion"**: Texto completo de lo que grabaste
- **Seccion "Resumen"**: Resumen generado por Claude (1-2 oraciones)
- **Categoria asignada**: Aparece bajo la info de la grabacion (ej: "trabajo", "personal", "recordatorio")
- **Tags**: Etiquetas asignadas automaticamente (visibles en la tarjeta del Home)
- **Tareas extraidas**: Lista de tareas con titulo, descripcion y prioridad (HIGH/MEDIUM/LOW)

**Verificacion en pantalla de Tareas:**
1. Ir a **Tareas** (icono en el TopAppBar del Home)
2. Deben aparecer las tareas extraidas de la nota
3. Cada tarea muestra: titulo, descripcion, prioridad (con color)
4. Se pueden marcar como completadas con el checkbox

**Verificacion por logs:**
```
Filtrar por: "AnalysisWorker"
```
Deberias ver:
- `Starting analysis for recording: {id}`
- `Analysis completed, created {N} tasks`
- O `Analysis failed: {error}`

**Lo que Claude analiza:**
El modelo `claude-sonnet-4-20250514` recibe la transcripcion y devuelve:
```json
{
  "summary": "Resumen conciso",
  "category": "trabajo|personal|idea|recordatorio|reunion|compras|salud|estudio|otro",
  "tags": ["tag1", "tag2"],
  "tasks": [
    {
      "title": "Titulo",
      "description": "Descripcion",
      "priority": "HIGH|MEDIUM|LOW",
      "category": "general"
    }
  ]
}
```

**Posibles errores:**
| Error | Causa | Solucion |
|-------|-------|----------|
| No aparece resumen ni tareas | API key de Claude no configurada | Verificar en Settings |
| No aparece resumen ni tareas | La transcripcion fallo primero | Verificar Fase 2 |
| Tareas vacias | La nota no contenia tareas identificables | Normal - Claude no inventa tareas |
| Error en analisis | API key invalida o sin credito | Verificar en console.anthropic.com |

---

## 4. Fase 4: Google Drive Sync

### 4.1 Obtener un Token de Acceso de Google Drive

Actualmente la app requiere un **token OAuth 2.0 manualmente**. Para obtenerlo para pruebas:

#### Opcion A: OAuth Playground (recomendado para pruebas)

1. Ir a https://developers.google.com/oauthplayground/
2. En el panel izquierdo, buscar **"Drive API v3"**
3. Seleccionar el scope: `https://www.googleapis.com/auth/drive.file`
4. Click en **"Authorize APIs"**
5. Iniciar sesion con tu cuenta de Google
6. Click en **"Exchange authorization code for tokens"**
7. Copiar el **Access Token** del resultado

> **Nota:** Este token expira en ~1 hora. Para pruebas extendidas, usa el "Refresh token" y repite el paso de exchange.

#### Opcion B: gcloud CLI

```bash
# Si tienes gcloud instalado
gcloud auth application-default login --scopes=https://www.googleapis.com/auth/drive.file
# El token se guarda en ~/.config/gcloud/application_default_credentials.json
```

### 4.2 Configuracion

Actualmente **no hay campo en la UI de Settings** para el token de Drive. Debes configurarlo de una de estas formas:

#### Via ADB (desde la terminal):
```bash
# Reemplazar {TOKEN} con tu access token
adb shell "am start -n com.voznote.app/.ui.MainActivity"

# Escribir el token en SharedPreferences via adb
adb shell "run-as com.voznote.app sh -c \"cat > /data/data/com.voznote.app/shared_prefs/voznote_prefs.xml << 'PREFS'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <string name=\"drive_access_token\">{TU_TOKEN_AQUI}</string>
</map>
PREFS\""
```

#### Via codigo (temporal, para desarrollo):
En `SettingsViewModel.kt`, agregar temporalmente en el init:
```kotlin
// SOLO PARA PRUEBAS - eliminar despues
prefs.edit().putString("drive_access_token", "tu_token_aqui").apply()
```

### 4.3 Prueba

1. Configurar el token de Drive (ver arriba)
2. Configurar ambas API keys (Whisper + Claude)
3. Grabar una nota de voz
4. Esperar el pipeline completo: Transcripcion → Analisis → Drive Sync
5. El sync a Drive se ejecuta **automaticamente** despues del analisis

### 4.4 Validacion

**Que observar:**
- En el DetailScreen de la nota, el `syncStatus` deberia ser `SYNCED`
- En Google Drive, debe existir una carpeta llamada **"VozNote"**
- Dentro de esa carpeta, el archivo de audio `.m4a` debe estar presente

**Verificar en Google Drive:**
1. Ir a https://drive.google.com
2. Buscar la carpeta "VozNote"
3. Dentro debe estar el archivo `note_YYYYMMDD_HHmmss.m4a`
4. Puedes reproducirlo directamente desde Drive para confirmar

**Verificacion por logs:**
```
Filtrar por: "DriveSyncWorker"
```
Deberias ver:
- `Starting Drive sync for recording: {id}`
- `Folder found/created: {folderId}`
- `File uploaded: {fileId}`
- O `Drive sync failed: {error}`

**Posibles errores:**
| Error | Causa | Solucion |
|-------|-------|----------|
| No se sube nada | Token no configurado | Ver seccion 4.2 |
| No se sube nada | Analisis fallo primero | Verificar Fase 3 |
| Error 401 | Token expirado | Generar nuevo token (expiran en ~1 hora) |
| Error 403 | Scope insuficiente | Usar scope `drive.file` al generar token |
| Error de red | Sin conexion | El worker reintentara con backoff exponencial |

---

## 5. Fase 5: Settings

### 5.1 Validacion de la pantalla de Settings

1. Abrir app → tocar icono de **engranaje**
2. Verificar que existen estas secciones:

**Seccion "API Keys":**
- [ ] Campo OpenAI API Key con placeholder `sk-...`
- [ ] Campo Anthropic API Key con placeholder `sk-ant-...`
- [ ] Iconos de ojo para mostrar/ocultar cada key
- [ ] Las keys se persisten al salir y volver a Settings

**Seccion "Metodo de activacion":**
- [ ] Radio button: "Triple-press boton bloqueo"
- [ ] Radio button: "Triple-press boton volumen"
- [ ] Radio button: "Ambos metodos"
- [ ] La seleccion se persiste al reiniciar la app

**Seccion "Idioma de transcripcion":**
- [ ] Dropdown con 6 idiomas
- [ ] Por defecto: Español
- [ ] La seleccion se persiste

### 5.2 Prueba de persistencia

1. Configurar una API key y cambiar el idioma
2. Cerrar la app completamente (swipe en recientes)
3. Reabrir la app → ir a Settings
4. Verificar que los valores configurados siguen ahi

---

## 6. Pipeline Completo (Prueba End-to-End)

### Preparacion
1. Configurar **OpenAI API Key** en Settings
2. Configurar **Anthropic API Key** en Settings
3. (Opcional) Configurar **Drive token** para sync

### Ejecucion

1. **Grabar** una nota de voz con contenido rico:
   > "Ayer tuve una reunion con el equipo de marketing. Decidimos lanzar la campana el 15 de mayo. Las tareas pendientes son: primero, Maria debe disenar el banner principal con prioridad alta. Segundo, yo tengo que escribir el copy para redes sociales. Tercero, pedir presupuesto a la agencia de publicidad. Tambien quiero recordar comprar un regalo de cumpleanos para mi mama."

2. **Observar la tarjeta** en el Home:
   - Debe aparecer inmediatamente con duracion y estado "Pendiente"
   - En ~10 segundos: estado cambia a "Transcribiendo..."
   - En ~20 segundos: estado cambia a "Transcrita"
   - En ~30 segundos: aparecen tags y categoria en la tarjeta

3. **Tocar la nota** para abrir el detalle:
   - [ ] Transcripcion completa visible
   - [ ] Resumen de 1-2 oraciones
   - [ ] Categoria asignada (ej: "trabajo" o "personal")
   - [ ] Reproductor de audio funcional
   - [ ] Tareas extraidas con prioridades

4. **Verificar tareas** (icono de tareas en Home):
   - [ ] Tareas listadas con titulo y descripcion
   - [ ] Prioridades correctas (HIGH para "prioridad alta", etc.)
   - [ ] Se pueden marcar como completadas

5. **Verificar Drive** (si se configuro):
   - [ ] Carpeta "VozNote" creada en Google Drive
   - [ ] Archivo de audio subido y reproducible

### Tiempos esperados del pipeline

```
Grabacion finalizada
    |
    +-- [0-5s] -----> TranscriptionWorker inicia
    |                     |
    +-- [5-30s] ----> Transcripcion completada
    |                     |
    +-- [30-45s] ---> AnalysisWorker inicia y completa
    |                     |
    +-- [45-60s] ---> DriveSyncWorker inicia y completa
    |
    v
Pipeline completo (~1 minuto para nota corta)
```

> Los tiempos varian segun duracion del audio y velocidad de internet.

---

## 7. Solucion de Problemas

### El worker no se ejecuta
- **Verificar conexion a internet**: Todos los workers requieren red
- **Verificar API key**: Si no hay key, el worker no se encola
- **Ver logs**: `adb logcat | grep -E "(Transcription|Analysis|DriveSync)Worker"`
- **WorkManager info**:
  ```bash
  adb shell "dumpsys jobscheduler | grep voznote"
  ```

### La transcripcion falla repetidamente
- Los workers reintentan hasta **3 veces** con backoff exponencial (30s, 60s, 120s)
- Despues de 3 fallos, el estado queda en **"Error"**
- Para reintentar: grabar una nueva nota (no hay boton de retry manual)

### El analisis no genera tareas
- Normal si la nota no contiene tareas identificables
- Claude solo extrae tareas cuando hay acciones claras en el texto
- Probar con texto que contenga verbos de accion: "tengo que...", "debo...", "necesito..."

### El token de Drive expira
- Los tokens de OAuth Playground duran ~1 hora
- Generar uno nuevo y actualizar en SharedPreferences
- Considerar implementar flujo OAuth completo para produccion

### Verificar estado de la base de datos
```bash
# Ver todas las grabaciones y su estado
adb shell "run-as com.voznote.app sqlite3 databases/voznote.db 'SELECT id, fileName, transcriptionStatus, syncStatus, isFavorite FROM recordings;'"

# Ver tareas extraidas
adb shell "run-as com.voznote.app sqlite3 databases/voznote.db 'SELECT id, title, priority, isCompleted FROM tasks;'"
```

### Limpiar datos para empezar de cero
```bash
# Borrar base de datos (requiere reinstalar o limpiar datos)
adb shell "pm clear com.voznote.app"
```