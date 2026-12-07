# Guía de estudio para examen: FarmaStock

**Enfoque:** explicar el código y relacionarlo con el problema de negocio.  
**Proyecto:** FarmaStock · `feat/farmastock-mvp`  
**Objetivo de estudio:** poder seguir un flujo desde la pantalla hasta Room/API/hardware y explicar qué está implementado, por qué y cuáles son sus límites.

> **Importante:** no memorices una frase como si la app hiciera automatización que aún no existe. Responde siempre en dos partes: **“Hoy el código hace…”** y, si preguntan por producción, **“Para completarlo falta…”**.

---

## 1. Explicación del producto en 30 segundos

FarmaStock ayuda a una farmacia, clínica o almacén a registrar lotes de insumos perecederos, priorizar su salida por FEFO, documentar la recepción con una foto y una ubicación, y reportar mermas con audio/foto. Hay dos roles: `admin` (gerente) y `operador` (almacén). Room conserva datos y cambios locales cuando falta red; Hilt conecta dependencias y Clean Architecture separa UI, negocio, datos y hardware.

### La respuesta más importante sobre caducidad

**La app no descubre ni lee automáticamente la fecha.** El operador revisa el envase y selecciona la fecha de caducidad impresa por el fabricante. La app valida y guarda ese día como `YYYY-MM-DD`; después calcula los días restantes con la fecha actual del dispositivo y aplica un semáforo FEFO. La persona y la organización son responsables de registrar y verificar la fecha. La foto no se procesa con OCR ni IA.

---

## 2. Cómo explicar cualquier parte del código

Usa este orden para responder:

1. **Problema:** ¿qué tarea real se intenta resolver?
2. **Responsable:** ¿qué usuario realiza o aprueba la tarea?
3. **Entrada:** ¿qué dato/permiso/hardware necesita?
4. **Regla:** ¿qué valida o calcula el dominio?
5. **Persistencia:** ¿qué queda en Room y qué llega a la API?
6. **Resultado:** ¿qué ve la persona en la UI?
7. **Límite:** ¿qué no hace todavía?

Ejemplo: “El operador recibe un lote. Introduce producto, código, cantidad y selecciona la caducidad impresa. Se requiere una foto y coordenadas. `ReceiveBatchUseCase` valida datos; `FefoRepositoryImpl` guarda primero en Room y después intenta el `POST`. La UI muestra éxito local o error según el estado. No estamos leyendo la fecha de la foto ni subiendo los bytes de la foto al servidor todavía.”

---

## 3. Mapa mental de la arquitectura

```text
Composable (pantalla)
  -> ViewModel (UiState, eventos, corrutinas)
    -> UseCase (acción/regla de negocio)
      -> Repository (interfaz domain)
        -> RepositoryImpl (data)
          -> API Retrofit / DAO Room / DataSource Android
```

Resultado que regresa:

```text
Android / Room / API
  -> DataSource o DTO
    -> mapper
      -> modelo domain
        -> Repository
          -> UseCase
            -> ViewModel
              -> StateFlow<UiState>
                -> collectAsStateWithLifecycle()
```

### Qué significa cada capa

| Capa | Responsabilidad | Ejemplo |
|---|---|---|
| `presentation/screens` | Renderiza interfaz y envía eventos. No contiene SQL ni reglas de negocio. | `FefoDashboardScreen.kt` |
| `presentation/viewmodel` | Mantiene `UiState`, lanza corrutinas y coordina casos de uso. | `FefoDashboardViewModel.kt` |
| `domain/usecase` | Expresa una acción del negocio y valida reglas. Usa `operator fun invoke`. | `ReceiveBatchUseCase` |
| `domain/model` | Modelos propios, independientes de Retrofit/Room. | `Batch`, `ShrinkageReport` |
| `domain/repository` | Contrato de operaciones que necesita el dominio. | `FefoRepository` |
| `data` | DTOs, mappers, APIs y `RepositoryImpl`; integra remoto/local. | `FefoRepositoryImpl` |
| `core/storage` | Room, DAO, entidades y sesión. | `BatchDao`, `BatchEntity` |
| `core/network` | Retrofit, OkHttp, JWT y errores HTTP. | `NetworkModule`, `AuthInterceptor` |
| `core/hardware` | Encapsula cámara, GPS y micrófono Android. | `LocationDataSource` |
| `di` | Conecta implementaciones y contratos con Hilt. | `FefoModule` |

### Por qué separar DataSource de RepositoryImpl

- **DataSource:** cómo hablar con una fuente concreta, como Android, Retrofit o Room.
- **RepositoryImpl:** cómo cumplir el contrato del dominio, decidir online/offline, combinar datos, mapear modelos y sincronizar.
- **Repository (interfaz):** qué operación requiere el dominio sin saber la tecnología.

Un ViewModel depende de UseCases, no de `Retrofit`, `DAO`, `MediaRecorder` ni `Activity`.

---

## 4. Hilt, ViewModel y estado Compose

### Hilt

- `MainApplication.kt`: `@HiltAndroidApp` inicia el contenedor.
- `MainActivity.kt`: `@AndroidEntryPoint` habilita inyección en Activity.
- ViewModels: `@HiltViewModel` + constructor `@Inject`.
- Módulos: `@Module`, `@InstallIn(SingletonComponent::class)`, `@Binds` para Repository y `@Provides` para Retrofit, Room o servicios Android.
- `@ApplicationContext` evita retener una Activity dentro de un objeto de larga vida.

### `StateFlow`

```kotlin
private val _uiState = MutableStateFlow(FefoDashboardUiState())
val uiState: StateFlow<FefoDashboardUiState> = _uiState.asStateFlow()

_uiState.update { it.copy(isLoading = true) }
```

- `_uiState` es privado y modificable.
- `uiState` es público y de solo lectura para Compose.
- `copy` crea un estado nuevo e inmutable.
- `collectAsStateWithLifecycle()` detiene/reanuda la recolección de UI según ciclo de vida.
- Los cambios de pantalla se comunican por callbacks/eventos; no se muta UI desde el Repository.

---

## 5. Caducidad: código exacto y una pregunta profunda

### 5.1 ¿De dónde viene `expirationDate`?

1. Fabricante imprime caducidad en el envase.
2. Operador la verifica físicamente.
3. En `BatchReceptionScreen.kt` toca el campo “Caducidad”.
4. Material 3 `DatePickerDialog` devuelve `selectedDateMillis`.
5. `BatchReceptionViewModel.onExpirationDateSelected()` convierte ese instante a `LocalDate` UTC y lo escribe en `UiState` como `YYYY-MM-DD`.
6. `ReceiveBatchUseCase` vuelve a validar con `LocalDate.parse` antes de guardar.

Código representativo:

```kotlin
val isoDate = Instant.ofEpochMilli(selection)
    .atZone(ZoneOffset.UTC)
    .toLocalDate()
    .toString()
```

El UTC se usa para que la selección del calendario no cambie de día por la zona horaria al convertir los milisegundos. La caducidad es un día calendario, no un instante con hora.

### 5.2 ¿Quién saca la fecha de hoy?

**No es el ViewModel.** `FefoDashboardViewModel` llama `observeBatches()`. El caso de uso contiene:

```kotlin
operator fun invoke(today: LocalDate = LocalDate.now()): Flow<List<FefoBatch>> =
    repository.observeBatches().map { batches ->
        batches.map { batch -> FefoPolicy.evaluate(batch, today) }
    }
```

- `LocalDate.now()` toma la fecha del reloj del dispositivo Android.
- Usa la zona horaria predeterminada del dispositivo; no se fuerza UTC.
- No usa GPS, red, foto ni fecha del servidor.
- `FefoPolicy.evaluate()` compara esa fecha con `expirationDate`.
- `System.currentTimeMillis()` aparece en otros lugares para timestamps o nombres temporales; no es la fuente de FEFO.

**Detalle importante si el profesor profundiza:** el valor `today` se obtiene una vez al invocar `ObserveBatchesUseCase`; el `Flow.map` lo captura. Si Room emite otra lista después, se vuelve a evaluar el semáforo, pero se sigue usando ese mismo `today`. El ViewModel no tiene un timer de medianoche ni vuelve a invocar automáticamente el caso de uso al cambiar el día. Reabrir/recrear la observación o implementar una señal/ticker de fecha recalcularía con un `today` nuevo.

**Limitación del MVP:** si el reloj del teléfono está mal, el semáforo puede estar mal; tampoco existe notificación programada de caducidad. En producción conviene definir la zona horaria de la sucursal, validar fecha en servidor y agregar refresco diario/scheduler.

### 5.3 FEFO exacto

En `Batch.kt`, `FefoPolicy` usa `ChronoUnit.DAYS.between(today, LocalDate.parse(expirationDate))`:

```text
daysRemaining < 0              -> RED
0 <= daysRemaining <= 30       -> AMBER
daysRemaining > 30             -> GREEN
```

| Ejemplo (hoy = 2026-12-03) | Días | Semáforo |
|---|---:|---|
| 2026-12-02 | -1 | Rojo |
| 2026-12-03 | 0 | Ámbar |
| 2026-12-04 | 1 | Ámbar |
| 2027-01-02 | 30 | Ámbar |
| 2027-01-03 | 31 | Verde |

- `EXPIRING_SOON_DAYS = 30` es una regla del MVP.
- Un medicamento que caduca hoy es ámbar; pasa a rojo al siguiente día calendario.
- Los lotes se ordenan por fecha ascendente: primero el que vence antes.
- `quantity` no modifica el color.
- `isWithdrawn=true` lo excluye de la lista activa; no borra el historial.
- El semáforo ayuda a priorizar; no certifica que el medicamento sea seguro.

---

## 6. Flujo que conviene saber dibujar en el examen

### Recepción de lote

```text
Operador -> Dashboard -> Recibir lote
 -> producto + batchCode + cantidad
 -> DatePicker -> expirationDate ISO
 -> pedir CAMERA -> FileProvider URI -> cámara
 -> pedir fine/coarse -> FusedLocationProviderClient
 -> ReceiveBatchUseCase valida
 -> UUID estable + Batch
 -> Room PENDING
 -> POST /lotes
 -> si 2xx: SYNCED; si red falla: conservar local y pendiente
 -> dashboard observa Room -> FefoPolicy -> UiState -> Compose
```

Reglas obligatorias del caso de uso:

- Producto no vacío.
- `batchCode` no vacío.
- Cantidad > 0.
- Fecha válida `YYYY-MM-DD`.
- Foto obligatoria.
- Latitud y longitud disponibles.
- El UUID se crea una sola vez para que los reintentos no dupliquen el lote.

### Retiro preventivo

```text
Card AMBER/RED -> operador confirma
 -> DAO marca isWithdrawn + PENDING
 -> PATCH /lotes/{id} {isWithdrawn:true}
 -> si API confirma: se limpia fila local
 -> si falla: queda pendiente para retry
```

Retiro, borrado físico y merma son cosas distintas.

### Merma

```text
Operador -> lote -> motivo + notas opcionales
 -> micrófono .m4a + foto obligatoria
 -> Room PENDING -> POST /mermas
 -> admin GET -> Aprobar/Rechazar
 -> PATCH /mermas/{id}
```

El operador reporta; el admin decide. `reviewStatus` (PENDING/APPROVED/REJECTED) no es lo mismo que `syncStatus` (PENDING/SYNCED).

---

## 7. Permisos y hardware

| Permiso | Para qué | Qué NO significa |
|---|---|---|
| `CAMERA` | Fotografiar empaque/daño. | No analiza automáticamente la fecha. |
| `ACCESS_FINE_LOCATION` | Permitir ubicación precisa. | No garantiza exactitud ni autenticidad. |
| `ACCESS_COARSE_LOCATION` | Alternativa aproximada. | No debe describirse como GPS preciso. |
| `RECORD_AUDIO` | Grabar nota real `.m4a`. | No es transcripción ni speech-to-text. |
| `POST_NOTIFICATIONS` | Mostrar FCM en Android 13+. | No hace que backend envíe FCM automáticamente. |

### Cámara

- `CameraFileDataSource`: archivo temporal `cacheDir/images` + `FileProvider` `content://`.
- UI usa `ActivityResultContracts.TakePicture`; no `TakePicturePreview`.
- No inyectar una `Activity` en DataSource/Repository.
- Cancelar la captura elimina temporal.
- `content://` no es URL que un servidor pueda leer. Producción necesita subir bytes y persistir URL.

### Ubicación

- `LocationDataSource` comprueba permisos antes de llamar a Google Play Services.
- Consulta puntual: `getCurrentLocation`, suspendida con `suspendCancellableCoroutine`.
- Prioridad actual: `PRIORITY_BALANCED_POWER_ACCURACY`; equilibrio batería/precisión, no precisión máxima.
- Si faltan permisos: `Result.failure(SecurityException("Permiso de ubicación no concedido"))`.
- Flujo continuo está preparado con `callbackFlow`; `awaitClose` llama `removeLocationUpdates`.
- La pantalla actual usa consulta puntual; no ubicación en background.
- Fine permite mayor precisión que coarse, pero la ubicación depende de señal, ajustes y dispositivo.

### Micrófono

- `MediaRecorder(context)` API 31+; `MediaRecorder()` en versiones anteriores.
- Configura `MIC`, `MPEG_4`, `AAC`, `prepare()`, `start()`.
- `.m4a` temporal en `cacheDir/audio`.
- `stop/cancel/fallo` liberan con `try/finally`; referencias se ponen en `null`.
- `DisposableEffect` ayuda a liberar al salir de la pantalla.
- No se sube el archivo de audio al backend en el MVP.

### Denegación permanente

Se usa `shouldShowRequestPermissionRationale` tras intentar pedir permiso. Cuando ya no se puede volver a solicitar, explicar el uso y ofrecer `Settings.ACTION_APPLICATION_DETAILS_SETTINGS`. Denegar el permiso no debe cerrar la app ni ejecutar la función protegida.

---

## 8. Roles, autenticación, API y seguridad

### Roles

| `admin` | `operador` |
|---|---|
| Gerente/jefe de compras. Ve alertas, revisa mermas y crea personal. | Almacenista. Recibe lotes, confirma retiros y reporta mermas. |
| Puede aprobar o rechazar merma. | No puede aprobar ni crear personal. |
| No se crea desde registro público. Primer admin se aprovisiona de forma segura fuera del endpoint. | Registro público actual siempre debe asignar `operador`; el rol no se elige libremente en `/register`. |

El admin crea empleados en `features/staff` mediante `POST /users`; no se agregan seeds productivos. La API debe validar el rol aunque la UI oculte acciones.

### Sesión y HTTP

- `AuthApi`: `POST /login`, `/register`.
- El backend devuelve `accessToken` y `user.email/role`.
- `AuthRepositoryImpl` valida token, mapea DTO a `AuthSession`, guarda sesión.
- `SessionStorage` conserva token/correo/rol y publica `StateFlow`.
- `AuthInterceptor` agrega `Authorization: Bearer ...`.
- Cualquier 401 de endpoint protegido limpia sesión; `AppNavigation` vuelve a Login con backstack limpio.
- 403 significa falta de rol; no debe borrar sesión.
- No existe renovación automática de refresh token.

### API necesaria

`/login`, `/register`, `/users`, `/lotes`, `/mermas`, `/contacto`, `/devices`. Los lotes/mermas se guardan por UUID idempotente. El backend final de Sarid debe implementarlos con base persistente, HTTPS, JWT seguro, 401/403 y no devolver hashes de contraseña.

---

## 9. Room y operación offline

`BatchEntity` y `ShrinkageEntity` viven en Room. Los cambios empiezan `PENDING` y pasan a `SYNCED` cuando el servidor confirma. El Dashboard observa Room como fuente para UI.

- Sin red + dato cacheado: mostrar dato y banner offline.
- Sin red + sin dato: mostrar error y reintentar.
- Cambios pendientes se vuelven a enviar con el mismo `id`.
- Backend debe hacer upsert idempotente.
- Contacto no tiene outbox offline actual.
- No hay `WorkManager`, retry periódico ni reconciliación avanzada multi-dispositivo.
- Room actual es versión 1; producción necesita migraciones.
- La Mock API es temporal, usa JSON y cuentas públicas de prueba; no usar en producción.

---

## 10. Clean Architecture / Hilt: preguntas de código

### ¿Por qué ViewModel solo recibe UseCases?

El ViewModel es presentación. Los casos de uso ofrecen acciones claras, como `ReceiveBatchUseCase`, y mantienen regla reusable/testable fuera de Compose. Recibir directamente Retrofit/DAO acoplaría UI a infraestructura.

### ¿Por qué `operator fun invoke`?

Permite llamar el caso como función: `receiveBatch(draft)`. El método sigue siendo clase inyectable y fácil de sustituir en pruebas.

### ¿Qué hace `Result<T>`?

Representa éxito o fallo sin forzar a la pantalla a capturar excepciones de API/hardware. El ViewModel actualiza `errorMessage`, `isLoading` y datos según el resultado. No convertir errores en listas vacías.

### ¿Por qué `Flow` para observar lotes?

Room emite una nueva lista cuando cambian filas. `ObserveBatchesUseCase` transforma esa lista a `FefoBatch`; `ViewModel` la colecta en `viewModelScope`; Compose observa `StateFlow`.

### ¿Qué hace Hilt?

Construye objetos y entrega dependencias por constructor. `@Binds` liga contrato→implementación; `@Provides` crea Retrofit/Room/Fused client. `@Singleton` comparte objetos app-scope.

---

## 11. Archivo que debes abrir si el profesor pregunta por tema

| Tema | Código |
|---|---|
| Fecha seleccionada y conversión ISO | `features/fefo/presentation/screens/BatchReceptionScreen.kt`; `BatchReceptionViewModel.kt` |
| Validación de recepción | `features/fefo/domain/usecase/FefoUseCases.kt` (`ReceiveBatchUseCase`) |
| Fecha actual/FEFO | `features/fefo/domain/usecase/FefoUseCases.kt` (`ObserveBatchesUseCase`); `domain/model/Batch.kt` (`FefoPolicy`) |
| UI y semáforo | `features/fefo/presentation/screens/FefoDashboardScreen.kt` |
| Estado/dashboard | `features/fefo/presentation/viewmodel/FefoDashboardViewModel.kt` |
| Room/DAO | `core/storage/BatchEntity.kt`, `BatchDao.kt`, `AppDatabase.kt` |
| Sync offline | `features/fefo/data/FefoRepositoryImpl.kt` |
| JWT/401 | `core/network/AuthInterceptor.kt`, `NetworkModule.kt` |
| Login/rol | `features/auth/data/AuthRepositoryImpl.kt`; `domain/model/AuthSession.kt`; `ui/navigation/AppNavigation.kt` |
| Cámara | `core/hardware/camera/data/CameraFileDataSource.kt`; `CameraModule.kt` |
| GPS puntual/continuo | `core/hardware/location/data/LocationDataSource.kt` |
| Audio y release | `core/hardware/audio/data/AudioRecorderDataSource.kt` |
| Merma y revisión | `features/shrinkage/presentation/...`; `domain/usecase/ShrinkageUseCases.kt` |
| Alta de personal | `features/staff/...`; `mock-api/src/app.js` |
| FCM | `features/notifications/FarmaStockMessagingService.kt`; `NotificationApi.kt` |
| Permisos | `ui/components/PermissionSettingsDialog.kt`; pantallas de captura |

---

## 12. Preguntas típicas con razonamiento

1. **¿Cómo sabe cuándo caduca?** La fecha impresa la captura el operador con DatePicker; la app valida y compara con hoy. No OCR.
2. **¿Quién saca hoy?** `ObserveBatchesUseCase` usa `LocalDate.now()`. El ViewModel solo lo invoca.
3. **¿Cuándo se recalcula?** Al crear la observación y cuando Room emite; el `today` se captura una vez por invocación. No hay timer a medianoche.
4. **¿Qué permiso precisa GPS?** Fine; se pide fine/coarse, pero aceptar coarse no permite prometer precisión. FusedLocationProviderClient no garantiza accuracy.
5. **¿La foto se manda a API?** No, ahora se crea archivo cache + URI; producción requiere upload multipart/signed URL.
6. **¿Para qué `awaitClose`?** Retirar el `LocationCallback` al cancelar/cerrar Flow y no filtrar recursos.
7. **¿Por qué `release()` en finally?** Aunque `stop()` falle, se libera el micrófono y se anula la referencia.
8. **¿Qué pasa sin internet?** Room conserva lotes/mermas pending; no todo funciona offline: login nuevo, contacto y notificaciones dependen de red/servicios.
9. **¿Cómo evita duplicar al reintentar?** UUID estable + backend debe upsert idempotente por id.
10. **¿El admin lo crea el seed?** Solo en Mock local; primer admin productivo se aprovisiona seguro. Luego crea empleados por `/users`.
11. **¿UI admin protege API?** No. Backend siempre verifica JWT y rol; UI solo facilita navegación.
12. **¿FCM ya manda alertas de caducidad?** Android recibe/configura canal; no existe scheduler/API Firebase final todavía.
13. **¿Una merma retira el lote?** No automáticamente. Son acciones/estados distintos.
14. **¿Por qué Room y API?** Room mantiene estado visible/offline; API centraliza y comparte estado entre dispositivos.
15. **¿Se puede editar fecha?** No hay edición completa de lote en UI actual. Propuesta: endpoint autorizado, motivo y auditoría.
16. **¿Por qué Clean Architecture?** Para separar reglas FEFO y validación de UI, Room, Retrofit y hardware.
17. **¿Qué representa `@Serializable`?** DTO de transporte JSON; se mapea a domain y no se devuelve directamente a UI.
18. **¿Qué diferencia 401 y 403?** 401 sesión inválida y se limpia; 403 autenticado sin permiso y no debe cerrar sesión.
19. **¿Qué hacen las pruebas?** Validan lógica/repository con fakes/mocks; no prueban ubicación real, cámara física ni FCM productivo.
20. **¿Está 100% en producción?** No; API final, evidencia durable, FCM, signing y QA de dispositivo siguen pendientes.

---

## 13. Flash cards: intenta responder sin ver la respuesta

- ¿Quién lee la fecha del envase?
- ¿Por qué DatePicker y no campo de texto?
- ¿Qué formato se envía al backend?
- ¿Qué estado corresponde a 0 días? ¿Por qué?
- ¿Cuál es la diferencia entre `syncStatus` y `reviewStatus`?
- ¿Qué guarda `CapturedPhoto`: URI o archivo? ¿Para qué sirve cada uno?
- ¿Qué pasa si se deniega cámara para siempre?
- ¿Qué sucede en `awaitClose`?
- ¿Qué errores se evitan con `try/finally release()`?
- ¿Qué hace repository al recibir lote sin Internet?
- ¿Quién crea el primer admin?
- ¿Qué debe validar backend, aunque Android ya validó?
- ¿Qué es hipótesis y qué dato real de investigación existe?
- ¿Qué función de producción aún no puedes demostrar?

### Respuestas cortas de autocontrol

- La fecha la lee y captura el operador; la app la compara.
- DatePicker evita formato inválido; `YYYY-MM-DD`.
- 0 días es ámbar, rango 0–30.
- `syncStatus` indica sincronización; `reviewStatus` decisión del admin.
- URI `content://` se comparte con cámara; ruta absoluta sirve administración local.
- Ajustes mediante `ACTION_APPLICATION_DETAILS_SETTINGS`.
- Retira callback GPS.
- El release evita micrófono retenido incluso si stop falla.
- Room guarda pending y muestra offline; no significa backend confirmado.
- Primer admin por bootstrap seguro; nunca endpoint público/seed productivo.
- Backend revalida, verifica rol, integridad, duplicados y transacción.
- Entrevistas no están documentadas; los perfiles son hipótesis.
- API Sarid, FCM real y upload de evidencia siguen pendientes.

---

## 14. Guion de estudio de 45 minutos

1. **5 min:** problema, roles y no-alcance.
2. **10 min:** seguir fecha: DatePicker→ViewModel→UseCase→FefoPolicy→Dashboard.
3. **10 min:** dibujar recepción y explicar permisos.
4. **8 min:** explicar capas y Hilt; identificar un archivo por cada capa.
5. **5 min:** explicar Room PENDING/SYNCED y reintentos.
6. **5 min:** repasar audio/GPS cleanup.
7. **2 min:** decir tres limitaciones producción con honestidad.

### Guion final de 40 segundos

“FarmaStock ayuda al personal a controlar lotes perecederos con FEFO. El operador lee la caducidad impresa y la selecciona en calendario; no se detecta automáticamente. `ObserveBatchesUseCase` toma el día actual con `LocalDate.now()`, `FefoPolicy` calcula días y clasifica >30 verde, 0–30 ámbar y <0 rojo. Recepción requiere producto, lote, cantidad, foto y ubicación. Room conserva caché y outbox; la API comparte datos y autoriza roles. Admin revisa mermas y gestiona personal. La app tiene la estructura y pruebas locales; API final, upload permanente de evidencia y FCM productivo siguen pendientes.”

---

## 15. Verificación y límites para decir en el examen

Según el estado documentado del proyecto:

- Rama `feat/farmastock-mvp`.
- 22 pruebas Android unitarias verificadas; 9 pruebas de la API.
- `assembleDebug` se ejecutó correctamente.
- Mock API local no es producción.
- No se han documentado entrevistas reales; buyer persona/mapas son hipótesis.
- No hay OCR de caducidad.
- No se envían bytes de foto/audio al backend actual.
- No hay scheduler de notificaciones de caducidad.
- No se recalcula automáticamente FEFO a medianoche.
- No hay UI completa de edición de lotes.
- GPS balanced no garantiza exactitud; coarse es aproximado.
- No hay WorkManager/periodic sync ni resolución de conflictos multi-dispositivo completa.

**Estudiar la explicación y abrir el código para apoyar la respuesta. No presentar una propuesta futura como si ya estuviera en producción.**
