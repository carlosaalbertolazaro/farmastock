# FarmaStock — índice de documentación

Este índice separa lo que ya está implementado de lo que backend/producción debe completar. No usar los datos de prueba como documentación funcional definitiva.

## Para Sarid: API y backend

0. **[FARMASTOCK_PRODUCTION_GUIDE.md](FARMASTOCK_PRODUCTION_GUIDE.md)** — guía de producción: qué falta actualmente, mínimo production-ready vs 100 %, backend/final HTTPS, FCM, evidencias, seguridad, Room, signed release, testing y checklist.
1. **[FARMASTOCK_SARID_API_GUIDE.md](FARMASTOCK_SARID_API_GUIDE.md)** — guía paso a paso para construir la API final: autenticación, roles, endpoints, JSON exacto, status, JWT, SQL, transacciones, idempotencia/outbox, `POST /users`, evidencias, FCM, seguridad, pruebas y Definition of Done.
2. **[farmastock-openapi.yaml](farmastock-openapi.yaml)** — OpenAPI 3.0.3 importable a Swagger/Postman; contrato mínimo `/login`, `/register`, `/users`, `/lotes`, `/mermas`, `/contacto`, `/devices`, seguridad Bearer.
3. **[FARMASTOCK_API_CONTRACT.md](FARMASTOCK_API_CONTRACT.md)** — resumen abreviado; enlaza guía detallada.
4. **[../mock-api/README.md](../mock-api/README.md)** — API Node local temporal, comandos, cuentas, URL emulador/físico, offline y reset.
5. **[../mock-api/src/app.js](../mock-api/src/app.js)** — implementación local de referencia; no copiar credenciales/almacenamiento JSON producción.

## Android/app

- **[FARMASTOCK_TECHNICAL_GUIDE.md](FARMASTOCK_TECHNICAL_GUIDE.md)** — arquitectura, cada carpeta, cada clase/modelo/usecase, DI, `StateFlow`, Room, sync, hardware, permisos, FCM, navegación, build, tests, limitaciones y recorrido de estudio.
- **[FARMASTOCK_BUSINESS_RULES.md](FARMASTOCK_BUSINESS_RULES.md)** — negocio, roles, procesos, FEFO, recepción, retiro, merma, offline, contacto, sesión, límites y criterios de aceptación.
- **[HARDWARE_STUDY_GUIDE.md](HARDWARE_STUDY_GUIDE.md)** — guía histórica detallada `core/hardware`, FileProvider, Fused GPS, `callbackFlow/awaitClose`, MediaRecorder, pruebas y Compose. La nota inicial distingue el estado `feat/hardware-core`.
- **[../README.md](../README.md)** — inicio rápido y estado actual.
- **[../app/build.gradle.kts](../app/build.gradle.kts)**, **[../gradle/libs.versions.toml](../gradle/libs.versions.toml)** — build y dependencias.

## Puntos clave

- `POST /users` + `Administración de personal`: crear trabajadores sin seed, roles `admin`/`operador`.
- Fecha `expirationDate` seleccionada con `DatePicker`; output `YYYY-MM-DD`.
- `StateFlow` + `collectAsStateWithLifecycle`.
- Room offline `PENDING`, preservación local frente a respuesta remota antigua, retry.
- Evidencias actuales son rutas; production necesita upload durable.
- FCM requiere `google-services.json` + Firebase Admin.
- No se ha hecho commit ni push.

## No confundir estado

- Mock local no es API final.
- Contrato documentado no significa endpoint backend implementado.
- `mustChangePassword`/`POST /users/me/password` recomendados no significa Android ya lo impone.
- `POST /evidencias` recomendado no implementado actual.
- FCM service Android no significa backend envía mensajes sin Firebase.
- Unit tests no sustituyen device test/API integration production.
