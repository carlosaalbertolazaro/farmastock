# FarmaStock — índice de documentación

Este índice separa lo implementado de lo que depende de credenciales o de un backend de producción. La documentación de Unidad 4 está en `docs/unidad-4/`.

## Unidad 4 · entregables académicos

| Documento | Contenido |
| --- | --- |
| [`unidad-4/00_LEEME.md`](unidad-4/00_LEEME.md) | Índice del paquete y estado real. |
| [`unidad-4/01_INGENIERIA_DE_REQUERIMIENTOS.md`](unidad-4/01_INGENIERIA_DE_REQUERIMIENTOS.md) | Negocio, roles, matriz rol × funcionalidad, tres procesos, 19 historias, MoSCoW y trazabilidad. |
| [`unidad-4/02_WIREFRAMES_Y_NAVEGACION.md`](unidad-4/02_WIREFRAMES_Y_NAVEGACION.md) | Wireframes Must, rutas reales, deep links y estados UI. |
| [`unidad-4/03_ARQUITECTURA_Y_CONTRATOS.md`](unidad-4/03_ARQUITECTURA_Y_CONTRATOS.md) | Clean Architecture, MVVM, Hilt, Room, Retrofit, JWT, contratos y hardware. |
| [`unidad-4/04_GUIA_DE_IMPLEMENTACION_BACKEND.md`](unidad-4/04_GUIA_DE_IMPLEMENTACION_BACKEND.md) | Ejecución local, variables, Firebase Admin, despliegue HTTPS y pruebas. |
| [`unidad-4/05_SEGUIMIENTO_Y_EVIDENCIAS.md`](unidad-4/05_SEGUIMIENTO_Y_EVIDENCIAS.md) | Matriz de rúbrica, evidencias, guion de demostración y pendientes reales. |

## API y backend

0. [`FARMASTOCK_PRODUCTION_GUIDE.md`](FARMASTOCK_PRODUCTION_GUIDE.md) — brechas hacia producción: HTTPS, FCM, evidencias, seguridad, Room, release y checklist.
1. [`FARMASTOCK_SARID_API_GUIDE.md`](FARMASTOCK_SARID_API_GUIDE.md) — guía para una API final con JWT, roles, SQL, transacciones, idempotencia, `POST /users`, evidencias y FCM.
2. [`farmastock-openapi.yaml`](farmastock-openapi.yaml) — OpenAPI 3 importable a Swagger/Postman.
3. [`FARMASTOCK_API_CONTRACT.md`](FARMASTOCK_API_CONTRACT.md) — resumen del contrato.
4. [`../mock-api/README.md`](../mock-api/README.md) — API Node del MVP: comandos, cuentas, JWT, roles, dispositivos y reset.
5. [`../mock-api/src/app.js`](../mock-api/src/app.js) — implementación de referencia; no copiar el almacenamiento JSON a producción.

## Android y app

- [`GUIA_ESTUDIO_EXAMEN_FARMASTOCK.md`](GUIA_ESTUDIO_EXAMEN_FARMASTOCK.md) y [PDF](GUIA_ESTUDIO_EXAMEN_FARMASTOCK.pdf) — guía de estudio para la defensa.
- [`FARMASTOCK_TECHNICAL_GUIDE.md`](FARMASTOCK_TECHNICAL_GUIDE.md) — arquitectura, carpetas, clases, DI, `StateFlow`, Room, hardware, FCM, navegación y pruebas.
- [`FARMASTOCK_BUSINESS_RULES.md`](FARMASTOCK_BUSINESS_RULES.md) — roles, procesos, FEFO, recepción, retiro, merma, offline y aceptación.
- [`HARDWARE_STUDY_GUIDE.md`](HARDWARE_STUDY_GUIDE.md) — cámara, GPS, audio, `FileProvider`, `callbackFlow/awaitClose` y `MediaRecorder`.
- [`../README.md`](../README.md) — inicio rápido y estado actual.
- [`../app/build.gradle.kts`](../app/build.gradle.kts) y [`../gradle/libs.versions.toml`](../gradle/libs.versions.toml) — build y dependencias.

## Puntos clave

- `POST /users` y **Administración de personal** crean trabajadores sin seeds; roles `admin`/`operador`.
- La caducidad se selecciona con `DatePicker` y se guarda como `YYYY-MM-DD`.
- `StateFlow` se observa con `collectAsStateWithLifecycle`.
- Room conserva cambios `PENDING` y no los sobrescribe con respuestas remotas antiguas.
- Las evidencias actuales son rutas locales; producción necesita carga durable.
- FCM: `google-services.json` del cliente presente en local; falta la cuenta de servicio del servidor para push real.
- La API usa JWT HS256 y contraseñas con `scrypt`; no es un backend de producción.

## No confundir el estado

- La Mock API no es la API final de una farmacia.
- El contrato documentado no sustituye un despliegue HTTPS verificado.
- `mustChangePassword` está modelado, pero Android no impone todavía el cambio obligatorio.
- `POST /evidencias` recomendado no está implementado; las fotos y audios son locales.
- El servicio FCM de Android no envía nada por sí solo: el backend debe tener Firebase Admin.
- Las pruebas unitarias no sustituyen pruebas instrumentadas en dispositivo ni una prueba E2E de producción.
