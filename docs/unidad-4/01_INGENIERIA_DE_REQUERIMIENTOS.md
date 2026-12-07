# 01 · Ingeniería de requerimientos — FarmaStock

**Proyecto:** FarmaStock · MVP de control de caducidades FEFO  
**Asignatura:** Desarrollo de aplicaciones móviles · Android nativo  
**Modalidad actual:** individual  
**Versión:** 2.0 · diciembre de 2026  
**Estado:** documento de alcance alineado al código de la rama `main`.

> Este documento describe el MVP **implementado**. Cuando una capacidad es una propuesta futura se marca explícitamente como **fuera de alcance** o **Won't**. No se presentan entrevistas, métricas ni integraciones que no existan en el repositorio.

---

## 1. Descripción del negocio

FarmaStock es una aplicación Android para farmacias, clínicas y almacenes que manejan insumos perecederos. El problema central es que los lotes con caducidad cercana se mezclan con inventario vigente, se retiran tarde y no queda evidencia de quién recibió, retiró o reportó una merma.

La app resuelve tres necesidades:

1. **Priorizar la salida por FEFO** (*First Expired, First Out*): mostrar primero lo que vence antes y clasificarlo con semáforo.
2. **Documentar la operación**: foto y coordenadas al recibir un lote; foto y nota de voz al reportar una merma.
3. **Separar responsabilidades**: el operador ejecuta la operación de almacén; el gerente revisa mermas y administra personal.

La fecha de caducidad **la lee y captura el operador** desde el envase. La app no hace OCR, no interpreta imágenes y no certifica la seguridad sanitaria del producto.

### 1.1 Propuesta de valor

| Actor | Valor que recibe |
|---|---|
| Operador de almacén | Sabe qué lote sacar primero, registra evidencia sin papeleo y puede seguir trabajando sin red. |
| Gerente / administrador | Ve alertas globales, aprueba o rechaza mermas y crea cuentas de trabajadores sin seeds. |
| Organización | Reduce pérdidas por caducidad y conserva trazabilidad mínima de recepción, retiro y merma. |

---

## 2. Actores y roles

El producto implementa **dos roles autenticados**. El rol legado `user` o un rol ausente se interpreta como `operador` para no romper sesiones anteriores.

| Rol técnico | Nombre funcional | Responsabilidad |
|---|---|---|
| `admin` | Gerente / jefe de compras | Consulta alertas globales, revisa mermas, crea personal y usa el contacto. |
| `operador` | Almacén / encargado de piso | Recibe lotes, confirma retiros preventivos, reporta mermas y usa el contacto. |
| Público | Visitante | Solo puede registrarse como operador o iniciar sesión. No ve inventario. |

### 2.1 Matriz rol × funcionalidad

| Funcionalidad | `admin` | `operador` | Evidencia en código |
|---|:---:|:---:|---|
| Login y registro | Sí | Sí | `features/auth` |
| Sesión persistente y logout | Sí | Sí | `SessionStore` / `SessionStorage` |
| Dashboard FEFO | Sí, sin acciones operativas | Sí, con acciones | `FefoDashboardScreen` |
| Recibir lote | No | Sí | `BatchReceptionScreen` |
| Retiro preventivo | No | Sí | `ConfirmPreventiveWithdrawalUseCase` |
| Reportar merma | No | Sí | `ShrinkageReportScreen` |
| Aprobar / rechazar merma | Sí | No | `ShrinkageReviewScreen` |
| Administración de personal | Sí | No | `StaffManagementScreen` |
| Contacto / soporte | Sí | Sí | `ContactScreen` |
| Notificaciones push | Sí | Sí | `FarmaStockMessagingService` |

**Importante:** ocultar un botón no es seguridad. La API valida el JWT y el rol en cada endpoint protegido; la navegación solo mejora la experiencia.

---

## 3. Procesos de negocio

El MVP evidencia **tres procesos completos**, con datos reales de la API y participación de roles distintos cuando aplica.

### 3.1 P-01 · Inventario FEFO y retiro preventivo

**Objetivo:** recibir un lote con evidencia y priorizar su salida según caducidad.

```text
Operador inicia sesión
  → Dashboard consulta Room y sincroniza GET /lotes
  → Operador toca "Recibir lote"
  → Captura producto, código de lote, cantidad
  → Selecciona caducidad impresa con DatePicker (YYYY-MM-DD)
  → Toma foto con cámara (FileProvider)
  → Sella ubicación con GPS
  → ReceiveBatchUseCase valida
  → Room guarda PENDING con UUID estable
  → POST /lotes
  → Si 2xx: SYNCED; si falla: queda PENDING y la UI conserva el dato
  → Dashboard observa Room, calcula FEFO y pinta verde/ámbar/rojo; ambos roles ven foto si está disponible, Detalles y filtros Todos/Por vencer/Caducados/Vigentes; solo operador pulsa Editar para corregir producto/código/caducidad/cantidad vía PATCH /lotes/{id} conservando evidencia, GPS, sucursal e isWithdrawn
  → Operador confirma retiro de un lote ámbar/rojo
  → Room marca isWithdrawn y PENDING
  → PATCH /lotes/{id} { isWithdrawn: true }
```

**Resultado:** el lote deja de aparecer en la lista activa y el historial no se borra físicamente.

### 3.2 P-02 · Merma y revisión administrativa

**Objetivo:** documentar una pérdida y que el gerente decida.

```text
Operador elige un lote del dashboard
  → Indica motivo (cadena de frío / empaque dañado)
  → Graba nota de voz .m4a
  → Adjunta foto obligatoria
  → SubmitShrinkageReportUseCase valida
  → Room guarda PENDING
  → POST /mermas
  → Admin abre "Aprobación de mermas"
  → GET /mermas (admin ve todos; operador solo los suyos)
  → Admin aprueba o rechaza
  → PATCH /mermas/{id} { reviewStatus }
  → El reporte cambia a APPROVED o REJECTED
  → Si FCM está configurado, el operador recibe la notificación
```

**Resultado:** la merma conserva motivo, notas, evidencia y decisión. Reportar una merma **no retira automáticamente** el lote: son acciones distintas.

### 3.3 P-03 · Personal, acceso y roles

**Objetivo:** que un gerente cree trabajadores sin seeds y que cada rol vea solo lo que le corresponde.

```text
Primer admin: se aprovisiona fuera de la app (bootstrap seguro)
  → Admin inicia sesión
  → Abre "Administración de personal"
  → Captura nombre, correo, contraseña temporal y rol
  → CreateStaffMemberUseCase valida
  → POST /users (admin-only)
  → La API guarda hash de contraseña y mustChangePassword
  → El trabajador inicia sesión con su cuenta
  → La app navega al dashboard de su rol
```

**Resultado:** no hay usuarios semilla en producción y el registro público siempre crea operadores, aunque el cliente intente enviar otro rol.

### 3.4 Procesos de apoyo

- **Autenticación:** login, registro público de operador, persistencia de sesión, logout y retorno a Login ante `401`.
- **Contacto:** formulario a `POST /contacto` y apertura de correo, teléfono o WhatsApp con `Intent`.
- **Notificaciones:** registro del dispositivo, canal `fefo_alerts`, permiso `POST_NOTIFICATIONS` y deep link a la pantalla correspondiente.

---

## 4. Historias de usuario

Formato obligatorio: **Como** [actor], **quiero** [acción], **para** [beneficio].  
Prioridad MoSCoW: **Must** = indispensable para el MVP; **Should** = valioso pero no bloqueante; **Could** = mejora; **Won't** = fuera de esta entrega.

### HU-01 · Inicio de sesión
**Como** operador o gerente, **quiero** iniciar sesión con correo y contraseña, **para** acceder a las funciones de mi rol.

**Prioridad:** Must  
**Criterios de aceptación:**
- [ ] El correo se valida con formato antes de llamar a la API.
- [ ] La contraseña no puede enviarse vacía.
- [ ] Un `200` guarda token, correo y rol en la abstracción de sesión.
- [ ] Un `400` muestra el mensaje del servidor en la UI.
- [ ] Al reabrir la app, la sesión persiste.
- [ ] El token viaja como `Authorization: Bearer <token>` en un interceptor OkHttp.

**Trazabilidad:** `LoginScreen`, `LoginViewModel`, `LoginUseCase`, `AuthRepositoryImpl`, `AuthInterceptor`.

### HU-02 · Registro público de operador
**Como** visitante, **quiero** crear una cuenta de operador, **para** empezar a usar la app sin pedirle al gerente que me registre.

**Prioridad:** Must  
**Criterios de aceptación:**
- [ ] Se validan correo, contraseña mínima de 6 caracteres y confirmación.
- [ ] La API crea siempre `operador`, aunque el cuerpo incluya otro rol.
- [ ] Un correo duplicado responde `409` y se muestra el error.
- [ ] Al registrarse, la app navega al dashboard de operador.

**Trazabilidad:** `RegisterScreen`, `RegisterViewModel`, `RegisterUseCase`, `POST /register`.

### HU-03 · Sesión persistente, logout y 401
**Como** usuario autenticado, **quiero** que mi sesión se conserve y se cierre correctamente, **para** no repetir el login y proteger mi cuenta.

**Prioridad:** Must  
**Criterios de aceptación:**
- [ ] Token y rol se guardan detrás de `SessionStore`, no directamente en la UI.
- [ ] Logout limpia la sesión y no permite volver con Atrás.
- [ ] Cualquier `401` de un endpoint protegido limpia la sesión y regresa a Login.
- [ ] Un `403` muestra falta de permisos y **no** borra la sesión.
- [ ] El token FCM se desasocia del usuario al cerrar sesión.

**Trazabilidad:** `SessionStore`, `SessionStorage`, `AppNavigation`, `AuthInterceptor`, `UnregisterDeviceTokenUseCase`.

### HU-04 · Dashboard diferenciado por rol
**Como** usuario, **quiero** ver un tablero distinto según mi rol, **para** no confundir mis responsabilidades.

**Prioridad:** Must  
**Criterios de aceptación:**
- [ ] `admin` ve alertas globales, revisión de mermas y administración de personal.
- [ ] `operador` ve el botón "Recibir lote" y las acciones de retiro/merma.
- [ ] Las rutas de administración redirigen al dashboard del rol si un operador intenta abrirlas.
- [ ] La API rechaza con `403` las operaciones que no corresponden al rol.

**Trazabilidad:** `AppNavigation`, `FefoDashboardScreen`, `FefoDashboardViewModel`.

### HU-05 · Consultar inventario FEFO
**Como** operador, **quiero** ver los lotes ordenados por fecha de caducidad y con semáforo, **para** saber qué sacar primero.

**Prioridad:** Must  
**Criterios de aceptación:**
- [ ] Los lotes se ordenan por `expirationDate` ascendente.
- [ ] `daysRemaining < 0` es rojo; `0..30` es ámbar; `> 30` es verde.
- [ ] El dashboard muestra contadores de "por vencer" y "caducados".
- [ ] La UI tiene estados de carga, vacío, error con reintento y banner offline.
- [ ] La fecha de hoy se obtiene con `LocalDate.now()` en `ObserveBatchesUseCase`.

**Trazabilidad:** `FefoPolicy`, `ObserveBatchesUseCase`, `FefoDashboardScreen`, `FefoDashboardViewModel`.

### HU-06 · Recibir un lote con evidencia
**Como** operador, **quiero** registrar un lote con producto, código, cantidad, foto y ubicación, **para** dejar trazabilidad de la recepción.

**Prioridad:** Must  
**Criterios de aceptación:**
- [ ] Producto, código y cantidad mayor que cero son obligatorios.
- [ ] La caducidad debe ser una fecha válida `YYYY-MM-DD`.
- [ ] La foto es obligatoria y se obtiene con cámara real mediante `FileProvider`.
- [ ] Latitud y longitud son obligatorias.
- [ ] El lote se guarda primero en Room con UUID estable.
- [ ] Si la API falla, el lote queda `PENDING` y la UI no pierde el dato.
- [ ] Un reintento no duplica el lote en el servidor.

**Trazabilidad:** `BatchReceptionScreen`, `BatchReceptionViewModel`, `ReceiveBatchUseCase`, `FefoRepositoryImpl`.

### HU-07 · Seleccionar caducidad con calendario
**Como** operador, **quiero** elegir la caducidad en un calendario, **para** no escribir fechas con formato inválido.

**Prioridad:** Must  
**Criterios de aceptación:**
- [ ] El campo es de solo lectura y abre `DatePickerDialog`.
- [ ] La selección se convierte de milisegundos UTC a `YYYY-MM-DD`.
- [ ] El caso de uso vuelve a validar con `LocalDate.parse`.
- [ ] No se permite guardar sin fecha.

**Trazabilidad:** `BatchReceptionScreen`, `BatchReceptionViewModel.onExpirationDateSelected`, `ReceiveBatchUseCase`.

### HU-08 · Capturar foto del empaque
**Como** operador, **quiero** fotografiar el empaque al recibir un lote, **para** tener evidencia visual.

**Prioridad:** Must  
**Criterios de aceptación:**
- [ ] Se pide `CAMERA` en tiempo de ejecución.
- [ ] Si se deniega, se explica y no se ejecuta la cámara.
- [ ] Si se deniega permanentemente, se ofrece abrir Ajustes.
- [ ] Se usa `ActivityResultContracts.TakePicture`, no una vista previa.
- [ ] Cancelar la captura elimina el archivo temporal.
- [ ] La foto del lote se recomprime y envía como `data:image/jpeg;base64`; la evidencia de merma sigue local.

**Trazabilidad:** `CameraFileDataSource`, `CameraRepositoryImpl`, `PermissionSettingsDialog`.

### HU-09 · Sellar ubicación GPS
**Como** operador, **quiero** registrar la ubicación de la recepción, **para** acreditar que el lote se recibió físicamente.

**Prioridad:** Must  
**Criterios de aceptación:**
- [ ] Se solicitan `ACCESS_FINE_LOCATION` y `ACCESS_COARSE_LOCATION`.
- [ ] La consulta usa `FusedLocationProviderClient`.
- [ ] Si no hay permiso o ubicación, se muestra error y no se guarda el lote.
- [ ] El flujo continuo libera el callback con `awaitClose`.
- [ ] No se promete precisión exacta: la prioridad es balanceada.

**Trazabilidad:** `LocationDataSource`, `LocationRepositoryImpl`, `GetCurrentLocationUseCase`.

### HU-10 · Retiro preventivo de lote
**Como** operador, **quiero** retirar un lote ámbar o rojo, **para** evitar que se use.

**Prioridad:** Must  
**Criterios de aceptación:**
- [ ] Solo se ofrece la acción para lotes no verdes.
- [ ] El lote se marca `isWithdrawn = true` y deja de mostrarse en la lista activa.
- [ ] No se borra el historial.
- [ ] Si la API falla, el cambio queda pendiente para reintento.
- [ ] Un admin no ve la acción operativa.

**Trazabilidad:** `ConfirmPreventiveWithdrawalUseCase`, `BatchDao.markWithdrawn`, `PATCH /lotes/{id}`.

### HU-11 · Reportar merma
**Como** operador, **quiero** reportar una merma con motivo, foto y nota de voz, **para** documentar la pérdida.

**Prioridad:** Must  
**Criterios de aceptación:**
- [ ] El motivo se selecciona entre opciones del dominio.
- [ ] La foto es obligatoria.
- [ ] La nota de voz es obligatoria para el MVP.
- [ ] El reporte se guarda en Room como `PENDING`.
- [ ] La UI muestra error si falla la validación.
- [ ] El reporte no aprueba ni retira nada por sí solo.

**Trazabilidad:** `ShrinkageReportScreen`, `ShrinkageReportViewModel`, `SubmitShrinkageReportUseCase`.

### HU-12 · Grabar nota de voz
**Como** operador, **quiero** dictar la falla en audio, **para** explicar la merma sin escribir.

**Prioridad:** Must  
**Criterios de aceptación:**
- [ ] Se pide `RECORD_AUDIO` en contexto.
- [ ] Se graba un archivo `.m4a` en caché.
- [ ] Al detener, cancelar o salir se libera `MediaRecorder`.
- [ ] El recurso se libera incluso si `stop()` falla.
- [ ] No se afirma que exista transcripción automática.

**Trazabilidad:** `AudioRecorderDataSource`, `AudioRepositoryImpl`, `DisposableEffect`.

### HU-13 · Revisar mermas
**Como** gerente, **quiero** aprobar o rechazar mermas, **para** cerrar el proceso con una decisión.

**Prioridad:** Must  
**Criterios de aceptación:**
- [ ] Solo `admin` puede abrir la pantalla y llamar `PATCH /mermas/{id}`.
- [ ] El operador solo ve sus propios reportes.
- [ ] El estado cambia a `APPROVED` o `REJECTED`.
- [ ] Si la API falla, el cambio local queda `PENDING`.
- [ ] La decisión se refleja en la UI con color y etiqueta.

**Trazabilidad:** `ShrinkageReviewScreen`, `ShrinkageReviewViewModel`, `ReviewShrinkageReportUseCase`.

### HU-14 · Crear personal sin seeds
**Como** gerente, **quiero** crear cuentas de trabajadores desde la app, **para** incorporar personal sin tocar la base de datos.

**Prioridad:** Must  
**Criterios de aceptación:**
- [ ] Solo `admin` puede llamar `POST /users`.
- [ ] Se valida nombre, correo, contraseña temporal y rol permitido.
- [ ] La API guarda hash de contraseña, no texto plano.
- [ ] La respuesta no devuelve contraseña ni hash.
- [ ] El nuevo usuario puede iniciar sesión con su rol.
- [ ] El primer admin productivo se aprovisiona fuera de este endpoint.

**Trazabilidad:** `StaffManagementScreen`, `CreateStaffMemberUseCase`, `POST /users`.

### HU-15 · Enviar formulario de contacto
**Como** usuario, **quiero** enviar una consulta a soporte, **para** pedir ayuda desde la app.

**Prioridad:** Must  
**Criterios de aceptación:**
- [ ] Asunto mínimo de 3 caracteres y mensaje mínimo de 10.
- [ ] El formulario se envía a `POST /contacto` con JWT.
- [ ] Éxito y error se muestran en la UI.
- [ ] El formulario no se guarda offline en esta versión.

**Trazabilidad:** `ContactScreen`, `ContactViewModel`, `SendContactMessageUseCase`.

### HU-16 · Abrir canales directos de contacto
**Como** usuario, **quiero** abrir correo, teléfono o WhatsApp, **para** elegir el canal que prefiera.

**Prioridad:** Should  
**Criterios de aceptación:**
- [ ] Correo usa `ACTION_SENDTO` con `mailto:`.
- [ ] Teléfono usa `ACTION_DIAL`.
- [ ] WhatsApp usa `https://wa.me/...` con mensaje precargado.
- [ ] Si no hay app para el intent, no se cierra la app.

**Trazabilidad:** `ContactScreen`.

### HU-17 · Recibir notificaciones push
**Como** usuario, **quiero** recibir alertas de caducidad, mermas y decisiones, **para** actuar sin abrir la app.

**Prioridad:** Must  
**Criterios de aceptación:**
- [ ] Al iniciar o restaurar sesión, el token FCM se registra en `POST /devices`.
- [ ] Al cerrar sesión, se desasocia con `DELETE /devices/{token}`.
- [ ] Se pide `POST_NOTIFICATIONS` en contexto en Android 13+.
- [ ] Se usa un canal propio `fefo_alerts`.
- [ ] Al tocar la notificación se abre la pantalla correspondiente mediante deep link.
- [ ] La cuenta de servicio de Firebase vive solo en el servidor.
- [ ] Sin `google-services.json` la app compila y no simula que FCM funciona.

**Trazabilidad:** `FarmaStockMessagingService`, `RegisterDeviceTokenUseCase`, `UnregisterDeviceTokenUseCase`, `POST/DELETE /devices`.

### HU-18 · Operar sin conexión
**Como** operador, **quiero** seguir viendo y registrando datos sin red, **para** no detener el trabajo en el almacén.

**Prioridad:** Must  
**Criterios de aceptación:**
- [ ] Room conserva lotes y mermas.
- [ ] Los cambios locales se marcan `PENDING`.
- [ ] Al volver la red, se reintentan con el mismo UUID.
- [ ] La UI muestra banner offline y permite reintentar.
- [ ] Los datos remotos no sobrescriben cambios locales pendientes.
- [ ] Login nuevo, contacto y notificaciones sí dependen de red.

**Trazabilidad:** `BatchEntity`, `ShrinkageEntity`, `FefoRepositoryImpl`, `ShrinkageRepositoryImpl`.

### HU-19 · Estados de carga, vacío y error
**Como** usuario, **quiero** saber qué está pasando cuando la app espera o falla, **para** no quedarme bloqueado.

**Prioridad:** Should  
**Criterios de aceptación:**
- [ ] Cada pantalla de datos muestra `CircularProgressIndicator` al cargar.
- [ ] Una lista vacía muestra un mensaje claro.
- [ ] Un error sin caché muestra tarjeta de error con botón de reintento.
- [ ] Un error con caché mantiene los datos y muestra banner.
- [ ] Los mensajes no exponen stack traces ni tokens.

**Trazabilidad:** `StateComponents.kt`, `FefoDashboardScreen`, `ShrinkageReviewScreen`.

---

## 5. Priorización MoSCoW y alcance del MVP

### Must (MVP entregado)

HU-01 a HU-15, HU-17 y HU-18. Son los procesos P-01, P-02 y P-03, autenticación, hardware, offline y push.

### Should (incluido si el tiempo alcanza)

HU-16 (canales directos) y HU-19 (estados de UI). Ambos están implementados.

### Could (mejora posterior)

- Historial de movimientos por lote.
- Filtros por sucursal, producto o estado.
- Cambio obligatorio de contraseña temporal en el primer login.
- Notificaciones programadas de caducidad.
- Carga durable de foto/audio a un almacenamiento de objetos.

### Won't (fuera de esta entrega)

- OCR o lectura automática de la fecha del envase.
- Firma digital o validación sanitaria.
- Facturación, compras o proveedores.
- Multi-sucursal con inventario separado.
- WorkManager con sincronización periódica.
- Refresh token y revocación fina de sesiones.
- Panel web administrativo.

---

## 6. Matriz de trazabilidad

| Historia | Pantalla / ruta | Caso de uso | Endpoint | Prueba |
|---|---|---|---|---|
| HU-01 | `login` | `LoginUseCase` | `POST /login` | `api.test.js` login |
| HU-02 | `register` | `RegisterUseCase` | `POST /register` | `api.test.js` registro |
| HU-03 | `AppNavigation` | `LogoutUseCase` | `DELETE /devices/{token}` | `api.test.js` devices |
| HU-04 | dashboards | `GetStoredSessionUseCase` | — | `FefoDashboardViewModelTest` |
| HU-05 | `operador/dashboard` | `ObserveBatchesUseCase` | `GET /lotes` | `FefoDashboardViewModelTest` |
| HU-06 | `lotes/recepcion` | `ReceiveBatchUseCase` | `POST /lotes` | `ReceiveBatchUseCaseTest` |
| HU-07 | `lotes/recepcion` | `ReceiveBatchUseCase` | `POST /lotes` | `BatchReceptionViewModelTest` |
| HU-08 | `lotes/recepcion` | `CreatePhotoUriUseCase` | — | `CameraRepositoryImplTest` |
| HU-09 | `lotes/recepcion` | `GetCurrentLocationUseCase` | — | `LocationRepositoryImplTest` |
| HU-10 | dashboard | `ConfirmPreventiveWithdrawalUseCase` | `PATCH /lotes/{id}` | `api.test.js` retiro |
| HU-11 | `mermas/reporte/{batchId}` | `SubmitShrinkageReportUseCase` | `POST /mermas` | `SubmitShrinkageReportUseCaseTest` |
| HU-12 | `mermas/reporte/{batchId}` | `StartAudioRecordingUseCase` | — | `AudioRepositoryImplTest` |
| HU-13 | `mermas/revision` | `ReviewShrinkageReportUseCase` | `PATCH /mermas/{id}` | `api.test.js` mermas |
| HU-14 | `admin/staff` | `CreateStaffMemberUseCase` | `POST /users` | `CreateStaffMemberUseCaseTest` |
| HU-15 | `contacto` | `SendContactMessageUseCase` | `POST /contacto` | `api.test.js` contacto |
| HU-16 | `contacto` | Intents Android | — | Manual |
| HU-17 | Servicio FCM | `RegisterDeviceTokenUseCase` | `POST/DELETE /devices` | `api.test.js` devices |
| HU-18 | Dashboard / mermas | Repositorios Room | `GET/POST` | `FefoDashboardViewModelTest` |
| HU-19 | Componentes UI | — | — | Manual / Compose preview |

---

## 7. Reglas de negocio visibles

| ID | Regla |
|---|---|
| RN-01 | Solo existen los roles `admin` y `operador`. |
| RN-02 | El registro público crea siempre `operador`. |
| RN-03 | `POST /users` es exclusivo de `admin`. |
| RN-04 | El primer admin se aprovisiona fuera del endpoint público. |
| RN-05 | FEFO: `< 0` rojo, `0..30` ámbar, `> 30` verde. |
| RN-06 | La caducidad es un día calendario `YYYY-MM-DD`, no un instante. |
| RN-07 | La foto y la ubicación son obligatorias al recibir. |
| RN-08 | Foto y audio son obligatorios al reportar merma. |
| RN-09 | Retiro, borrado y merma son operaciones distintas. |
| RN-10 | Un cambio local pendiente no se sobrescribe con la respuesta remota. |
| RN-11 | Los lotes y mermas usan UUID estable para reintentos idempotentes. |
| RN-12 | `syncStatus` (PENDING/SYNCED) no es lo mismo que `reviewStatus` (PENDING/APPROVED/REJECTED). |
| RN-13 | La app no hace OCR ni decide validez sanitaria. |
| RN-14 | Foto de lote se recomprime y comparte como base64 `data:image`; audio y evidencia de merma permanecen locales. Object storage persistente queda pendiente. |
| RN-15 | El token y el rol se guardan detrás de `SessionStore`. |

---

## 8. Criterios de aceptación globales

- [ ] La app compila con `assembleDebug`.
- [ ] Pasan las pruebas unitarias de Android.
- [ ] Pasan las pruebas de la API.
- [ ] Login, registro y contacto funcionan contra la API.
- [ ] Los tres procesos se recorren con datos reales.
- [ ] Las pantallas muestran carga, vacío y error.
- [ ] El APK no contiene cuentas de servicio ni contraseñas de producción.
- [ ] La documentación distingue lo implementado de lo pendiente.

---

## 9. Supuestos y riesgos

| Riesgo | Impacto | Mitigación actual |
|---|---|---|
| El operador captura mal la caducidad | Semáforo incorrecto | DatePicker, validación y responsabilidad humana documentada |
| El reloj del teléfono está mal | FEFO incorrecto | Se documenta; producción debe validar fecha en servidor |
| No hay red | Datos no centralizados | Room + outbox + reintento |
| Firebase no está configurado | No llegan push | La app compila; se documenta el paso de `google-services.json` |
| La API local no es HTTPS | No cumple producción | Guía de despliegue con Render/Railway + volumen |
| Evidencias locales se borran | Pérdida de prueba | Se documenta; producción requiere upload durable |
| Un operador intenta abrir una ruta admin | Acceso indebido | Guard de navegación + `403` en API |

---

## 10. Conclusión

El alcance del MVP está delimitado por tres procesos verificables y 19 historias con criterios de aceptación. La app implementa los flujos Must con datos de API, roles distintos, hardware, Room y notificaciones preparadas. Las capacidades que no están terminadas se declaran como Won't o pendientes de producción, en lugar de presentarlas como si ya funcionaran.
