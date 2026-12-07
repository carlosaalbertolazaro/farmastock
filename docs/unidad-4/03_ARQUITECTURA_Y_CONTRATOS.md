# 03 · Arquitectura, seguridad y contratos — FarmaStock

**Propósito:** explicar cómo está construida la app, qué contratos consume y qué debe respetar el backend para que el MVP funcione.  
**Estado:** alineado a la rama `main`, diciembre de 2026.

---

## 1. Vista general

```text
┌─────────────────────────────────────────────────────────────┐
│ Presentation (Compose + ViewModel)                          │
│  - Composables sin SQL ni Retrofit                          │
│  - StateFlow<UiState> inmutable                             │
│  - collectAsStateWithLifecycle()                            │
└──────────────────────────┬──────────────────────────────────┘
                           │ casos de uso
┌──────────────────────────▼──────────────────────────────────┐
│ Domain                                                      │
│  - model: Batch, FefoPolicy, ShrinkageReport, UserRole      │
│  - repository: interfaces                                   │
│  - usecase: validaciones y acciones                         │
└──────────────────────────┬──────────────────────────────────┘
                           │ implementaciones
┌──────────────────────────▼──────────────────────────────────┐
│ Data                                                        │
│  - RepositoryImpl                                           │
│  - DTOs @Serializable + mappers                             │
│  - Retrofit APIs                                            │
│  - Room DAOs / DataSources de hardware                      │
└──────────────────────────┬──────────────────────────────────┘
                           │
        ┌──────────────────┼───────────────────┐
        │                  │                   │
┌───────▼──────┐   ┌───────▼───────┐   ┌───────▼────────┐
│ API REST     │   │ Room/SQLite   │   │ Android        │
│ JWT + roles  │   │ caché/outbox  │   │ cámara/GPS/audio│
└──────────────┘   └───────────────┘   └────────────────┘
```

### Paquetes reales

```text
app/src/main/java/com/example/appcrud/
  core/
    hardware/{camera,location,audio}/
    network/       Retrofit, OkHttp, interceptor, apiCall
    storage/       Room, DAOs, entidades, SessionStore
  features/
    auth/          login, registro, sesión
    fefo/          dashboard, recepción, FEFO
    shrinkage/     reporte y revisión de mermas
    staff/         alta de personal
    contact/       contacto
    notifications/ FCM, token, deep links
  ui/
    components/    estados y permisos
    navigation/    rutas y guardas por rol
    theme/         Material 3
  di/              módulos Hilt por feature
```

---

## 2. Decisiones de arquitectura

| Decisión | Motivo |
|---|---|
| Clean Architecture por feature | Aísla reglas FEFO y validaciones de Compose, Room, Retrofit y hardware. |
| MVVM con `StateFlow` | Estado único, inmutable y observable con ciclo de vida. |
| Hilt | Inyección consistente de repositorios, APIs, DAOs y hardware. |
| Room como fuente de UI | Permite mostrar caché y outbox sin red. |
| Retrofit 3 + kotlinx.serialization | Contratos JSON tipados y DTOs aislados en `data`. |
| `Result<T>` en casos de uso | La UI muestra errores sin capturar excepciones de infraestructura. |
| UUID estable | Reintentos idempotentes de lotes y mermas. |
| `SessionStore` | El token y el rol no se leen desde la UI ni desde `SharedPreferences` directamente. |

### Regla de dependencias

- `presentation` conoce `domain`.
- `domain` no conoce `presentation`, `data` ni Android.
- `data` implementa interfaces de `domain`.
- `core` contiene infraestructura transversal.
- Los DTOs no salen de `data`.

---

## 3. Seguridad

### 3.1 Autenticación

- `POST /login` y `POST /register` son públicos.
- El backend emite un **JWT HS256** con `sub`, `role`, `iat` y `exp` (8 horas).
- El cliente guarda token, correo y rol detrás de `SessionStore`.
- `AuthInterceptor` agrega `Authorization: Bearer <token>` a todas las peticiones.
- Un `401` limpia la sesión y regresa a Login.
- Un `403` indica falta de rol y **no** limpia la sesión.
- No hay refresh token en el MVP.

### 3.2 Contraseñas

- La API no guarda contraseñas en texto plano.
- Usa `scrypt` con salt aleatorio y comparación en tiempo constante.
- La respuesta pública elimina `password`, `passwordHash` y `passwordSalt`.
- El registro público fuerza `operador`; el cliente no puede autoescalar.
- `POST /users` solo lo puede llamar un `admin`.

### 3.3 Secretos

- `JWT_SECRET` se configura por variable de entorno en producción.
- La cuenta de servicio de Firebase se lee del entorno del servidor, nunca del APK.
- `google-services.json` se ignora en Git; se entrega un `.example`.
- La Mock API local no debe usarse como producción con las contraseñas semilla.

### 3.4 Red

- La variante debug permite HTTP local solo para `10.0.2.2` y una IP de pruebas.
- El backend final debe usar **HTTPS**.
- Compilar con `-PAPI_BASE_URL=https://.../`.
- No se permite cleartext global.

---

## 4. Contrato REST

**Base:** `https://<host>/`  
**Formato:** JSON UTF-8  
**Autenticación:** `Authorization: Bearer <jwt>` en endpoints protegidos.

### 4.1 Endpoints

| Método | Ruta | Auth | Rol | Descripción |
|---|---|---|---|---|
| `GET` | `/health` | No | — | Estado del servicio |
| `POST` | `/login` | No | — | Devuelve JWT y usuario |
| `POST` | `/register` | No | — | Crea operador |
| `GET` | `/users/me` | Sí | Ambos | Perfil autenticado |
| `GET` | `/users` | Sí | Admin | Lista usuarios sin secretos |
| `POST` | `/users` | Sí | Admin | Crea admin u operador |
| `GET` | `/lotes` | Sí | Ambos | Inventario ordenado por caducidad |
| `POST` | `/lotes` | Sí | Ambos | Upsert idempotente por `id` |
| `PATCH` | `/lotes/{id}` | Sí | Ambos | Retiro preventivo |
| `GET` | `/mermas` | Sí | Ambos | Admin ve todas; operador solo las suyas |
| `POST` | `/mermas` | Sí | Ambos | Upsert idempotente por `id` |
| `PATCH` | `/mermas/{id}` | Sí | Admin | Aprobar o rechazar |
| `POST` | `/contacto` o `/contact` | Sí | Ambos | Registra mensaje de soporte |
| `POST` | `/devices` | Sí | Ambos | Asocia token FCM al usuario |
| `DELETE` | `/devices/{token}` | Sí | Ambos | Desasocia token FCM |

### 4.2 Ejemplos

**Login**

```http
POST /login
Content-Type: application/json

{ "email": "operador@farmastock.local", "password": "Operador123*" }
```

```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "user": { "id": "user-operator", "email": "operador@farmastock.local", "role": "operador" }
}
```

**Recepción de lote**

```http
POST /lotes
Authorization: Bearer <jwt>
Content-Type: application/json

{
  "id": "uuid-estable",
  "productName": "Amoxicilina 250 mg",
  "batchCode": "LOT-TEST",
  "expirationDate": "2027-10-31",
  "quantity": 25,
  "branchName": "Sucursal Centro",
  "photoUri": "content://...",
  "latitude": 16.6,
  "longitude": -93.1,
  "isWithdrawn": false
}
```

**Revisión de merma**

```http
PATCH /mermas/{id}
Authorization: Bearer <admin-jwt>
Content-Type: application/json

{ "reviewStatus": "APPROVED" }
```

**Registro de dispositivo**

```http
POST /devices
Authorization: Bearer <jwt>
Content-Type: application/json

{ "token": "fcm-token", "platform": "ANDROID", "deviceName": "Pixel 8" }
```

**Desasociar dispositivo**

```http
DELETE /devices/{token}
Authorization: Bearer <jwt>
```

### 4.3 Códigos HTTP

| Código | Uso |
|---|---|
| `200` | Operación correcta |
| `201` | Recurso creado |
| `204` | Sin contenido (si aplica) |
| `400` | Validación o credenciales incorrectas |
| `401` | Token ausente, inválido o expirado |
| `403` | Autenticado sin rol suficiente |
| `404` | Recurso no encontrado |
| `409` | Correo duplicado |
| `500` | Error interno |

### 4.4 Errores

```json
{ "error": "Solo el gerente puede revisar mermas." }
```

La app convierte `401`, `403`, `404`, `5xx` y fallos de red en mensajes de UI. No muestra stack traces.

---

## 5. Modelo de datos

### 5.1 Dominio Android

```kotlin
data class Batch(
    val id: String,
    val productName: String,
    val batchCode: String,
    val expirationDate: String, // YYYY-MM-DD
    val quantity: Int,
    val branchName: String,
    val photoUri: String?,
    val latitude: Double?,
    val longitude: Double?,
    val isWithdrawn: Boolean,
    val isSynced: Boolean,
)
```

```kotlin
data class ShrinkageReport(
    val id: String,
    val batchId: String,
    val batchLabel: String,
    val reason: String,
    val notes: String,
    val audioFilePath: String?,
    val photoUri: String?,
    val reviewStatus: ShrinkageReviewStatus,
    val createdAt: Long,
    val isSynced: Boolean,
)
```

### 5.2 Room

| Tabla | Campos clave | Estados |
|---|---|---|
| `batches` | `id`, `expirationDate`, `isWithdrawn`, `syncStatus` | `PENDING`, `SYNCED` |
| `shrinkage_reports` | `id`, `reviewStatus`, `syncStatus` | `PENDING/SYNCED` + `PENDING/APPROVED/REJECTED` |

- `BatchDao.observeActiveBatches()` excluye `isWithdrawn = 1` y ordena por caducidad.
- `BatchDao.markWithdrawn()` marca `isWithdrawn` y `PENDING`.
- `ShrinkageDao.markReviewed()` marca `reviewStatus` y `PENDING`.

### 5.3 Semántica offline

```text
Sin red:
  Room conserva datos y cambios.
  La UI muestra banner offline.
  Los cambios quedan PENDING.

Vuelve la red:
  syncPendingBatches() reenvía con el mismo id.
  El backend hace upsert idempotente.
  Si responde, pasa a SYNCED.
  Si falla, sigue PENDING.

Consulta remota:
  Se fusiona con Room.
  Un cambio local PENDING no se sobrescribe.
```

**Límite:** no hay `WorkManager`, reintento periódico ni resolución completa de conflictos multi-dispositivo.

---

## 6. FEFO exacto

```kotlin
val days = ChronoUnit.DAYS.between(today, LocalDate.parse(batch.expirationDate)).toInt()
val status = when {
    days < 0 -> RED
    days <= 30 -> AMBER
    else -> GREEN
}
```

- `today` se obtiene con `LocalDate.now()` en `ObserveBatchesUseCase`.
- Usa el reloj y la zona horaria del dispositivo.
- No usa GPS, red ni fecha del servidor.
- `expirationDate` se selecciona con `DatePicker` y se guarda como día calendario.
- El valor `today` se captura al invocar el caso de uso; no hay timer de medianoche.
- Si el reloj está mal, el semáforo puede estar mal. Producción debe validar la fecha en servidor.

---

## 7. Hardware

| Hardware | Interfaz de dominio | Implementación | Uso |
|---|---|---|---|
| Cámara | `CameraRepository` | `CameraFileDataSource` + `CameraRepositoryImpl` | Foto de recepción y merma |
| GPS | `LocationRepository` | `LocationDataSource` + `LocationRepositoryImpl` | Coordenadas de recepción |
| Micrófono | `AudioRepository` | `AudioRecorderDataSource` + `AudioRepositoryImpl` | Nota de voz de merma |

### Permisos

| Permiso | Solicitud | Rechazo | Rechazo permanente |
|---|---|---|---|
| `CAMERA` | En recepción y merma | Mensaje y no ejecuta | Diálogo con Ajustes |
| `ACCESS_FINE_LOCATION` | En recepción | Mensaje y no guarda | Diálogo con Ajustes |
| `ACCESS_COARSE_LOCATION` | Alternativa | Acepta precisión aproximada | Diálogo con Ajustes |
| `RECORD_AUDIO` | En merma | Mensaje y no graba | Diálogo con Ajustes |
| `POST_NOTIFICATIONS` | Android 13+ | Mensaje | Diálogo con Ajustes |

### Liberación de recursos

- Cámara: archivo temporal + `FileProvider`; cancelar elimina el temporal.
- GPS: `getCurrentLocation` cancelable; flujo continuo con `awaitClose` que retira el callback.
- Audio: `MediaRecorder` se libera en `finally`; `DisposableEffect` al salir.

---

## 8. Notificaciones push

### 8.1 Flujo implementado

```text
Login / sesión restaurada
  → SessionViewModel observa sesión
  → RegisterDeviceTokenUseCase obtiene token FCM
  → guarda token en SessionStore
  → POST /devices con JWT
  → backend asocia token a userId

Evento de negocio en backend
  → POST /mermas: notifica a admins
  → PATCH /mermas/{id}: notifica al operador que reportó
  → POST /lotes con caducidad <= 30 días: notifica a admins
  → Firebase Admin / HTTP v1 envía push

Android
  → FarmaStockMessagingService.onMessageReceived
  → canal fefo_alerts
  → Room app_notifications: historial persistente + leído/no leído
→ pantalla Notificaciones
→ PendingIntent con deep link
→ setAutoCancel no borra el historial FarmaStock

Payload FCM
→ data-only + data.title/data.body + route + batchId
→ FarmaStockMessagingService construye notificación Android; no duplica FCM
  → abre dashboard, revisión de mermas o reporte

Logout
  → UnregisterDeviceTokenUseCase
  → DELETE /devices/{token}
  → limpia token local y sesión
```

### 8.2 Requisitos de configuración

1. Crear proyecto Firebase.
2. Agregar app Android con package `com.example.appcrud`.
3. Descargar `google-services.json` en `app/`.
4. El plugin de Google Services se aplica automáticamente si el archivo existe.
5. En el servidor, definir `FIREBASE_SERVICE_ACCOUNT_PATH` o `FIREBASE_SERVICE_ACCOUNT` en `mock-api/.env`; la API carga ese archivo al iniciar.
6. La cuenta de servicio **no** se incluye en el APK ni en el repositorio.

### 8.3 Límites actuales

- Sin `google-services.json`, la app compila pero no recibe push; no se simula.
- La Mock API envía push si la cuenta de servicio está configurada en `mock-api/.env`; sin ella omite el envío e informa.
- La autenticación con Firebase ya fue verificada; falta la entrega en un dispositivo real.
- No hay notificaciones programadas de caducidad; los eventos son de negocio.
- No hay preferencias de usuario ni horas de silencio.

---

## 9. API local y despliegue

La carpeta `mock-api/` contiene una API REST funcional para desarrollo y para el despliegue académico:

- Node.js sin dependencias externas.
- Persistencia JSON con escritura atómica.
- JWT HS256 y contraseñas con `scrypt`.
- Roles `admin`/`operador`.
- Endpoints de lotes, mermas, contacto y dispositivos.
- Push opcional con Firebase HTTP v1.
- Dockerfile, `.env.example` y `render.yaml`.

**No es el backend final de una farmacia real**: usa archivo JSON, no tiene auditoría, backups, rate limiting ni migraciones. Para el alcance académico es suficiente; para producción se recomienda PostgreSQL, HTTPS, backups y observabilidad.

---

## 10. Verificación técnica

| Comprobación | Comando | Resultado |
|---|---|---|
| Pruebas Android | `./gradlew testDebugUnitTest` | 24 pruebas, 0 fallos |
| Build debug | `./gradlew assembleDebug` | BUILD SUCCESSFUL |
| Pruebas API | `cd mock-api; npm test` | 11 pruebas, 0 fallos |
| OpenAPI | `docs/farmastock-openapi.yaml` | 11+ rutas documentadas |

---

## 11. Riesgos técnicos

| Riesgo | Estado |
|---|---|
| Sin `google-services.json` no hay FCM real | Documentado; plugin condicional y `.example` |
| Sin HTTPS desplegado no se cumple producción | `render.yaml` + Dockerfile + guía |
| JSON no es base robusta | Aceptado para MVP académico; producción PostgreSQL |
| Evidencia de merma local no se sube | Documentado; producción requiere multipart/signed URL u object storage |
| Sin refresh token | Documentado; sesión de 8 h |
| Sin WorkManager | Documentado; reintento manual/sincronización al abrir |
| Sin pruebas instrumentadas | Documentado; se requiere dispositivo para hardware/FCM |

---

## 12. Conclusión

La arquitectura separa presentación, dominio, datos y hardware; los DTOs no salen de `data`; Room sostiene el modo offline; Hilt conecta todo; y la seguridad se apoya en JWT, roles y secretos fuera del APK. Las notificaciones y el despliegue HTTPS quedan preparados para completarse con credenciales reales, sin fingir que ya están activos.
