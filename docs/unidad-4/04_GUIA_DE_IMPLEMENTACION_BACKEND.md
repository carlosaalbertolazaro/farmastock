# 04 · Guía de implementación del backend — FarmaStock

**Propósito:** permitir que otra persona levante la API, conecte Firebase y despliegue el servicio sin adivinar variables ni rutas.  
**Alcance:** API REST de `mock-api/`, que para el MVP académico funciona como backend real de desarrollo y demostración.

---

## 1. Requisitos

| Herramienta | Versión mínima |
| --- | --- |
| Node.js | 20 |
| npm | 10 |
| Cuenta Firebase | Proyecto con app Android `com.example.appcrud` |
| Docker (opcional) | 24 |

No hay dependencias npm externas: la API usa solo módulos nativos de Node.

---

## 2. Ejecución local

```powershell
cd mock-api
npm start
```

Servidor por defecto:

- PC: `http://localhost:3000`
- Emulador Android: `http://10.0.2.2:3000/`
- Salud: `GET /health`

Para desarrollo con recarga automática:

```powershell
npm run dev
```

Para restaurar los datos de demostración:

```powershell
npm run reset
```

> `npm run reset` borra usuarios, dispositivos y movimientos, y vuelve a crear las cuentas de prueba. No lo ejecutes sobre datos que quieras conservar.

### Cuentas de demostración

| Rol | Correo | Contraseña |
| --- | --- | --- |
| `admin` | `gerente@farmastock.local` | `Admin123*` |
| `operador` | `operador@farmastock.local` | `Operador123*` |

---

## 3. Variables de entorno

Copia `.env.example` o define las variables en el proceso:

| Variable | Obligatoria | Uso |
| --- | --- | --- |
| `PORT` | No | Puerto HTTP. Por defecto `3000`. |
| `HOST` | No | Interfaz de escucha. Por defecto `0.0.0.0`. |
| `JWT_SECRET` | Sí en producción | Firma HS256. Usa 64 caracteres aleatorios. |
| `DATA_FILE` | No | Ruta del JSON persistente. Por defecto `mock-api/data/db.json`. |
| `FIREBASE_SERVICE_ACCOUNT_PATH` | Para push | Ruta a la cuenta de servicio de Firebase. |
| `FIREBASE_SERVICE_ACCOUNT` | Para push | JSON de la cuenta de servicio en una sola variable. |
| `FIREBASE_PROJECT_ID` | Opcional | Solo si la cuenta de servicio no incluye `project_id`. |

Generar un secreto:

```powershell
node -e "console.log(require('crypto').randomBytes(32).toString('hex'))"
```

**Nunca** subas `.env`, `service-account.json` ni `data/db.json` al repositorio.

---

## 4. Seguridad implementada

| Aspecto | Implementación |
| --- | --- |
| Contraseñas | `scrypt` con salt aleatorio de 16 bytes y comparación en tiempo constante. |
| Tokens | JWT HS256 firmado con `JWT_SECRET`, vigencia de 8 horas. |
| Claims | `sub`, `role`, `iat`, `exp`. |
| Autorización | Validación de rol en cada endpoint protegido. |
| Registro público | Fuerza `operador`; ignora un rol enviado por el cliente. |
| Alta de personal | `POST /users` exige rol `admin`. |
| Respuestas | Eliminan `password`, `passwordHash` y `passwordSalt`. |
| Dispositivos | Un usuario solo puede borrar su propio token FCM. |
| Persistencia | Escritura atómica mediante archivo temporal y `rename`. |

### Flujo de autenticación

```text
POST /login { email, password }
  → busca usuario por correo
  → verifyPassword con scrypt
  → issueToken(user, JWT_SECRET)
  → 200 { accessToken, user }

Petición protegida
  → Authorization: Bearer <jwt>
  → verifyToken valida firma y exp
  → busca usuario por sub
  → si falta o es inválido: 401
  → si el rol no alcanza: 403
```

---

## 5. Endpoints

| Método | Ruta | Auth | Rol | Códigos esperados |
| --- | --- | --- | --- | --- |
| GET | `/health` | No | — | 200 |
| POST | `/login` | No | — | 200, 400 |
| POST | `/register` | No | — | 201, 400, 409 |
| GET | `/users/me` | Sí | Ambos | 200, 401 |
| GET | `/users` | Sí | Admin | 200, 401, 403 |
| POST | `/users` | Sí | Admin | 201, 400, 403, 409 |
| GET | `/lotes` | Sí | Ambos | 200, 401 |
| POST | `/lotes` | Sí | Ambos | 201, 200, 400, 401 |
| PATCH | `/lotes/{id}` | Sí | Ambos | 200, 401, 404 |
| GET | `/mermas` | Sí | Ambos | 200, 401 |
| POST | `/mermas` | Sí | Ambos | 201, 200, 400, 401 |
| PATCH | `/mermas/{id}` | Sí | Admin | 200, 401, 403, 404 |
| POST | `/contacto` o `/contact` | Sí | Ambos | 201, 400, 401 |
| POST | `/devices` | Sí | Ambos | 201, 200, 400, 401 |
| DELETE | `/devices/{token}` | Sí | Ambos | 200, 401, 404 |

El contrato completo está en `docs/farmastock-openapi.yaml`.

---

## 6. Ejemplos con PowerShell

### Login

```powershell
$login = Invoke-RestMethod `
  -Method Post `
  -Uri http://localhost:3000/login `
  -ContentType 'application/json' `
  -Body '{"email":"gerente@farmastock.local","password":"Admin123*"}'

$token = $login.accessToken
$headers = @{ Authorization = "Bearer $token" }
```

### Consultar inventario

```powershell
Invoke-RestMethod -Uri http://localhost:3000/lotes -Headers $headers | ConvertTo-Json -Depth 5
```

### Registrar un lote

```powershell
$batch = @{
  id = [guid]::NewGuid().ToString()
  productName = 'Amoxicilina 250 mg'
  batchCode = 'LOT-DEMO-001'
  expirationDate = '2027-10-31'
  quantity = 25
  branchName = 'Sucursal Centro'
  photoUri = 'content://demo/amoxicilina.jpg'
  latitude = 16.61582
  longitude = -93.09024
  isWithdrawn = $false
} | ConvertTo-Json

Invoke-RestMethod -Method Post -Uri http://localhost:3000/lotes `
  -Headers $headers -ContentType 'application/json' -Body $batch
```

### Aprobar una merma

```powershell
$mermas = Invoke-RestMethod -Uri http://localhost:3000/mermas -Headers $headers
$id = $mermas[0].id

Invoke-RestMethod -Method Patch -Uri "http://localhost:3000/mermas/$id" `
  -Headers $headers -ContentType 'application/json' `
  -Body '{"reviewStatus":"APPROVED"}'
```

### Registrar y borrar un dispositivo

```powershell
Invoke-RestMethod -Method Post -Uri http://localhost:3000/devices `
  -Headers $headers -ContentType 'application/json' `
  -Body '{"token":"fcm-demo","platform":"ANDROID","deviceName":"Pixel 8"}'

Invoke-RestMethod -Method Delete -Uri http://localhost:3000/devices/fcm-demo -Headers $headers
```

---

## 7. Firebase Admin y push real

### 7.1 Lado Android

1. En Firebase Console, crea el proyecto y registra una app Android con paquete `com.example.appcrud`.
2. Descarga `google-services.json` y colócalo en `app/google-services.json`.
3. Recompila. El plugin de Google Services se aplica automáticamente cuando el archivo existe.
4. Al iniciar sesión, la app obtiene el token FCM y llama `POST /devices`.

### 7.2 Lado servidor

1. En Firebase Console → Configuración del proyecto → Cuentas de servicio → **Generar nueva clave privada**.
2. Guarda el JSON fuera del repositorio, por ejemplo `C:\secrets\farmastock-service-account.json`.
3. Agrega la ruta a `mock-api/.env`; la API lo carga automáticamente al iniciar:

```text
FIREBASE_SERVICE_ACCOUNT_PATH=C:\secrets\farmastock-service-account.json
```

También puedes definirla solo para la sesión actual:

```powershell
$env:FIREBASE_SERVICE_ACCOUNT_PATH = 'C:\secrets\farmastock-service-account.json'
npm start
```

O usar el JSON en una sola variable:

```powershell
$env:FIREBASE_SERVICE_ACCOUNT = Get-Content 'C:\secrets\farmastock-service-account.json' -Raw
```

Para verificar las credenciales sin un dispositivo, envía una prueba a un token inválido: FCM debe responder `400 INVALID_ARGUMENT` con “registration token is not a valid FCM registration token”. Eso confirma que la cuenta de servicio autenticó correctamente; la entrega real requiere un token de dispositivo.

### 7.3 Eventos que disparan push

| Evento | Destinatario | Título |
| --- | --- | --- |
| `POST /lotes` con caducidad ≤ 30 días | Todos los `admin` | Lote próximo a vencer / caducado |
| `POST /mermas` | Todos los `admin` | Nueva merma pendiente |
| `PATCH /mermas/{id}` | Operador que reportó | Merma aprobada / rechazada |

Si Firebase no está configurado, la API **no falla**: registra el evento y omite el envío. Esto permite demostrar los procesos sin credenciales.

### 7.4 Verificación

- En la app, inicia sesión y revisa que `POST /devices` responda `201`.
- En el servidor, crea una merma desde el operador.
- El gerente debe recibir la notificación en el canal `fefo_alerts`.
- Al tocar la notificación se abre la pantalla de revisión.
- Al cerrar sesión, `DELETE /devices/{token}` debe responder `200`.

---

## 8. Despliegue HTTPS

### Render

1. Sube `mock-api/` a un repositorio o usa el monorepo.
2. Crea un **Web Service** con:
   - Build: `npm install --omit=dev`
   - Start: `npm start`
   - Health check: `/health`
3. Agrega `JWT_SECRET` con valor generado.
4. Monta un disco persistente en `/var/data` y define `DATA_FILE=/var/data/db.json`.
5. Render entrega HTTPS automático.

`render.yaml` ya contiene esa configuración como plantilla.

### Docker

```powershell
cd mock-api
docker build -t farmastock-api .
docker run -p 3000:3000 `
  -e JWT_SECRET="<secreto>" `
  -e DATA_FILE=/data/db.json `
  -v farmastock-data:/data `
  farmastock-api
```

### Apuntar la app al backend

```powershell
.\gradlew.bat assembleDebug -PAPI_BASE_URL=https://tu-servicio.onrender.com/
```

La URL debe terminar en `/`. La variante debug permite HTTP local solo para desarrollo; el backend público debe ser HTTPS.

---

## 9. Pruebas

```powershell
cd mock-api
npm test
```

Cobertura actual: 11 pruebas de integración.

| Prueba | Qué valida |
| --- | --- |
| health y login | Roles `admin` y `operador`. |
| lotes exige token | 401 sin JWT y orden por caducidad. |
| recepción y retiro | Idempotencia por `id`. |
| mermas | Solo admin revisa; operador ve las suyas. |
| hash y JWT alterado | Contraseñas con hash y rechazo de firma inválida. |
| contacto y dispositivos | Alta y baja de token FCM. |
| registro | Crea operador y `/users/me` responde. |
| personal | Admin crea usuarios; no hay autoescalado. |
| expiración y push | JWT vencido rechazado; sin cuenta de servicio no se intenta enviar. |

---

## 10. Limitaciones conocidas

- Persistencia en archivo JSON, no en base relacional.
- Sin rate limiting ni bloqueo por intentos fallidos.
- Sin refresh token ni revocación individual de JWT.
- Sin auditoría inmutable ni backups automáticos.
- Sin carga durable de fotos/audio.
- Sin notificaciones programadas; los push son por evento de negocio.

Estas limitaciones están documentadas en `docs/unidad-4/05_SEGUIMIENTO_Y_EVIDENCIAS.md`. Para el alcance académico, la API cumple JWT, roles, códigos HTTP, dispositivos y los tres procesos.
