# 05 · Seguimiento, rúbrica y evidencias — FarmaStock

**Fecha de corte:** 6 de diciembre de 2026  
**Rama:** `main` (merge de `feat/farmastock-mvp`)  
**Modalidad:** individual  
**Estado general:** MVP funcional; la cuenta de servicio de Firebase está configurada. Queda pendiente la entrega en dispositivo y el despliegue HTTPS público.

---

## 1. Matriz de rúbrica

| Criterio | Peso | Estado | Evidencia |
| --- | :---: | --- | --- |
| Requerimientos | 10% | **Completo** | `01_INGENIERIA_DE_REQUERIMIENTOS.md`: negocio, roles, matriz, 3 procesos, 19 historias, MoSCoW, trazabilidad. |
| Procesos del MVP | 15% | **Completo** | P-01 FEFO, P-02 merma, P-03 personal; pantallas y endpoints conectados. |
| Autenticación, roles y contacto | 10% | **Completo** | JWT, roles en servidor, registro público como operador, `POST /users` admin-only, `POST /contacto`, pantallas Login/Registro/Contacto. |
| API backend | 15% | **Completo en código** | JWT HS256, contraseñas con scrypt, códigos HTTP, CRUD de procesos, `users/me`, `devices`, OpenAPI, 9 pruebas. HTTPS público requiere despliegue. |
| Arquitectura | 15% | **Completo** | Clean por feature, MVVM, `StateFlow`, `collectAsStateWithLifecycle`, Hilt, casos de uso, `Result`, `SessionStore`. |
| Red y Room | 10% | **Completo** | Retrofit 3 + kotlinx.serialization + OkHttp interceptor, DTOs, Room, outbox PENDING/SYNCED, reintento idempotente. |
| FCM | 10% | **Implementado; credenciales configuradas; entrega en dispositivo pendiente** | Token al iniciar sesión, baja al cerrar, `DELETE /devices`, permiso contextual, canal `fefo_alerts`, deep links, push del backend en eventos. |
| Hardware | 10% | **Completo** | Cámara, GPS y micrófono detrás de interfaces, casos de uso, permisos en contexto y liberación de recursos. |
| Calidad y equipo | 5% | **Completo** | 22 pruebas Android, 9 pruebas API, documentación y guion de demostración. |

### Lectura honesta

- **FCM:** el código del cliente y del servidor está completo. `google-services.json` y la cuenta de servicio ya están configurados; la API obtuvo un token de Firebase y solo rechazó un token de prueba inválido. Falta registrar un dispositivo real y capturar la notificación.
- **HTTPS:** la API corre en HTTP local para desarrollo. El despliegue HTTPS está preparado con `Dockerfile`, `.env.example` y `render.yaml`, pero requiere una cuenta de hosting.
- **Evidencias multimedia:** las rutas de foto y audio son locales (`content://`, caché). La carga durable a un almacenamiento de objetos está fuera del MVP y declarada como Won't.

---

## 2. Estado por proceso

### P-01 · Inventario FEFO y retiro preventivo

| Paso | Implementado | Verificación |
| --- | :---: | --- |
| Login de operador | Sí | `POST /login` + `LoginScreen` |
| Dashboard con semáforo | Sí | `ObserveBatchesUseCase` + `FefoPolicy` |
| Recepción con fecha | Sí | `DatePicker` + `ReceiveBatchUseCase` |
| Foto con cámara | Sí | `CameraRepository` + `TakePicture` |
| Ubicación GPS | Sí | `LocationRepository` + `FusedLocationProviderClient` |
| Guardado local primero | Sí | Room `PENDING` |
| Envío a API | Sí | `POST /lotes` idempotente |
| Retiro preventivo | Sí | `PATCH /lotes/{id}` |
| Sin conexión | Sí | Room + banner + reintento |

### P-02 · Merma y revisión

| Paso | Implementado | Verificación |
| --- | :---: | --- |
| Motivo de merma | Sí | `ShrinkageReason` |
| Nota de voz | Sí | `AudioRepository` + `MediaRecorder` |
| Foto obligatoria | Sí | `CameraRepository` |
| Reporte local | Sí | Room `PENDING` |
| Envío a API | Sí | `POST /mermas` |
| Lista para admin | Sí | `GET /mermas` filtrado por rol |
| Aprobación o rechazo | Sí | `PATCH /mermas/{id}` |
| Notificación al operador | Condicionada a Firebase | `notify()` en la API |

### P-03 · Personal y roles

| Paso | Implementado | Verificación |
| --- | :---: | --- |
| Primer admin fuera de la app | Sí, documentado | `seed` solo para demo |
| Alta de personal | Sí | `POST /users` admin-only |
| Hash de contraseña | Sí | `scrypt` |
| Rol operador o admin | Sí | Validación de servidor |
| Registro público seguro | Sí | Fuerza `operador` |
| Guard de rutas admin | Sí | `AppNavigation` + 403 en API |

---

## 3. Evidencias de verificación

Ejecutar desde la raíz del repositorio.

| Evidencia | Comando | Resultado esperado |
| --- | --- | --- |
| Compilación | `./gradlew assembleDebug` | `BUILD SUCCESSFUL` |
| Pruebas Android | `./gradlew testDebugUnitTest` | 22 pruebas, 0 fallos |
| Pruebas API | `cd mock-api; npm test` | 9 pruebas, 0 fallos |
| Contrato | Abrir `docs/farmastock-openapi.yaml` | Rutas y esquemas documentados |
| APK | `app/build/outputs/apk/debug/app-debug.apk` | Archivo generado |

### Capturas sugeridas para el reporte

1. Login con error y con éxito.
2. Dashboard de operador con semáforo y acciones.
3. Dashboard de admin sin acciones operativas.
4. Recepción con fecha, foto y GPS.
5. Reporte de merma con audio.
6. Revisión de mermas por el gerente.
7. Administración de personal.
8. Contacto con canales directos.
9. Pruebas Android y API en terminal.
10. `POST /devices` y `DELETE /devices` en la API.

---

## 4. Guion de demostración (10–12 minutos)

1. **Contexto (1 min):** problema de caducidades y propuesta FEFO.
2. **Login operador (1 min):** credenciales de demo; mostrar rol y dashboard.
3. **Recepción (2 min):** producto, lote, cantidad, DatePicker, foto, GPS y guardado.
4. **FEFO (1 min):** explicar verde/ámbar/rojo y retiro preventivo.
5. **Merma (2 min):** motivo, audio, foto y envío.
6. **Login gerente (1 min):** dashboard global y revisión de merma.
7. **Personal (1 min):** crear un operador sin seeds.
8. **Contacto (1 min):** formulario y canales.
9. **Pruebas y cierre (1 min):** `npm test`, `testDebugUnitTest`, arquitectura y pendientes reales.

### Frases que conviene evitar

- “La foto se sube al servidor”: en el MVP se guarda una URI local.
- “El OCR lee la caducidad”: la fecha la captura el operador.
- “Las notificaciones ya llegan siempre”: depende de un dispositivo registrado; la cuenta de servicio ya está configurada.
- “Está desplegado en HTTPS”: el despliegue está preparado, no ejecutado.

---

## 5. Checklist de entrega

- [x] Repositorio público con código Android y API.
- [x] `README` con instrucciones de ejecución.
- [x] 19 historias con criterios de aceptación.
- [x] Matriz rol × funcionalidad.
- [x] Tres procesos documentados.
- [x] Wireframes de todas las pantallas Must.
- [x] Contrato OpenAPI.
- [x] JWT y contraseñas con hash.
- [x] Roles autorizados en servidor.
- [x] CRUD de los tres procesos.
- [x] Room y modo offline.
- [x] Cámara, GPS y micrófono.
- [x] Código FCM de cliente y servidor.
- [x] Cuenta de servicio de Firebase configurada para push real.
- [ ] Entrega de una notificación real en dispositivo.
- [ ] Despliegue HTTPS público.
- [x] Reporte PDF de Unidad 4 con el nombre solicitado.

> El reporte PDF consolidado está en la raíz con el nombre `2026.AD.U3.RD.Proyecto Movil.253457.pdf`; se regenera con `python scripts/generate_unit4_pdf.py`.

---

## 6. Riesgos abiertos y mitigación

| Riesgo | Impacto | Mitigación |
| --- | --- | --- |
| Sin dispositivo registrado | No se puede demostrar la entrega real | Probar en el AVD `Pixel_9` o en un teléfono; la cuenta de servicio ya está configurada. |
| Sin HTTPS público | No cumple despliegue de producción | Desplegar en Render con `render.yaml` o declararlo como pendiente. |
| Reloj del dispositivo incorrecto | Semáforo FEFO erróneo | Documentado; producción debe validar en servidor. |
| JSON como base | Poca concurrencia y sin backups | Aceptado para MVP; migrar a PostgreSQL en producción. |
| Evidencias locales | Se pierden al limpiar caché | Documentado; requiere almacenamiento de objetos. |
| Sin pruebas instrumentadas | Hardware y FCM no se validan en CI | Probar en dispositivo físico y registrar capturas. |

---

## 7. Conclusión

El MVP cubre los tres procesos, los dos roles, las pantallas obligatorias, la arquitectura solicitada, Room, hardware y el ciclo de vida de las notificaciones. La brecha restante de infraestructura es el despliegue HTTPS público; el push ya cuenta con credenciales y requiere una prueba de entrega en dispositivo. Declararlas con precisión es parte de la calidad de la entrega.
