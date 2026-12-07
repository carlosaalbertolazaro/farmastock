# FarmaStock — reglas de negocio, funcionamiento, límites y aceptación

## 1. Propósito

FarmaStock reduce pérdidas por caducidad y falta de control en insumos perecederos. Ayuda a una farmacia/clínica/almacén a:

- Saber qué lote salir primero (FEFO).
- Registrar lotes con evidencia y ubicación.
- Ver alertas de vencidos/próximos.
- Retirar preventivamente lotes ámbar/rojo.
- Reportar merma con evidencia y voz.
- Que un gerente revise y apruebe/rechace mermas.
- Contactar soporte.
- Seguir trabajando offline con caché/outbox.
- Notificar eventos.

No vende inventario, no reemplaza contabilidad/farmacovigilancia/regulación sanitaria, no decide si un medicamento puede usarse en paciente, no maneja dosis, no compra proveedores, no rastrea pacientes, no aprueba recalls externos. No inferir cantidad ni vencimiento por IA desde imagen. La validación física es responsabilidad de la persona y el backend.

## 2. Actores

### Rol `admin` — Gerente / Jefe de Compras

Nombre UI `Gerente · Alertas globales`.

Puede:
- Login/reabrir admin.
- Ver dashboard global/local cached y alertas.
- Consultar lotes.
- Contacto/notificaciones.
- Revisar todas mermas; APPROVED/REJECTED.
- Abrir `admin/staff`.
- Crear trabajador `operador` o otro `admin` con contraseña temporal sin seed.
- Ver personal admin (`GET /users`, backend).
- No ver pantalla `Recibir Lote` como operador ni botones Confirmar Retiro/Reportar Merma UI actual. Backend regla de rol actual recomendada para POST/PATCH lotes es admin+operador; si producción requiere admin solo lectura debe cambiar Android.
- No hay edición/desactivación personal actual.

### Rol `operador` — Almacén / Encargado de Piso

Nombre UI `Operador · Sucursal Centro`.
Puede:
- Login/registro público actual; o recibir cuenta admin.
- Dashboard.
- `Recibir Lote`.
- `POST /lotes`.
- Confirmar retiro.
- `PATCH /lotes`.
- Reportar merma con nota voz/foto.
- `POST /mermas`.
- Ver propias mermas (backend).
- Contacto.
- Notificaciones propias.
No puede aprobar/rechazar merma (403 backend); no puede crear personal (`POST /users` 403); no puede escalar a admin. No UI admin route.
### No es rol `user`, `trabajador`, `gerente`

El trabajador operativo tiene rol **`operador`**. `user` legacy o ausente Android mapea a operador por compatibilidad, pero backend final no lo emite. No crear tercer rol sin cambios dominio/navegación/backend.

### Primer admin y creación sin seed

- Mock local usa `gerente@farmastock.local` / `Admin123*`, solo pruebas.
- Primer admin production no se crea con `POST /users` público; una migración/script seguro server-side una sola vez.
- Luego admin crea trabajadores; no seeds.
- Nombre, email, contraseña temporal, rol; correo único; no se devuelven secretos.
- `mustChangePassword=true` recomendado; `POST /users/me/password` recomendado no implementado actual.
- No autologin como usuario creado.
- No `role` self-service. Admin no obtiene privilegios por campo body; token identifica actor.

## 3. Glosario

- **Producto**: nombre comercial/insumo; no código de lote.
- **Número de lote**: identificador proveedor/fabricante `batchCode`, no `id`.
- **id**: UUID string interno, estable; no confundir `id` lote con `batchCode`.
- **Caducidad**: `expirationDate=YYYY-MM-DD`, día calendario, no timestamp UTC.
- **Cantidad**: entero unidades actuales recibidas, >0; no cantidad salida current.
- **Sucursal**: `branchName`, app envía `Sucursal Centro`; production multi-branch backend.
- **Evidencia**: `photoUri` + GPS recepción; merma `photoUri` + `audioFilePath`.
- **Uri segura**: `content://` FileProvider temporal, no archivo público, no acceso server.
- **FEFO**: First Expired First Out, salir primero caducidad más cercana. 
- **Merma**: pérdida/diferencia; `reviewStatus` no significa automáticamente remover lote.
- **Retiro preventivo**: `isWithdrawn=true`, no borrar historial.
- **Pendiente**: `syncStatus=PENDING` local; `reviewStatus=PENDING` merma admin separados. No confundir.
- **Online/offline**: conectividad+sincronización; no simplemente tener datos Room. Banner actual `isOffline=result.isFailure`.
- **Admin seed**: datos iniciales solo local; no producción.

## 4. Regla FEFO exacta

```text
daysRemaining = LocalDate(expirationDate) - LocalDate.now()
GREEN  si daysRemaining > 30
AMBER  si 0 <= daysRemaining <= 30
RED    si daysRemaining < 0
```

- On expiration date `days=0`: ámbar, no rojo hasta siguiente día.
- Rojo se llama `Caducado`; no significa necesariamente sync error.
- Por vencer = ámbar contador.
- Caducado = rojo contador.
- Ordenar `expirationDate ASC`.
- `isWithdrawn=false` para listar activos.
- `quantity` no cambia color; una cantidad no reemplaza verificación.
- No salida automática sin confirmación; `ConfirmPreventiveWithdrawalUseCase`.
- Admin ve global, operador UI no filtra sucursal pero backend production debe.
- Día calculado en fecha local dispositivo; backend fecha DATE. Multi-zona production debe definir zona de sucursal si se requiere.
- `GREEN` no botón retiro/merma actual; ámbar/rojo sí.
- UI state recalcula al observar; no hay timer real-time a medianoche, recargar al sincronizar/abrir. 
## 5. Proceso recepción de lote

1. Login rol admin/operador; route actual FAB operador. `ReceiveBatch`.
2. Producto obligatorio no blank. trim.
3. Número lote obligatorio no blank. trim. 
4. Caducidad no texto: abrir calendario. Seleccionar fecha válida; output `YYYY-MM-DD`. No error formato manual. No necesitar preexistente.
5. Cantidad entero positiva; `"1.5"`/`"0"`/`"-1"`/no numérico invalid. UI no pasa no numérico -> 0 -> error.
6. Fotografía obligatoria. Permiso CAMERA; temporal `.jpg`; sistema cámara; si cancela eliminar temp y exigir. `FileProvider`, no Preview. Si retry reemplaza eliminar anterior. 
7. GPS obligatorio. Permiso fine/coarse; `FusedLocationProviderClient`; coordenadas válidas; loading; permiso rechazado/no ubicación error; no sellar coordenadas fake. `content` no. 
8. `branchName` app `Sucursal Centro`.
9. `id=UUID.randomUUID`.
10. Room first PENDING. 
11. API POST. Only remote 2xx+parse can update synced; remote failure local pending still saved; local DB error cannot claim saved. No UI `isSavedSuccess` for remote specifically currently true for local+offline; interpret saved local.
12. Navigate back on success. Dashboard refresh online/offline.
13. Retry stable id. Backend upsert, no duplicate.
14. `isSavedSuccess` photo not delete local on dispose.
15. No screenshot CRUD old.

Backend additional restrictions production optional but cannot reject valid app payload; no extra required `name`, `syncStatus`, `createdAt`, `isWithdrawn=true`, `isSynced`, `reportedBy`. `isSynced` Android not sent in BatchDto. `reviewStatus` sent only mermas.

## 6. Retiro preventivo

1. Only visible operator nonGREEN currently.
2. `batchId` nonblank.
3. Room `isWithdrawn=1`, `syncStatus=PENDING`.
4. PATCH `{isWithdrawn:true}`.
5. Remote success delete local; remote failure retain pending. Local hidden.
6. Retry refresh. Backend `isWithdrawn`, no physical DELETE current. Admin/operador backend policy; UI operator.
7. No implicit merma creation or stock reduction current. If production couples, transaction + separate process needed.

## 7. Proceso reporte merma

1. Operador chooses nonGREEN lote current; passes id/label. API doesn't require lote status but no direct GREEN button. Backend can enforce if needed; current app won't produce direct GREEN request manually except external API.
2. `batchId`, `batchLabel` nonblank. id `UUID`.
3. Reason no blank; app choices `Cadena de frío`/`Empaque dañado`; backend no invented strict enum unless app aligned.
4. Notes optional; trim output, no null from app; backend tolerate blank.
5. **Nota de voz obligatoria** actual; permission RECORD_AUDIO; `.m4a`; start -> stop success; no send while recording. `audioFilePath`. No speech-to-text actual; audio not transcript. Stop failure no path update, can retry; invalid stop no crash. cancel on exit deletes. `release`.
6. **Foto obligatoria** actual; permission camera; no remote image upload current. `photoUri`.
7. `reviewStatus=PENDING`; no self approve; backend rechecks.
8. `createdAt` epoch ms.
9. `reportedBy` server JWT not client.
10. Room first, remote, offline retain. Backend preserve review on POST retry.
11. No requirement app upload audio/photo bytes current; final production limitation.

### Review admin

- Route admin `mermas/revision`.
- Local+remote list; admin GET all.
- `reviewStatus=PENDING` shows approve/reject.
- `PATCH` only APPROVED/REJECTED; admin only; `reviewedBy/At`.
- Local pending sync then remote. 
- No required review note current.
- Retry preserve `id`.
- Notification optional; do not block persistence on FCM failure.

## 8. Offline/outbox exact semantics

### State

`PENDING` means local changes not confirmed remote. `SYNCED` means API 2xx + valid response. Not presence of network. `reviewStatus` independent. `isWithdrawn` independent. `isSavedSuccess` independent UI. Room data survives process; cache not new offline login token backend production. 
### Save
- Room PENDING then remote. Only remote confirmation clears pending. If remote returns success with different id current code would add response; backend contract must same id. 
- On local Room error no success claim. 
### Sync
1. refresh calls pending first.
2. no auto retry timers; `loadInventory`, `loadReports` manual retry or next call. 
3. pending order DB unspecified; backend idempotency required. 
4. GET after. `stillPending` not overwritten. 
5. On error keep cache, `isOffline=true`. With data `errorMessage=null`, show OfflineBanner. Without data error + Reintentar. 
6. On pending sync failure + remote GET success `isOffline=true` because pending. 
7. Online success `isOffline=false`. 
8. No remote `syncStatus`. 
9. No delete remote stale cache; production reconcile. 
10. No network listener; no WorkManager. 
### UI state
Loading initial if empty; no separate loading if data; no list error hiding data currently for dashboard shows error + data; empty if no rows; retry `loadInventory/loadReports`. Contact no offline.
## 9. Cámara/GPS/micrófono reglas

### Android permissions

Declarar no es conceder. Runtime context. Permiso denegado no crashear, message. 
- First denial vs permanent: `shouldShowRequestPermissionRationale` after request. Permanent no rationale+already requested => clear + **Abrir Ajustes**. On return app should recheck; production lifecycle currently dialog only no automatic recheck; user can retry. `Settings.ACTION_APPLICATION_DETAILS_SETTINGS`. No permission -> operation not started. 
- `CAMERA` no `READ_EXTERNAL_STORAGE`. `FileProvider`.
- Location permission check again DataSource before Android call and handle `SecurityException`. No background location current; no `ACCESS_BACKGROUND_LOCATION`. fine or coarse accepted but precision differs. `Result.failure(SecurityException("Permiso de ubicación no concedido"))`.
- `RECORD_AUDIO`. No `WRITE_EXTERNAL_STORAGE`.
- `POST_NOTIFICATIONS` Android13+ contextual bell, doesn't imply FCM backend, runtime denial app still works no notifications. 
- Hardware optional manifest, app handles no sensor/result. 
- `DisposableEffect` release. 
### Camera lifecycle
app Context; temp cache images; safe Uri; no Activity; camera app grant temporary; cancelled delete; `DeleteTempPhotoUseCase`; orphan cleanup method; no persistent image guarantee; temporary not submitted clean; saved local still cache.
### GPS lifecycle
puntual one Task; cancellable; no continuous listener in UI; core callbackFlow awaitClose remove; cancel `Job`. No fake `0,0`.
### Audio lifecycle
start no active invalid; release stopped/cancel/fail; no crash invalid stop; `release` always try/finally; temporary incomplete delete; `stop` failure `Result`; completed unsubmitted deleted on exit; no file persistence production.
## 10. Contact

Form subject/message. Calls API only authenticated current. Must `POST /contacto`. No API offline queue. `201/2xx`. No success if error. `subject`/`message` trim. Optional native email/call/WhatsApp no `android.permission.CALL_PHONE`, no starting calls automatically (`ACTION_DIAL`). Real support contact production. 
## 11. Sesión roles 401

- `POST /login`, `POST /register`, `POST /users` created user behavior separate. `POST /users` actor remains current admin.
- JWT accessToken stored; token role. Session reopened dashboard based role.
- On any HTTP401 `AuthInterceptor` clear session + StateFlow; AppNavigation login `popUpTo(0)`; no back to protected. 
- `403` error not logout. 
- logout clear local + stack; remote revocation recommended not called current. 
- No refresh token current; token expiry => 401 => login.
- No hardcoded production admin. 
## 12. API responsibilities divide Android/backend

Android validates + renders + local stores + hardware; backend revalidates + auth + role + persistence + transaction + durable evidence + notifications + conflicts. Android success not server guarantee. Read `farmastock-openapi.yaml`.
## 13. Current limitations summarized

- Sarid final API endpoints `/lotes`, `/mermas`, `/contacto`, `/devices`, `/users` need implement. Mock local works separate.
- Batch photo is recompressed/shared as base64 `data:image`; shrinkage audio/photo remain local `content://`/cache paths.
- Admin staff create works; no must-change-password UI; no user editing. 
- No admin creation of lote UI; operator UI actual, backend reglas can differ but not forget app. 
- No real FCM credentials.
- No background sync; no robust conflict; no server pagination. 
- Room v1; no session encryption; no instrumented tests.
- `AudioRepository` additive method required implementers update.
- No multi-role other than admin/operador.
- No automatic hardware permission recheck production.
- Contact demo intents addresses.
## 14. Acceptance criteria

Use these scenarios; “all listed Android tests pass” does not replace backend integration.

### Autenticación/personal

1. Admin seeded/bootstrap login -> admin/dashboard; correct creds. 
2. Operador login -> operador/dashboard. 
3. Reopen retains role. 
4. Wrong login error no 500. 
5. expired/invalid token protected -> logout Login no back. 
6. operator forbidden ->403 no logout. 
7. admin creates operator without seed; new user login operator. 
8. admin creates admin if policy; no self escalation. 
9. public register can't create admin. 
10. no password response. 

### FEFO

11. Seed/API lots show FEFO sorted. 
12. Fixed date boundary `d-1 red`, `d amber`, `d+30 amber`, `d+31 green`. 
13. empty, loading, error retry, offline. 
14. offline reopen Room + banner; pending preserved. 
15. receive valid; each invalid rejects. 
16. `DatePicker` no manual invalid. 
17. camera/GPS permission denied + permanent Ajustes + no operation. 
18. foto/GPS retained model/API. 
19. withdraw hide local persist sync no physical delete. 
20. retry no duplicate.

### Mermas

21. valid audio+photo; missing rejects. 
22. mic permission denied + permanent. 
23. start/stop/invalid stop/release always. 
24. on dispose release + temp cleanup. 
25. offline pending. 
26. admin sees; operator 403 API. 
27. approve/reject; no reset retry. 
28. notifications optional.

### Contact/FCM

29. valid 2xx only; invalid/error no success. 
30. native intents available. 
31. notification permission state not break core. 
32. token registration payload; renewal upsert. 
33. own channel. 
34. FCM deep link correct. 
35. production Firebase configured separately.
### Verification currently provided

JUnit `ReceiveBatchUseCaseTest`, `BatchReceptionViewModelTest`, `FefoDashboardViewModelTest`, `SubmitShrinkageReportUseCaseTest`, `CreateStaffMemberUseCaseTest`, original hardware tests; MockK/Fakes. No requirement backend test for Android but recommended. Current counts verified: Android 22 tests, Mock API 7 tests, 0 failures.
