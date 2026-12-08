# 06 · Cambios implementados y funcionamiento detallado

**Fecha de actualización:** 8 de diciembre de 2026
**Rama:** `main`
**Commits funcionales relevantes:** `edabed2`, `1c3cb6f`, `725d1d4`
**Alcance:** cambios implementados sobre el MVP FarmaStock de Unidad 4. Este documento no amplía requerimientos ni convierte pendientes en funcionalidad. Lo verificado, lo construido y lo que requiere dispositivo/producción se indica por separado.

---

## 1. Resumen ejecutivo

FarmaStock ya no limita las fotos de lote al dispositivo que las capturó. La foto tomada por el operador se **recomprime, convierte a JPEG base64 `data:image` y guarda como `photoUri` compartido por backend**. Cualquier usuario autorizado —Gerente `admin` u Operador `operador`— puede ver la imagen en tarjeta y en **Detalles**, en su propio dispositivo, siempre que el backend conserve la URI y el servidor pueda servir/almacenar el contenido. En la implementación actual, el contenido se envía dentro del propio JSON, no requiere que el otro teléfono acceda a la caché local del primero.

En el dashboard se agregaron:

- **Detalles** por lote.
- **Editar** por lote, visible **solo para operador**, no Gerente.
- Campos editables: `productName`, `batchCode`, `expirationDate`, `quantity`.
- `expirationDate` se modifica con **DatePicker**, no escribiendo fecha libre.
- Validación Android + backend.
- Conservación de `photoUri`, `latitude`, `longitude`, `branchName`, `isWithdrawn`.
- Filtros `Todos`, `Por vencer`, `Caducados`, `Vigentes`, disponibles para ambos roles.
- Imagen con rendering `BitmapFactory`, `ContentScale.Crop`, icono fallback.
- `PATCH /lotes/{id}` backend ampliado sin romper `PATCH {isWithdrawn}`.

Notificaciones FCM ahora incluyen **historial persistente dentro de FarmaStock**:

- Botón dashboard **Notificaciones** abre pantalla propia, no solo permisos Android.
- Registro por notificación recibida.
- Tabla Room `app_notifications`, migración **1 → 2**.
- Campos `id`, `title`, `body`, `deepLink`, `route`, `batchId`, `createdAt`, `readAt`, `sourceMessageId`.
- Lista ordenada descendente por `createdAt`.
- `leído/no leído`, `markRead`, `markAllRead`.
- Abrir una notificación la marca como leída + navega por deep link.
- `setAutoCancel=true` quita el aviso del panel Android, pero **no borra** el historial FarmaStock.
- Si la notificación ya desapareció del panel Android, puede recuperarse desde **Notificaciones**, siempre que `onMessageReceived` haya registrado la notificación.
- Ruta `notifications`, deep link `farmastock://notifications`.
- Canal `fefo_alerts`, `POST_NOTIFICATIONS`, token FCM, registro `POST /devices`, baja `DELETE /devices/{token}`.

FCM server-side se corrigió para que:

- Envío sea **data-only**, no `notification` top-level duplicado.
- Payload incluye `data.title`, `data.body`, `route`, `batchId`.
- Android crea notificación propia, registra historial y aplica `PendingIntent`, `BigText`, `fefo_alerts`.
- `android.priority=high`, `android.notification.channel_id=fefo_alerts`.
- **`readServiceAccount()` no rompe JSON** antes de `JSON.parse`.
- `FIREBASE_SERVICE_ACCOUNT`, `FIREBASE_SERVICE_ACCOUNT_PATH`, inline JSON + `\n`, JSON Firebase, `private_key` se normalizan correctamente.
- Logs saneados indican `omitido`, `no enviado`, `enviado`, `UNREGISTERED`, `INVALID_ARGUMENT`, `Sin dispositivos registrados`, JSON inválido.
- Push no bloquea proceso de negocio ni hace rollback.

Mermas verificadas:

- `POST /mermas` reporte nuevo `index < 0` → `notify(admins, Nueva merma pendiente, route=shrinkage-review)`.
- `PATCH /mermas/{id}` `APPROVED` / `REJECTED` → `notify(reportedBy, Merma aprobada/rechazada, route=dashboard)`.
- `POST /mermas` reintento `index >= 0` no reenvía `Nueva merma pendiente`.
- `POST /mermas` no emite push si validación/auth falla, o si reporte queda pendiente local sin haber llegado API.
- `POST /mermas` no envía push por operador directamente; envía a **admins** por merma nueva.
- `PATCH` envía resultado al **operador que reportó**.
- Sin `FIREBASE_SERVICE_ACCOUNT` + `FIREBASE_SERVICE_ACCOUNT_PATH`, `sendPushToUsers` retorna `skipped`, pero reporte se guarda.
- Sin `google-services.json`, token FCM, `POST_NOTIFICATIONS`, token registrado `POST /devices`, evento emitido, Firebase cuenta/project válidos, no hay recepción.
- Con token deliberadamente inválido se verificó que evento de merma llega a Firebase y falla solo por `INVALID_ARGUMENT` / token no registrado; **no se verificó recepción con token FCM real de Android**.

---

## 2. Cambios añadidos desde la versión Unidad 4 inicial

### 2.1 Android / UI

#### `FefoDashboardScreen.kt`

Rutas/actions añadidas:

```kotlin
onEditBatch: (BatchEditDraft) -> Unit
onNavigateToNotifications: () -> Unit
```

`BatchFefoCard` ahora incluye `photoUri`, `expirationDate`, `Detalles`, `Editar` condicionado, `BatchDetailsDialog`, `BatchEditDialog`.

**Condición real:**

```kotlin
if (showOperations) TextButton(onClick = { showEdit = true }) { Text("Editar") }
```

`showOperations = !uiState.isAdmin`.
Gerente no ve **Editar**; tampoco puede abrirlo desde **Detalles** porque `canEdit=showOperations`. Operador sí.

Filtros:

```kotlin
private enum class FefoFilter { ALL, EXPIRING, EXPIRED, VALID }

FefoFilter.ALL       -> todos
FefoFilter.EXPIRING  -> FefoStatus.AMBER
FefoFilter.EXPIRED   -> FefoStatus.RED
FefoFilter.VALID     -> FefoStatus.GREEN
```

La lista `LazyColumn` recibe `visibleBatches`, no `uiState.batches`; `items` key sigue `id`. Si `uiState.batches` no vacío pero filtro vacío, `EmptyState("No hay lotes en este filtro.")`.

Botón notificaciones:

```kotlin
FarmaStockMessagingService.ensureNotificationChannel(context)
if (Build.VERSION.SDK_INT >= TIRAMISU && !hasPostNotificationsPermission) {
    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
} else {
    onNavigateToNotifications()
}
```

Si permiso concedido `onNavigateToNotifications()`. Si denegado se muestra diálogo. Si sistema/canal bloqueado la pantalla/historial puede abrirse, pero nuevas notificaciones no llegarán; **Abrir Ajustes** aplica cuando permanently denied. Botón no envía test push.

#### `BatchPhoto.kt`

```kotlin
produceState<ImageBitmap?>(..., key1 = photoUri)
```

Renderiza:

- `data:image/...;base64,...`
- `content://...`
- `file://...`
- rutas absolutas si Android puede leerlas
- `http(s)` **no se implementa** por Coil/remota; en este proyecto `photoUri` nuevo se convierte a `data:image`.
- Foto se escala `ContentScale.Crop`.
- Fallback `Icons.Default.Medication` si `photoUri=null`, blank, cache borrada, URI inaccesible, base64 inválido o contenido no decodificable.
- `content://demo` seed típicamente cae a fallback.

No se agrega galería, reemplazo de foto ni upload separado desde edición. No hay OCR.

#### `BatchDetailsDialog.kt`

Muestra:

```text
foto
productName
batchCode
quantity + cajas
expirationDate
daysRemaining
FefoStatus
branchName
```

`FefoStatus` texto:

```text
GREEN -> Vigente · N días
AMBER -> Por vencer · N días
RED   -> Caducado · retirar
```

Botón `Editar` visible `canEdit`. Botón `Cerrar`. No muestra `photoUri` raw, `latitude`, `longitude`, `id`, `syncStatus`, `createdAt`.

#### `BatchEditDialog.kt`

`BatchEditDraft`:

```kotlin
data class BatchEditDraft(
    val id: String,
    val productName: String,
    val batchCode: String,
    val expirationDate: String,
    val quantity: Int,
)
```

Estado local `remember(batch.id)`; `validationError`. Validaciones Android:

- `id.isNotBlank`
- `productName.isNotBlank`
- `batchCode.isNotBlank`
- `quantity > 0`, `toIntOrNull`, entero
- `expirationDate` parse `LocalDate`
- formato efectivo `YYYY-MM-DD`

`DatePickerDialog`, `rememberDatePickerState`, `initialSelectedDateMillis`, UTC `LocalDate` / `Instant`. Fecha se convierte `pickerMillisToExpiration`, igual patrón `BatchReceptionScreen`. No se permite escribir `onValueChange` en campo; `readOnly`, overlay `clickable`, `trailingIcon`. Botones `Guardar`, `Cancelar`, `Aceptar`. No valida fecha no pasada; `RED` puede mostrar vencido. No valida contra proveedor. No permite editar `photoUri`, GPS, `branchName`, `isWithdrawn`, `quantity` fraccionada, `product` catálogo independiente.

#### `FefoDashboardViewModel.kt`

`BatchItemUi` ampliado con `expirationDate`, `photoUri`.
`observeBatches` proyecta `item.batch.*`.
Nuevo `updateBatchUseCase`, `updateBatch`.
`_uiState.errorMessage` se limpia al inicio, se rellena en `onFailure`. No `Result` expuesto por acción; UI cierra diálogo al pedir guardar. `isLoading`, `isOffline`, `isAdmin` se conservan. `userRoleLabel` `Gerente` / `Operador`. `confirmPreventiveWithdrawal`, `logout`, `loadInventory`, `ObserveBatchesUseCase`, `RefreshInventoryUseCase`, `FefoPolicy` intactos.

### 2.2 Dominio FEFO

```kotlin
repository.updateBatch(draft): Result<Batch>
```

`UpdateBatchUseCase`:

1. Valida `id`.
2. `trim` `productName`, `batchCode`.
3. `trim` previo en UI; dominio `trim`.
4. `expirationDate` `LocalDate.parse`.
5. `quantity <= 0`.
6. `repository.updateBatch`.

No permite `photoUri=null` por edición. No hay `UpdateBatchPhotoUseCase`. No hay `UpdateBatchOfflineUseCase`. No se recalcula `quantity`, `FEFO` se recalcula `FefoPolicy.evaluate` por `expirationDate`. `FefoStatus` `GREEN`, `AMBER`, `RED`, `EXPIRING_SOON_DAYS=30`. `AMBER` incluye `daysRemaining=0..30`, `RED` `<0`, `GREEN` `>30`. Orden `expirationDate ASC`. `isWithdrawn` excluye.

### 2.3 API Android / DTO

```kotlin
@PATCH("lotes/{id}")
suspend fun updateBatch(
    @Path("id") batchId: String,
    @Body request: BatchUpdateRequestDto,
): BatchDto
```

```kotlin
@Serializable
data class BatchUpdateRequestDto(
    val productName: String,
    val batchCode: String,
    val expirationDate: String,
    val quantity: Int,
)
```

`PATCH` no envía `photoUri`, `latitude`, `longitude`, `branchName`, `isWithdrawn`. `withdrawBatch` usa body `WithdrawBatchRequestDto(isWithdrawn=true)`. Retrofit/OkHttp `Authorization Bearer`, `application/json`, `kotlinx.serialization`, `apiCall`, 15 s timeouts. `BatchDto` `photoUri` recibe contenido. `Batch` `photoUri` `String?`. `BatchEntity` `photoUri`. No Room version bump para edición; **Room app DB `version=2`** por notificaciones. No `@TypeConverter`, no BLOB de imagen, no `photoUpload`.

### 2.4 Backend `mock-api/src/app.js`

`PATCH /lotes/{id}` hoy acepta patch parcial:

```json
{
  "isWithdrawn": true,
  "productName": "...",
  "batchCode": "...",
  "expirationDate": "2028-01-31",
  "quantity": 10
}
```

No exige `isWithdrawn`, porque antes solo se exigía; este es ajuste retrocompatible. No exige ningún campo editable en backend patch vacío; Android siempre envía cuatro campos. Validación servidor:

```js
productName -> requireText + trim
batchCode   -> requireText + trim
expirationDate -> typeof string + /^\d{4}-\d{2}-\d{2}$/ + Date.parse(...T00:00:00Z)
quantity    -> Number.isInteger + > 0
isWithdrawn -> typeof boolean si presente
```

No valida fecha no pasada, `productName` contra catálogo, lote contra proveedor, `quantity` contra stock actual, permiso admin-only para editar, optimistic concurrency, auditoría `updatedAt`, historial de cambios, `photoUri`, GPS, `branchName`. Server checks `authenticatedUser`, `user.role==="admin"` donde corresponde; esta edición no añade restricción admin server-side. **El bloqueo Gerente sin Editar es restricción UI**; server API con Bearer válido no exige rol admin específico en este PATCH. No hay transacción atómica en JSON; no se reemplaza por object storage.

`PATCH` carga `existing`, crea `updated`, `store.data.lotes[index]=updated`, `store.save`. Preserva `photoUri`, `latitude`, `longitude`, `branchName`, `isWithdrawn`, `id`, campos extra. `404` si no existe. Responde `200` con lote actualizado.

### 2.5 OpenAPI + docs

`docs/farmastock-openapi.yaml`, `/lotes/{id}.patch`, renombrado `Editar lote y/o marcar retiro preventivo`, propiedades opcionales `isWithdrawn`, `productName`, `batchCode`, `expirationDate`, `quantity`. `docs/FARMASTOCK_API_CONTRACT`, Unit4 `01`, `03`, `04`, `05`, README. Este `06` consolida implementación.

---

## 3. Flujo completo de imagen de lote

### 3.1 Recepción inicial

```text
Operador
  → BatchReceptionScreen
  → producto, lote, cantidad, DatePicker, foto, GPS
  → camera permission runtime
  → CameraFileDataSource.createPhotoUri()
       cacheDir/images/IMG_<timestamp>_.jpg
       FileProvider authority <package>.fileprovider
  → ActivityResultContracts.TakePicture()
  → BatchReceptionViewModel.pendingPhotoPath
  → photoUri local + latitude/longitude
  → ReceiveBatchUseCase
       foto no blank
       GPS no null
       producto/lote no blank
       cantidad >0
       fecha YYYY-MM-DD
  → Batch local UUID + branchName="Sucursal Centro"
  → FefoRepositoryImpl.receiveBatch
       Room PENDING con photoUri original
       sharedBatchDto(localBatch)
```

### 3.2 Conversión `sharedPhotoUri`

`FefoRepositoryImpl.sharedPhotoUri(rawUri)`:

```kotlin
if rawUri == null || blank -> rawUri
if rawUri.startsWith("data:image/") -> rawUri
if rawUri.startsWith("http://") || rawUri.startsWith("https://") -> rawUri
```

Para `content://`, `file://`, `/ruta`, `file://`, `content://`, cache `content://`, app-private JPG u otra URI local que `ContentResolver` pueda abrir:

```kotlin
val sourceUri = if (rawUri.startsWith("/")) Uri.fromFile(File(rawUri)) else Uri.parse(rawUri)
appContext.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
```

**`Uri.fromFile`** para ruta absoluta; **`Uri.parse`** para `content://`, `file://`, etc. Bytes leídos con `Dispatchers.IO`. Si no puede abrir/decodificar/recomprimir, `apiCall` recibe fallo; `receiveBatch` conserva local `PENDING`; no se afirma imagen servidor. **No se envía `content://` local como sustituto si conversión falla.**

### 3.3 Recompresión

`compressImageToJpeg(originalBytes,maxDimension=1280)`:

```kotlin
BitmapFactory.Options(inJustDecodeBounds=true)
sourceWidth/sourceHeight
largestSide
sampleSize *= 2 while largestSide/sampleSize > maxDimension*2
BitmapFactory.decodeByteArray(..., inSampleSize=sampleSize)
scale = min(1.0, maxDimension / max(width,height))
Bitmap.createScaledBitmap(...,true) si scale <1
Bitmap.CompressFormat.JPEG quality=80
```

Salida `data:image/jpeg;base64,<Base64.NO_WRAP>`. Se recicla `scaled`, `decoded`; `try/finally`. Se reduce bytes aproximadamente según foto; no garantía tamaño máximo exacto. `BitmapFactory` original puede fallar; `check(scaled.compress(...))`. No se preserva EXIF, orientación original no se rota manualmente, metadatos no se conservan. Foto recomprimida puede perder calidad; no OCR.

### 3.4 Backend

Servidor `validateBatch` exige `photoUri` string no vacío pero **no verifica prefijo `data:image`, base64 válido, magic bytes, MIME real, tamaño por foto**; solo request total `readJson` **12 MB**. No procesa imagen servidor, no genera thumbnails, no escanea malware, no convierte remota, no copia `content://`. `photoUri` `data:image/jpeg;base64` se persiste en JSON `DATA_FILE`. Respuesta `GET /lotes` devuelve contenido. Ambos roles con Bearer obtienen `GET /lotes`. Edición `PATCH` no toca `photoUri`. `POST /lotes` id estable retry preserva/reintenta; no se afirma que `POST` duplicado no reemplace si el backend no garantiza semántica; **mock-api** id existente reemplaza `store.data.lotes[index]`, id nuevo no duplica. No push específico por `photoUri`. `isWithdrawn` no borra físico. No hay `DELETE` de lote. `npm run reset` en mock no debe ejecutarse sobre datos reales.

### 3.5 Room local

`BatchEntity.photoUri` guarda `content://...`, `data:image...`, `http(s)`, etc. Si `POST` convierte `photoUri` `data`, respuesta `BatchDto` `SYNCED` reemplaza referencia local con contenido servidor. Si API falla, local original sigue `PENDING`; `BatchPhoto` intenta renderizar local original en teléfono publicador; no está disponible en otros. Al `refreshInventory`, `GET /lotes` remoto + pendientes locales `stillPending`; pendientes locales tienen precedencia. Si remoto id no pendiente, `photoUri` servidor se inserta. No borra imágenes cache automáticamente aquí; `CameraFileDataSource.deleteTempPhoto`, `deleteOrphanedTempPhotos`, `BatchReceptionViewModel.discardTemporaryMedia` son lógica separada; **si `POST` conversión lee cache, temporal ya no hace falta server pero no se garantiza borrado tras upload**. No hay `ContentResolver` `takePersistableUriPermission`. No upload a Firebase Storage. No hay server remoto file path persistente.

### 3.6 Render Free

Render actual `farmastock-api`, URL `https://farmastock-api-rqbc.onrender.com`, `render.free.yaml`, `DATA_FILE=/tmp/farmastock-db.json`. `render.free` sin disco persistente. Base64 hace **cross-device** mientras servidor conserva DB; no hace producción persistente. Reinicio/spin-down/redeploy/12h/15min etc. no debe prometer permanencia; **Render Free redeploy/restart** pierde `/tmp`. `JWT_SECRET`, `FIREBASE...`, etc. son env; service account secret se monta `/etc/secrets`, no repo. Redeploy puede resetear datos. Para producción objeto storage + DB persistente + URLs `http(s)`, no `data` base64 en JSON si escala, + `render.yaml`, no `render.free`, disco, backups, scanner, MIME, tamaño, cache, CDN, `Content-Length`, acceso por rol, permisos `READ_MEDIA`, etc.

---

## 4. Notificaciones persistentes — implementación técnica

### 4.1 `AppNotificationEntity`

```kotlin
@Entity(tableName="app_notifications")
data class AppNotificationEntity(
    @PrimaryKey val id:String,
    val title:String,
    val body:String,
    val deepLink:String,
    val route:String,
    val batchId:String? = null,
    val createdAt:Long,
    val readAt:Long? = null,
    val sourceMessageId:String? = null,
)
```

No se guarda imagen de notificación, `PendingIntent`, FCM raw payload completo, remote message extras extra, `notification` Android `Notification`, token FCM, userId por notificación, `readAt` por user; es historial app-local por dispositivo, no sincronizado servidor. Logout no limpia `app_notifications`; `clearSession` limpia token auth, `UnregisterDeviceToken`, no `notificationDao.delete`. Al limpiar app data / reinstalar / cambiar usuario en mismo dispositivo, historial app-local puede permanecer; no hay per-user scoping. **No hay borrado individual, paginación, retención, trim, search, filter read/unread** además `markAllRead`. No hay notificación FCM `notification` top-level además data porque se evita duplicado.

### 4.2 `AppNotificationDao`

```sql
SELECT * FROM app_notifications ORDER BY createdAt DESC
INSERT OR IGNORE INTO app_notifications ... ON CONFLICT DO NOTHING
UPDATE app_notifications SET readAt=:readAt WHERE id=:id AND readAt IS NULL
UPDATE app_notifications SET readAt=:readAt WHERE readAt IS NULL
```

Real Room generated uses `INSERT OR IGNORE`, no `REPLACE`; duplicate `id`, normalmente FCM `messageId`, no resetea `readAt`. `createdAt` epoch ms. `readAt` null = no leído. `markRead` no sobrescribe `readAt`. `markAllRead`. `observeUnreadCount` expuesto DAO pero botón dashboard no muestra badge; pantalla cuenta `unreadCount`.

### 4.3 `AppDatabase` + migration

`entities=[BatchEntity,ShrinkageEntity,AppNotificationEntity]`, `version=2`. `StorageModule.MIGRATION_1_2` `CREATE TABLE IF NOT EXISTS app_notifications`. Columnas SQLite `id TEXT NOT NULL PRIMARY KEY`, `title`,`body`,`deepLink`,`route` `TEXT NOT NULL`, `batchId`, `sourceMessageId` nullable, `createdAt INTEGER NOT NULL`, `readAt INTEGER`. `.addMigrations(MIGRATION_1_2)`. DB `farmastock.db`. No `fallbackToDestructiveMigration`. Existing Room v1 DB migra. **Si una versión previa tiene DB inconsistente no se sana**; no hay schema export. No se borra historial. No se elimina `app_notifications` al logout. Tests JVM no incluyen instrumented Room migration test.

### 4.4 `FarmaStockMessagingService`

Registro FCM:

```kotlin
override fun onNewToken(token:String) { registerDeviceToken(token) }
```

`RegisterDeviceTokenUseCase` guarda `fcm_device_token`, `POST /devices`, `platform=ANDROID`, `deviceName=Build.MODEL`. `SessionViewModel` llama `registerDeviceToken()` cuando session !=null, `unregisterDeviceToken()` cuando null. Login re-registra. `POST_NOTIFICATIONS`. Channel `fefo_alerts`, `"Alertas FEFO"`, `IMPORTANCE_HIGH`, descripción `Caducidades, retiros preventivos y revisión de mermas`. `ensureNotificationChannel`. Small icon app launcher. No sound custom, vibration custom, LED, badge, group, sticky, foreground service, `deleteIntent`, `setNumber`, `setCategory`. `PendingIntent.FLAG_UPDATE_CURRENT or FLAG_IMMUTABLE`. `singleTop`. `AutoCancel`. `notificationId=id.hashCode`. `sourceMessageId=message.messageId`. `id=messageId` o UUID. `title`, `body`. `route`. `batchId`.

**Title** `message.notification?.title ?: data.title ?: "Alerta FarmaStock"`.
**Body** `message.notification?.body ?: data.body ?: fallback`.
Server sends `data.title`,`data.body`, so `notification` null but `data` wins.

### 4.5 Route mapping

```kotlin
route == "shrinkage-review" -> farmastock://mermas/revision
route == "contact"          -> farmastock://contacto
route == "staff"            -> farmastock://admin/staff
route == "shrinkage" + id   -> farmastock://shrinkage/{id}
route != known + id         -> farmastock://shrinkage/{id}
else                        -> farmastock://dashboard
```

Server uses `dashboard`, `shrinkage-review`. It can send `contact`,`staff`,`shrinkage` + `batchId` if triggered. `farmastock://dashboard` resuelve `admin/dashboard` o `operador/dashboard`. `farmastock://mermas/revision` + `farmastock://admin/staff` admin-only; session/protected checks. `farmastock://contacto` protected. `farmastock://shrinkage` protected. `farmastock://notifications`. No login pending replay promise. Session nulo → login. No token in `PendingIntent`; deep link target.

### 4.6 `NotificationsScreen`

`@HiltViewModel`, `StateFlow`, `collectAsStateWithLifecycle`, `LazyColumn`, `items(key=id)`. Card click. `SimpleDateFormat("dd/MM/yyyy HH:mm",Locale.getDefault())`. `onOpen` `markRead` + `onOpenNotification`. `onOpenNotification` `handleDeepLink`. `farmastock://dashboard` `replaceAll`. Empty. Unread. Buttons. No fetch server history. No `onCleared`. App-local history.

### 4.7 Navigation

```kotlin
private const val NOTIFICATIONS_ROUTE="notifications"
composable(
 route=NOTIFICATIONS_ROUTE,
 deepLinks=[navDeepLink { uriPattern="farmastock://notifications" }],
)
```

`currentRoute==NOTIFICATIONS_ROUTE` protected. Dashboard `onNavigateToNotifications`. `onNavigateBack`.

---

## 5. Mermas / shrinkage con FCM

### 5.1 App shrinkage

`ShrinkageReportScreen` no cambia aquí; requiere lote + motivo + `.m4a` + foto. `ShrinkageReason` UI `Cadena de frío`,`Empaque dañado`. `ShrinkageDraft`, `SubmitShrinkageReportUseCase`, `ShrinkageRepositoryImpl`. `POST /mermas`, `PENDING`, id UUID, createdAt. `ShrinkageRepositoryImpl.submitReport`:

```kotlin
Room PENDING
apiCall { api.submitReport(local.toDto()) }.fold(
 onSuccess { response.toDomain SYNCED },
 onFailure { Result.success(local) } // local pending, no FCM
)
```

No `RegisterDeviceTokenUseCase` llamado específicamente por merma; session registration suficiente si server `devices` contiene token. No `push` app-created local. Si operador recibe `Merma aprobada`, debe token `userId=reportedBy`. Si admin recibe `Nueva merma`, `userId` admin registrado.

### 5.2 Servidor `POST /mermas`

Validation `batchId`,`batchLabel`,`reason`,`audioFilePath`,`photoUri`; `id=body.id || randomUUID`, `index`, `existing`. Reporte `reviewStatus=existing?.reviewStatus || PENDING`, `createdAt`, `reportedBy=existing?.reportedBy || user.id`. `POST` `index<0` notify. `notify` **fire-and-forget** no `await`, `.catch`. `sendPushToUsers` async. Push failure no `500`, no rollback.

`notify` `pushErrorSummary`, `console`. No secret output. Logs not print FCM `token`. `UNREGISTERED` removes matching `device.token`. `INVALID_ARGUMENT` invalid token does not remove unless `UNREGISTERED`, no retry. `Sin dispositivos`, `no configurado`, `no se pudo leer`, `no contiene JSON válido`. `sendOne` obtains OAuth `accessToken`, `project_id`, calls FCM HTTP v1. FCM `notification` no longer included. `data` all string. `android`.

### 5.3 Eventos push relevantes

```text
POST /lotes nuevo + daysRemaining <=30 -> admins, Lote próximo..., Lote caducado..., route=dashboard
POST /mermas nuevo -> admins, Nueva merma pendiente, route=shrinkage-review
PATCH /mermas/{id} APPROVED -> reportedBy, Merma aprobada, route=dashboard
PATCH /mermas/{id} REJECTED -> reportedBy, Merma rechazada, route=dashboard
```

No FCM por `PATCH /lotes`, `POST /mermas` `index>=0`, no periodic FEFO scan, no Contacto, no Personal, no `POST /register`, no FCM `UNREGISTERED` test sin token real. No `POST /mermas` push si `sendPushToUsers` service account no lee, no tokens, invalid token, Firebase `INVALID_ARGUMENT`, `UNREGISTERED`, network. No FCM retries. No audio/photo upload relation.

---

## 6. FCM server account config

Android `app/google-services.json`, `app/google-services.json.example`, `FIREBASE`, `google-services`. Server `.env` `FIREBASE_SERVICE_ACCOUNT`, `FIREBASE_SERVICE_ACCOUNT_PATH`, `FIREBASE_PROJECT_ID`, `JWT_SECRET`. `render.free` actual `FIREBASE_SERVICE_ACCOUNT_PATH`. `render` Secret File + `/etc/secrets/<filename>`. `FIREBASE_SERVICE_ACCOUNT` inline **or** `FIREBASE_SERVICE_ACCOUNT_PATH`; inline takes precedence.

**Render actual:** `FIREBASE_SERVICE_ACCOUNT_PATH=/etc/secrets/farmastock-95a18-firebase-adminsdk-fbsvc-2ab533732a.json`, Secret File name `farmastock-95a18-firebase-adminsdk-fbsvc-2ab533732a.json`, project `farmastock-95a18`. No key contents in repo/chat/response. OIDC not implemented; Render OIDC recommendation no aplica a FCM service account actual.

**Bug corregido:**

```js
// antes rompía JSON con \n escapado en private_key
JSON.parse(inline.replace(/\\n/g, "\n"))

// ahora
JSON.parse(inline)
// después normalizar solo private_key
private_key = private_key.replace(/\\n/g, "\n")
```

No se imprimen contenidos, errores JSON ni tokens. `render` event verificó que logs `INVALID_ARGUMENT` son fallo token, no cuenta no configurada.

---

## 7. Roles

```text
admin     = Gerente
    dashboard admin
    Detalles + filtros + foto + notificaciones + contacto + personal + revisión
    NO Editar lote
    NO recepción / retiro / merma desde dashboard
    NO crear condición admin-only bypass server
operador = Operador
    dashboard operador
    Detalles + Editar + filtros + foto + notificaciones + contacto
    Recibir Lote + Confirmar Retiro + Merma
    NO revisión admin + personal
    NO ver mermas de otros operador
```

Server:

```js
user.role === "admin"
```

controla `/users`, `PATCH /mermas`, etc. `GET /mermas` admin todos, operador `reportedBy=user.id`. `GET /lotes` any authenticated. `POST /lotes` any authenticated; `PATCH /lotes` any authenticated. `POST /mermas` any authenticated; `PATCH /mermas` admin. No autoescalación. Gerente sin Editar es decisión de producto UI; servidor PATCH lote no verifica rol admin en implementación actual.

---

## 8. Contratos de prueba / verificación

### 8.1 Automatizadas ejecutadas

```powershell
.\gradlew testDebugUnitTest assembleDebug lintDebug
```

```powershell
cd mock-api
npm test
```

Resultado en este cambio:

```text
Android testDebugUnitTest   24 pruebas / 24, 0 fallos
Android assembleDebug       BUILD SUCCESSFUL
Android lintDebug           BUILD SUCCESSFUL
API npm test                11 pruebas / 11, 0 fallos
```

Pruebas añadidas/actualizadas:

- `UpdateBatchUseCaseTest` — campos válidos + trim + rechazo antes de API.
- `FefoDashboardViewModelTest` — constructor `UpdateBatchUseCase`, repository `updateBatch`.
- `ReceiveBatchUseCaseTest` — repository `updateBatch`, no afecta recepción.
- Fake repositories implementan `updateBatch`.
- API `foto de lote compartida llega a otro usuario como data image`.
- API `edición de lote valida campos y conserva evidencia`.
- `BatchDetailsDialog`, `BatchEditDialog`, `BatchPhoto`, `NotificationsScreen`, `NotificationsViewModel`, `AppNotificationDao`, `AppNotificationEntity`, migration compilan.
- FCM server `render` diagnóstico no test permanente nuevo; verificación con token inválido + logs + eventos.
- Se intentó prueba JVM `Bitmap`, pero **no se incluye**; `android.graphics.Bitmap` no mocked; no se añade Robolectric. Conversión Bitmap requiere dispositivo/instrumentación. No se cuenta como test fallido final.

### 8.2 Render verificado

```text
Render commit 725d1d4 Live
POST /lotes Operador photoUri=data:image/jpeg;base64...
GET /lotes Gerente SharedImage=true
PATCH /lotes/{id} isWithdrawn cleanup=true
POST /mermas Gerente? No; Operador + GET Gerente + PATCH Gerente verificados
Render POST /mermas evento + Firebase INVALID_ARGUMENT token inválido
Render PATCH Merma aprobada evento; Sin dispositivos si reportedBy no registrado
```

Render test `render-shared-photo-check` se marca `isWithdrawn`, no `DELETE` existe. `render-shrinkage-push-check` se `APPROVED`, no delete shrinkage; instancia Render Free ephemeral. No test `render-invalid-shrinkage-check`, se intenta `DELETE` invalid token.

### 8.3 No verificado / no disponible

- No `adb`; no screenshot Android real ni test en dos dispositivos reales.
- No app `.apk` instalada en Android Studio por `adb`.
- No test foto real `FileProvider` + cámara + `ContentResolver` en dispositivo; conversión código + servidor + app build.
- No test `Bitmap` unitario sin instrumentación.
- No recepción FCM real con token FCM válido; invalid token rechazado por Firebase; historial requiere `onMessageReceived`.
- FCM data-only cambio no re-test en dispositivo real. Checkpoint inicial verificó FCM `notification` + data en `Pixel_9`, no equivalente actual.
- No test background/foreground todos estados, physical Android, Firebase console test con data payload en app background, `role`, etc.
- No server instrumented + migration test + Room device test.
- No FCM retry, no durable delivery.
- No object storage real, no production HTTPS custom domain, no Render persistent, no PostgreSQL, no scan, no backups.
- No `PATCH` `photoUri`, no replace photo, no product catalog, no stock adjust, no OCR, no audio sharing, no shrinkage image in shrinkage UI.

---

## 9. Cómo probar manualmente en Android Studio

**Cross-device image**

1. Recompilar / reinstalar commit actual.
2. Press Run.
3. Operador inicia sesión + **Recibir Lote** + tomar foto + GPS + caducidad + cantidad + guardar.
4. Gerente inicia sesión en otro dispositivo + dashboard + **Detalles**.
5. Confirmar imagen + datos + rol Gerente sin **Editar**.
6. Operador en su dispositivo pulsa **Editar** en otro lote sincronizado; corregir `productName`, `batchCode`, `expirationDate`, `quantity`; DatePicker; Guardar.
7. Confirmar `photoUri`, GPS, `branchName`, `isWithdrawn` preservados.
8. Filtrar `Por vencer`, `Caducados`, `Vigentes`, `Todos`. Requiere `render` + `app/google-services` etc. no para imagen base64, sí backend API + session.
9. Condición foto: cache original accesible al momento `POST`; foto publicada antes del cambio con `content://` no se reconstruye.
10. Si `POST` falla por servidor inaccesible, lote `PENDING`; reintento `loadInventory` con cache aún disponible + API accesible. Si cache se perdió, no hay imagen que subir.

**Notifications**

1. `POST_NOTIFICATIONS`, canal `fefo_alerts`, sesión.
2. Verificar `POST /devices`.
3. Operador crear merma con foto + audio + motivo + observación.
4. Gerente recibir `Nueva merma pendiente`.
5. Panel Android descartar / `setAutoCancel`.
6. Botón dashboard **Notificaciones**; ver card no leída; abrir; `readAt`.
7. Volver historial ver leída; `Marcar todas`.
8. Gerente aprobar/rechazar; Operador recibir `Merma aprobada/rechazada`.
9. `farmastock://...`, route correcto, admin-only, logout/re-login `POST/DELETE`.

Render logs `[push]`.

---

## 10. Pendientes honestos / producción

- **Evidence de merma:** no imagen merma en review, no audio playback, no upload `.m4a`, no upload foto merma.
- **Durable object storage:** foto lote base64 no es mejor práctica para producción escalable; mover a S3/GCS/Firebase Storage o disk + URLs; persistent DB; `ContentResolver` copiar bytes a almacenamiento app-private si contenido original se puede perder antes retry.
- **Image processing:** thumbnail server, formato WEBP/JPEG, EXIF orientation, size checks, antivirus scan, `ContentResolver`, remote image loader `Coil`, `Content-Length`, `Cache`.
- **Editing:** editar foto, reemplazar foto, editar GPS/sucursal, audit log, motivo de cambio, `updatedAt`, `updatedBy`, versionado/lock, conflict resolution, offline edit `PENDING`, undo.
- **Notifications:** per-user history servidor, sync history, delete individual, retention, unread badge, grouping, search, filters, notification sound/style, scheduled FEFO, periodic scan, `FCM retry queue`, `onMessageReceived` test real.
- **Offline:** no cola específica para `PATCH` edición, no cola `DELETE`, no retry image si cache se perdió, no scope por usuario.
- **Server:** `mock-api` JSON no producción; `render.free` no persistent; `POST` photo base64 aumenta JSON `DATA_FILE`; no `POSTGRES`, transactions, rate limit, `audit`, `HTTPS` custom, backups, reset protection.
- **Android testing:** no instrumented tests, no physical, no `adb`.
- **FCM:** actual data-only no test token válido; no OIDC; no service account in repo.
- **UI:** Gerente no edita lote por requisito actual; no professor verify screenshot.
