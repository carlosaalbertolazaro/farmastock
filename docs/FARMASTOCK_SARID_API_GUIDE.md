# Guía detallada para Sarid: API final de FarmaStock

## 1. Objetivo y alcance

Esta guía define exactamente qué debe implementar el backend final para que el APK Android actual funcione con el mínimo de cambios. Android no conoce tablas internas: conoce únicamente la **URL base**, los JSON de este documento y los códigos HTTP.

Estado actual:

- Android ya está implementado con `feat/farmastock-mvp`.
- `mock-api/` es una implementación local **temporal** que sirve para aprender y probar; no es el backend de producción.
- El backend heredado de `API-PRUEBA-ITINVENTORY` no implementa completamente este contrato.
- Sarid puede construir la API final en NestJS, Express, Spring Boot o cualquier tecnología, siempre que devuelva el contrato acordado.

### Fuentes a comparar

- Contrato abreviado: `docs/FARMASTOCK_API_CONTRACT.md`.
- Contrato importable: `docs/farmastock-openapi.yaml`.
- Implementación de referencia local: `mock-api/src/app.js`.
- Cliente Retrofit de autenticación: `app/.../features/auth/data/AuthApi.kt`.
- Cliente Retrofit FEFO: `app/.../features/fefo/data/FefoApi.kt`.
- Cliente Retrofit de mermas: `app/.../features/shrinkage/data/ShrinkageApi.kt`.
- Cliente Retrofit de contacto: `app/.../features/contact/data/ContactApi.kt`.
- Cliente Retrofit FCM: `app/.../features/notifications/data/NotificationApi.kt`.
- Llamadas y errores compartidos: `app/.../core/network/ApiCall.kt`.
- JWT: `app/.../core/network/AuthInterceptor.kt`.
- Modelos locales: `app/.../core/storage/BatchEntity.kt` y `ShrinkageEntity.kt`.

`app/...` en esta guía significa `app/src/main/java/com/example/appcrud/...`.

## 2. Requisitos del servidor

### Stack recomendado

- API REST con Node.js/NestJS o Express, o un framework equivalente.
- PostgreSQL como base de datos persistente.
- Migraciones versionadas; no construir el esquema con seeds en producción.
- JSON UTF-8 y `Content-Type: application/json; charset=utf-8`.
- HTTPS público.
- JWT firmado con secreto/clave privada en variables de entorno.
- Contraseñas con Argon2id o bcrypt; nunca texto plano.
- Validación tanto en servidor como en Android.
- Transacciones para operaciones multi-tabla.
- Restricciones `PRIMARY KEY`, `UNIQUE`, `CHECK`, `FOREIGN KEY`.
- Pruebas de integración contra una base temporal.
- OpenAPI generada o mantenida y sincronizada con este documento.

### Sugerida estructura

```text
api/
  src/
    config/
    db/
      migrations/
      pool.js
    middleware/
      authenticate.js
      authorizeRole.js
      errorHandler.js
    routes/
    controllers/
    services/
    repositories/
    validation/
    fcm/
    public/
  tests/
  .env.example
  package.json
```

Responsabilidades:

- `routes`: método, ruta y middleware.
- `controllers`: validar entrada/salida, responder HTTP.
- `services`: reglas de negocio y transacciones.
- `repositories`: SQL; nunca confiar en strings dinámicos no validados.
- `middleware/authenticate`: verificar JWT y cargar usuario actual.
- `middleware/authorizeRole`: exigir `admin` donde corresponde.
- `middleware/errorHandler`: respuesta homogénea y sin stack traces públicos.
- `fcm`: Firebase Admin y trabajos de notificación.

### Variables de entorno

```text
NODE_ENV=production
PORT=3000
DATABASE_URL=postgres://...
JWT_SECRET=...secreto_largo_aleatorio...
JWT_EXPIRES_IN=8h
PUBLIC_BASE_URL=https://...
FIREBASE_PROJECT_ID=...
FIREBASE_CLIENT_EMAIL=...
FIREBASE_PRIVATE_KEY=...
FIREBASE_DATABASE_URL=...
ALLOWED_ORIGINS=https://...
```

No confirmar credenciales reales en Git. `.env.example` contiene solo placeholders. El proyecto Android no necesita `JWT_SECRET`, `DATABASE_URL` ni claves Firebase Admin; esas credenciales son exclusivamente servidor. Android necesita únicamente `google-services.json` generado por Firebase, sin colocar `firebase-admin` ni service account en el APK.

### Primer administrador

No se puede crear el primer `admin` usando un endpoint público que permita elegir `role`. Hay dos opciones seguras:

1. Script de aprovisionamiento ejecutado una sola vez por un operador del servidor, con hash de contraseña.
2. Migración/configuración segura que crea el admin inicial y obliga a cambiar contraseña.

Después, un admin autenticado crea usuarios mediante `POST /users`. Los seeds de `mock-api` son solo para pruebas locales y no deben reutilizarse en producción. Actualmente Android también tiene pantalla pública `RegisterScreen`, por lo que la API temporal permite `/register`; el backend final puede dejarla habilitada para operadores o desactivarla, pero **siempre ignorar `role` recibido y asignar `operador`**. Para crear trabajadores adicionales, usar **Administración de personal**, no seeds.

## 3. Android y URL base

La API debe exponer una URL base y la app se compila con:

```powershell
./gradlew installDebug "-PAPI_BASE_URL=http://10.0.2.2:3000/"
```

Producción:

```powershell
./gradlew assembleRelease "-PAPI_BASE_URL=https://api.farmastock.example/"
```

Reglas:

- Terminar la URL con `/`.
- Retrofit antepone las rutas `login`, `lotes`, `mermas`, `contacto`, `devices`, etc.; no incluir `/api` en `API_BASE_URL` si las rutas no tienen `/api`.
- No usar `localhost` dentro del emulador Android para apuntar al PC; `localhost` apunta al propio emulador.
- Emulador Android + API en PC: `http://10.0.2.2:3000/`.
- Teléfono físico + API en PC: `http://IPV4_PC:3000/`, misma red y firewall privado.
- HTTP solo se habilita para debug local; producción exige HTTPS.
- Reinstalar/reconstruir la app después de cambiar `API_BASE_URL`; un APK anterior conserva la URL compilada.
- No exigir encabezados propios adicionales. Android enviará `Authorization` y `Content-Type`.
- El error body se puede devolver como objeto `{"error":"..."}`; Android no lo analiza actualmente y muestra mensajes HTTP genéricos.
- Android no acepta DTOs dentro de `{"data": ...}`. Devolver objeto/array directo.
- Los campos `id` deben ser **string**, incluso si PostgreSQL los guarda como `UUID`.
- Campos desconocidos extras son tolerados, pero no omitir los requeridos.
- Fechas son `YYYY-MM-DD`, no `DD/MM/YYYY`, no timestamp de día ni zona horaria. `expirationDate` pertenece a la fecha local de la sucursal; no convertirla a UTC almacenándola como `TIMESTAMP`.
- `createdAt` es epoch milliseconds numérico. No enviarlo como texto si el esquema indica `integer`.
- Números no deben ser strings; `quantity` no acepta `"10"`.
- Cadenas vacías no equivalen a `null`; `photoUri`, `latitude`, `longitude`, `audioFilePath`, etc. son obligatorias donde se indica.
- La respuesta HTTP debe ser válida antes de cerrar la transacción.
- Para logout actual no se invoca un endpoint remoto; basta borrar sesión local. Para producción se recomienda invalidar token/revocar refresh token y `DELETE /devices/{token}`.

## 4. Convenciones globales

### Petición

```http
Content-Type: application/json; charset=utf-8
Authorization: Bearer <accessToken>
```

Ejemplos de rutas protegidas no tienen `@NoAuth`; `/health`, `/login`, `/register` son públicas. `OPTIONS` puede responder `204`.

### Respuesta de login/register

```json
{
  "accessToken": "JWT_ACCESS_TOKEN",
  "user": {
    "id": "f47ac10b-58cc-4372-a567-0e02b2f8d5be",
    "name": "Gerente de Compras",
    "email": "gerente@farmastock.local",
    "role": "admin"
  }
}
```

Campos adicionales `username` son tolerados, pero `password`, `passwordHash`, `password_hash` nunca deben devolverse. Android usa `accessToken`, `user.email`, `user.role`; `name` es útil aunque actualmente no se muestre. Si `user` falta, Android no obtendrá el rol. `role=admin` se reconoce también `administrador`, pero la API final debe emitir exactamente `admin`. `operador` es el único otro rol; `user` no debe emitirse en producción. Un rol ausente se trataría como `operador`, pero no se debe depender de esa tolerancia.

### JWT

- `Authorization: Bearer <token>`, sin comillas alrededor del token.
- JWT válido hasta `expiresAt`/`expiresIn`, normalmente 8 h.
- `sub`: id del usuario.
- Rol se consulta del servidor/DB, no se confía en un `role` incluido por el cliente.
- Token ausente, malformado, revocado o expirado: **401**.
- Usuario desactivado/no encontrado: **401**.
- Rol insuficiente: **403**, no 401.
- No responder 401 por un error interno ni por un recurso inexistente.
- **Credenciales de login incorrectas: preferir 400**, no 401. Esta app usa 401 para invalidar una sesión y regresar a Login; responder 401 en un intento erróneo no es incorrecto, pero el mensaje específico no se mostrará y puede borrar sesión local. El ejemplo local usa 400.
- `WWW-Authenticate: Bearer` opcional.
- Cualquier **401** en una petición protegida hace que `AuthInterceptor` limpie `SharedPreferences`, emita sesión nula y navegue a Login con backstack limpio. No devolver 401 transitorio para forzar lógica distinta.
- `403` no cierra sesión; muestra error de operación.
- No devolver `accessToken` en `/users/me`; no devolver secretos.

### Códigos HTTP

| Código | Cuándo usarlo |
| --- | --- |
| `200 OK` | GET correcto; PATCH correcto; POST idempotente que actualiza una entidad existente. |
| `201 Created` | Creación real de lote, merma, contacto, dispositivo o usuario. |
| `204 No Content` | Borrado/logout sin body; no usado por los clientes actuales. |
| `400 Bad Request` | JSON inválido, campos obligatorios ausentes, tipo incorrecto, fecha/cantidad inválida; credenciales de login incorrectas preferiblemente 400. |
| `401 Unauthorized` | No autenticado, token ausente/expirado/revocado. |
| `403 Forbidden` | Autenticado pero sin permiso; p. ej. operador aprobando merma. |
| `404 Not Found` | Ruta o entidad no encontrada; no revelar si una entidad pertenece a otro usuario si no debe ser visible. |
| `409 Conflict` | Duplicado no idempotente, correo repetido, conflicto de negocio. |
| `413 Payload Too Large` | Body/archivo demasiado grande. |
| `415 Unsupported Media Type` | Body no JSON o contenido inesperado. |
| `422 Unprocessable Entity` | JSON válido pero regla de negocio; Android trata igual que error, aunque internamente se prefiere 400 para validación simple. |
| `500 Internal Server Error` | Error inesperado; no devolver SQL, stack o secretos. |

Android mapea errores HTTP a mensajes genéricos en español; no requiere un esquema de `error` específico. Aun así la API debe responder siempre:

```json
{ "error": "Mensaje seguro para desarrollo/pruebas" }
```

El `id` del cliente es esencial para outbox y reintentos; un endpoint no debe generar un id distinto en cada retry.

## 5. Endpoints requeridos por el APK actual

### 5.1 `POST /login`

Público. Body:

```json
{
  "email": "gerente@farmastock.local",
  "password": "Admin123*"
}
```

- Correo: string no vacía; comparar normalizado a minúsculas; contraseña string exacta.
- Email se valida en Android con `LoginUseCase`, contraseña no vacía; servidor debe volver a validar.
- Respuesta `200` login `AuthResponseDto`.
- `accessToken` obligatorio y no vacío. Android no soporta `token`, `jwt`, `access_token` ni `accessToken` dentro de otro objeto.
- `user.role` exacto `admin` o `operador`.
- No se necesita `refreshToken`, pero puede agregarse; Android lo ignora. Si se agrega, implementar renovación no es automático actualmente.

Ejemplo local:

```bash
curl -X POST http://localhost:3000/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"gerente@farmastock.local","password":"Admin123*"}'
```

### 5.2 `POST /register`

Público en la app actual. Body enviado por Android:

```json
{
  "email": "nuevo@farmastock.local",
  "password": "Nuevo123*",
  "role": "operador"
}
```

- Correo normalizado y único, responder `409` duplicado.
- Android exige contraseña >= 6 y confirmación igual; servidor exige >= 6.
- **Ignorar `role` del cliente**. Asignar `operador`.
- `200`/`201` con `AuthResponseDto`; Android acepta ambos, aunque `201` es semánticamente preferible.
- Política de producto recomendada para el backend final: desactivar este endpoint y crear usuarios desde admin; si se mantiene, solo permitir registro de operadores.
- `name` no se envía actualmente; obtenerlo por defecto del correo o permitir nulo.

### 5.3 `POST /users` — crear personal sin seed

Solo `admin`. La app tiene pantalla **Administración de personal** en el panel del gerente.

Body:

```json
{
  "name": "María Trabajadora",
  "email": "maria@farmastock.local",
  "password": "Temporal123*",
  "role": "operador"
}
```

- `name` no vacío; `email` normalizado único; `password` temporal >= 6; `role=admin|operador`.
- **Nunca confiar en `role` salvo para admin autenticado**; `/register` público siempre crea operador.
- `201` con `User` seguro, **sin `password` ni `passwordHash`**; no devolver `accessToken` del nuevo usuario.
- No iniciar sesión automáticamente como la persona creada; la app permanece autenticada como admin.
- `mustChangePassword=true` recomendado; el APK actual todavía no implementa pantalla de cambio ni bloqueo por este campo, pero backend puede hacerlo con `POST /users/me/password`.
- `409` correo duplicado; `403` no admin; `400` datos inválidos.
- Correo/contraseña temporal debe comunicarse por canal seguro; no usar seed.
- `GET /users` solo admin lista personal sin secretos; no requerido por Android pero útil administración.
- Para crear trabajador operador no se necesita crear `operador`, usar rol `operador`. El primer `admin` requiere bootstrap seguro fuera de este endpoint.

### 5.4 `GET /users/me`

Protegido. No consume todavía Android, pero recomendado para sesión remota/perfil. Respuesta `200`:

```json
{
  "id": "uuid",
  "name": "Gerente de Compras",
  "email": "gerente@farmastock.local",
  "role": "admin"
}
```

No devolver `password`, `passwordHash`, tokens ni datos internos.

### 5.4 `GET /lotes`

Protegido. Sin query params usados por Android. Devuelve **array directo**, ordenado preferiblemente por `expirationDate ASC`:

```json
[
  {
    "id": "batch-001",
    "productName": "Paracetamol 500 mg",
    "batchCode": "LOT-2026-001",
    "expirationDate": "2026-12-20",
    "quantity": 18,
    "branchName": "Sucursal Centro",
    "photoUri": "https://api.example.com/evidence/batch-001.jpg",
    "latitude": 16.61582,
    "longitude": -93.09024,
    "isWithdrawn": false
  }
]
```

- `id`, `productName`, `batchCode`, `expirationDate`, `quantity`, `branchName`, `photoUri`, `latitude`, `longitude`, `isWithdrawn` son los campos que Android espera.
- `photoUri`: string; `latitude`/`longitude`: números válidos. En producción debe apuntar a una URL persistente accesible por Android.
- `quantity`: entero positivo.
- `branchName`: default `Sucursal Centro` en servidor si se omite por clientes externos, pero Android lo envía.
- Incluir lotes pendientes offline por su `id` no es necesario si otro dispositivo aún no los ha recibido; Android conserva su copia local.
- **No devolver `{"data":[]}`**. No devolver objeto con clave `lotes`.
- `isWithdrawn=true`: Android lo recibe pero no lo muestra; sigue siendo histórico.
- `reportedBy`, `reviewedBy`, `createdAt`, `updatedAt` extras son tolerados.

### 5.5 `POST /lotes`

Protegido. Body completo enviado por `Batch.toDto()`:

```json
{
  "id": "uuid-generado-por-android",
  "productName": "Paracetamol 500 mg",
  "batchCode": "LOT-2026-001",
  "expirationDate": "2027-03-31",
  "quantity": 40,
  "branchName": "Sucursal Centro",
  "photoUri": "content://...o-URL-persistente",
  "latitude": 16.61582,
  "longitude": -93.09024,
  "isWithdrawn": false
}
```

Campos requeridos por Android:

- `id` no vacío. UUID v4 local; no exigir un formato distinto.
- `productName` no vacío. Android `trim()`.
- `batchCode` no vacío. Android `trim()`. Unicidad por sucursal opcional; no inventar regla extra si no se desea.
- `expirationDate` ISO `YYYY-MM-DD`, fecha calendario válida. Seleccionada mediante Material 3 `DatePicker`; no recibir texto libre. Permite elegir pasado si el negocio quiere registrar lotes vencidos para retirarlos.
- `quantity` entero > 0.
- `branchName` no vacía; app envía `Sucursal Centro`.
- `photoUri` no vacía. Ver sección 9 sobre `content://`.
- `latitude` número [-90,90]; `longitude` [-90? no, -180,180]. `latitude` [-90,90], `longitude` [-180,180]. Android `FusedLocationProviderClient`.
- `isWithdrawn` booleano.

Comportamiento:

- **Upsert idempotente por `id`.** Si `id` no existe insertar; si existe actualizar. No generar nuevo id.
- En un retry tras respuesta perdida no duplicar.
- Devolver `201` o `200` con **exactamente el mismo `id`** y objeto guardado `BatchDto`.
- El `POST` es usado tanto por recepción inicial como por outbox. No asumir que `isWithdrawn=false`.
- `photoUri` no puede guardar `content://` durable si otros dispositivos deben verlo; ver evidencias.
- `POST /lotes` puede ser llamado por `admin`/`operador`; regla operativa recomendada operador o admin.
- La transacción debe incluir evidencia si se integra subida.

Ejemplo `curl` con token:

```bash
curl -X POST http://localhost:3000/lotes \
  -H 'Authorization: Bearer TOKEN' \
  -H 'Content-Type: application/json' \
  -d '{"id":"batch-001","productName":"Paracetamol 500 mg","batchCode":"LOT-001","expirationDate":"2027-03-31","quantity":40,"branchName":"Sucursal Centro","photoUri":"https://.../foto.jpg","latitude":16.61582,"longitude":-93.09024,"isWithdrawn":false}'
```

### 5.6 `PATCH /lotes/{id}`

Protegido. `id` segmento URL; Android no lo codifica manualmente pero Retrofit lo coloca en `@Path`. UUID seguro. Body:

```json
{ "isWithdrawn": true }
```

- `id` no encontrado: 404.
- `isWithdrawn` booleano obligatorio.
- Puede enviarse también `false`.
- `200` con objeto `BatchDto` completo, no `204`.
- No borrar físicamente si se desea historial; marcar `isWithdrawn`.
- Android marca local primero. Si PATCH remoto falla conserva pendiente y reintenta.
- Si la respuesta 200 llega, Android elimina la fila local; si GET remoto devuelve la versión antigua en otra sincronización, backend debe persistir correctamente antes de responder.

### 5.7 `GET /mermas`

Protegido. Array directo `ShrinkageDto`, preferiblemente `createdAt DESC`:

```json
[
  {
    "id": "shrinkage-001",
    "batchId": "batch-001",
    "batchLabel": "Paracetamol 500 mg · LOT-001",
    "reason": "Cadena de frío",
    "notes": "Se detectó humedad en el empaque.",
    "audioFilePath": "https://api.example.com/evidence/merma.m4a",
    "photoUri": "https://api.example.com/evidence/dano.jpg",
    "reviewStatus": "PENDING",
    "createdAt": 1798761600000
  }
]
```

- `reviewStatus` exacto `PENDING`, `APPROVED`, `REJECTED`.
- `notes` puede ser string vacía; Android tolera valor ausente con default vacío, pero `POST` siempre envía string.
- `createdAt` epoch milliseconds. `reviewedAt`, `reviewedBy`, `reportedBy` extras tolerados.
- `admin` ve todos. `operador` seguro ve solo reportes propios. Android `ShrinkageReviewViewModel` solo se abre para admin; backend no debe confiar en UI.
- `audioFilePath`, `photoUri` no pueden ser rutas privadas locales si otros usuarios deben acceder; recomendada URL durable.
- No inventar `reason` enum fijo si no está acordado; la app envía `Cadena de frío`, `Empaque dañado`, pero se pueden aceptar otros motivos no vacíos.

### 5.8 `POST /mermas`

Protegido. Body:

```json
{
  "id": "uuid-generado-por-android",
  "batchId": "batch-001",
  "batchLabel": "Paracetamol 500 mg · LOT-001",
  "reason": "Cadena de frío",
  "notes": "Empaque húmedo",
  "audioFilePath": "/data/user/0/.../cache/audio/AUDIO_x.m4a",
  "photoUri": "content://...",
  "reviewStatus": "PENDING",
  "createdAt": 1798761600000
}
```

Requerido:

- `id` no vacío y estable.
- `batchId`, `batchLabel`, `reason`, `audioFilePath`, `photoUri` no vacíos.
- `notes` string; puede ir vacía.
- `reviewStatus=PENDING` desde app; servidor **ignora intento de crear directamente APPROVED/REJECTED** para no permitir auto-aprobación.
- `createdAt` epoch ms; servidor puede conservarlo o reemplazarlo, pero devolver valor consistente.
- `reportedBy` se deriva del JWT, no del body.
- La app también valida audio y foto antes de enviar, pero no se debe depender solo de Android.
- `POST` usado para outbox. **Upsert por `id`.**
- Si una merma ya fue revisada y llega un retry del `POST` original, no resetear `reviewStatus` a `PENDING`; conservar la decisión administrativa. Es la semántica usada por `mock-api`.
- No exigir campos `syncStatus`; es interno Android.
- `201` o `200`, objeto completo `ShrinkageDto`, mismo `id`.
- Devolver `photoUri`/`audioFilePath` persistentes si el backend los reemplaza por URLs; Android los recibe, aunque el contenido local original permanece en el dispositivo.

### 5.9 `PATCH /mermas/{id}`

Protegido. Body exacto:

```json
{ "reviewStatus": "APPROVED" }
```

o:

```json
{ "reviewStatus": "REJECTED" }
```

- Solo `admin`; operador → 403.
- No aceptar `PENDING` en este endpoint porque Android solo envía decisión final.
- Registrar `reviewedBy=admin.id`, `reviewedAt=now`.
- `id` no encontrado → 404.
- `200` con `ShrinkageDto` completo y estado actualizado.
- Android conserva local `PENDING` si remoto falla y reintenta en `refreshReports`.
- No requerir nota de rechazo actualmente; puede añadir `reviewNote` extra si Android se adapta, pero no es requisito actual.

### 5.10 `POST /contacto`

Protegido. Body:

```json
{
  "subject": "Revisión de lote",
  "message": "Necesito validar una caducidad."
}
```

- `subject`, `message` no vacíos. Android exige asunto >=3 y mensaje >=10.
- Asociar `userId=JWT.sub`.
- Guardar timestamp y estado.
- `201` respuesta `{ "id": "uuid", "status": "RECEIVED" }`.
- Android solo muestra “Enviar” exitoso tras 2xx + respuesta `ContactResponseDto`. Campos extra tolerados. `id` y `status` pueden omitirse, pero es recomendable devolverlos.
- **No hay outbox offline para contacto** en el MVP. Si responde error, mostrar error y no afirmar envío.
- No confundir este endpoint con intents nativos de correo/teléfono/WhatsApp, que son independientes y no llaman API.

### 5.11 `POST /devices`

Protegido. Body enviado por `FarmaStockMessagingService`:

```json
{
  "token": "FCM_TOKEN",
  "platform": "ANDROID",
  "deviceName": "Pixel 8"
}
```

- `token` no vacío; `platform=ANDROID`; `deviceName` string.
- `userId` del JWT; no confiar en usuario del body.
- `token` es `PRIMARY KEY` o `UNIQUE`; re-registro actualiza usuario, platform, deviceName y `updatedAt`.
- Android llama `onNewToken` cuando FCM renueva token; backend debe responder 2xx. Android espera Unit; `{ "id": "...", "status": "REGISTERED" }` es tolerado.
- `201` primera vez, `200` actualización.
- **Recomendado para producción:** `DELETE /devices/{token}` en logout para desasociar dispositivo y `onDestroy`. El MVP actual no llama DELETE; si se implementa solo backend no rompe Android.
- Al cambiar usuario en el mismo teléfono, el upsert por token actualiza `userId`, evitando notificar al usuario anterior.
- Rechazar token vacío, no responder secretos del dispositivo.

## 6. Reglas de sincronización y transacciones

### Qué guarda Android

Room guarda lotes y mermas localmente. `syncStatus=PENDING` se usa para outbox; `SYNCED` significa que servidor confirmó operación. `syncStatus` no debe recibirse del servidor.

### Al reabrir/sincronizar

Android `refreshInventory` / `refreshReports` hace:

1. Cargar operaciones `PENDING` localmente.
2. Reintentar cada una contra backend.
3. Si éxito, actualizar syncStatus/delete local según tipo.
4. Si falla, conservar `PENDING`.
5. Hacer `GET` remoto.
6. Upsert remoto.
7. **Si una operación local sigue pendiente, no sobrescribirla con una respuesta remota antigua.**
8. Mantener banner offline si hubo error o pendientes.

### Backend debe

- Tratar `POST` con `id` existente como retry idempotente, no como duplicado.
- Responder 2xx solo tras `COMMIT`.
- Si recibe `POST /mermas` retry no resetear revisión.
- Ordenar GET de forma estable.
- No devolver campos que alternen innecesariamente.
- Paginar en backend futuro si hay muchos datos, pero entonces Android necesita adaptación; el contrato actual espera array completo.
- Usar transacciones para crear merma + evidencia + notificación, o patrón outbox servidor.
- Definir resolución de conflictos multi-dispositivo. Actual Android no tiene versionado `revision`, `etag`, `updatedAt` enviado por app ni merge completo; último upsert por id puede ganar. Si no se necesita multi-dispositivo, documentar.
- `lastSync` no se envía por Android; no implementar respuesta sync incremental sin cambio Android.

### `syncStatus` no es seguridad

Un cliente malicioso puede llamar API directamente. Backend siempre valida rol y estado. Android no puede ser única protección.

## 7. Reglas de negocio de referencia

### FEFO

- `daysRemaining = expirationDate - currentLocalDate`.
- `RED` si `daysRemaining < 0`.
- `AMBER` si `0 <= daysRemaining <= 30`.
- `GREEN` si `daysRemaining > 30`.
- On date expiration, still `AMBER`, no expired until next day. No depende de stock >0 salvo que producto decida; app muestra cantidad pero no filtra vencidos por `quantity`.
- Ordenar por fecha ascendente para salida primero.
- Confirmar retiro no borra lote; `isWithdrawn=true`.
- Admin ve alertas globales; operador opera su sucursal. Campo `branchName` persistido. Si producción usa multi-sucursal, filtrar server-side por sucursal y membresía; actual app usa `Sucursal Centro`.

### Recepción

No aceptar lote sin producto, lote, fecha válida, cantidad >0, foto y GPS. Android ya aplica esto. Backend no debe exigir formato UUID distinto ni `productName` exacto enum.
Cámara/GPS son evidencia, no reemplazan validación de inventario física. No inferir cantidad desde imagen.

### Mermas

No aceptar sin lote, motivo, nota de voz y fotografía. El motivo es texto. `reason`, notes, paths. Admin decide `APPROVED/REJECTED`. Reportar merma no implica retirar automáticamente lote; retiro preventivo es acción separada. Backend puede añadir regla transaccional pero no debe confundir estados.

### Permisos Android y backend

Android declara CAMERA, ubicación, micrófono y notificaciones. Concederlos no otorga acceso a API. Backend revisa JWT/rol. GPS y `FileProvider` no comparten acceso privado al API server.

## 8. Matriz de roles para backend

| Endpoint | `operador` | `admin` | Público |
| --- | --- | --- | --- |
| login/register | sí | sí | sí |
| `POST /users` | no | sí | no |
| `GET /users` | no | sí | no |
| `GET /users/me` | propio | propio | no |
| `GET /lotes` | sí | sí | no |
| `POST /lotes` | sí (regla propuesta) | sí | no |
| `PATCH /lotes/{id}` | sí (regla propuesta) | sí | no |
| `GET /mermas` | propias | todas | no |
| `POST /mermas` | sí | sí (regla propuesta) | no |
| `PATCH /mermas/{id}` | no | sí | no |
| `POST /contacto` | sí | sí | no |
| `POST /devices` | propio | propio | no |
| `DELETE /devices/{token}` | propio | propio | no |

UI role checks no sustituyen `authorizeRole`. Un admin no obtiene permisos que backend no haya implementado.

## 9. Evidencias: límite actual y diseño producción

### Lo que envía Android hoy

- Cámara crea archivo temporal `.jpg` en `cacheDir/images`.
- `FileProvider` devuelve `content://...`.
- Ubicación son `Double`.
- Micrófono crea `.m4a` temporal `cacheDir/audio`.
- Los campos `photoUri` se envían como **string**; `audioFilePath` como **string local absoluta**.
- El temporal puede desaparecer; no puede interpretarse como acceso disponible para el servidor.
- **Una API final debe aceptar los JSON actuales para no romper las pruebas, pero no debe depender de `content://` o `/data/user/...` como archivo accesible.**

El `mock-api` local no recibe bytes: simplemente guarda esos strings. No significa almacenamiento de imagen/audio real.

### Para producto final robusto

Implementar subida de evidencias antes de confirmar el lote/merma. Dos formas:

1. **Multipart:** `POST /evidencias` con `multipart/form-data`, campo `file`, tipo real `image/jpeg` o `audio/mp4`, límite tamaño, almacenamiento S3/Firebase Storage. Respuesta `{ "url": "https://...", "kind": "image", "id": "..." }`. Pasar URL persistente a `photoUri`/`audioFilePath`.
2. **Two-step signed URL:** solicitar URL temporal de upload, subir bytes directamente, confirmar backend con id de objeto. Mejor para archivos grandes.

Luego adaptar Android para leer `content://` con `ContentResolver`, subir bytes y usar URL retornada antes de `POST /lotes` / `POST /mermas`. Este cambio **no está incluido todavía**; no prometer que el APK actual suba binarios.

Storage debe bloquear acceso público no deseado, validar content type, tamaño y malware/escaneo según riesgo, usar nombres server-side, preservar audio `.m4a`, no guardar PII innecesaria. No hacer que `FileProvider` exponga el archivo al servidor.

## 10. Firebase Cloud Messaging

### Android ya implementa

- `@AndroidEntryPoint FarmaStockMessagingService`.
- `com.google.firebase.MESSAGING_EVENT`.
- `POST_NOTIFICATIONS` Android 13+ solicitado en contexto.
- canal propio `fefo_alerts`.
- `onNewToken` → `POST /devices`.
- `PendingIntent` deep link.
- `farmastock://dashboard`.
- `farmastock://shrinkage/{batchId}`.
- `BIG_TEXT`, title/body, `messageId`.
- `google-services.json` no está incluido y debe generarse para package `com.example.appcrud`.

### Servidor Sarid

Usar Firebase Admin SDK **backend**, service account segura. No reutilizar `google-services.json`. Guardar tokens en `devices`, eliminar inválidos `UNREGISTERED`, asociar a usuario, respetar permiso real del dispositivo. No garantizar entrega: permiso denegado, app desinstalada, sistema limita, offline.

Payload recomendado para evento real:

```json
{
  "message": {
    "token": "FCM_TOKEN",
    "notification": {
      "title": "Lote próximo a vencer",
      "body": "Lote X vence en 3 días"
    },
    "data": {
      "title": "Lote próximo a vencer",
      "body": "Lote X vence en 3 días",
      "batchId": "batch-001",
      "screen": "fefo",
      "deepLink": "farmastock://dashboard"
    },
    "android": { "priority": "HIGH" }
  }
}
```

Eventos:

- Cadencia de caducidad: lote entra en ámbar/rojo → alerta a roles configurados.
- Nueva merma → notificar admins.
- Revisión APPROVED/REJECTED → notificar reportador.
- Nueva asignación/recepción/retiro si producto lo requiere.
- `batchId` string; si se usa `farmastock://shrinkage/{batchId}`, enviar id seguro y app navegará a reporte de merma. Para alerta simple FEFO usar dashboard.
- No depender de `data.role` del cliente.

FCM se puede probar con Firebase console independientemente de `/devices`, pero backend sin Firebase Admin no genera eventos reales.

## 11. PostgreSQL sugerido

No es necesario usar exactamente estos nombres físicos; el mapper backend debe producir el JSON. No usar texto inseguro.

```sql
CREATE TABLE users (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  name TEXT NOT NULL,
  email TEXT NOT NULL UNIQUE,
  password_hash TEXT NOT NULL,
  role TEXT NOT NULL CHECK (role IN ('admin','operador')),
  is_active BOOLEAN NOT NULL DEFAULT true,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE batches (
  id UUID PRIMARY KEY,
  product_name TEXT NOT NULL,
  batch_code TEXT NOT NULL,
  expiration_date DATE NOT NULL,
  quantity INTEGER NOT NULL CHECK (quantity > 0),
  branch_name TEXT NOT NULL DEFAULT 'Sucursal Centro',
  photo_uri TEXT NOT NULL,
  latitude DOUBLE PRECISION NOT NULL CHECK (latitude BETWEEN -90 AND 90),
  longitude DOUBLE PRECISION NOT NULL CHECK (longitude BETWEEN -180 AND 180),
  is_withdrawn BOOLEAN NOT NULL DEFAULT false,
  created_by UUID REFERENCES users(id) ON DELETE SET NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX batches_expiration_idx ON batches(expiration_date);
CREATE INDEX batches_branch_idx ON batches(branch_name);

CREATE TABLE shrinkage_reports (
  id UUID PRIMARY KEY,
  batch_id UUID NOT NULL REFERENCES batches(id) ON DELETE RESTRICT,
  batch_label TEXT NOT NULL,
  reason TEXT NOT NULL,
  notes TEXT NOT NULL DEFAULT '',
  audio_file_path TEXT NOT NULL,
  photo_uri TEXT NOT NULL,
  review_status TEXT NOT NULL DEFAULT 'PENDING'
    CHECK (review_status IN ('PENDING','APPROVED','REJECTED')),
  created_at TIMESTAMPTZ NOT NULL,
  reported_by UUID REFERENCES users(id) ON DELETE SET NULL,
  reviewed_by UUID REFERENCES users(id) ON DELETE SET NULL,
  reviewed_at TIMESTAMPTZ,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX shrinkage_created_idx ON shrinkage_reports(created_at DESC);
CREATE INDEX shrinkage_status_idx ON shrinkage_reports(review_status);

CREATE TABLE contact_messages (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID REFERENCES users(id) ON DELETE SET NULL,
  subject TEXT NOT NULL,
  message TEXT NOT NULL,
  status TEXT NOT NULL DEFAULT 'RECEIVED',
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE devices (
  token TEXT PRIMARY KEY,
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  platform TEXT NOT NULL,
  device_name TEXT,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
```

Mapping examples:

- PostgreSQL `UUID` → JSON string.
- `expiration_date DATE` → `YYYY-MM-DD`.
- `created_at TIMESTAMPTZ` → epoch milliseconds `createdAt`.
- `password_hash` never output.
- `quantity` integer no string.
- No crear `syncStatus` server-side; es estado Android/Room.
- `reviewedAt` extra no se lee actualmente, pero útil para auditoría.
- `createdAt` de merma debe recibir/persistir epoch ms enviado por Android; `created_at` DB puede ser `timestamptz` con mapper. Si se usa Postgres `TIMESTAMPTZ`, insertar `to_timestamp(createdAt/1000.0)` en SQL, no pasar número directamente.
- `photoUri`/`audioFilePath` eventualmente deben ser URLs; actualmente son strings independientes.

### Idempotencia SQL

Para lotes:

```sql
INSERT INTO batches (...) VALUES (...)
ON CONFLICT (id) DO UPDATE SET ...
RETURNING *;
```

Para mermas no usar un `DO UPDATE SET review_status='PENDING'`. En conflicto actualizar datos pero preservar `reviewed_by`, `reviewed_at`, `reported_by`, `review_status` si la versión existente ya fue revisada y la operación es retry POST.

`POST /contacto` no debe ser retry-seguro si no hay `id`; el APK no envía id. Duplicados deben manejarse con key retry/idempotency si se desea fuerte garantía; actual MVP no lo hace.

## 12. Errores, logging y seguridad

- No `console.log(token)`, `Authorization`, password, service account ni SQL sensible.
- Redactar logs; correlation id por request recomendado.
- No `stack` en respuesta producción.
- Habilitar Helmet/CORS restringido; `*` solo ejemplo local.
- Validar body tamaño, `Content-Type`, ids, roles, `isFinite` números, fecha calendario real.
- No hacer `OR`/SQL concatenado; prepared statements.
- Limitar rate especialmente login/contact/devices.
- No revelar si correo existe.
- Revocar token en logout si se agrega refresh token; no se llama logout remoto actual.
- HTTPS siempre producción.
- `Access-Control-Allow-Headers: Content-Type, Authorization`.
- Preflight `OPTIONS`.
- `403` para rol insuficiente, `401` solo sesión.
- No responder `401` indefinidamente con token justo emitido; verificar reloj, secret y issuer/audience.
- Backend siempre verifica estado actual `is_active`, no confiar en claims `role` firmados sin estrategia de revocación.

## 13. Definition of Done para Sarid

### Autenticación

- [ ] `POST /login`, `POST /register` respuesta `AuthResponseDto` correcta.
- [ ] `accessToken`, no `token`.
- [ ] `user.role=admin/operador`.
- [ ] Rol no asignable por cliente en register.
- [ ] Contraseñas hash y secretos seguros.
- [ ] `GET /users/me` opcional pero recomendado.
- [ ] `401` token inválido/expirado; `403` rol insuficiente.
- [ ] Login incorrecto no rompe con error 500.
- [ ] Primer admin seguro sin seed producción.
- [ ] `POST /users` admin-only; crear trabajador/admin sin seed; no exponer secretos.

### Lotes

- [ ] GET array directo.
- [ ] Campos exactos y tipos correctos.
- [ ] `expirationDate=YYYY-MM-DD`, `quantity>0`, coordenadas numéricas.
- [ ] POST upsert por id estable y no duplica retries.
- [ ] Mismo id respuesta.
- [ ] PATCH `{isWithdrawn}`.
- [ ] Filtro seguro por rol/sucursal si multi-sucursal.
- [ ] Transacciones y `updated_at`.
- [ ] FEFO consistente.
- [ ] No exponer datos internos.

### Mermas

- [ ] GET rol; POST evidencia; PATCH admin only.
- [ ] `reviewStatus` correcto.
- [ ] POST retry no resetea revisión.
- [ ] `createdAt` epoch ms numérico.
- [ ] Mismo id.
- [ ] `notes` no nula.
- [ ] No auto-aprobación.
- [ ] `reportedBy` server-side.
- [ ] Notificación FCM opcional separada, no bloquear guardado si Firebase falla.

### Contacto / FCM

- [ ] `POST /contacto` y respuesta 2xx solo tras persistir.
- [ ] `POST /devices` upsert por token, usuario server-side.
- [ ] `google-services.json` Android + Firebase Admin backend.
- [ ] Permiso notificaciones no asumido.
- [ ] Eventos reales, no solo endpoint.
- [ ] `farmastock://dashboard` y `farmastock://shrinkage/{batchId}` manejados.
- [ ] `DELETE /devices/{token}` recomendado.

### Pruebas Android actual

- [ ] Reinstalar APK con URL final.
- [ ] Login admin/operador y reabrir app.
- [ ] Seed no necesario; crear usuarios por flujo producción.
- [ ] Dashboard online, vacío, error/retry, offline.
- [ ] Fecha calendario + foto + GPS + guardar.
- [ ] Room pendiente apagando API y reintento.
- [ ] Reporte merma con micrófono/foto.
- [ ] Admin aprueba/rechaza.
- [ ] Contacto 2xx; error no muestra éxito.
- [ ] `401` limpia backstack y va Login.
- [ ] `403` no rompe app.
- [ ] FCM foreground/background/deep link.
- [ ] Ejecutar Android `testDebugUnitTest`, `assembleDebug`, `npm test` mock si aplica.
- [ ] Probar contra base temporal, nunca producción durante seed/reset.

## 14. Referencia local temporal vs backend final

Para enseñar/validar contratos ejecutar `mock-api`. Usa `db.json`, JWT HS256, contraseñas con `scrypt`, roles, dispositivos y push opcional con Firebase Admin; no tiene subida binaria ni es producción.

Sarid no necesita convertir el repositorio Android. Primero hacer API contra `docs/farmastock-openapi.yaml` y `mock-api` tests; después compilar Android contra API final HTTPS. No hay clase backend a copiar en Kotlin; este documento es contrato, no arquitectura obligatoria backend.

## 15. Integración con backend heredado

No seguir usando `/equipos` para estas pantallas. No esperar `role=user`; backend final emite operador. No reutilizar `EquipoDto`. La API heredada puede conservar `/equipos` para otros usos pero Android FarmaStock consume `/lotes`.
