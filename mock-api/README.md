# FarmaStock API

API REST de FarmaStock para desarrollo y demostración académica. Usa solo módulos nativos de Node.js, persiste en un archivo JSON y aplica JWT, roles y contraseñas con hash.

> **No es el backend de una farmacia real.** No tiene base relacional, auditoría, backups automáticos, rate limiting ni carga durable de archivos. Para producción se recomienda PostgreSQL, HTTPS, observabilidad y almacenamiento de objetos.

## 1. Iniciar

Requiere Node.js 20 o superior. No necesita `npm install` porque no hay dependencias externas.

```powershell
cd mock-api
npm start
```

Disponible en:

- PC: `http://localhost:3000`
- Emulador Android: `http://10.0.2.2:3000/`
- Salud: `GET /health`

Para recarga automática:

```powershell
npm run dev
```

Para restaurar los datos de demostración:

```powershell
npm run reset
```

## 2. Cuentas de prueba

| Rol | Correo | Contraseña |
| --- | --- | --- |
| Gerente / administrador | `gerente@farmastock.local` | `Admin123*` |
| Operador de almacén | `operador@farmastock.local` | `Operador123*` |

Las contraseñas se guardan con `scrypt` y salt aleatorio. El registro público siempre crea `operador`; solo un `admin` puede crear otras cuentas con `POST /users`.

## 3. Datos incluidos

- Tres lotes: vigente, próximo a vencer y caducado.
- Una merma pendiente y una aprobada.
- Contactos y dispositivos vacíos al restablecer.
- Configuración JWT generada al primer arranque.

## 4. Endpoints

| Método | Ruta | Autorización |
| --- | --- | --- |
| GET | `/health` | Pública |
| POST | `/login`, `/register` | Pública |
| GET | `/users/me` | Bearer |
| GET, POST | `/users` | Solo `admin` |
| GET, POST | `/lotes` | Bearer |
| PATCH | `/lotes/{id}` | Bearer |
| GET, POST | `/mermas` | Bearer |
| PATCH | `/mermas/{id}` | Solo `admin` |
| POST | `/contacto` o `/contact` | Bearer |
| POST | `/devices` | Bearer |
| DELETE | `/devices/{token}` | Bearer, dueño del token |

El contrato completo está en `docs/farmastock-openapi.yaml`.

## 5. Variables de entorno

| Variable | Uso |
| --- | --- |
| `PORT` | Puerto HTTP, por defecto `3000`. |
| `HOST` | Interfaz de escucha, por defecto `0.0.0.0`. |
| `JWT_SECRET` | Firma HS256. Obligatoria en producción. |
| `DATA_FILE` | Ruta del JSON persistente. |
| `FIREBASE_SERVICE_ACCOUNT_PATH` | Ruta a la cuenta de servicio. |
| `FIREBASE_SERVICE_ACCOUNT` | Cuenta de servicio en una variable. |

Copia `.env.example` como `mock-api/.env`: la API lo carga automáticamente al iniciar. Para push real, `FIREBASE_SERVICE_ACCOUNT_PATH` debe apuntar a un JSON fuera del repositorio. Nunca subas `.env`, secretos ni `data/db.json`.

## 6. Notificaciones

La API envía push con Firebase HTTP v1 cuando existe una cuenta de servicio:

- Lote nuevo con caducidad ≤ 30 días → administradores.
- Merma nueva → administradores.
- Merma aprobada o rechazada → operador que reportó.

Sin cuenta de servicio, los procesos siguen funcionando y el envío se omite.

## 7. Pruebas

```powershell
npm test
```

Son 11 pruebas de integración: login, JWT, roles, recepción/retiro/edición de lotes, foto compartida, mermas, contacto, dispositivos, alta de personal y expiración de token.

## 8. Despliegue

Incluye `Dockerfile`, `.dockerignore` y `render.yaml`. La guía paso a paso está en `docs/unidad-4/04_GUIA_DE_IMPLEMENTACION_BACKEND.md`.
