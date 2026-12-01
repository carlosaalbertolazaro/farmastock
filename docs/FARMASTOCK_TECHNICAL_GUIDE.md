# FarmaStock — guía técnica completa

Esta guía explica **qué es cada parte del proyecto, cómo se conecta, por qué existe y qué responsabilidad tiene**. Está pensada para leerla con el código abierto. Las reglas funcionales están en `FARMASTOCK_BUSINESS_RULES.md`; el contrato backend está en `FARMASTOCK_SARID_API_GUIDE.md` y `farmastock-openapi.yaml`.

## 1. Resumen

FarmaStock transforma el CRUD `IT-INVENTORY` en una app operativa para insumos perecederos. Usa Kotlin + Jetpack Compose Material 3 + Clean Architecture por feature + Hilt + Retrofit 3 + kotlinx.serialization + OkHttp + Room + corrutinas/`StateFlow`, hardware Android propio, Room offline/outbox y FCM.

Rama: `feat/farmastock-mvp`, a partir de `feat/hardware-core`.
Paquete: `com.example.appcrud`.
Application id actual: `com.example.appcrud`.
App label/FarmaStockTheme: `FarmaStock`.
Estructura original `app/` Android + proyecto separado `mock-api/`.
No se requiere renombrar package para usar FarmaStock; cambiar applicationId es una migración de identidad Android aparte y requeriría recrear configuración Firebase/provider.

### Flujo general

```text
Composable
  -> ViewModel (@HiltViewModel)
    -> UseCase (operator invoke)
      -> Repository (interfaz domain)
        -> RepositoryImpl (data)
          -> RemoteDataSource/Retrofit API
          -> LocalDataSource Room
          -> hardware core si corresponde
```

Unidireccional inverso:

```text
Room / API / Android hardware
-> DTO / Android types
-> mapper
-> domain model
-> Result / Flow
-> UseCase
-> ViewModel
-> immutable UiState
-> StateFlow
-> collectAsStateWithLifecycle
```

## 2. Reglas no negociables de arquitectura

1. **domain no conoce Retrofit, Room, Android Compose ni DTO.** En hardware se usan tipos Android `Uri`/`Context` en sus bordes públicos, pero no se llevan clases Android a las features. `Batch`, `ShrinkageReport`, `AuthSession`, `ContactMessage`, `StaffMember`, `DeviceLocation`, `CapturedPhoto`, `AudioRecording` son modelos propios.
2. **DTO no sale de data.** Clases `@Serializable ...Dto` se mapean a domain. No hay DTO del CRUD antiguo; no modificar DTOs de red para reflejar UI.
3. **Repository domain es contrato.** `RepositoryImpl` implementa detalles de API/Room/offline.
4. **ViewModel no recibe Repository.** Constructor inyecta solo UseCases + `SavedStateHandle` para argumentos de navegación. No repository imports.
5. **Composable no tiene lógica de negocio.** No hardware directo, no Retrofit, no Room, no SQL, no validación de negocio. Envía eventos y renderiza `UiState`. La única validación visual es estado `enabled`; la real está en UseCase/repository.
6. **Estado inmutable.** `UiState` data class; `MutableStateFlow` privado `_uiState`; público `StateFlow` `.asStateFlow()`; `.update { it.copy(...) }`; Compose `collectAsStateWithLifecycle`.
7. **Toda lista/detalle soporta carga, vacío, error + reintentar y offline cuando cacheada.** `isLoading`, `isOffline`, `errorMessage`, `onRetry`.
8. **Result seguro.** Operaciones puntuales devuelven `Result`, no exponer excepción inesperada a Compose. Offline-first convierte error remoto en caché/pending con banner; contacto no da éxito remoto sin respuesta.
9. **DI por Hilt.** `@HiltAndroidApp`, `@AndroidEntryPoint`, `@HiltViewModel`, `@Inject constructor`, `@Module`, `@InstallIn`, `@Binds`, `@Provides`, `@Singleton`, `@ApplicationContext`. No `AppContainer`, `AppViewModelFactory`, Gson ni inyección Activity.
10. **Core hardware no se borra.** Conservar casos de uso existentes y paquete `core/hardware`.
11. **401 global.** Cualquier token inválido limpia sesión, no queda backstack autenticado.
12. **Rol backend.** Navegación por rol es UX; seguridad backend `authorizeRole`.
13. **Liberación.** `DisposableEffect.onDispose`, `callbackFlow.awaitClose`, `release()`, cámara temporal cleanup, FCM scope cancel/Room independiente.
14. **Separación data offline.** No usar Room en Composable; solo `FefoRepository`.
15. **Sin secretos hardcode.** Cuentas `Admin123*` etc son solo mock local. No token/service account DB en Git. `SessionStorage` no cifra actualmente (limitación).

## 3. Gradle y build

Archivos:

- `settings.gradle.kts`: `rootProject.name=FarmaStock`, plugin repositories, `:app`.
- `build.gradle.kts`: plugins `com.android.application`, Kotlin Compose, Kotlin Serialization, KSP, Hilt `apply false`.
- `app/build.gradle.kts`: namespace/app id, minSdk 26, compileSdk 37, targetSdk 34, Java 11 bytecode + Kotlin JVM 17, Compose, BuildConfig.
- `gradle/libs.versions.toml`: versiones centralizadas; no versiones hardcode en app.
- `gradle/wrapper`: Gradle wrapper.

Dependencias clave:

```text
Hilt 2.60.1 + KSP + hilt-navigation-compose
Retrofit 3.0.0 + converter-kotlinx-serialization + OkHttp + kotlinx-serialization-json
Room runtime/ktx 2.8.5 + room-compiler KSP
kotlinx-coroutines-android
play-services-location
androidx.core/FileProvider
Firebase BoM + firebase-messaging
Compose BOM + Material3 + lifecycle-runtime-compose + navigation-compose
```

No Gson. Retrofit antiguo `retrofit-converter-gson` eliminado.
`API_BASE_URL` es la propiedad Gradle real, no `PAPI_BASE_URL`; sintaxis `-PAPI_BASE_URL=...`.
Local default `http://10.0.2.2:3000/`.
Producción `-PAPI_BASE_URL=https://.../`.
Reconstruir APK tras cambio.
`app/src/main/res/xml/network_security_config.xml`: release HTTP solo dominios locales específicos; `app/src/debug/...`: HTTP debug amplio.
`app/src/main/res/xml/file_paths.xml`: FileProvider `cache-path images/`.
`app/src/main/AndroidManifest.xml`: permisos, hardware optional, `@HiltAndroidApp`, FileProvider no exported + grant, FCM service, deep link.

## 4. Árbol de carpetas

```text
app/src/main/java/com/example/appcrud/
  MainApplication.kt
  MainActivity.kt
  core/
    hardware/
      camera/{data,domain/model,domain/repository,domain/usecase,di}
      location/{data,domain/model,domain/repository,domain/usecase,di}
      audio/{data,domain/model,domain/repository,domain/usecase,di}
    network/{NetworkModule,AuthInterceptor,ApiCall}
    storage/{AppDatabase,BatchDao,ShrinkageDao,BatchEntity,ShrinkageEntity,SessionStorage,StoredSession,StorageModule}
  features/
    auth/{data,domain/model,domain/repository,domain/usecase,presentation/screens,presentation/viewmodel,di}
    fefo/{data,domain/model,domain/repository,domain/usecase,presentation/screens,presentation/viewmodel,di}
    shrinkage/{data,domain/model,domain/repository,domain/usecase,presentation/screens,presentation/viewmodel,di}
    staff/{data,domain/model,domain/repository,domain/usecase,presentation/screens,presentation/viewmodel,di}
    contact/{data,domain/model,domain/repository,domain/usecase,presentation/screens,presentation/viewmodel,di}
    notifications/{data,domain/repository,domain/usecase,di,FarmaStockMessagingService}
  ui/
    components/{PermissionSettingsDialog,StateComponents}
    navigation/AppNavigation
    theme/FarmaStockTheme

app/src/test/java/com/example/appcrud/...
mock-api/{server,reset-data,src,tests,data,README}
docs/
```

CRUD antiguo `domain/Equipo`, `data/dto/EquipoDto`, `HomeScreen`, `EquipoRepository`, `AppContainer`, `AppViewModelFactory` y sus pruebas fueron reemplazados, no usarlos.

## 5. `core/hardware`: qué existe y por qué

### Común

Cada feature sigue `Hardware Android -> DataSource -> RepositoryImpl -> Repository -> UseCase`. DataSource encapsula API Android; RepositoryImpl adapta domain; domain no inyecta DataSource en ViewModel. Hilt `@Singleton` audio comparte exactamente un `AudioRepository`/recorder entre Start/Stop/Release.

### Cámara

Ruta `core/hardware/camera`.

| Archivo | Responsabilidad |
| --- | --- |
| `data/CameraFileDataSource.kt` | Context app; crea `cacheDir/images`; `File.createTempFile("IMG_", ".jpg")`; `FileProvider.getUriForFile(appContext, packageName+".fileprovider", file)`; `CapturedPhoto(uri,filePath)`; borra con canonical path dentro del directorio; `deleteOrphanedTempPhotos(retained)`. No Activity. |
| `data/CameraRepositoryImpl.kt` | `@Inject`, implementa `CameraRepository`, delega dataSource. |
| `domain/model/CapturedPhoto.kt` | `uri` content seguro + `filePath` absoluta. |
| `domain/repository/CameraRepository.kt` | `createPhotoUri`, `deleteTempPhoto`, `deleteOrphanedTempPhotos`. |
| `domain/usecase/CreatePhotoUriUseCase.kt` | `operator invoke(): Result<CapturedPhoto>`. |
| `domain/usecase/DeleteTempPhotoUseCase.kt` | `invoke(path)` y `deleteOrphans(retainedPaths)`. |
| `di/CameraModule.kt` | `@Binds @Singleton CameraRepository`. |

No `TakePicturePreview`. Feature Compose usa `ActivityResultContracts.TakePicture`, no inyecta Activity a DataSource. `content://` no es acceso persistente; no añadir permiso global de storage. Ver `docs/HARDWARE_STUDY_GUIDE.md` para lectura bloque a bloque original.

### Ubicación

Ruta `core/hardware/location`.

| Archivo | Responsabilidad |
| --- | --- |
| `data/LocationDataSource.kt` | app Context; `FusedLocationProviderClient`; check fine/coarse; `suspend getCurrentLocation`; `callbackFlow observeLocation`. |
| `data/LocationRepositoryImpl.kt` | adapta `LocationDataSource`. |
| `domain/model/DeviceLocation.kt` | `latitude`, `longitude`. |
| `domain/repository/LocationRepository.kt` | `suspend getCurrentLocation`, `Flow<Result<DeviceLocation>>`. |
| `domain/usecase/GetCurrentLocationUseCase.kt` | consulta puntual. |
| `domain/usecase/ObserveLocationUseCase.kt` | flujo. |
| `di/LocationModule.kt` | provee Fused, `@Binds`. |

Consulta puntual `suspendCancellableCoroutine`, priority balanced, `CancellationTokenSource`, cancelación; Task success null -> error; failure -> `Result`. Sin permiso exacto `SecurityException("Permiso de ubicación no concedido")`.
Continuo `LocationRequest`, callback `onLocationResult`, `trySend`, errores, **`awaitClose { removeLocationUpdates(callback) }`**, scope cancellation. App actual usa puntual, no continuo UI. `callbackFlow` no sustituye permiso runtime.
`ACCESS_FINE_LOCATION OR ACCESS_COARSE_LOCATION` para operar, pero GPS preciso requiere fine. `ACCESS_COARSE_LOCATION` también declarado. Feature usa `RequestMultiplePermissions`, `LocationManager` no.

### Audio

Ruta `core/hardware/audio`.

| Archivo | Responsabilidad |
| --- | --- |
| `data/AudioRecorderDataSource.kt` | `MediaRecorder`, `cacheDir/audio`, `.m4a`, states, `release`, `deleteRecording`. |
| `data/AudioRepositoryImpl.kt` | domain adapter + release finally; delete safe temporary M4A. |
| `domain/model/AudioRecording.kt` | `filePath`. |
| `domain/repository/AudioRepository.kt` | start/stop/cancel/delete/release. |
| `domain/usecase/StartAudioRecordingUseCase.kt` | iniciar. |
| `domain/usecase/StopAudioRecordingUseCase.kt` | detener resultado. |
| `domain/usecase/CancelAudioRecordingUseCase.kt` | cancelar/borrar (añadido en migración). |
| `domain/usecase/DeleteAudioRecordingUseCase.kt` | borrar temp no enviado (añadido en migración). |
| `domain/usecase/ReleaseAudioRecorderUseCase.kt` | liberar siempre. |
| `di/AudioModule.kt` | `@Binds @Singleton`. |

`MediaRecorder(context)` API31+; `MediaRecorder()` API26-30. Config `MIC`, `MPEG_4`, `AAC`, 128kbps, 44100; `prepare`, `start`, `stop`. No `start` sin prepare; no `stop` sin active; no doble release. `release()` en `finally`, referencia null. `stop()` failure -> Result.failure + archivo incompleto delete + release. cancel delete + release. `RECORD_AUDIO`. `DisposableEffect` llama `viewModel.discardTemporaryMedia` que cancela si graba, release, limpia temporal. UI disable envío mientras graba.

## 6. `core/network`: Retrofit, JWT, errores

- `NetworkModule.kt`: Json `ignoreUnknownKeys=true`, `explicitNulls=false`, `encodeDefaults=true`; `asConverterFactory`; OkHttp 15s timeouts; `addInterceptor(authInterceptor)`; `Retrofit` base `BuildConfig.API_BASE_URL`, `@Singleton`.
- `AuthInterceptor.kt`: `SessionStorage.getToken`, `Authorization Bearer`, no auth header vacía; **HTTP401 clearSession**. No refresh automático. No retry.
- `ApiCall.kt`: `suspend apiCall`, `Result.success`, `HttpException` mapeo 400/401/403/404/5xx, `IOException`, otras; no logs de token; no swallow error con lista vacía. Feature repository puede convertir remoto a outbox/offline explícitamente.
- `BuildConfig` permite base URL sin cambiar Kotlin.
- No `okhttp3.logging.HttpLoggingInterceptor` para no loguear secretos.

## 7. `core/storage`: SharedPreferences y Room

### `SessionStorage`

`@Singleton`, SharedPreferences `farmastock_session`, key `access_token`, `user_email`, `user_role`.
`StoredSession(token,email,role)`.
`sessions: StateFlow<StoredSession?>`, initial read; `saveSession`, `getToken`, `currentSession`, `clearSession`, no public token exposure to domain beyond repository. `apply`, no encryption currently.
No `Conscrypt`/`EncryptedSharedPreferences`, no biometric; producción recomendar revisar protección sesión y revocar tokens.

### `AppDatabase`

`RoomDatabase`, `@Database(entities=[BatchEntity,ShrinkageEntity],version=1,exportSchema=false)`, `farmastock.db`, `batchDao`, `shrinkageDao`, `StorageModule @Provides @Singleton`.
`batches`, `shrinkage_reports`.
No migrations porque v1; producción añadir migrations, no `fallbackToDestructiveMigration`.
No autenticación cacheada offline producción; una sesión previamente persistida puede abrir, backend decide al sincronizar.

### `BatchEntity`

`id PK`, `productName`, `batchCode`, `expirationDate`, `quantity`, `branchName`, `photoUri?`, `latitude?`, `longitude?`, `isWithdrawn`, `syncStatus`, `updatedAt`.
`PENDING` outbox vs `SYNCED`. `observeActiveBatches` `isWithdrawn=0 ORDER BY expirationDate`, Flow. `getPending`, `upsert`, `upsertAll`, `markWithdrawn`, `deleteById`.
No Android Uri/File en DB string.

### `ShrinkageEntity`

`id PK`, `batchId`, `batchLabel`, `reason`, `notes`, `audioFilePath`, `photoUri`, `reviewStatus`, `syncStatus`, `createdAt`.
`observeReports DESC`, `getPending`, `markReviewed`. Pending sync preserves local pending vs remote. No conversion `DTO` persisted; mapper.

## 8. Feature `auth`

### Domain

`AuthSession(token,email,role)`, `UserRole.ADMIN/OPERADOR`, `apiValue=admin/operador`.
`fromApi`: `admin/administrador` admin; all other incl `user`, empty/null operador. Final server exact roles.
`AuthRepository`: `login`, `register`, `getStoredSession`, `observeSession`, `logout`.
Use cases `LoginUseCase`, `RegisterUseCase`, `GetStoredSessionUseCase`, `ObserveSessionUseCase`, `LogoutUseCase`.
Login trim email + valid email/nonblank password. Register valid email + >=6 + confirmation. Register sends role operador; backend repeats.
Register `name` not currently collected. 
`401` clearing repository session occurs in interceptor and repository error remains safe.

### Data

`AuthApi` `@Serializable AuthRequestDto`, `AuthResponseDto`, `AuthUserDto`; `POST login/register`. Only `accessToken`, `user.email`, `user.role`. `apiCall`, requires nonblank token. Save `StoredSession`. `UserRole`. No DTO returned. No password model.
`AuthModule`: `@Binds @Singleton`, `@Provides @Singleton Retrofit.create`.
- `AuthResponse` raw object no `data`.
- Public `LoginScreen`, `RegisterScreen` still available. Staff feature now handles no-seed worker creation.

### Presentation

`LoginViewModel`, `RegisterViewModel`, `SessionViewModel`.
`LoginUiState`, `RegisterUiState`, `SessionUiState`.
`StateFlow`, `viewModelScope`, `MutableStateFlow`, `hiltViewModel`.
`LoginScreen`, `RegisterScreen`, Material3.
`AppNavigation` start destination role; login/register `popUpTo(0)`.
`SessionViewModel` observes repository session.
`LogoutUseCase` + `popUpTo(0)` clear backstack.

## 9. Feature `fefo`

### Domain `Batch.kt`

`Batch`: id/product/batch/expiration/qty/branch/photoUri/lat/lng/isWithdrawn/isSynced.
`BatchDraft`: input no id. `FefoStatus.GREEN/AMBER/RED`. `FefoBatch`: original + days/status.
`FefoPolicy.EXPIRING_SOON_DAYS=30`; `ChronoUnit.DAYS`; LocalDate; no extra stock rule.
`FefoRepository`: observe, refresh, receive, withdraw.

### `FefoUseCases.kt`

- `ObserveBatchesUseCase(today=LocalDate.now())` Flow maps sorted Room + FefoPolicy.
- `RefreshInventoryUseCase`.
- `ReceiveBatchUseCase`: validates product/batch, LocalDate, quantity>0, photoUri, lat/lng; **UUID once**; `Batch` then repository; branch; `Result<Batch>`. `BatchDraft` has no id so stable id created before Room+API.
- `ConfirmPreventiveWithdrawalUseCase`: nonblank id.

### `FefoApi`

`@GET("lotes")`, `@POST("lotes")`, `@PATCH("lotes/{id}")`, `@Serializable BatchDto`, `WithdrawBatchRequestDto`. No Gson.
`toDomain`, `toDto`, `toEntity`, `BatchEntity.toDomain`.
`FefoModule`.
`PHOTO_URI` no evidence upload currently.
`GET` response direct list, no `data`.

### `FefoRepositoryImpl`

Room + API:

- `observeBatches` local active.
- `refreshInventory`: sync pending then GET. Failure preserves cache. Remote upsert. `stillPending` not overwritten. `Result` offline.
- `receiveBatch`: `batch.isSynced=false`, `dao.upsert PENDING`, API POST; on remote success synced same id, on remote failure return local success + pending. **Local storage failure => Result.failure**, not pretend offline success.
- `confirmPreventiveWithdrawal`: mark local first, API patch; success remove; remote failure still local success/pending; local db error failure.
- `syncPendingBatches`: every PENDING; withdrawn patch else POST; success update; failure `allSynchronized=false`, continue.
- No cross-device `revision`, no conflict merge beyond pending-local-wins.

### `FefoDashboardViewModel`

`@HiltViewModel`, only usecases + auth usecases. `FefoDashboardUiState`, `BatchItemUi`. `init` session role + observe + `loadInventory`. `loadInventory`, `confirmPreventiveWithdrawal`, `logout`. State `isAdmin`, `isOffline`, counts, retry. No repository.
No dummy data production; seed only `mock-api`.
`FefoDashboardScreen` + `FefoDashboardContent`, `Scaffold`, TopAppBar, `ExtendedFloatingActionButton`, role hides admin-only operations, `LazyColumn`, `FefoBatchCard`, semáforo. `collectAsStateWithLifecycle`.
Permissions notifications separate. `onNavigateToStaff`.
`BatchReceptionViewModel`: fields, `onProductNameChange`, `onBatchCodeChange`, `onQuantityChange`, `onExpirationDateSelected`, `preparePhotoUri`, `onPhotoCaptured`, `captureCurrentLocation`, `saveAuditedBatch`, `discardTemporaryMedia`. Only hardware/business usecases. Pending photo cleanup. `BatchReceptionScreen`: state, `DatePicker`, `Camera`, `GPS`, `Map`, `PermissionSettingsDialog`, `DisposableEffect`, `LaunchedEffect`, scroll. No inner logic in Composable.

### DatePicker exact

Material3 `DatePickerDialog`, `DatePicker`, `rememberDatePickerState`, `showModeToggle=false`, read-only field + clickable overlay, confirm disabled until selected.
`selectedDateMillis` UTC -> `Instant.ofEpochMilli(selection).atZone(ZoneOffset.UTC).toLocalDate().toString()`.
State output `YYYY-MM-DD`; `ReceiveBatchUseCase` validates; API regex/date DB `DATE`. No manual invalid text. Past/future not rejected so expired lots can be registered; product can add policy later. Prueba `BatchReceptionViewModelTest`: `1_798_761_600_000L -> 2027-01-01`.

## 10. Feature `shrinkage`

### Domain

`ShrinkageReviewStatus.PENDING/APPROVED/REJECTED`; `ShrinkageReport`; `ShrinkageDraft`. `ShrinkageRepository`.
- `SubmitShrinkageReportUseCase`: valid batch, reason, audio, photo; notes optional; **UUID once**; repository; does not auto-approve.
- `ObserveShrinkageReportsUseCase`.
- `RefreshShrinkageReportsUseCase`.
- `ReviewShrinkageReportUseCase`: id; boolean approved -> APPROVED/REJECTED. Backend rechecks admin.
No contact mixing.

### Data

`ShrinkageApi`, DTO `@Serializable`, mapping, `ShrinkageModule`.
`POST /mermas`, `GET`, `PATCH`. `reviewStatus`.
`ShrinkageRepositoryImpl` same Room/outbox semantics; `syncStatus`; `PENDING` report retry doesn't reset remote review; local reviewed pending sync patch. `ShrinkageDao`.
PENDING sync + remote merge preserves pending.

### ViewModels

`ShrinkageReportViewModel`: `SavedStateHandle batchId/batchLabel`, hardware use cases + submit; `ShrinkageUiState`; audio start/stop; recording disables submit; photo create/delete; `releaseAudioResource`; `cancel`; `deleteAudioRecording`; `discardTemporaryMedia`; `DisposableEffect`.
`ShrinkageReportScreen`: two reasons (`Cadena de frío`, `Empaque dañado`), notes, `.m4a`, photo, permissions/settings, release, no output inside composable.
`ShrinkageReviewViewModel`, `ShrinkageReviewScreen`: admin-only route; loading/empty/error/retry/offline; approve/reject. Admin uses review, operator no review button/route UI.

## 11. Feature `staff` — trabajadores sin seed

Roles exactly `admin` + `operador`. Not `user`, not `trabajador` role.
Domain `StaffMember`, `StaffRepository`, `CreateStaffMemberUseCase`.
Use case validates name>=2, email, temporaryPassword>=6, preserves selected `UserRole`. ViewModel `StaffViewModel` + `StaffUiState`, checks confirmation. `StaffManagementScreen` admin route.
Data `StaffApi @POST("users")`, `@Serializable`, `StaffRepositoryImpl`, `StaffModule`.
Mock/API `POST /users` admin only; `GET /users` admin. `mustChangePassword` recommended + `POST /users/me/password` recommended **not implemented Android/backend actual**.
Created user not auto-login; current admin session stays. First admin bootstrap securely. No seed worker requirement.
Temporary password cannot be hardcoded in production; deliver securely and enforce rotation backend if used.

## 12. Feature `contact`

Domain `ContactMessage`, `ContactRepository`, `SendContactMessageUseCase`.
Subject trim >=3, message >=10, server repeats.
Data `POST /contacto`, DTO, `ContactModule`.
`ContactViewModel`, `ContactUiState`, `ContactScreen`.
Only show success after 2xx; no offline contact outbox current. 
Native intents independently `ACTION_SENDTO mailto`, `ACTION_DIAL tel`, `ACTION_VIEW https://wa.me`, `resolveActivity`, `Uri.encode`. No extra tel/mail permission.
Hardcoded `soporte@farmastock.mx`, `+529611234567` currently demo; configure real support.
## 13. Feature `notifications`

- `@AndroidEntryPoint FarmaStockMessagingService : FirebaseMessagingService`.
- `onCreate NotificationChannel fefo_alerts`, importance HIGH.
- `onNewToken -> RegisterDeviceTokenUseCase -> DeviceRepository -> POST /devices`; `CoroutineScope SupervisorJob IO`, cancel onDestroy; no unauthenticated requirement but API 401 handled.
- `onMessageReceived`, title/body data fallback, `BigTextStyle`, `PendingIntent.FLAG_IMMUTABLE|UPDATE_CURRENT`, notification id, autoCancel, `R.mipmap`.
- `POST_NOTIFICATIONS`, `isPermissionPermanentlyDenied`, `Settings.ACTION_APPLICATION_DETAILS_SETTINGS`.
- `farmastock://dashboard`, `farmastock://shrinkage/{batchId}`, manifest BROWSABLE, Nav `navDeepLink`.
- `NotificationModule`, `DeviceRepositoryImpl`, `NotificationApi`.
- `google-services.json` + Firebase Admin backend required. `mock-api POST /devices` only records, does not send FCM. No DELETE currently; production recommended.
- app must run after FCM token renewal; no secret in repo.

## 14. Navigation

`AppNavigation` `NavHost`, `hiltViewModel`, `rememberNavController`, `navArgument`, `navDeepLink`.
Routes:
`login`, `register`, `admin/dashboard`, `operador/dashboard`, `lotes/recepcion`, `mermas/reporte/{batchId}?batchLabel={batchLabel}`, `mermas/revision`, `contacto`, `admin/staff`, FCM deep links. `Uri.encode(batchLabel)`.
`UserRole.dashboardRoute`, `replaceAll popUpTo(0)`.
On null session protected -> Login. No `context` passed; `MainActivity` no manual DI. Logout clear stack.
## 15. UI shared + permissions

`FarmaStockTheme.kt` exact palette `#00695C`, `#004D40`, `#E0F2F1`, `#00251A`, `#F4F7F6`, white, `#102027`, `#546E7A`, FEFO `#E8F5E9/#1B5E20`, `#FFF3E0/#E65100`, `#FFEBEE/#C62828`; `FarmaTypography`.
Shared `OfflineBanner`, `ErrorRetryCard`, `EmptyState`.
`PermissionSettingsDialog`; `isPermissionPermanentlyDenied(context,permissions)` uses `ActivityCompat.shouldShowRequestPermissionRationale` **after a request**, rationale vs permanent; `Settings`. No permission request in ViewModel.
- `CAMERA`
- `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`
- `RECORD_AUDIO`
- `POST_NOTIFICATIONS` API33+
No `READ_EXTERNAL_STORAGE`; FileProvider only.
Runtime request in context, permanent settings action, state recheck suggested production, optional hardware.
## 16. `MainApplication` / `MainActivity`

`MainApplication @HiltAndroidApp`, no manual appContainer. `MainActivity @AndroidEntryPoint`, `FarmaStockTheme`, `AppNavigation`, exported launcher + deep links. `@AndroidEntryPoint` service separately.
## 17. `mock-api`

Node20+ no dependency. `server.js`, `reset-data`, `JsonStore` atomic JSON, temp `data/db.json`, `createSeedData`, routes. Health. local credentials only. `npm start`, `npm test`, `npm run reset`, `PORT`. Emulator/fisico config. CORS. Temporary evidence not uploaded. Read `mock-api/README.md`.
Final Sarid API does not require mock. 
## 18. DI modules map

| Module | Scope/binding |
| --- | --- |
| CameraModule | bind CameraRepository, constructor DataSource, app Context |
| LocationModule | provide Fused + bind LocationRepository |
| AudioModule | bind singleton AudioRepository |
| NetworkModule | Json/OkHttp/Retrofit/AuthInterceptor |
| StorageModule | DB/DAOs; SessionStorage @Singleton |
| AuthModule | bind + AuthApi |
| FefoModule | bind + FefoApi |
| ShrinkageModule | bind + ShrinkageApi |
| StaffModule | bind + StaffApi |
| ContactModule | bind + ContactApi |
| NotificationsModule | bind + NotificationApi |
SingletonComponent. No qualifiers duplicate `Fused`. Use cases unscoped because repo singleton.
## 19. Tests

### Android JUnit4 current

Existing 10 hardware tests retained.
- Camera 3: create photo file+URI, delete, orphan.
- Location 2: no permission puntual/flow SecurityException.
- Audio 5: start-stop-release, invalid stop, prepare error, stop error, cancel. (Added delete method has no dedicated new test but remains same safe logic.)
- ReceiveBatchUseCaseTest 3.
- BatchReceptionViewModelTest 1 DatePicker UTC.
- FefoDashboardViewModelTest 3.
- SubmitShrinkageReportUseCaseTest 3.
- CreateStaffMemberUseCaseTest 2.
Total current Android **22** (`testDebugUnitTest` actual count checked: 22 tests, 0 failures). No screen instrumentation test; no Room device test.
### Mock API Node test current

7 integration tests including staff no-seed. 6+1. API local totals independent.
### Commands

```powershell
$env:JAVA_HOME="C:\Users\Gigan\AppData\Local\Programs\Android Studio\jbr"
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew installDebug
cd mock-api; npm test
```

Original requested `C:\Program Files\Android\Android Studio\jbr` only if exists; fallback actual JBR.
## 20. Limitations / production backlog

- API production not final; backend contract new endpoints pending Sarid.
- **Evidence is local string.** `content://`, cache M4A not uploaded. No multipart. Current local API stores path, not bytes. Production implement `/evidencias` multipart or signed URL + persistent URLs + ContentResolver. Photo/audio may be cleared by OS. No remote deletion.
- Offline only previously cached Room, no account offline fresh; no WorkManager scheduler; sync occurs `loadInventory`/`refreshReports`, no periodic background sync; no network callback auto refresh. Pending remote calls sequential.
- Outbox simple no robust server conflict resolution, no `revision`, no `updatedAt` client send, no retry backoff/max, no dedupe server guarantee; stable UUID helps but backend must upsert. Contact not offline. Local pending protected but multi-device semantics need API.
- No pagination/search/branch multi-user filtering UI; app branch fixed `Sucursal Centro`; admin global list server can enforce. Sorting local date.
- `isSynced` server state not production full audit. No field `updatedAt` sent in app.
- `SessionStorage` plain SharedPreferences; no token encryption/refresh/revocation/remote logout current. `targetSdk34` production check Android latest; debug cleartext not release.
- No admin `mustChangePassword` UI enforcement; staff production recommended flow. No staff edit/delete UI. No public admin registration.
- No admin `POST /evidencias`, no FCM actual without Firebase config. `POST /devices` no DELETE current. No notification preferences, quiet hours, scheduled expiry notifications current. Deep links require backend payload.
- No CameraX preview in app, only system camera full-screen; no image editing/compression/quality selection; no map preview; no location continuous UI. `TakePicture` temp file. 
- No `DisposableEffect` for `ObserveLocationUseCase` GPS app because not used; core callbackFlow supports it; ViewModel should cancel observe Job.
- Camera temp cleanup cancels unsubmitted, but saved local `content://` cache paths can expire before remote upload.
- `apiCall` doesn't expose server `error` body to UI. Android `CancellationException` not specially rethrown in `apiCall`; coroutine caller scopes standard; production review.
- Role model simple, no branch assignments, approvals workflows beyond merma, audit actor details server.
- No instrumented/Compose UI tests, Room migrations tests, Android hardware real-device tests, Hilt test modules, FCM integration tests current.
- No Room shrinkage UI offline label; Room always stores, offline banner only where implemented; requirement interpreted data availability not all pages identical banner.
- Admin role cannot edit catalog external current, no extra admin-only hardening in app beyond server.
- `POST /register` public actual; production can disable. Register no `name` UI.
- App labels/theme `AppCrudTheme` removed, manifest `Theme.AppCrud` resources can retain style name though app label FarmaStock.
- No commit/push performed.

## 21. What each `core/hardware` original use case does

Camera: CreatePhotoUri, DeleteTempPhoto.
Location: GetCurrentLocation, ObserveLocation.
Audio: StartAudioRecording, StopAudioRecording, ReleaseAudioRecorder; migration adds CancelAudioRecording/DeleteAudioRecording.
No hardware repository changed name; `AudioRepository` extended non-breakingly adding deleteRecording method; existing calls still work. All constructors remain @Inject.
## 22. Recommended study order

1. Theme + AppNavigation + MainActivity.
2. UiState/StateFlow + Compose collect.
3. Domain model + Repository + UseCase.
4. `apiCall`, DTO mapper, `NetworkModule`, auth/401.
5. RepositoryImpl + Room merge/outbox.
6. FefoPolicy + ReceiveBatch + screen.
7. DatePicker conversion.
8. Shrinkage + staff.
9. hardware original guide + callbackFlow/release/permissions.
10. FCM + API.
11. tests + known limitations.
