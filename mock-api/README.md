# FarmaStock Mock API

API local temporal para probar Android sin depender del backend final de Sarid. Usa únicamente módulos nativos de Node.js y persiste cambios en `data/db.json`. **No está destinada a producción**: las contraseñas semilla son públicas y las sesiones duran 8 horas.

## 1. Iniciar

Requiere Node.js 20 o superior. No necesita `npm install`.

```powershell
cd mock-api
npm start
```

Queda disponible en:

- PC: `http://localhost:3000`.
- Emulador Android: `http://10.0.2.2:3000/`.
- Salud: `GET http://localhost:3000/health`.

El `API_BASE_URL` predeterminado de esta rama Android ya apunta a `http://10.0.2.2:3000/`. Reinstala o vuelve a ejecutar la app después de cambiar esa propiedad.

## 2. Cuentas de prueba

| Rol funcional | Correo | Contraseña | `role` JSON |
| --- | --- | --- | --- |
| Gerente / administrador | `gerente@farmastock.local` | `Admin123*` | `admin` |
| Operador de almacén | `operador@farmastock.local` | `Operador123*` | `operador` |

### ¿Cómo inicia sesión el gerente?

1. Inicia la Mock API.
2. Abre FarmaStock en el emulador.
3. Escribe `gerente@farmastock.local` y `Admin123*`.
4. Pulsa **Iniciar sesión**.
5. `POST /login` devuelve `role: "admin"`; Android guarda token y rol y abre `admin/dashboard`.
6. En el panel verá **Gerente · Alertas globales**, el acceso **Aprobación de Mermas** y no verá el botón **Recibir Lote** ni las acciones operativas de retiro/reporte.

El operador entra con la segunda cuenta y sí puede recibir lotes, confirmar retiros y reportar mermas. El registro público siempre crea operadores, aunque el cuerpo intente enviar otro rol.

## 3. Datos incluidos

- Tres lotes: uno vigente, uno próximo a vencer y uno caducado. Las fechas se recalculan al restablecer los datos.
- Una merma pendiente y una aprobada para probar la revisión del gerente.
- Contactos, dispositivos y sesiones vacíos al restablecer.

Para restaurar el estado inicial, detén el servidor y ejecuta:

```powershell
npm run reset
npm start
```

## 4. Endpoints

| Método | Ruta | Autorización |
| --- | --- | --- |
| GET | `/health` | Pública |
| POST | `/login`, `/register` | Pública |
| GET | `/users/me` | Bearer |
| GET, POST | `/users` | Solo `admin`; crear `admin` u `operador`, sin seeds |
| POST | `/users/me/password` | Recomendado backend final; no implementado aún en esta Mock API |
| GET, POST | `/lotes` | Bearer |
| PATCH | `/lotes/{id}` | Bearer |
| GET, POST | `/mermas` | Bearer; GET admin ve todos y operador solo los suyos |
| PATCH | `/mermas/{id}` | Solo `admin` |
| POST | `/contacto` | Bearer |
| POST | `/devices` | Bearer |

Los `POST` de lotes y mermas respetan el `id` enviado por Android para que los reintentos sean idempotentes.

## 5. Pruebas de la API

```powershell
cd mock-api
npm test
```

La suite usa un puerto y una base temporales, por lo que no altera `data/db.json`.

## 6. Pruebas recomendadas en Android

1. **Login por rol:** entra con ambas cuentas y compara acciones disponibles.
2. **Dashboard:** sincroniza los tres lotes y revisa el semáforo FEFO.
3. **Offline:** detén la API y vuelve a abrir el dashboard; deben aparecer Room y el banner offline.
4. **Outbox:** con la API detenida recibe un lote o reporta una merma; reinicia la API y pulsa reintentar.
5. **Recepción:** prueba permisos de cámara/GPS, foto, coordenadas y validación de campos.
6. **Mermas:** graba y detén la nota de voz, adjunta foto y envía; inicia como gerente para aprobarla o rechazarla.
7. **401:** borra la sesión en `data/db.json` o deja que expire; la siguiente petición protegida debe regresar a Login.
8. **Contacto:** envía el formulario y prueba correo, llamada y WhatsApp.

## 7. Teléfono físico

PC y teléfono deben compartir red. Obtén la IPv4 del PC con `ipconfig` y compila indicando la URL:

```powershell
./gradlew installDebug "-PAPI_BASE_URL=http://IP_DEL_PC:3000/"
```

La variante `debug` permite HTTP local mediante su configuración de red. Si Windows solicita permiso de firewall, habilita Node.js únicamente en la red privada de pruebas.

## 8. Cambiar al backend final

No es necesario modificar Kotlin: Sarid solo necesita respetar `docs/FARMASTOCK_API_CONTRACT.md` y compilar con su URL:

```powershell
./gradlew installDebug "-PAPI_BASE_URL=https://API_FINAL/"
```

FCM real sigue requiriendo `google-services.json` y Firebase Admin; esta API solamente valida el registro local del token.
