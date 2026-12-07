# FarmaStock — Guía personal de exposición y pruebas

**Unidad:** 4 · **Fecha de referencia:** 6 de diciembre de 2026
**Base revisada:** `main`, commit `45e6199`, proyecto `farmastock`
**Objetivo:** entender *qué hace FarmaStock, por qué está construido así, cómo se prueba y cómo se explica*, sin confundir lo implementado con lo previsto.

> No es solo una lista de pantallas. Es el hilo completo: pantalla → ViewModel → caso de uso → repositorio → API/Room → respuesta → estado → interfaz. La app y el backend incluido son un **MVP académico**, no un sistema clínico o farmacéutico listo para producción.

---

## 0. Cómo usar esta guía

1. Lee primero **§1–§4** para construir el modelo mental.
2. Reproduce uno de los procesos de **§5** con datos de demostración.
3. Antes de la exposición ejecuta **§11** y revisa el checklist.
4. Usa **§12** como guion de 10–12 minutos.
5. Prepárate con **§13**, respondiendo primero *qué pasa* y *por qué*, y mostrando código solo si la pregunta lo pide.
6. No prometas nada de **§14**.

**Archivos imprescindibles**

- Requerimientos, roles, 3 procesos y 19 historias: `docs/unidad-4/01_INGENIERIA_DE_REQUERIMIENTOS.md`
- Navegación y pantallas: `docs/unidad-4/02_WIREFRAMES_Y_NAVEGACION.md`
- Arquitectura, contratos, FCM y hardware: `docs/unidad-4/03_ARQUITECTURA_Y_CONTRATOS.md`
- Backend y Firebase: `docs/unidad-4/04_GUIA_DE_IMPLEMENTACION_BACKEND.md`
- Evidencias y rúbrica: `docs/unidad-4/05_SEGUIMIENTO_Y_EVIDENCIAS.md`
- API completa: `docs/farmastock-openapi.yaml`
- Informe PDF final, nombre obligatorio: `2026.AD.U3.RD.Proyecto Movil.253457.pdf`

---

## 1. Respuesta de 30 segundos

**FarmaStock** es una aplicación Android, escrita en Kotlin con Jetpack Compose, para farmacias, clínicas y almacenes con productos perecederos. Ayuda a recibir lotes, ordenar la salida por **FEFO** (*First Expired, First Out*), detectar vencimientos próximos o vencidos, registrar merma, revisarla administrativamente, administrar personal y contactar soporte.

FEFO no significa simplemente “lo último recibido sale último”. Significa que, entre productos compatibles, primero debe salir el lote cuya fecha de vencimiento es más cercana. En FarmaStock, el orden visible es por `expirationDate ASC`. El producto compatible con otro producto no es un problema que la app resuelva: no hace recomendaciones clínicas ni ventas; señala prioridad de salida entre lotes ya recibidos.

La app tiene dos roles:

| Rol técnico | Nombre en pantalla | Capacidades principales |
| --- | --- | --- |
| `operador` | Operador | Ver inventario FEFO, recibir lote, confirmar retiro, reportar merma, ver sus mermas, contactar soporte, recibir notificaciones propias; las mermas nuevas notifican a admins. |
| `admin` | Gerente / Gerente / Admin | Ver inventario, revisar **todas** las mermas, aprobar/rechazar, crear cuentas `operador` o `admin`, contactar soporte, recibir notificaciones. No aparece el botón de recibir lote ni operaciones de retiro/merma en el dashboard. |

El registro público crea solamente `operador`. Un `admin` puede crear otro admin, pero **no existe escalación automática** desde registro ni desde payloads enviados por un no-admin. Hay valores legados `user`/`administrador` interpretados hacia roles soportados; el rol persistido válido es `admin` o `operador`.

**Tres procesos**

- **P-01 · Inventario FEFO y retiro preventivo:** recepción, evidencia, sincronización, semáforo, prioridad de salida, retiro del lote.
- **P-02 · Merma y revisión:** motivo, observación, foto, audio, reporte pendiente, aprobación/rechazo por gerente, notificación.
- **P-03 · Personal y roles:** login/registro, JWT, protección por rol, alta de trabajadores por gerente, cuentas temporales, protección del servidor, no solo ocultar botones.

**Pantallas obligatorias y reales**

- `LoginScreen` — ruta `login`
- `RegisterScreen` — ruta `register`, crea operador
- `ContactScreen` — ruta `contacto`, **Contáctame / Soporte y Proveedores**
- `FefoDashboardScreen` — `admin/dashboard` o `operador/dashboard`
- `BatchReceptionScreen` — `lotes/recepcion`, operador
- `ShrinkageReportScreen` — `mermas/reporte/{batchId}`, merma de un lote
- `ShrinkageReviewScreen` — `mermas/revision`, admin
- `StaffManagementScreen` — `admin/staff`, admin

---

## 2. Modelo mental: qué corre en cada parte

```text
Android Compose UI
    │  evento: click, texto, foto, fecha, GPS, audio
    ▼
ViewModel
    │  validaciones de pantalla + estado MutableStateFlow
    ▼
UseCase
    │  regla de negocio + UUID + validaciones puras
    ▼
Repository (interfaz de dominio)
    │
    ├── FefoRepositoryImpl / ShrinkageRepositoryImpl
    │       ├── Room: caché + outbox PENDING/SYNCED
    │       └── Retrofit API: JSON + JWT Bearer
    │
    ├── AuthRepositoryImpl ──► POST /login /register; SharedPreferences
    ├── ContactRepositoryImpl ─► POST /contacto
    ├── StaffRepositoryImpl ───► POST /users
    └── Notification services ─► POST /devices / DELETE /devices/{token}

Retrofit / OkHttp
    │  Content-Type JSON, timeouts 15 s, Authorization Bearer
    ▼
mock-api Node.js :3000
    │  JSON persistente + scrypt + JWT HS256 + roles + validación
    ├── store.data.lotes / mermas / contacto / users / devices
    └── push.js ──► Firebase Cloud Messaging HTTP v1
                         │
                         ▼
              FarmaStockMessagingService Android
                         │
                         ▼
              notificación local + PendingIntent + deep link
```

### Lenguaje preciso

- **DTO:** objeto serializable de entrada/salida de API; vive en `data`. No se mezcla con la regla de dominio.
- **Dominio:** `Batch`, `ShrinkageReport`, `ContactMessage`, `AuthSession`, `StoredSession`, etc.; no depende de Android ni Retrofit.
- **Repository:** puerta de entrada abstracta; permite sustituir mock API por backend real sin reescribir ViewModels.
- **ViewModel:** mantiene estado de interfaz, invoca casos de uso, no conoce Retrofit directamente.
- **Composable:** pinta estado y emite eventos; no contiene reglas de negocio ni llamadas HTTP directas.
- **Result:** representa éxito/fallo sin lanzar excepciones a la UI; `apiCall` normaliza errores HTTP, `IOException` y otros errores.
- **StateFlow:** fuente observable; la UI usa `collectAsStateWithLifecycle()`. Un `StateFlow` contiene el **último** estado, no el historial.
- **Coroutines:** operaciones suspendidas y Flows sin bloquear la interfaz; `viewModelScope` se cancela con el ViewModel.

### Estructura Android

```text
app/src/main/java/com/example/appcrud/
  core/
    hardware/{camera,location,audio}
    network/{Retrofit,OkHttp,AuthInterceptor,ApiCall}
    storage/{Room,SessionStorage}
  features/
    auth/
    fefo/
    shrinkage/
    contact/
    staff/
    notifications/
  ui/navigation/AppNavigation.kt
  MainActivity.kt
  MainApplication.kt
```

Hilt construye `@HiltViewModel`, repositorios, APIs Retrofit, `OkHttpClient`, `Room`, `SessionStore`, hardware y casos de uso. Las implementaciones se enlazan en módulos `@Module`; por ejemplo `StorageModule`, `NetworkModule`, `ContactModule`, `NotificationsModule`, `AudioModule`, `CameraModule`, `LocationModule`. No hace falta hacer `new` de estas dependencias dentro de Compose.

**Reglas de navegación**

- Sin sesión, una ruta protegida redirige a `login`.
- Admin abre `admin/dashboard`; operador abre `operador/dashboard`.
- `farmastock://dashboard` se resuelve según rol, no siempre a la pantalla de operador.
- `mermas/revision`, `admin/staff`, `farmastock://mermas/revision`, `farmastock://admin/staff` son admin-only.
- La navegación mejora la experiencia; **la autorización real está en el backend**. Ocultar un botón no basta.

---

## 3. Qué pasa al iniciar la app y usar una pantalla

1. `MainApplication` inicializa Hilt.
2. `MainActivity` recibe `ACTION_VIEW`, `intent.dataString`, `onNewIntent`, y lo pasa a `AppNavigation` como `StateFlow<String?>`.
3. `SessionViewModel` restaura sesión desde SharedPreferences privadas: `access_token`, `user_email`, `user_role`, token FCM `fcm_device_token`.
4. Si hay sesión, `RegisterDeviceTokenUseCase` intenta asociar el token FCM; si no hay, intenta desasociarlo. Un fallo de push no debe bloquear el proceso de negocio.
5. `FefoDashboardViewModel`, creado por `hiltViewModel()`, observa Room inmediatamente y llama `loadInventory()`.
6. `refreshInventory()` primero reintenta pendientes, pide `GET /lotes`, combina servidor con pendientes locales, actualiza Room; los cacheados no se pierden si la red falla.
7. `ObserveBatchesUseCase` toma `LocalDate.now()`, calcula `FefoPolicy`, publica `FefoBatch`; la UI deriva contadores y tarjetas.
8. Un evento de UI llama una función del ViewModel; se valida, se persiste y/o se llama API; el nuevo `StateFlow` provoca recomposición.
9. La UI muestra `isLoading`, `isOffline`, `errorMessage`, lista vacía, error + reintentar, datos cacheados y acciones permitidas por rol.

Una sesión no es lo mismo que conectividad. Se puede tener JWT válido y estar offline; tampoco un token presente garantiza que no haya expirado. Cualquier respuesta HTTP `401` hace `sessionStorage.clearSession()`; `AppNavigation` redirige a login. La sesión JWT dura **8 horas** en el backend incluido. No hay refresh token.

---

## 4. Contrato FEFO exacto

`FefoPolicy.evaluate(batch, today)`:

```kotlin
val days = ChronoUnit.DAYS.between(today, LocalDate.parse(batch.expirationDate)).toInt()
val status = when {
    days < 0 -> FefoStatus.RED
    days <= FefoPolicy.EXPIRING_SOON_DAYS -> FefoStatus.AMBER // 30
    else -> FefoStatus.GREEN
}
```

| Estado | Condición | Texto actual en tarjeta | Acción de operador |
| --- | --- | --- | --- |
| `GREEN` Verde | `daysRemaining > 30` | `Vigente · N días` | No aparece bloque de acciones. |
| `AMBER` Ámbar | `0 <= daysRemaining <= 30` | `Vence en N días`; hoy = `Vence en 0 días` | `Confirmar Retiro`, `Merma`. |
| `RED` Rojo | `daysRemaining < 0` | `Caducado · Retirar` | `Confirmar Retiro`, `Merma`. |

- Fecha esperada: `YYYY-MM-DD`, elegida con **Material 3 DatePicker**; no se acepta una fecha libre ni OCR.
- `daysRemaining = expirationDate - hoy`. No es un conteo de recepción ni tiempo en inventario.
- `today` se obtiene cuando se aplica `ObserveBatchesUseCase`; si la app permanece abierta a medianoche, reabre o vuelve a sincronizar.
- `isWithdrawn = true` excluye el lote; `observeActiveBatches()` filtra `isWithdrawn = 0`. Se conserva histórico local.
- `observeActiveBatches()` ordena `ORDER BY expirationDate ASC`; la API `GET /lotes` también devuelve ascendente. FEFO no inventa compatibilidad entre fármacos.
- `Confirmar Retiro` es retiro del **lote completo**, no salida parcial ni ajuste de `quantity`. No hay venta, dispensación ni decremento de cantidad por venta.
- `quantity` es entero positivo; la pantalla lo llama “cajas”. No hay conversión de unidades ni reposición automática.
- `branchName` existe, pero `ReceiveBatchUseCase` fija `Sucursal Centro`; la pantalla no permite elegir sucursal. No hay filtro multi-sucursal.
- Un lote vencido o próximo a vencer **no debe recomendarse clínicamente**; la app ordena inventario y pide acción, no sustituye criterio profesional.

Snippet mínimo:

```kotlin
when {
    days < 0 -> FefoStatus.RED
    days <= 30 -> FefoStatus.AMBER
    else -> FefoStatus.GREEN
}
```

---

## 5. Los tres procesos, paso a paso

### P-01 · Recepción de lote y retiro preventivo

**Entrada en `BatchReceptionScreen`.**

1. **Producto** — obligatorio, `trim`, no vacío.
2. **Número de Lote** — obligatorio, `trim`, no vacío.
3. **Caducidad** — obligatoria, `LocalDate.parse`, `YYYY-MM-DD`, escogida con DatePicker. La app no impide elegir una fecha pasada; el resultado será `RED`. No hay verificación clínica ni contra el proveedor.
4. **Cantidad** — `Int`, > 0; texto no numérico no se convierte; el backend valida `Number.isInteger` y > 0.
5. **Foto del empaque** — obligatoria. Botón `Tomar Foto del Empaque`; external camera app crea JPG temporal; `onPhotoCaptured(false)` descarta. No se captura foto galería ni OCR.
6. **GPS** — obligatorio. `Sellar GPS Actual`; se pide `ACCESS_FINE_LOCATION` + `ACCESS_COARSE_LOCATION`; basta una concedida. Latitud/longitud no nulas. Botón `Mapa` abre mapa externo si existe. No hay reverse geocoding ni validación contra una dirección.
7. **Guardar Lote Auditado** — `ReceiveBatchUseCase`.
   - `id = UUID.randomUUID().toString()`, reutilizable en retry.
   - `photoUri`, `latitude`, `longitude` conservados.
   - `isSynced=false` inicialmente; Room `PENDING`.
   - `POST /lotes`.
   - En respuesta `SYNCED` con `BatchDto`; en fallo de API, la función devuelve éxito **local**, no confirma servidor. La pantalla regresa al dashboard; hay que verificar sincronización, no interpretar “pantalla volvió” como “servidor respondió”.
   - La API valida campos obligatorios y devuelve `201` nuevo o `200` si `id` ya existía; retry con mismo id evita duplicado en backend incluido.
   - Foto y GPS son **evidencia registrada**, no prueba forense ni acceso server-side al archivo de imagen.

**Retiro preventivo**

1. En tarjeta `AMBER` o `RED`, operador pulsa `Confirmar Retiro`.
2. `ConfirmPreventiveWithdrawalUseCase` valida `batchId`.
3. Room marca `isWithdrawn=1`, `syncStatus=PENDING`, `updatedAt`.
4. `PATCH /lotes/{id}` con `{"isWithdrawn":true}`.
5. En éxito, `markSynced`; en fallo queda `PENDING` para `syncPendingBatches()` en `refreshInventory()`.
6. El lote desaparece localmente porque `isWithdrawn=0` es requisito de observación; no se muestra como lote activo.
7. El servidor responde `404 Lote no encontrado`, `400`, `401`, `403`, `500`, etc., según cause; no hay recuperación funcional implementada en UI más allá de reintento en refresh.

### P-02 · Merma y revisión

**Reporte `ShrinkageReportScreen`.**

- Se llega con `batchId` y `batchLabel`, normalmente `Producto · LOTE`, desde `Merma`.
- **Motivo** — obligatorio; únicas opciones UI: `Cadena de frío`, `Empaque dañado`. Default `Cadena de frío`. Backend solo exige no vacío.
- **Nota de voz** — obligatoria; formato `.m4a`; iniciar con micrófono, detener, se puede volver a grabar. No hay reproductor, transcripción ni OCR. `RECORD_AUDIO` se solicita en contexto.
- **Fotografía del daño** — obligatoria; `ActivityResultContracts.TakePicture`; foto local `content://`; se puede volver a tomar. No hay adjuntar imagen existente.
- **Observaciones adicionales** — opcionales, `trim`.
- **Enviar Reporte de Merma** — valida `batchId`, `reason`, `audioFilePath`, `photoUri`; no permite enviar si no hay audio/foto; no permite enviar mientras graba; `id=UUID.randomUUID()`.
- `reviewStatus=PENDING`, `isSynced=false`, `createdAt`; Room `PENDING`; `POST /mermas`.
- Con API responde `201` nuevo o `200` si el `id` existía; retry con id estable; `reportedBy` se asigna una sola vez en backend; `reviewStatus` existente se conserva.
- Con fallo de API, el resultado puede ser éxito **local**; no se afirma que admins ya recibieron push. Push ocurre en backend solo si se crea un reporte nuevo remoto (`index < 0`).

**Revisión admin `ShrinkageReviewScreen`.**

- `GET /mermas`: admin recibe todos; operador recibe solo `reportedBy == user.id`; orden `createdAt` descendente.
- Campos visibles: `batchLabel`, `reason`, `notes`, `reviewStatus`, botones `Aprobar` / `Rechazar`. No muestra `audioFilePath`, `photoUri`, ni reproduce evidencia; la API no sirve esos archivos.
- `PENDING`, `APPROVED`, `REJECTED`, pintados `Pendiente`, `Aprobada`, `Rechazada`.
- Admin pulsa `Aprobar` o `Rechazar`; `ReviewShrinkageReportUseCase`; `PATCH /mermas/{id}` con `reviewStatus=APPROVED` o `REJECTED`.
- Backend valida rol admin, existencia, valor; registra `reviewedBy`, `reviewedAt`, `reviewStatus`; responde reporte actualizado.
- Push se envía a `reportedBy` con `route=dashboard`, título `Merma aprobada` o `Merma rechazada`, cuerpo `batchLabel: reason`.
- Offline local: Room marca `reviewStatus`, `syncStatus=PENDING`; se intenta API; hay lógica `syncPendingReports`; no se demuestra aquí todos los conflictos concurrentes entre admins. Último escritor que llegue a servidor puede sobrescribir `reviewStatus`, no hay control optimista de versiones.

### P-03 · Personal, roles y contacto

**Login**

- Correo `trim`, lowercase en backend; patrón de correo en Android; contraseña no vacía para login.
- `POST /login` `{email,password}`.
- Éxito `200 {accessToken,user:{...role,email,...}}`; `SharedPreferences` guarda token/correo/rol; sesión StateFlow `StoredSession`.
- Fallo `401`; no se dice si correo o contraseña fue el error incorrecto.
- `POST /register` `{email,password}`; validación Android contraseña >= 6, confirmación igual; backend verifica correo, duplicado `409`, contraseña string >= 6; **role forzado `operador`**; responde `201`.
- Registro no pide nombre; nombre en servidor deriva de parte local del correo. Registro no pide confirmación enviada a backend; la app la verifica.

**Alta de personal admin `StaffManagementScreen`.**

- `name` >= 2 tras `trim`.
- correo válido y no duplicado.
- contraseña temporal >= 6 + confirmación en Android; backend exige `password` >= 6; **no hay política de complejidad**.
- rol `operador` o `admin`; default `operador`.
- `POST /users`, auth `admin`, body `{name,email,password,role}`.
- `mustChangePassword=true` se guarda en backend, pero **no hay flujo Android para cambio obligatorio**; debe entregarse contraseña por canal seguro.
- `GET /users`, admin, lista públicos sin `password`, `passwordHash`, `passwordSalt`. No hay edición, baja, listado UI ni cambio de rol posterior.
- La cuenta no se crea por registro público ni por seeds en el flujo real. El primer admin en producción se provisiona fuera de la app. En demo `npm run reset` crea admins/operadores semilla.
- `403` si no-admin intenta; `409` duplicado; `400` datos; no autoescalación.

**Contacto `ContactScreen`.**

- `Asunto` >= 3 tras `trim`; `Mensaje` >= 10 tras `trim`; botón `Enviar a Soporte`.
- `POST /contacto` o `POST /contact`, auth; body `{subject,message}`. No se envían nombre/correo extra; backend `userId` sale de JWT.
- Backend guarda `id`, `userId`, `subject`, `message`, `status=RECEIVED`, `createdAt`; responde `201 {id,status}`. No hay listado, respuesta ni ticket tracking en UI; sin outbox para Contacto. Si la API falla, se muestra error y hay que reintentar.
- Canales directos: `mailto:soporte@farmastock.mx`, `tel:+529611234567`, `https://wa.me/529611234567?text=...`. `Correo`, `Llamar`, `WA`. Se usa `Intent`; si no hay app que resuelva, no pasa nada. Asunto se pasa en correo; mensaje se pasa en WhatsApp; llamada no incluye contenido. No hay SMS. Estos canales son externos, no dependen de FCM.

---

## 6. Hardware real: cámara, GPS y micrófono

### Principio común

El hardware no se inyecta como `Activity` en los ViewModels. Se modela por interfaces de dominio; la implementación Android vive en `data`. Esto permite pruebas con mocks y sustituir hardware. Permisos se solicitan **en contexto**, no todos al abrir login. `AndroidManifest` declara permisos y `uses-feature`, pero `required=false` no concede acceso ni garantiza hardware.

- Cámara: `android.permission.CAMERA`
- GPS: `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`
- Audio: `RECORD_AUDIO`
- Notificaciones Android 13+: `POST_NOTIFICATIONS`
- Red: `INTERNET`
- `CAMERA`, `RECORD_AUDIO`, `ACCESS_FINE_LOCATION`, `POST_NOTIFICATIONS`, etc. se verifica en runtime donde corresponde.

Interfaces:

```kotlin
interface CameraRepository {
    fun createPhotoUri(): Result<CapturedPhoto>
    fun deleteTempPhoto(filePath: String): Result<Boolean>
    fun deleteOrphanedTempPhotos(retainedFilePaths: Set<String> = emptySet()): Result<Int>
}

interface LocationRepository {
    suspend fun getCurrentLocation(): Result<DeviceLocation>
    fun observeLocation(): Flow<Result<DeviceLocation>>
}

interface AudioRepository {
    fun startRecording(): Result<AudioRecording>
    fun stopRecording(): Result<AudioRecording>
    fun cancelRecording(): Result<Unit>
    fun deleteRecording(filePath: String): Result<Boolean>
    fun release()
}
```

### Cámara

- `CameraFileDataSource.createPhotoUri()` crea archivo `.jpg` vacío en `cacheDir/images`, prefijo `IMG_<timestamp>_`, directorio app-private.
- `FileProvider` authority `${packageName}.fileprovider`, manifest provider `${applicationId}.fileprovider`, `grantUriPermissions=true`; rutas en `res/xml/file_paths`. Se concede acceso temporal a la cámara externa.
- `CapturedPhoto(uri: Uri, filePath: String)`. `ActivityResultContracts.TakePicture()` recibe URI destino y devuelve `Boolean`, no bitmap. La imagen la escribe la cámara externa; app no comprime ni normaliza ni muestra preview propio.
- La app solicita `CAMERA`, lanza picker/cámara, `viewModel.onPhotoCaptured(success)`. Si `success=false`, `discardPhoto()`.
- Se crea temporal antes de `onReady(photo.uri)`. `preparePhotoUri` borra temporal anterior pendiente, no la foto remota. `deleteTempPhoto` verifica que la ruta sea hija canónica de `cacheDir/images`. `deleteOrphanedTempPhotos` borra `.jpg` no retenidos, protegiendo contra rutas arbitrarias. `DisposableEffect` al salir intenta limpiar temporal si no se envió.
- `photoUri` se persiste como **string** (`content://...` normalmente) en Room/API. No se copia bytes al servidor. No se conserva acceso permanente a URI de terceros ni se emite foto al backend.
- Cámara obligatoria en FarmaStock para ambos procesos; no hay bypass “sin foto”.
- Cámara denegada muestra mensaje. `PermissionSettingsDialog`; si permiso permanentemente denegado, lleva a ajustes. El texto real pide empaque para recepción o evidencia para merma.
- Sin hardware/cámara externa, la cámara no puede producir JPG; `createPhotoUri` solo crea destino, `success=false` descarta. No hay imagen simulada.

### GPS

- `LocationDataSource` usa Google Play services `FusedLocationProviderClient`, no `LocationManager` directo.
- `getCurrentLocation()` verifica permisos, llama `fusedLocationClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cancellationTokenSource.token)`.
- No usa `Priority.PRIORITY_HIGH_ACCURACY`. No hay `requestLocationUpdates` en recepción; `observeLocation()` existe y permite actualizaciones cada 10 s con mínimo 5 s, pero **este flujo no se usa**. No hay tracking en segundo plano.
- Permiso: `RequestMultiplePermissions` con fino + aproximado; se acepta `ACCESS_FINE_LOCATION=true` **o** `ACCESS_COARSE_LOCATION=true`. Android puede conceder aproximada. La app comprueba permisos y falla `SecurityException`.
- `getCurrentLocation` devuelve `DeviceLocation(latitude,longitude)`; no incluye precisión, altitud, proveedor, timestamp, dirección ni historial. `location == null` produce `IllegalStateException("No hay una ubicación actual disponible")`.
- Cancelación `CancellationTokenSource`; `invokeOnCancellation`. Coroutine cancellation detiene espera. No hay `lastLocation` fallback.
- Android exige no nulas, backend exige tipo número; no se valida rango `-90..90` / `-180..180`, no se verifica que coordenadas correspondan a sucursal, no se detecta GPS spoofing. Producción debe validar servidor.
- `captureCurrentLocation()` actualiza `latitude`, `longitude`, `isLoadingLocation`, error. `Sellar GPS Actual`; se puede volver a sellar. Recepción requiere GPS. Merma no requiere GPS. GPS denegada muestra mensaje; `PermissionSettingsDialog`.
- En emulador hay que dar ubicación desde **Extended controls → Location**; en teléfono hay que permitir GPS; `COARSE/FINE` puede necesitar ubicación precisa para coordenadas exactas. El emulador puede no entregar ubicación si no hay fix.

### Micrófono

- `AudioRecorderDataSource`, Android `MediaRecorder`, `AudioSource.MIC`.
- `OutputFormat.MPEG_4`, `AudioEncoder.AAC`, bitrate `128_000`, sample rate `44_100`, salida `.m4a`, directorio `cacheDir/audio`, prefijo `AUDIO_<timestamp>_`.
- `startRecording`, `stopRecording`, `cancelRecording`, `release`, `deleteRecording`.
- `stopRecording` `recorder.stop`, resultado ruta absoluta `.m4a`; en fallo elimina archivo incompleto. `release()` es idempotente, `mediaRecorder=null`, `currentFile=null`; `release` se llama en `finally`. `AudioRepositoryImpl` también `release` en `stopRecording` / `cancelRecording` `finally`.
- `cancelRecording` intenta `stop`, devuelve error si falla, pero `finally` borra archivo y libera. `releaseRecorder` puede invocarse al salir; `ShrinkageReportViewModel.discardTemporaryMedia`.
- Si ya hay grabación, `startRecording` libera/borra anterior y devuelve fallo; UI no inicia si `isRecording`. Empezar otra grabación borra audio previo no enviado. `toggleRecording`, `audioPermissionLauncher`, permiso `RECORD_AUDIO`; botón `Grabar o detener nota de voz`. Mensaje `.m4a`, `Grabando audio en curso...`, `Audio grabado listo para enviar`, `Toca el micrófono para dictar la falla`, `El recurso se libera al detener o salir`.
- No hay pausa, reproducción, edición, calidad selectable, transcripción ni grabación por llamada telefónica. No hay audio para recepción, solo para merma. `audioFilePath` se envía como ruta string; no hay multipart ni upload real.
- Micrófono denegado muestra mensaje; `PermissionSettingsDialog`. En emulador verifica que host tenga micrófono; puede ser necesario permitir acceso a audio de Android emulator. `RECORD_AUDIO` en manifest no evita runtime.
- Si `stop` de una grabación extremadamente corta lanza `IllegalStateException`, app muestra error; haz una nota de 2–3 segundos en demo.

### Limpieza de evidencia temporal

- Foto/audio locales pueden perderse al limpiar caché; no son durable. Room guarda referencia, no bytes.
- Si reporte no enviado, al salir se intenta borrar temporal propio; si ya `isSubmitted`, no se afirma que borrara archivos locales. Servidor recibe ruta pero no contenido.
- Producción debe acordar almacenamiento de objetos (S3/GCS/Firebase Storage/etc.), subida segura (multipart o URLs firmadas), permisos, retención, cifrado, política de borrado y copias server-side; validar MIME/tamaño y no confiar en `content://`.

---

## 7. Red y API: qué se envía, qué responde, qué pasa si falla

### Base URL

- Build property `API_BASE_URL`, inyectada como `BuildConfig.API_BASE_URL`.
- Default `http://10.0.2.2:3000/`.
- Barra final añadida si falta; `http` o `https` obligatorio.
- `10.0.2.2` es alias del PC host **desde emulador Android**, no `localhost` dentro del emulador.
- Teléfono físico: usar `http://<IPv4-del-PC>:3000/`, API `HOST=0.0.0.0`, misma red, firewall; no `10.0.2.2`. En producción `https://...`; release bloquea cleartext. `src/debug` permite HTTP local; `src/main` base prohíbe cleartext.
- Recompilar tras cambiar `API_BASE_URL`, porque es valor de BuildConfig.
- `API_BASE_URL` no es secreto de Firebase; es la URL del backend.
- Backend mock no necesita `npm install`, requiere Node.js 20+, escucha `PORT=3000`, `HOST=0.0.0.0`. API URL PC `http://localhost:3000`, emulador `http://10.0.2.2:3000/`. `GET /health`.
- Backend final puede sustituir mock manteniendo contrato; `API_BASE_URL` apunta a él. Hoy mock no es backend clínico real.

### Cómo se construye Retrofit

```kotlin
Retrofit.Builder()
    .baseUrl(BuildConfig.API_BASE_URL)
    .client(okHttpClient)
    .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
    .build()
```

`Json { ignoreUnknownKeys=true; explicitNulls=false; encodeDefaults=true }`, kotlinx.serialization. OkHttp timeouts connect/read/write 15 s. `@GET`, `@POST`, `@PATCH`, `@DELETE`; `@Body`, `@Path`. No se usa `@Multipart`. `@Serializable` DTOs. Los DTOs de respuesta tienen defaults donde el servidor puede omitir campos; `ignoreUnknownKeys` protege contra campos extra. No hay paginación, retries HTTP automáticos, interceptor de logging, offline interceptor, certificate pinning ni refresh token. Retry es explícito de pendientes.

### Auth interceptor

Código real simplificado:

```kotlin
class AuthInterceptor @Inject constructor(
    private val sessionStorage: SessionStore,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val token = sessionStorage.getToken()
        val request = if (token.isNullOrBlank()) chain.request()
        else chain.request().newBuilder()
            .header("Authorization", "Bearer $token")
            .build()
        return chain.proceed(request).also { response ->
            if (response.code == 401) sessionStorage.clearSession()
        }
    }
}
```

No se renueva token ni se reintenta request con nuevo token. Requests sin token se envían sin `Authorization`. `Content-Type: application/json` lo produce Retrofit para `@Body`. Backend exige Bearer en todo `/users`, `/lotes`, `/mermas`, `/contacto`, `/devices`; `/login`, `/register`, `/health` son públicos. El login no incluye `role`, `name` ni `branchName`; registro no incluye rol.

### `apiCall`: errores Android

- `Result.success` respuesta válida.
- `HttpException 400` → `La solicitud contiene datos inválidos.`
- `401` → `Tu sesión expiró. Inicia sesión nuevamente.`
- `403` → `No tienes permisos para realizar esta operación.`
- `404` → `El servicio solicitado todavía no está disponible.`
- `500..599` → `El servidor no está disponible. Inténtalo más tarde.`
- otros HTTP → `Error HTTP {code} al comunicarse con el servidor.`
- `IOException` → `No se pudo conectar. Se conservarán los datos locales.` No siempre hay datos locales (Contacto/Auth no); texto genérico.
- `Exception` restante → mensaje original del error.
- Backend responde `{ "error": "..." }`, pero `apiCall` no lo mapea normalmente; la UI suele recibir mensaje por código HTTP, no el JSON `error`. No asumir que se verá texto exacto servidor.

### Contrato REST real

| Método + ruta | Auth / rol | Body o parámetros | Respuesta principal |
| --- | --- | --- | --- |
| `GET /health` | público | — | `ok`, roles `admin`,`operador`. |
| `POST /login` | público | `email`, `password` | `200 {accessToken,user}`; `401`. |
| `POST /register` | público | `email`, `password` | `201 {accessToken,user}`; rol `operador`; `400/409`. |
| `GET /users/me` | Bearer | — | perfil público. |
| `GET /users` | Bearer + `admin` | — | lista sin secretos. |
| `POST /users` | Bearer + `admin` | `name`,`email`,`password`,`role` | `201`; rol `admin`/`operador`. |
| `GET /lotes` | Bearer | — | lotes ascendente por `expirationDate`. |
| `POST /lotes` | Bearer | `id?`, `productName`, `batchCode`, `expirationDate`, `quantity`, `branchName?`, `photoUri`, `latitude`, `longitude`, `isWithdrawn?` | `201` nuevo / `200` existente. `id`,`branchName`,`isWithdrawn` se pueden omitir en backend incluido; Android los envía. |
| `PATCH /lotes/{id}` | Bearer | `isWithdrawn: boolean` | lote actualizado; `404`. |
| `GET /mermas` | Bearer | — | admin todos; operador propios; `createdAt` desc. |
| `POST /mermas` | Bearer | `id?`, `batchId`, `batchLabel`, `reason`, `notes?`, `audioFilePath`, `photoUri`, `reviewStatus?`, `createdAt?` | `201` nuevo / `200` existente; `reviewStatus=PENDING`; `reportedBy` servidor. Android envía `PENDING`. |
| `PATCH /mermas/{id}` | Bearer + `admin` | `reviewStatus=APPROVED` o `REJECTED` | merma actualizada; `403/404`. |
| `POST /contacto` o `POST /contact` | Bearer | `subject`, `message` | `201 {id,status:RECEIVED}`. |
| `POST /devices` | Bearer | `token`, `platform="ANDROID"`, `deviceName` | registra/renueva token; `platform` default `ANDROID`. |
| `DELETE /devices/{token}` | Bearer + dueño | token URL-encoded | `200`; `404`. |
| ruta no encontrada | según guardia | — | `404`. |

**Validaciones backend incluido**

- Lote `expirationDate` regex + `Date.parse(...T00:00:00Z)`, no se valida que no sea pasado; `quantity` integer > 0; `productName`,`batchCode`,`photoUri` no vacíos; `latitude/longitude` type number. `expirationDate` `YYYY-MM-DD`.
- Merma `batchId`,`batchLabel`,`reason`,`audioFilePath`,`photoUri` no vacíos; no se verifica que `batchId` corresponda a un lote, ni que lote esté caducado/próximo, ni audio/foto real existan. No se valida `reviewStatus` al crear; PATCH sí exige `APPROVED`/`REJECTED`.
- Contacto backend solo exige `subject/message` no vacíos; longitudes mínimas están en Android.
- `requireText`, JSON inválido `400`, body > 1 MB `413`, error interno `500`. Content type irrelevante para backend que lee stream JSON; Retrofit usa JSON.
- CORS incluido en mock para desarrollo; no confundir con autorización JWT.

### Sesión, contraseñas y seguridad

- Password storage nuevo: `scryptSync(password, randomSalt16Hex, derivedLength=64).toString("hex")`, salt aleatorio 16 bytes; comparación `timingSafeEqual`. `password`,`passwordHash`,`passwordSalt` no salen en `publicUser`. La verificación contiene compatibilidad legada con `user.password` en texto para DB antigua; **no se recomienda**. No hay cifrado reversible.
- JWT **HS256**, header `alg=HS256`, payload `sub`, `role`, `iat`, `exp`, `exp = iat + 8h`; firma HMAC-SHA256 base64url; `timingSafeEqual`. No incluye email en JWT. Secreto `jwtSecret` por store; `JWT_SECRET` o aleatorio al crear seed; producción obligatoria. No hay `iss`,`aud`,`jti`, revocación, rotación ni refresh. `removePasswordFields`.
- `scrypt` no es bcrypt/Argon2; no hay rate limit. Producción requiere controles.
- SessionStore usa SharedPreferences app-private, no EncryptedSharedPreferences; no debe decirse “token cifrado en disco”. Android backup `allowBackup=false`.
- Servidor verifica token y busca `sub`; rol se toma del servidor `user`, no se confía en rol enviado por cliente. `role` dentro JWT no reemplaza relectura de usuario; verificar `authenticatedUser`. Reglas en servidor `user.role==="admin"`. Legado `user`, si aparece, no es admin; Android `UserRole.fromApi` lo interpreta como operador por defecto.
- No hay `mustChangePassword` flow. `mustChangePassword=true` alta admin no obliga cambio.
- `GET /users/me` no devuelve `mustChangePassword` por `removePasswordFields`? Sí, si existe en objeto, `removePasswordFields` conserva campos no secretos, incluido `mustChangePassword`; Android no lo consume. Evita afirmar que no se devuelve.
- HTTPS producción, secretos fuera del repo, mínimo privilegio, rate limit, CSRF no relevante para Bearer, auditoría, backups y controles clínicos son **no implementados**.

---

## 8. Room, modo offline y sincronización honesta

### Dos procesos con outbox; otros no

**Room `batches`.**

```text
id PK
productName
batchCode
expirationDate
quantity
branchName
photoUri?
latitude?
longitude?
isWithdrawn
syncStatus PENDING|SYNCED
updatedAt
```

**Room `shrinkage_reports`.**

```text
id PK
batchId
batchLabel
reason
notes
audioFilePath
photoUri
reviewStatus PENDING|APPROVED|REJECTED
syncStatus PENDING|SYNCED
createdAt
```

- `Room` DB AppDatabase + DAO + Entity; `allowBackup=false`. No se modela tabla `contacto`, `users`, `devices`, `sessions` Room. Session FCM/auth vive SharedPreferences. No hay cola Contacto/Staff. `Contact` no funciona offline.
- `BatchDao` `upsert` `REPLACE`, `observeActiveBatches`, `getPendingBatches`, `markWithdrawn`, `markSynced`.
- `ShrinkageDao` análogo; `getPendingReports`; `markReviewed`; `upsert`. No hay `syncStatus=SYNCED` sin confirmación server.
- **Local-first para `receiveBatch`, `submitReport`, retiro, revisión.** Entrada local se persiste antes de API; UUID estable.
- `receiveBatch`: remoto éxito `SYNCED`; remoto fallo `PENDING` local y resultado local; `refreshInventory` reintenta `getPendingBatches`.
  - Pendiente no retirado `POST /lotes`.
  - Pendiente `isWithdrawn` `PATCH /lotes/{id}`.
  - Retry `POST /lotes` id estable. Backend incluido hace upsert por id. Producción debe definir idempotencia y conflictos.
- `submitReport`: remoto éxito `SYNCED`; remoto fallo `PENDING`; `refreshReports` reintenta. Nuevo `POST /mermas`, id estable; backend hace upsert, no emite push si `index>=0`.
- `refresh` obtiene remoto, construye `merged`, **preserva objeto `stillPending[id]`** y no sobrescribe pendientes; pendientes que no haya remoto porque retry falló siguen en Room porque `upsertAll` no borra. No hay `clear()` que elimine pendientes. `PENDING` no se confunde con `PENDING` `reviewStatus` de merma; son campos independientes.
- `refreshInventory()` devuelve fallo si remoto falla o pendientes no se sincronizan; con cache UI puede seguir mostrando datos y `isOffline=true`. Si `syncPendingReports` falla pero remote `getReports` funciona, pueden mezclarse resultados; no hay transacción global.
- Si API no está disponible:
  - sesiones existentes siguen; no se permite login/register si no se puede validar servidor;
  - `receiveBatch` y `submitReport` conservan local, pero evidencia local puede desaparecer aunque referencia siga en Room;
  - retiro y revisión quedan pendientes; no hay cola de contacto ni personal;
  - `isOffline`, `OfflineBanner`, error + reintentar.
- Reintento manual: volver a dashboard / `loadInventory`; revisión `loadReports`. No hay WorkManager, conectividad listener, backoff exponencial, retry automático periódico, `ConflictResolver`, sincronización de archivos. Un restart con Room conserva pendientes; `cacheDir` no se garantiza; SharedPreferences session sí suele persistir, salvo app data clear/uninstall. Mock API `npm run reset` resetea servidor, no Room local.
- Reglas de conflicto son simples. Local pendiente tiene precedencia en merge; no hay CRDT ni version vector; admin reviews concurrentes no tienen protección. Producción necesita versionado y reglas explícitas.

---

## 9. FCM: cómo nace una notificación, cómo llega y qué abre

### Piezas

1. **Firebase Console + `app/google-services.json`.** El plugin Google Services se aplica si el archivo existe. `google-services.json` configura app/cliente; **no es la cuenta de servicio**. Se mantiene fuera de repo en la configuración real. La app sin archivo puede compilar; Firebase no inicializa / push no llega. `FirebaseApp.getApps(context)` permite diagnosticar.
2. **Backend `mock-api/.env`.** `FIREBASE_SERVICE_ACCOUNT_PATH` apunta a JSON fuera repo **o** `FIREBASE_SERVICE_ACCOUNT` contiene JSON inline. `FIREBASE_PROJECT_ID` es fallback. `.env` es cargado al iniciar; no se imprimen valores. `JWT_SECRET`, `DATA_FILE`, `PORT`, `HOST`, `FIREBASE_SERVICE_ACCOUNT`, `FIREBASE_SERVICE_ACCOUNT_PATH`.
3. **Cuenta de servicio.** JSON con `project_id`, `client_email`, `private_key`, permisos Firebase Messaging; **no es `google-services.json`**. No copiar su contenido al repo ni incluirlo en respuestas. Sin cuenta, `sendPushToUsers` devuelve `skipped`; los procesos siguen. Con cuenta pero sin dispositivos registrados, `skipped`.
4. **Registro del dispositivo.** Android obtiene `FirebaseMessaging.getInstance().token`. `FarmaStockMessagingService.onNewToken(token)` lanza `registerDeviceToken(token)`. Login/session restore llama `registerDeviceToken()`. Token se guarda local `fcm_device_token`. `RegisterDeviceTokenUseCase` elige `tokenOverride`, token guardado, o `tokenProvider.currentToken()`; token vacío no sirve; si no hay token Firebase, result failure; si no hay JWT, guarda token local y no llama API.
   - `POST /devices`, Bearer, `{token, platform:"ANDROID", deviceName:Build.MODEL}`.
   - Backend `devices[]`, `id`, `userId`, `token`, `platform`, `deviceName`, `createdAt`. Si token ya existe, se conserva `id`, actualiza dueño y `createdAt`, `userId`, etc.; un token no se asigna a dos usuarios.
   - `POST_NOTIFICATIONS` en Android 13+ es permiso OS separado; botón `Activar notificaciones`. Permiso denegado no impide registro token pero impide mostrar notificación. `PermissionSettingsDialog`.
5. **Canal.** `FarmaStockMessagingService.onCreate` crea `NotificationChannel(id="fefo_alerts", name="Alertas FEFO", importance=IMPORTANCE_HIGH)`, descripción `Caducidades, retiros preventivos y revisión de mermas`. Server payload `android.notification.channel_id="fefo_alerts"`.
6. **Envío backend.** `notify(store,userIds,payload)` llama `sendPushToUsers(store,userIds,payload)` **sin esperar**; `.catch(() => {})`. No afecta respuesta ni proceso si push falla; no hay reporte de error al usuario ni retry de push. `sendPushToUsers` filtra tokens por `userId`, dedupe, omite vacíos.
   - OAuth2 JWT `RS256` con `iss=client_email`, scope `https://www.googleapis.com/auth/firebase.messaging`, aud `https://oauth2.googleapis.com/token`, `iat`, `exp=iat+3600`. `POST https://oauth2.googleapis.com/token`, grant `urn:ietf:params:oauth:grant-type:jwt-bearer`. Token cacheado hasta 60 s antes de expirar.
   - `POST https://fcm.googleapis.com/v1/projects/{project_id}/messages:send`.
   - `Authorization: Bearer <OAuth access token>`, `Content-Type: application/json`.
   - `message.token`, `message.notification.title/body`, `message.data` valores convertidos a string, `message.android.priority="high"`, `message.android.notification.channel_id="fefo_alerts"`. No hay `topic`, `condition`, `image`, `sound`, `click_action`, TTL, collapse key, schedule.
   - Envío individual por token, secuencial. `UNREGISTERED` o HTTP 404 remueve token. Otros errores no rompen negocio ni se reintentan.
7. **Recepción Android.** `FarmaStockMessagingService.onMessageReceived`.
   - `title = notification.title ?: data["title"] ?: "Alerta FarmaStock"`.
   - `body = notification.body ?: data["body"] ?: "Revisa la prioridad de salida de tus lotes."`.
   - `NotificationCompat.Builder(CHANNEL_ID)`, `setSmallIcon(R.mipmap.ic_launcher)`, `setContentTitle`, `setContentText`, `BigTextStyle`, `PRIORITY_HIGH`, `setAutoCancel(true)`, `setContentIntent`.
   - Notification id = `messageId.hashCode()` o timestamp; `PendingIntent` requestCode igual id; `FLAG_UPDATE_CURRENT or FLAG_IMMUTABLE`.
   - Dependiendo estado app, FCM puede mostrar notificación por sistema o invocar `onMessageReceived`; app implementa ambos payload `notification` y fallback `data`, canal correcto, acción `PendingIntent`. No se afirma misma renderización en todos foreground/background/foreground-service; la verificación local fue en `Pixel_9`.
8. **Deep links.** `Intent(Intent.ACTION_VIEW, Uri.parse(deepLink), this, MainActivity::class.java)`, scheme `farmastock`, `MainActivity` `singleTop`, intent-filter `DEFAULT` + `BROWSABLE`. `onCreate` + `onNewIntent`.
   - `route=dashboard` → `farmastock://dashboard`.
   - `route=shrinkage-review` → `farmastock://mermas/revision`.
   - `route=contact` → `farmastock://contacto`.
   - `route=staff` → `farmastock://admin/staff`.
   - `route=shrinkage` + `batchId` → `farmastock://shrinkage/{batchId}`.
   - `batchId` presente sin route conocida → `farmastock://shrinkage/{batchId}`.
   - fallback `farmastock://dashboard`.
   - `farmastock://dashboard` `replaceAll(role.dashboardRoute() ?: login)`.
   - `farmastock://mermas/revision`, `farmastock://admin/staff`, `farmastock://shrinkage/{id}`, `farmastock://contacto` usan `handleDeepLink`.
   - `AppNavigation` verifica sesión y admin; no-admin o sin sesión no permanece en admin. No hay garantía de replay pendiente tras login; eventos enviados son para usuarios registrados.
9. **Baja.** `UnregisterDeviceTokenUseCase`. Si no token, success. Si hay token + JWT, `DELETE /devices/{token}`. `URL-encoded` por Retrofit `@Path`; backend `decodeURIComponent`. Local `fcm_device_token` se remueve incluso si API falla. Si no JWT, solo limpia local. `Logout` `unregisterDeviceToken()` antes `logoutUseCase()`. Logout también puede ser disparado por session null y llama unregister, pero el flujo principal es dashboard `Cerrar sesión`. Backend delete valida `token.userId == user.id`, responde `404` si no es dueño. Cerrar sesión no borra la app Firebase token ni los `PendingIntent` ya mostrados; sí intenta desasociar token servidor.

### Eventos que sí emiten push (no inventar más)

| Evento | Disparador | Destinatario | `data.route` |
| --- | --- | --- | --- |
| Lote nuevo próximo/caducado | `POST /lotes` nuevo (`index < 0`), `daysRemaining <= 30` incluido negativo; cálculo `Math.ceil((expiresAt-Date.now())/86400000)`. `expiresAt` interpreta fecha como `T00:00:00Z`. Título `Lote caducado recibido` si `daysRemaining<0`, si no `Lote próximo a vencer`. Cuerpo `Producto (Lote) vence en N días.`. | todos los `admin`. | `dashboard`. |
| Merma nueva | `POST /mermas` nuevo (`index<0`). Título `Nueva merma pendiente`. Cuerpo `batchLabel: reason`. | todos los `admin`. | `shrinkage-review`. |
| Merma revisada | `PATCH /mermas/{id}` admin, `APPROVED`/`REJECTED`. Título `Merma aprobada` / `Merma rechazada`. Cuerpo `batchLabel: reason`. | `reportedBy`. | `dashboard`. |

**No hay** push por lote verde recibido, lote retirado, contacto, personal, edición, lote ya existente que cruce 30 días, scanner periódico de lotes por vencer, recordatorio diario, push por merma reintentada, FCM topic, FCM silencioso, iOS/web. `POST /lotes` nuevo con caducidad >30 no emite. La pantalla `GREEN` se calcula localmente, pero no implica push.

**Evidencia verificada en proyecto**

- AVD `Pixel_9`, app `Pixel_9`.
- Firebase project `farmastock-95a18` (no incluir credenciales).
- `app/google-services.json` + cuenta de servicio fuera repo.
- token FCM registrado `POST /devices`.
- notificación real en `fefo_alerts`.
- toque abre dashboard; `farmastock://dashboard`.
- logout `DELETE /devices/{token}`; re-login re-register.
- Capturas reales: `docs/unidad-4/evidencias/01_login.png`, `02_dashboard.png`, `03_contacto.png`, `04_notificacion_push.png`, `05_deep_link_dashboard.png`.
- Verificación de push en emulador no equivale a validación en teléfono físico ni a disponibilidad sin red; no afirmarlo.

---

## 10. Autenticación, roles y contacto: responder con precisión

### Roles

```text
Público registro            → operador
Admin crea POST /users      → operador | admin
Login admin                 → admin → admin/dashboard
Login operador              → operador → operador/dashboard
Usuario no admin intenta    → 403 servidor + redirige UI
Pantalla oculta             → no es seguridad; server checks
```

**Operador puede**

- Dashboard FEFO; recepción; confirmar retiro; merma; ver mermas propias; contacto; registro/login; FCM; offline cache propias sesiones? Room es app-local, no hay aislamiento por usuario. Ver abajo.

**Admin puede**

- Dashboard; revisar mermas todas; aprobar/rechazar; crear personal; contacto; FCM. No se muestran acciones de recepción/retiro/merma en dashboard, pero no se debe inferir restricción API por rol en `POST /lotes`, `PATCH /lotes`, `POST /mermas`: backend incluido no exige admin para esos endpoints. La restricción de estos procesos es de UI para admin, no una garantía server-side admin-only. P-01/P-02 son procesos de operador según requerimientos; producción debe aplicar política de rol explícita servidor si se desea.
- `GET /users`, `POST /users`, `PATCH /mermas`, staff admin checks sí son server-side.

**Datos locales y cambio de usuario**

Room/SharedPreferences son app-local, no namespaced por `userId`. Un mismo teléfono puede contener cache/pending del usuario anterior. No hay purgado automático de Room en logout, ni aislamiento por cuenta, ni sincronización con token anterior. `POST` retry con JWT actual intenta enviar pendientes pendientes antes creados por otro usuario. Para producción, scope por usuario y definir logout/clear + pending ownership. En demo, usa emulador restablecido.

**Contacto**

Contacto requiere sesión; no hay contacto público anónimo; mensajes server-side `userId`. No hay archivo adjunto, conversación, prioridad, asignación, respuesta ni notificación FCM por contacto. `POST /contacto` + `POST /contact`. Canales directos `Correo`, `Llamar`, `WA`.

### 19 historias y cobertura

No repetir aquí lista completa; está en `01_INGENIERIA_DE_REQUERIMIENTOS.md`. En defensa di: **19 historias `HU-01`…`HU-19`, 2 roles, 3 procesos; Must/Should/Could/Won't; trazabilidad historia→requisito→pantalla→API→prueba; screens `W-01`…`W-09`; reglas `RN-01`…`RN-15`.** Lo implementado corresponde al MVP; lo pendiente no se presenta como funcional.

---

## 11. Cómo probar: comandos, resultados y checklist

### Requisitos locales

- Windows PowerShell.
- Android Studio, JDK/JBR. En este equipo `JAVA_HOME=C:\Users\Gigan\AppData\Local\Programs\Android Studio\jbr`.
- Android SDK + emulator `Pixel_9`, app id `com.example.appcrud`, `MainActivity`.
- Node.js 20+ para mock API.
- Firebase `app/google-services.json` + backend account solo para push real.
- No ejecutar `npm run reset` sobre datos reales; restaura demo y sobrescribe DB. Detén API antes de reset si el proceso mantiene store en memoria.
- No ejecutar `adb shell pm clear`, borrar app data, reinstalar, `git reset`, ni otras operaciones destructivas sin confirmación. En emulador dedicado sí pueden usarse para limpiar demo.

**Raíz proyecto**

```powershell
cd "C:\Users\Gigan\OneDrive\Documentos\proyecto Ali\IT-INVENTORY"
$env:JAVA_HOME = "C:\Users\Gigan\AppData\Local\Programs\Android Studio\jbr"
```

### 11.1 Pruebas automáticas verificadas

```powershell
.\gradlew testDebugUnitTest
.\gradlew assembleDebug
.\gradlew lintDebug

# Combinado
.\gradlew testDebugUnitTest assembleDebug lintDebug
```

**Resultado verificado en esta base:**

- Android `testDebugUnitTest`: **22 pruebas, 0 fallos, 0 errores, 0 omitidas**, 8 suites.
- `assembleDebug`: **BUILD SUCCESSFUL**.
- `lintDebug`: **BUILD SUCCESSFUL**, 0 errores.
- APK `app/build/outputs/apk/debug/app-debug.apk`.
- API `npm test`: **9 pruebas, 0 fallos**.
- Re-ejecución reciente de pruebas/lint/build registrada; no se modifica código funcional para crear esta guía.

**Suites Android**

1. `AudioRepositoryImplTest` — `.m4a`, start/stop/release, cancel, fallos, limpieza.
2. `CameraRepositoryImplTest` — JPG seguro, borrar temporal, huérfanos.
3. `LocationRepositoryImplTest` — permisos.
4. `BatchReceptionViewModelTest` — fecha ISO `YYYY-MM-DD`, formato esperado por API.
5. `FefoDashboardViewModelTest` — cache + semáforo offline, admin, error + retry.
6. `ReceiveBatchUseCaseTest` — validación, evidencia/GPS, fecha, foto.
7. `SubmitShrinkageReportUseCaseTest` — audio/foto obligatorios, reporte pendiente, evidencia conservada.
8. `CreateStaffMemberUseCaseTest` — validación, rol/datos, operador sin seeds.

**Pruebas API verificadas**

- health/login roles admin/operador.
- inventario ordenado + token.
- recepción + retiro idempotentes.
- merma admin + reportes propios + revisión.
- hash + JWT alterado + contraseña no expuesta.
- contacto + dispositivos.
- registro operador + `users/me`.
- admin staff + roles no autoescalados.
- JWT expirado + push omitido sin cuenta.
- contrato `docs/farmastock-openapi.yaml`.

### 11.2 Iniciar API y emulador

**API**

```powershell
cd "C:\Users\Gigan\OneDrive\Documentos\proyecto Ali\IT-INVENTORY\mock-api"
npm test

# opcional restaurar datos demo, con API detenida
npm run reset

npm start
# API: http://localhost:3000
# salud: Invoke-RestMethod http://localhost:3000/health
```

`npm run dev` existe con recarga automática. `npm test` no requiere `npm install`. `mock-api/.env` es opcional; sin Firebase account push se omite. `.env.example` documenta variables; no subir `.env`, DB ni secretos.

**Cuentas demo** (para `npm run reset`, API local; no son cuentas producción)

| Rol | Correo | Contraseña |
| --- | --- | --- |
| Gerente / `admin` | `gerente@farmastock.local` | `Admin123*` |
| Operador / `operador` | `operador@farmastock.local` | `Operador123*` |

**Datos semilla** tras `npm run reset`

- `Paracetamol 500 mg`, `LOT-VIGENTE-001`, `batch-green`, +120 días, 40, `Sucursal Centro`, verde.
- `Insulina NPH 100 UI/ml`, `LOT-RIESGO-002`, `batch-amber`, +12 días, 18, ámbar.
- `Suero oral 500 ml`, `LOT-CADUCADO-003`, `batch-red`, -3 días, 7, rojo.
- Merma `shrinkage-pending` `PENDING`, `Empaque dañado`, `Suero oral 500 ml · LOT-CADUCADO-003`, `reportedBy=user-operator`.
- Merma `shrinkage-approved` `APPROVED`, `Cadena de frío`, `Insulina NPH · LOT-RIESGO-002`.
- `contacto=[]`, `devices=[]` tras reset.
- `user-admin`, `user-operator`; nombres Gerente de Compras / Operador de Almacén.

**App + emulador**

```powershell
cd "C:\Users\Gigan\OneDrive\Documentos\proyecto Ali\IT-INVENTORY"
$env:JAVA_HOME = "C:\Users\Gigan\AppData\Local\Programs\Android Studio\jbr"

.\gradlew -PAPI_BASE_URL="http://10.0.2.2:3000/" installDebug
adb shell am start -n com.example.appcrud/.MainActivity
```

Si `Pixel_9` ya está iniciado y app instalada, basta `.\gradlew installDebug`. Si API URL estaba distinta, recompilar con `-PAPI_BASE_URL`. No se requiere `adb reverse` para `10.0.2.2` en emulador. API `HOST=0.0.0.0`. API `PORT=3000` libre.

**Teléfono físico**, sustituir por `http://192.168.1.50:3000/` usando IP real del PC, misma red y firewall; no usar `10.0.2.2`. `release` requiere HTTPS.

### 11.3 Checklist manual mínimo

**Sesión y roles**

- [ ] `GET /health`.
- [ ] Login admin `Gerente`, routes `admin/dashboard`, iconos `Revisar mermas`, `Administración de personal`, `Activar notificaciones`, `Contáctame`, `Cerrar sesión`, no `Recibir Lote`.
- [ ] Logout; login operador `Operador`, `Recibir Lote`, no admin icons; login correo/contraseña incorrectos `401`.
- [ ] Registrar operador correo nuevo + contraseña + confirmación; rol operador; duplicate `409`; contraseña <6 rechazada; confirmación distinta rechazada.
- [ ] Operador no puede `admin/staff`, `mermas/revision`, ni `POST /users`, `PATCH /mermas`; servidor responde `403`.
- [ ] Login persistente cerrar/reabrir app; token inválido/401 regresa login. `npm run reset` invalida token si `jwtSecret` se recrea; si `JWT_SECRET` fijo, investigar.

**FEFO y recepción**

- [ ] Verde +12/+120, ámbar +12, rojo -3, `0`, `30`, `31`, negativo; `daysRemaining`; orden por `expirationDate`.
- [ ] `Confirmar Retiro` en ámbar/rojo no verde; lote desaparece; `PATCH isWithdrawn=true`.
- [ ] Recepción vacío, cantidad 0/negativa/no numérica, fecha inválida, foto cancelada, GPS denegada; ninguna debe `POST`.
- [ ] Recepción válida `Producto`, `LOT-DEMO`, fecha `YYYY-MM-DD`, `quantity=1`, foto, GPS; `POST /lotes`; `branchName=Sucursal Centro`; `PENDING→SYNCED`.
- [ ] Foto puede volver a tomar; GPS puede volver a sellar; mapa si hay app; no OCR; no GPS en merma.
- [ ] Offline recepción + retiro; local `PENDING`; `isOffline`; restart API; `loadInventory`; `SYNCED`; no duplicado id; no perder pendientes al remote refresh. Verificar evidencia local si quieres backend real.

**Merma**

- [ ] Entrar `Merma` desde no verde; lote verde solo no muestra acceso pero ruta directa no se debe usar en demo.
- [ ] `Cadena de frío`, `Empaque dañado`, observación opcional; grabar 2–3 s; stop; volver a grabar; `.m4a`; foto; enviar.
- [ ] Faltar audio/foto/motivo/lote bloquea; `isSubmitting`; no enviar grabando; operador ve propia; admin ve todas; `createdAt` desc.
- [ ] Admin `Aprobar`, `Rechazar`; `PENDING→APPROVED/REJECTED`; acciones solo `PENDING`; push a operador si token + Firebase. Retry no duplica `id`.
- [ ] Offline `PENDING`; restaurar API + `loadReports`; no confundir `syncStatus` con `reviewStatus`.

**Personal**

- [ ] Admin abre `Administración de personal`; nombre, correo, rol, contraseña temporal + confirmación.
- [ ] Crear operador; login con credenciales; crear admin si disposible; invalido/duplicado; contraseña <6; rol no válido servidor; no autoescalar.
- [ ] Secretos no aparecen en respuesta; entregar contraseña temporal por canal seguro; app no fuerza cambio. `mustChangePassword` no se usa.
- [ ] No hay borrar/editar personal; limpiar cuenta de prueba con `npm run reset` en API mock detenida + limpiar app si es necesario.

**Contacto**

- [ ] Asunto <3, mensaje <10 rechazados; válido `POST /contacto`; `201 RECEIVED`; server `userId`.
- [ ] Contacto offline falla sin cola; no confundir con directo.
- [ ] `Correo`, `Llamar`, `WA`; `soporte@farmastock.mx`; `+529611234567`; asunto/mensaje pasados donde la acción lo permite.
- [ ] Sin app externa no hay error visible; no se afirma entrega real de correo/WhatsApp/llamada.

**FCM**

- [ ] `app/google-services.json`, `FIREBASE_SERVICE_ACCOUNT_PATH`, `FIREBASE_SERVICE_ACCOUNT`, `FIREBASE_PROJECT_ID`, `JWT_SECRET`.
- [ ] Android 13+ `POST_NOTIFICATIONS`; sistema no bloqueó canal; `fefo_alerts` `IMPORTANCE_HIGH`.
- [ ] Tras login `POST /devices`, `platform=ANDROID`, `deviceName`.
- [ ] Disparar lote `daysRemaining <=30`; ver `Lote próximo...` / `Lote caducado...`; `route=dashboard`.
- [ ] Disparar merma; admin `Nueva merma pendiente`; `route=shrinkage-review`.
- [ ] Admin aprobar/rechazar; operador recibe; `route=dashboard`.
- [ ] Toque `farmastock://dashboard`; rol correcto; logout `DELETE /devices/{token}`; re-login `POST /devices`.
- [ ] Sin Firebase push omitido; negocio sigue. Tokens `UNREGISTERED`/404 removidos. No afirmar scheduler.
- [ ] Capturas: `docs/unidad-4/evidencias/04_notificacion_push.png`, `05_deep_link_dashboard.png`.

**Calidad final**

```powershell
git status --short
.\gradlew testDebugUnitTest assembleDebug lintDebug
```

```powershell
cd mock-api
npm test
```

No hay pruebas instrumentadas (`app/src/androidTest` no contiene suite funcional) ni prueba automatizada FCM en CI. Los tests unitarios no prueban todos los Composables ni hardware físico; hay verificación FCM/hardware-adjacent en emulador pero hardware real + FCM teléfono físico pendiente. No inventar cobertura porcentual. Lint resultado HTML `app/build/reports/lint-results-debug.html`. PDF regenerar, si se incorpora esta guía a ese paquete, `python scripts/generate_unit4_pdf.py`; salida exacta `2026.AD.U3.RD.Proyecto Movil.253457.pdf`.

---

## 12. Guion realista de exposición de 10–12 minutos

**Preparación previa**

- `npm run reset` con API mock detenida; `npm start`.
- Emulador `Pixel_9`, app reinstalada o data limpia en emulador dedicado.
- Build `.\gradlew -PAPI_BASE_URL="http://10.0.2.2:3000/" installDebug`.
- Confirmar admin + operador + 3 lotes; GPS; cámara; micrófono; `POST_NOTIFICATIONS`.
- Firebase service account + `google-services.json` si se demuestra push.
- Tener `docs/unidad-4/01_INGENIERIA_DE_REQUERIMIENTOS.md`, `03_ARQUITECTURA_Y_CONTRATOS.md`, `05_SEGUIMIENTO_Y_EVIDENCIAS.md`, PDF final, capturas.
- No mostrar `.env`, `google-services.json`, service account, `JWT_SECRET`, tokens FCM, JWT, contraseñas reales. Contraseñas demo okay.
- Limpiar pantalla de login; no mostrar datos sensibles.

### Script minuto a minuto

| Tiempo | Qué decir | Qué hacer | Qué verificar |
| --- | --- | --- | --- |
| **0:00–1:00 Contexto** | “FarmaStock controla lotes perecederos por FEFO. El problema es vencer productos o sacar primero los equivocados. Hay dos roles, tres procesos, no ventas clínicas.” | Abrir app/login + slide pitch. | No prometer producción. |
| **1:00–2:00 Login / roles** | “JWT Bearer, scrypt, `admin` vs `operador`; reglas server-side. Admin = gerente; operador = recepción/merma; registro público crea operador.” | Login operador `operador@farmastock.local / Operador123*`. Mostrar dashboard; `Gerente` no. | `Operador`, cloud/offline, `Por vencer`, `Caducados`, `Inventario FEFO`. |
| **2:00–3:30 P-01 recepción** | “Recepción local-first; UUID; validación; FEFO no se calcula de recepción; producto/lote/cantidad/fecha/foto/GPS; fecha no OCR.” | `Recibir Lote`. Producto `Demo FarmaStock`, lote `LOT-DEMO-001`, fecha dentro de 15 días, cantidad 1. Foto + GPS. `Guardar Lote Auditado`. | `PENDING→SYNCED`, vuelve dashboard; aparece `Vence en N días`; no duplica. |
| **3:30–4:30 FEFO** | “Verde >30, ámbar 0–30, rojo <0; `expirationDate` asc; contadores; retiro completo.” | Mostrar seeded verde/ámbar/rojo; orden; `Confirmar Retiro` sobre `LOT-RIESGO-002` o `LOT-CADUCADO-003`, preferiblemente lote demo. | `Caducado`, `Vence en`, `Vigente`; `Confirmar Retiro`; lote sale; PATCH. |
| **4:30–5:45 P-02 merma** | “Merma local-first; motivo; audio `.m4a`; foto; observación; `PENDING`.” | `Merma` sobre `LOT-CADUCADO-003`. `Empaque dañado`. Grabar “Empaque abierto, revisión de merma demo.” 2–3 s; stop; foto; nota; `Enviar Reporte de Merma`. | `POST /mermas`; admin push si configurado; local `PENDING` si no server. |
| **5:45–6:30 FCM** | “Server → Firebase HTTP v1 → FCM → `FarmaStockMessagingService`; canal `fefo_alerts`; `route`; no push si no cuenta/tokens.” | Abrir `Activar notificaciones`. Si push llegó, mostrar `Nueva merma pendiente`; tocar. | `farmastock://mermas/revision`; admin-only pero estamos operador. **Corrección:** este evento `Nueva merma pendiente` va a admin. Si operador no recibe, correcto. Para demo abrir login admin antes de tocar, o esperar evento aprobado a operador. |
| **6:30–8:00 Admin + P-02 revisión** | “Admin ve todos, no escalación; `PENDING`, `APPROVED`, `REJECTED`; push resultado al `reportedBy`.” | Logout; login `gerente@farmastock.local / Admin123*`. `Revisar mermas`. Buscar merma `LOT-CADUCADO-003`; `Aprobar`. | `Aprobada`; operador recibe `Merma aprobada` si registrado; `PATCH`. |
| **8:00–9:00 P-03 personal** | “Solo admin; server checks; scrypt; roles; no autoescalación; no hay edición/baja; `mustChangePassword` no forzado.” | `Administración de personal`. Nombre `Demo Operador`, correo `demo.operador.<...>@farmastock.local`, `Operador`, contraseña temporal segura + confirmación; `Crear cuenta`. | `Crear cuenta`; no secret echo; duplicate check. No mostrar contraseña real. |
| **9:00–9:45 Contacto** | “Contacto autenticado + canales directos; no offline; no ticket tracking; campos.” | Logout/login operador. `Contáctame`. Asunto `Consulta FarmaStock`; mensaje `Prueba de contacto desde exposición.`. `Enviar a Soporte`. Mostrar `Correo`, `Llamar`, `WA`. | `Tu solicitud fue enviada a soporte.`; `201 RECEIVED`. No abrir apps externas si no hace falta. |
| **9:45–10:45 Arquitectura + pruebas** | “Clean por feature; MVVM; Hilt; StateFlow; Retrofit; kotlinx; Room outbox; `apiCall`; `AuthInterceptor`; local evidence no server upload.” | Mostrar `FefoDashboardViewModel`, `FefoPolicy`, `AuthInterceptor`, `FarmaStockMessagingService`, `mock-api/src/push.js`. | `22`, `9`, lint, `assembleDebug`. |
| **10:45–12:00 Límites + preguntas** | “Mock API JSON no producción; HTTPS no desplegado; evidencia no durable; no OCR; no periodic FEFO push; no physical test; known limits.” | Mostrar checklist `05`, known gaps. Responder Q&A. | Honestidad, no overclaim. |

### Si el push no llega en vivo

No improvises. Di: “El proceso de negocio no depende de push. En esta prueba no hay cuenta, no hay token, permiso OS bloqueado o evento no emitido; estas son exactamente las condiciones que hace `sendPushToUsers`.” Muestra evidencia `04/05`. No reintentes en loop. No uses login/password captcha.

### Flujo FCM específico corregido

- `Nueva merma pendiente`, `Lote próximo...`, `Lote caducado...`, `Merma aprobada`, `Merma rechazada` son eventos implementados.
- `Merma aprobada/rechazada` se envía a operador que reportó.
- `Nueva merma pendiente` se envía a admins.
- `route=shrinkage-review` siempre es admin; si demostramos esa notificación, inicia como admin antes de tocar.
- `farmastock://dashboard` resuelve rol.

---

## 13. Preguntas probables del profesor

### A. Producto, requerimientos y procesos

1. **¿Qué problema resuelve FarmaStock?** Control FEFO de lotes perecederos, alertas, evidencia de recepción, merma con evidencia y revisión, personal/roles. No vende ni dispensa; no sustituye regulación clínica.
2. **¿Quiénes son los usuarios?** Gerente `admin`, operador `operador`; soporte/proveedor aparece como canal contacto pero no rol autenticado; público registro crea operador.
3. **¿Cuáles son los tres procesos MVP?** P-01 inventario FEFO + retiro, P-02 merma + revisión, P-03 personal + roles.
4. **¿Qué pantallas obligatorias hay?** Login, Registro, Contacto, Dashboard FEFO, Recepción de Lote, Reportar Merma, Aprobación de Mermas y Administración de personal; navegación por rol.
5. **¿Cuántas historias?** 19 `HU-01`…`HU-19`; roles, procesos, criterios, MoSCoW, trazabilidad. No digas “20”.
6. **¿Qué historias no son Must?** Consultar `01`; no listar aspiracionales como implementadas. Won’t incluye evidencia durable y funciones fuera MVP.
7. **¿Qué es FEFO y cómo difiere FIFO?** FIFO sale primero lo recibido; FEFO sale primero lo que vence antes. En FarmaStock orden `expirationDate`, no `createdAt`, y no verifica compatibilidad.
8. **¿Cómo se calcula estado?** `ChronoUnit.DAYS.between(today, expiration)`. RED `<0`; AMBER `0..30`; GREEN `>30`. `isWithdrawn` excluye. Fecha hoy `LocalDate.now`.
9. **¿Verde, ámbar, rojo qué implica?** Verde no acción; ámbar vence en 30 días o menos incluido hoy; rojo vencido. No significa stock suficiente ni producto seguro.
10. **¿Qué hace Confirmar Retiro?** `PATCH isWithdrawn=true`; remueve lote activo; no reduce `quantity`; no separa producto vencido; no registra motivo; para merma se usa proceso separado.
11. **¿Puede recepción agregar stock a lote existente?** No. Cada recepción `POST /lotes` con nuevo `id`; no `quantity +=`. Backend incluido id duplicado reemplaza. No hay merge stock.
12. **¿Qué hace Contacto?** `POST /contacto` + payload; canales directos; min lengths; no contacto anónimo ni respuesta.

### B. Arquitectura y diseño

13. **¿Por qué Clean Architecture + MVVM?** Separar UI, estado, reglas, datos; testabilidad; sustituir API/hardware; no acoplar Composable a Retrofit. ViewModels sobreviven recomposición; repositorio abstracta persistencia.
14. **¿Por qué Jetpack Compose y no XML?** UI declarativa; estado → recomposición; `collectAsStateWithLifecycle`; Compose Material3.
15. **¿Cómo funciona `StateFlow`?** Estado inmutable `copy`; último valor; eventos funciones; `MutableStateFlow` privado + `StateFlow` público; `update`; Compose recolecta con lifecycle.
16. **¿Qué es recomposición?** Reejecutar función Composable con estado cambiado; no confundir con recrear ViewModel; eventos no deben hacer trabajo de negocio en composición.
17. **¿Qué es `SavedStateHandle`?** Shrinkage recibe `batchId`,`batchLabel`; conserva args navegación; no persistencia larga de evidencia.
18. **¿Por qué Hilt?** DI, grafo singleton, `@HiltViewModel`, sustitución, menos `new`, test; `@ApplicationContext`; no service locator.
19. **¿Por qué Result y corrutinas?** Errores esperados; `suspend` sin bloquear UI; `viewModelScope`; `Flow` reactivo; `apiCall`. No se lanzan excepciones no controladas.
20. **¿DTO vs dominio?** Separar contrato JSON de reglas; `toDomain`, `toDto`, `toEntity`; `ignoreUnknownKeys`; no exponer secretos.
21. **¿Dónde están las reglas, no solo la UI?** `FefoPolicy`, UseCases validan; backend `validateBatch`, `validateShrinkage`, auth checks; servidor autorización.
22. **¿Cómo protege roles?** `UserRole.ADMIN/OPERADOR`, nav guards; `user.role==="admin"` server; registro forzado; no confiar en body `role`.
23. **¿Qué hace `SessionStore`?** abstracción sobre SharedPreferences; `saveSession`, `getToken`, FCM token; `StateFlow sessions`; `clearSession`; no Encrypted.
24. **¿Qué hace `AuthInterceptor`?** añade Bearer; no exige token para requests sin él; `401` clear; no retry; snippet.

### C. Flujo de datos y API

25. **Sigue un lote desde pantalla hasta DB/API.** Pasos §3 + P-01; `BatchReceptionScreen` evento → ViewModel `saveAuditedBatch` → `ReceiveBatchUseCase` → `FefoRepositoryImpl.receiveBatch` → Room `PENDING` → Retrofit `POST lotes` → mock `validateBatch` → store `lotes` → response `BatchDto` → `SYNCED` → Room `observeActiveBatches` → `FefoPolicy` → StateFlow → Compose.
26. **Sigue una merma.** `ShrinkageReportScreen` → `SubmitShrinkageReportUseCase` → `ShrinkageRepositoryImpl.submitReport` → Room → `POST merma` → server validation + `PENDING` + `reportedBy` + `notify admins` → response → `SYNCED`. Admin `PATCH`, push `reportedBy`.
27. **¿Cuál es `BatchReceptionViewModel.saveAuditedBatch`?** Lee estado, convierte `quantity` con `toIntOrNull() ?: 0`, construye `BatchDraft` con `productName`, `batchCode`, `expirationDate`, `quantity`, `photoUri`, `latitude`, `longitude`, llama `ReceiveBatchUseCase`, y publica `isSaving`, `isSavedSuccess`, `errorMessage`. `ReceiveBatchUseCase` valida antes de persistir.
28. **¿Qué `Content-Type`?** `application/json`; kotlinx serialization; API `readJson`. No multipart.
29. **¿Cómo se configura URL?** `-PAPI_BASE_URL`, `BuildConfig`, trailing slash; emulator 10.0.2.2; host IP; HTTPS. Recompilar.
30. **¿Cuáles timeouts?** 15 s connect/read/write. No retry.
31. **¿Cómo maneja errores HTTP?** `apiCall`, map 400/401/403/404/500; server `{error}`; `IOException`; `Result`.
32. **¿Qué pasa con 401?** session clear + login; no refresh.
33. **¿Qué endpoints hay exactamente?** Tabla §7; `/health`, `/login`, `/register`, `/users/me`, `/users`, `/lotes`, `/lotes/{id}`, `/mermas`, `/mermas/{id}`, `/contacto`, `/contact`, `/devices`, `/devices/{token}`.
34. **¿Qué es JWT?** Bearer token HS256, claims `sub role iat exp`, 8h, servidor verifica `timingSafeEqual`, relectura user; no email; no refresh.
35. **¿Cómo se guardan contraseñas?** scrypt + salt random + `timingSafeEqual`; no plaintext en respuesta; legacy verify; no hay password recovery.
36. **¿Cómo valida servidor vs cliente?** Android valida campos obligatorios y reglas locales; backend revalida los suyos; servidor no valida reglas que no lista. No hacer duplicar checks para sustituir server.
37. **¿Qué es `publicUser`?** remueve `password`,`passwordHash`,`passwordSalt`; no inventa sanitización.
38. **¿Cómo funciona registro?** `POST /register`, público, operador, session; `RegisterUseCase`, min6 + confirmation; email trim lower server; duplicate 409.
39. **¿Cómo funciona alta admin?** `POST /users`, admin, name/email/password/role, temp password min6, `mustChangePassword`, no secret return; `CreateStaffMemberUseCase`; no autoescalación.
40. **¿Por qué `GET /users` admin-only?** Privacidad y autorización; no lista usuarios a operador.
41. **¿Qué es `UserRole.fromApi` legacy?** `admin`/`administrador` admin; `user`, `operador`, desconocido operador; el valor legado `user` se interpreta como operador. Backend no emite `user`.

### D. Room y offline

42. **¿Qué guarda Room?** batches + shrinkage; fields §8; no Contact/Staff/FCM tokens (FCM SharedPreferences); no session Room.
43. **¿Qué es `PENDING`/`SYNCED`?** syncStatus transporte; independiente de `reviewStatus`. `PENDING` no implica merma pendiente de revisión.
44. **¿Qué es `reviewStatus`?** `PENDING`, `APPROVED`, `REJECTED`; lifecycle negocio.
45. **¿Qué pasa offline?** local-first + cache + retry + `isOffline`; lotes/mermas; no contacto/personal/login; no evidence durable.
46. **¿Cómo evita duplicados?** UUID estable; `REPLACE` local; backend upsert id; server `index`; no duplicar push en retry `index>=0`.
47. **¿Cómo evita sobrescribir pendientes?** `stillPending`, no limpiar Room, merge; no conflict resolution.
48. **¿Cómo reintenta?** `syncPendingBatches`, `syncPendingReports`, `refreshInventory`, `refreshReports`, `loadInventory`; no WorkManager.
49. **¿Qué pasa con respuesta vacía remoto si hay pending?** no borra local pendiente; pendientes se reintentan primero; remote `merged` no incluye pendiente local pero no `clear`.
50. **¿Qué pasa con `receiveBatch` fallo remoto?** Result local; no afirmar synced; check status.
51. **¿Qué pasa con `submitReport` fallo remoto?** Result local; no afirmar push/admin recibido.
52. **¿Qué pasa con retiro offline?** local `isWithdrawn` + `PENDING`, retry `PATCH`, no reenvío `POST`.
53. **¿Qué pasa con revisión offline?** Room `reviewStatus`, `PENDING`, retry `PATCH`; pero no demos conflictos avanzados.
54. **¿Room guarda bytes de foto/audio?** No, strings; cache puede limpiarse.
55. **¿Cambia usuario en mismo teléfono?** No scope/logout clear implementado; production improvement.

### E. Hardware

55. **¿Cómo integra cámara sin acoplar Android a dominio?** `CameraRepository`, `CapturedPhoto`, `CameraFileDataSource`, FileProvider, `ActivityResultContracts.TakePicture`, `CameraModule`.
56. **¿Cómo obtiene imagen?** Crea JPG en cache, `FileProvider` URI, cámara externa escribe, success bool; no bitmap; no galería; no server upload.
57. **¿Qué permisos pide cámara?** Manifest + runtime `CAMERA`; `PermissionSettingsDialog`.
58. **¿Cómo limpia temporales?** `deleteTempPhoto`, `deleteOrphanedTempPhotos`, `DisposableEffect`, verifica canonical directory; no borrar URI servidor.
59. **¿Cómo integra GPS?** `LocationRepository`, `LocationDataSource`, `FusedLocationProviderClient`, `getCurrentLocation`, `PRIORITY_BALANCED_POWER_ACCURACY`, lat/lon, permisos fino+aproximado.
60. **¿Fine o coarse?** pide ambos, acepta uno; puede recibir coarse; no exige precise.
61. **¿Cómo sella ubicación?** `captureCurrentLocation`, `Sellar GPS Actual`, `isLoadingLocation`, mapa; obligatorio recepción.
62. **¿GPS continuo?** `observeLocation` existe, pero no usado; no background.
63. **¿GPS captura dirección/precisión?** No; solo lat/lon; no reverse geocode; no server range check.
64. **¿Cómo integra micrófono?** `AudioRepository`, `AudioRecorderDataSource`, `MediaRecorder`, `RECORD_AUDIO`, `.m4a`, AAC MPEG4, 128 kbps, 44.1 kHz, cache.
65. **¿Cómo garantiza `release`?** `finally`, `AudioRepositoryImpl`, `DisposableEffect`, `releaseRecorder`, `cancelRecording`, `stop`, idempotent.
66. **¿Qué pasa fallo micrófono?** `Result.failure`, error UI, cancel + release; archivo incompleto borra; `MediaRecorder.stop` on too short can fail.
67. **¿Audio es obligatorio?** Sí merma; no recepción; no transcripción; no playback; no upload.
68. **¿Motivos de merma?** `Cadena de frío`, `Empaque dañado`; backend acepta cualquier no vacío, pero app no permite otros.
69. **¿Foto merma obligatoria?** Sí; foto recepción obligatoria; foto no se sube bytes.
70. **¿Puedes probar hardware en emulador?** cámara sintética, GPS fix, micrófono host; permisos; no equivale teléfono físico.

### F. FCM detallado

71. **¿Qué es FCM?** Firebase Cloud Messaging entrega notificaciones push a token registrado; no es local `NotificationCompat` solamente; backend envía Firebase, FCM entrega, Android muestra.
72. **¿Cómo recibe token?** `FirebaseMessaging`, `onNewToken`, `registerDeviceToken`, `POST /devices`.
73. **¿Qué es `google-services.json` vs service account?** cliente Firebase vs backend RS256 key; ambos secretos/config externa; no confundir.
74. **¿Cómo obtiene Firebase backend access token?** JWT RS256 + OAuth token + scope + project id; no paquete Admin obligatorio.
75. **¿Qué endpoint Firebase usa?** `POST /v1/projects/{project_id}/messages:send`.
76. **¿Qué canal Android?** `fefo_alerts`, Alertas FEFO, HIGH.
77. **¿Qué permiso Android?** `POST_NOTIFICATIONS` runtime API33+, `INTERNET`, service.
78. **¿Qué contenido envía?** title/body + `data`, strings; `route`,`batchId`; `android` high + channel.
79. **¿Qué eventos envían push?** 3 eventos exactos §9; no inventar.
80. **¿Cuándo se envía push de lote?** `POST /lotes` nuevo + `daysRemaining <=30`, recipients admins. No por `GET`, no por expiración transcurrida sin evento, no por retiro.
81. **¿Cuándo se envía push merma?** nueva + revisión.
82. **¿Cuándo no?** sin service account, sin devices, invalid tokens, push API error; app processes still succeed.
83. **¿Qué hace `onMessageReceived`?** construye local notification + `PendingIntent`, title/body, `route`; `AutoCancel`; `BigText`.
84. **¿Qué hace al tocar?** `ACTION_VIEW` `farmastock://...`, MainActivity; `handleDeepLink`/replaceAll; role/session guards.
85. **¿Cuáles deep links?** dashboard, contacto, mermas revision, admin staff, shrinkage id; `farmastock://dashboard`.
86. **¿Cómo ruta `route=...` se mapea?** `when` §9.
87. **¿Qué hace `onNewToken` si no session?** guarda local; asocia server al login.
88. **¿Qué hace logout?** `DELETE /devices/{token}`, clear local token, logout; no afirmar server delete si API falla.
89. **¿Qué pasa `UNREGISTERED`?** Firebase response `UNREGISTERED` o 404 remueve token server.
90. **¿Qué pasa push failure?** `notify` fire-and-forget `.catch`, no rollback, no retry, no business failure.
91. **¿Qué evidencia hay?** Pixel_9 real emulator + screenshots; no physical.

### G. Pruebas y calidad

92. **¿Cómo corro tests Android?** `.\gradlew testDebugUnitTest`, `JAVA_HOME`, `assembleDebug`, `lintDebug`, combinado.
93. **¿Cómo corro tests API?** `cd mock-api; npm test`; Node20; no npm install; `npm run reset`; `npm start`.
94. **¿Qué resultados?** 22 + 0; 9 + 0; lint 0 errors; build success. No digas FCM cubierto por unit tests; verificación separada emulador.
95. **¿Qué testea cada suite?** §11.
96. **¿Cómo testear offline?** `npm stop`/stop API process, operations, restart, `loadInventory`; not stop API before login; cached session.
97. **¿Cómo testear permisos?** deny then grant; permanently denied settings; emulator/hardware.
98. **¿Cómo testear FCM?** checklist §11.3; don't solve captcha; not relevant.
99. **¿Cómo restablecer demo?** `npm run reset`, disposed mock API, clean emulator if local cache remains.
100. **¿Cómo generar PDF?** `python scripts/generate_unit4_pdf.py`, salida exacto `2026.AD.U3.RD.Proyecto Movil.253457.pdf`, nombre original Unidad 3 archivado. No renombrar.

### H. Límites y producción

101. **¿Es backend final o mock?** Mock API Node + JSON incluido; contrato para backend final; no `npm install`; no concurrencia; `API_BASE_URL`.
102. **¿Está desplegado HTTPS?** No; local HTTP debug; `Dockerfile`,`render.yaml`,`.env.example` preparados; hosting/dominio pendiente; release HTTPS.
103. **¿Se guardan evidencias?** No; URI local, cache, no multipart; production object storage.
104. **¿Hay OCR?** No; fecha manual DatePicker; no lectura de empaque.
105. **¿Hay alerta periódica FEFO?** No; push por nuevo lote que cumple condición; FEFO visible siempre recalcula; no scheduler.
106. **¿Hay validación servidor clínica?** No; no verificar lote-batch relation, product compatibility, stock, temperatura actual, regulatory traceability, GPS range, file contents, user `mustChangePassword`.
107. **¿Hay offline completo?** No; local-first dos procesos; contacto/personal no; evidence not durable; no sync FCM; no WorkManager.
108. **¿Hay pruebas instrumentadas?** No; unit + API + emulator verification; no CI FCM; no physical phone.
109. **¿Hay audio/cámara reales?** App integrates real hardware APIs; no OCR/transcription/upload; verificar físico antes producción.
110. **¿Cómo migrar producción?** PostgreSQL transactions, auth refresh + password change, rate limiting, object storage, server-side validation, evidence scanning, audit logs, backups, monitoring, HTTPS, secrets manager, FCM retry queue, worker schedule, scope Room by user, conflict resolution, role policy server. No afirmar ya hecho.

### I. Preguntas con código si piden ver

**Auth**

```kotlin
chain.request().newBuilder()
    .header("Authorization", "Bearer ${sessionStorage.getToken()}")
    .build()
```

Más exactamente ver `AuthInterceptor.kt`. El `if token.isNullOrBlank` escoge request original. `response.code == 401` clear.

**FEFO**

```kotlin
val days = ChronoUnit.DAYS.between(today, LocalDate.parse(batch.expirationDate)).toInt()
when {
    days < 0 -> FefoStatus.RED
    days <= 30 -> FefoStatus.AMBER
    else -> FefoStatus.GREEN
}
```

**ViewModel**

```kotlin
private val _uiState = MutableStateFlow(FefoDashboardUiState())
val uiState: StateFlow<FefoDashboardUiState> = _uiState.asStateFlow()
viewModelScope.launch { /* use cases */ }
_uiState.update { it.copy(isOffline = result.isFailure) }
```

**Cámara**

```kotlin
val takePictureLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.TakePicture(),
) { success -> viewModel.onPhotoCaptured(success) }
```

`preparePhotoUri(takePictureLauncher::launch)`. `FileProvider.getUriForFile(...)`.

**GPS**

```kotlin
fusedLocationClient.getCurrentLocation(
    Priority.PRIORITY_BALANCED_POWER_ACCURACY,
    cancellationTokenSource.token,
)
```

**Audio**

```kotlin
recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
recorder.setOutputFile(file.absolutePath)
recorder.prepare()
recorder.start()
// ...
recorder.stop()
recorder.release()
```

En app real `release()` protegido por `finally`, idempotente.

**FCM recepción**

```kotlin
val intent = Intent(Intent.ACTION_VIEW, Uri.parse(deepLink), this, MainActivity::class.java)
val pendingIntent = PendingIntent.getActivity(
    this, id, intent,
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
)
NotificationCompat.Builder(this, "fefo_alerts")
    .setContentTitle(title)
    .setContentText(body)
    .setContentIntent(pendingIntent)
    .setAutoCancel(true)
    .build()
```

**Push backend**

```js
notify(store, admins, {
  title: "Nueva merma pendiente",
  body: `${report.batchLabel}: ${report.reason}`,
  data: { route: "shrinkage-review" },
});
```

`notify` no hace `await`.

**Firebase HTTP v1 body**

```json
{
  "message": {
    "token": "FCM_TOKEN",
    "notification": { "title": "...", "body": "..." },
    "data": { "route": "dashboard" },
    "android": {
      "priority": "high",
      "notification": { "channel_id": "fefo_alerts" }
    }
  }
}
```

`Authorization: Bearer OAUTH_ACCESS_TOKEN`, no confundir con JWT app.

---

## 14. Límites reales y qué no debes prometer

### Implementado

- Kotlin/Compose MVVM Clean, Hilt, Room, Retrofit3 kotlinx, coroutines.
- Login/Register/Contact + Contact channels.
- admin/operador + server authorization + JWT scrypt.
- 19 historias + 3 procesos + docs + evidence.
- FEFO + recepción + retiro + merma + revisión + personal.
- Cámara + GPS + micrófono + permisos + cleanup + tests.
- Room cache/outbox + pending retry.
- FCM registration/unregister + notifications + channel + route + server push + verified Pixel_9.
- Mock API + tests + OpenAPI + Firebase config + reproducible PDF report.

### No implementado / no verificado

- **Producción HTTPS pública.**
- **Backend final de Sarid / PostgreSQL.**
- **Upload durable de foto/audio** ni preview/playback ni transcripción.
- **OCR** ni extracción de fecha del empaque.
- **Stock movements**, salida parcial, venta, dispensación, reposición, productos compatibles, multi-sucursal.
- **FCM periódico / FEFO scanner**, `CROSSING_30`, `EXPIRED`, recordatorios.
- **FCM retry/outbox**, rich images, click_action beyond URI, topic.
- **Password reset**, forced password change, profile edit, logout server session invalidation, token encrypted local.
- **Contact ticket**, respuesta, attachments, notifications.
- **Staff edit/delete**, last-admin protection, audit per field.
- **Global conflict resolution**, per-user Room, logout purge, WorkManager.
- **Physical-device validation**; FCM verificado en `Pixel_9` emulator.
- **Instrumented test suite**, coverage %, CI FCM.
- **Clinical/regulatory validation**, backups, rate limit, monitoring.

**Regla de oro para defensa:** describe el código real, separa “implementado”, “verificado en emulador”, “preparado”, “pendiente”, y nunca presentes una limitación como feature.

---

## 15. Glosario rápido

- **API base URL:** raíz backend, `http://10.0.2.2:3000/` local emulador.
- **Bearer token:** `Authorization: Bearer JWT`.
- **JWT:** JSON Web Token HS256, 8h; no es token FCM.
- **FCM token:** token dispositivo Firebase; por usuario + dispositivo; no es JWT.
- **google-services.json:** configuración app Firebase.
- **Service account:** clave backend Firebase; no distribuir.
- **FEFO:** `expirationDate ASC`; verde/ámbar/rojo.
- **UUID:** id estable para retry/idempotencia.
- **DTO:** JSON contract; **Entity:** Room row; **Domain:** reglas; **Repository:** puerta.
- **PENDING:** no confirmado sync; `SYNCED`: server aceptó; `reviewStatus`: negocio.
- **Offline:** sin API; cache/outbox; no todo feature offline.
- **Deep link:** URI `farmastock://...`; protegida por sesión/rol.
- **Composable:** UI; **ViewModel:** estado + eventos; **UseCase:** regla; **Repository:** acceso.

**Cierre personal:** empieza explicando qué problema resuelves, no por frameworks. Luego enseña una ruta completa, una regla FEFO, una prueba automática, un flujo push, un pedazo hardware, una limitación honesta. Con eso respondes la mayoría; el código es evidencia, no reemplazo del modelo mental.
