# Contrato API esperado por FarmaStock Android

> **Contrato OpenAPI:** [farmastock-openapi.yaml](farmastock-openapi.yaml).

El backend heredado actualmente solo ofrece `POST /register`, `POST /login` y el CRUD anterior de equipos. Los siguientes contratos son los que consume esta versión Android y deben implementarse o adaptarse en el backend; no se presentan como servicios ya desplegados.

## Autenticación disponible

- `POST /login` y `POST /register` con `{ "email", "password" }`.
- Registro Android agrega `role: "operador"`.
- Respuesta esperada: `{ "accessToken", "user": { "email", "role" } }`.
- `admin` conserva acceso administrativo; `user`, `operador` o un rol ausente se interpretan como operador.
- `401` en cualquier petición limpia la sesión local y regresa a Login.

## Contratos nuevos requeridos

| Operación | Endpoint | Resultado offline Android |
| --- | --- | --- |
| Consultar lotes | `GET /lotes` | Conserva y muestra Room con banner offline. |
| Recibir lote | `POST /lotes` | Guarda outbox local con el mismo `id` y reintenta. |
| Retiro preventivo | `PATCH /lotes/{id}` con `{ "isWithdrawn": true }` | Marca el lote local y reintenta. |
| Editar lote | `PATCH /lotes/{id}` con `productName`, `batchCode`, `expirationDate`, `quantity` | Actualiza campos editables si la API responde; conserva evidencia, GPS, sucursal y `isWithdrawn`. |
| Consultar mermas | `GET /mermas` | Conserva reportes en Room. |
| Reportar merma | `POST /mermas` | Guarda outbox local con el mismo `id`. |
| Revisar merma | `PATCH /mermas/{id}` con `{ "reviewStatus": "APPROVED" | "REJECTED" }` | Conserva la decisión pendiente. |
| Crear personal | `POST /users` con `{ "name", "email", "password", "role": "admin" | "operador" }`; solo `admin` | Sin seeds; no se devuelven secretos; contraseña temporal. |
| Contacto | `POST /contacto` con `{ "subject", "message" }` | No muestra éxito hasta recibir respuesta del servidor. |
| Registrar dispositivo FCM | `POST /devices` con `{ "token", "platform": "ANDROID", "deviceName" }` | Reintenta cuando Firebase emita otro token. |

### Lote JSON

```json
{
  "id": "uuid",
  "productName": "Paracetamol 500 mg",
  "batchCode": "LOT-2026-001",
  "expirationDate": "2027-03-31",
  "quantity": 40,
  "branchName": "Sucursal Centro",
  "photoUri": "content://...",
  "latitude": 16.61582,
  "longitude": -93.09024,
  "isWithdrawn": false
}
```

### Merma JSON

```json
{
  "id": "uuid",
  "batchId": "uuid-del-lote",
  "batchLabel": "Paracetamol 500 mg · LOT-2026-001",
  "reason": "Cadena de frío",
  "notes": "Observaciones",
  "audioFilePath": "/cache/audio/nota.m4a",
  "photoUri": "content://...",
  "reviewStatus": "PENDING",
  "createdAt": 1790000000000
}
```

Las rutas locales de archivos acreditan la captura en el dispositivo, pero no sustituyen URLs públicas ni carga multipart. Antes de una entrega multi-dispositivo, el backend debe proporcionar almacenamiento de evidencias y Android debe reemplazar esos campos por las URLs resultantes.

## Firebase

El servicio, canal `fefo_alerts`, permiso y deep links están implementados. El cliente ya cuenta con `app/google-services.json` de desarrollo y el plugin de Google Services se aplica cuando el archivo existe. Para enviar mensajes reales falta configurar la cuenta de servicio de Firebase Admin en el servidor; sin ella la API omite el envío y lo informa.
