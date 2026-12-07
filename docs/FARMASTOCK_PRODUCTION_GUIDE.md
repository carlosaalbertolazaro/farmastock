# FarmaStock — guía de producción: qué falta para funcionar al 100 %

## 1. Respuesta directa

**La app no está production-ready al 100 % todavía.** El estado actual es:

```text
Android FarmaStock + Hilt + Compose + Room + hardware + offline
    + API local temporal mock-api
    + contrato documentado
    + FCM implementado en Android
    = versión verificada localmente, no producto producción completo
```

Verificación actual:

- `testDebugUnitTest`: **22 Android tests, 0 fallos**.
- `assembleDebug`: **BUILD SUCCESSFUL**.
- `mock-api npm test`: **9 API tests, 0 fallos**.
- `assembleDebug` produce APK **debug no firmado para producción**.
- `mock-api` no es backend final.
- `app/google-services.json` está configurado localmente (ignorado por Git); falta la cuenta de servicio de Firebase Admin en el servidor.
- La API ya implementa `/lotes`, `/mermas`, `/contacto`, `/devices`, `/users` con JWT y roles; sigue siendo un backend académico con persistencia JSON.
- No se afirma una garantía de “100 %”: producción exige pruebas reales, seguridad, operación, dispositivo y backend.

No se necesita rehacer Clean Architecture. Se necesita **cerrar integraciones externas y endurecer release**.

## 2. Dos niveles de objetivo

### A. Mínimo production-ready funcional

Cumple exactamente las necesidades actuales de FarmaStock:

1. API final HTTPS persistente implementa contrato.
2. Roles y JWT seguros.
3. Evidencias durables o restricción explícita de funcionalidad.
4. FCM si se considera obligatorio (lo es por rúbrica); no publicar sin Firebase.
5. Admin no-seed y política de contraseña.
6. Signed release APK/AAB.
7. QA dispositivo y roles.
8. Sin mock/seeds/cleartext.
9. Monitoring/backup.
10. Release notes + responsibles.

### B. “100 %” robusto

Además de A:

- subida multipart/signed URLs;
- outbox WorkManager + conflictos;
- logout remoto + `DELETE /devices`;
- change-password flow;
- session encryption;
- migrations Room;
- background sync + notifications production;
- paginación/multi-branch/audit;
- staging, testing E2E, rollback, monitoring, security/privacy;
- permanent denial recheck/resume;
- instrumented hardware/FCM tests;
- accessibility + real device matrix;
- operational procedures.

A no garantiza cero bugs; B reduce riesgos. Una versión con API mínima y funciones no solicitadas puede publicarse conservando limitaciones, pero no puede llamarse 100 % con criterios no cumplidos.

## 3. Condiciones actuales exactas que hay que cambiar

| Elemento actual | No usar en producción | Acción requerida |
| --- | --- | --- |
| rama `feat/farmastock-mvp` | publicar sin revisión | QA/release branch separada |
| `assembleDebug` `app-debug.apk` | distribuir debug | `assembleRelease` + `lintRelease` + signing |
| `API_BASE_URL` default `http://10.0.2.2:3000/` | emulador en release | `-PAPI_BASE_URL=https://...` |
| `mock-api` `npm start` | persistencia JSON/público | apagar; API Sarid |
| seeds `gerente@farmastock.local`, `operador@farmastock.local`; `Admin123*`, `Operador123*`, `Temporal123*` | producción | borrar de DB prod, no documentar reales, rotar |
| `mock-api/data/db.json` | datos reales | no usar; DB persistente |
| `network_security_config` debug permite cleartext | solo desarrollo local | release bloquea cleartext; verificar merge |
| `app/src/main/res/xml/network_security_config.xml` solo HTTPS | release seguro | mantener; no agregar dominios HTTP |
| `android:allowBackup=false` | evita respaldos no auditados | mantener o usar reglas seguras |
| `google-services.json` solo local | cada entorno necesita el suyo | descargarlo en Firebase para applicationId |
| plugin Google Services condicional | no se aplica sin el archivo | colocar `app/google-services.json` al compilar |
| cuenta de servicio Firebase Admin no configurada | no se envían FCM reales | definir `FIREBASE_SERVICE_ACCOUNT_PATH` o `FIREBASE_SERVICE_ACCOUNT` |
| `POST /devices` implementado en la API | token registrado por usuario | mantener y probar en dispositivo |
| no `POST /users/me/password` app/backend | `mustChangePassword` no aplicado | implementar |
| `POST /register` público | admin self-service no; operador registration policy | desactivar o restringir + quitar pantalla app si no se usa |
| `DELETE /devices/{token}` implementado | token se desasocia al cerrar sesión | mantener y probar con Firebase real |
| no `POST /evidencias` | rutas locales no disponibles server | subida durable |
| `content://` `CapturedPhoto.uri`, cache `.jpg`, `.m4a`, local `filePath` | pérdida/no acceso remoto | persistent object URLs |
| Room v1 `exportSchema=false` no migrations | upgrades pueden fallar | migrations/export schemas/test |
| SharedPreferences plain token | token extracción en device compromised | encrypted storage + revocation |
| sin `refreshToken` | expiry login repetido | opcional refresh flow |
| no `WorkManager` | sync solo manual | scheduling retry production |
| no conflict revision | último upsert puede pisar | backend version/conflict policy |
| no paginación | muchos datos/memoria | paginated APIs + app |
| sin tests device/FCM | no acreditado real | instrumented E2E |
| no observability | no diagnostic prod | logs/monitoring/crash |
| no backups rollback procedure | recuperación | ops checklist |
| app id `com.example.appcrud`, label/icon default | identidad poco profesional | applicationId/branding carefully |
| targetSdk34 | Google Play requirements change | verificar Play Console/current policy |
| `minifyEnabled=false` | no shrink | enable + test R8/ProGuard |
| no release signing | unsigned release | external keystore env |

No mantener FCM opcional si la entrega evaluada exige FCM completo. No afirmar que `POST /devices` local sustituye Firebase.

## 4. Checklist ordenado de producción

### Fase 0 — definir alcance y owners

- [ ] Confirmar nombre/dominio production e.g. `https://api.farmastock.example`.
- [ ] Assign backend Sarid, Android owner, Firebase owner, DB owner, security/privacy, QA.
- [ ] Confirmar roles exactly `admin`/`operador`.
- [ ] Confirmar `Sucursal Centro` vs multi-branch; actual app envía `Sucursal Centro`.
- [ ] Confirmar register public vs admin-only.
- [ ] Confirmar retention deletion photos/audio/messages.
- [ ] Confirmar devices target/Play requirements.
- [ ] Decide minimum production vs robust B scope.
- [ ] Record versions.
- [ ] No hardcoded production endpoints in committed seeds.

### Fase 1 — backend final contract

Read `docs/FARMASTOCK_SARID_API_GUIDE.md`, `docs/farmastock-openapi.yaml`, `docs/FARMASTOCK_API_CONTRACT.md`.
- [ ] Persistent PostgreSQL or equivalent, not JSON/json-server/Render Free ephemeral.
- [ ] Migrations; backups; `DATABASE_URL`.
- [ ] `/health`.
- [ ] `POST /login`, `/register`, `/users/me`.
- [ ] `POST /users`; optional `GET /users`, `POST /users/me/password`.
- [ ] `GET /lotes`, `POST /lotes`, `PATCH /lotes/{id}`.
- [ ] `GET /mermas`, `POST /mermas`, `PATCH /mermas/{id}`.
- [ ] `POST /contacto`.
- [ ] `POST /devices`, optional `DELETE /devices/{token}`.
- [ ] Response JSON exact direct object/array, not `{"data":...}`.
- [ ] `accessToken`, not `token`; `user.role`, `expirationDate`, `createdAt`, `reviewStatus`; string ids.
- [ ] `YYYY-MM-DD`, `quantity`, `latitude/longitude`, booleans, `notes`, `isWithdrawn`.
- [ ] Validate repeat semantics same id, no duplicate retries.
- [ ] Validate `401`, `403`, `400`, `404`, `409`, `500`.
- [ ] 2xx only after DB transaction.
- [ ] No pending remote reset review.
- [ ] No default `user` production; `operador`.
- [ ] `POST /mermas` review pending; no auto approve.
- [ ] Contact response 2xx after persist.
- [ ] FCM event only after DB success, not dependency for DB response.
- [ ] API docs production regenerate.

### Fase 2 — security backend

- [ ] HTTPS valid certificate.
- [ ] CORS allowed origins only; Android doesn't need CORS but no `*` prod.
- [ ] Secrets env `JWT_SECRET`, `DATABASE_URL`, Firebase Admin; no Git.
- [ ] JWT signing verification issuer/audience/expiration; clock skew.
- [ ] Secret rotation.
- [ ] Argon2id/bcrypt password hashing; no plaintext.
- [ ] `password`, `passwordHash` never output.
- [ ] First admin bootstrap secure one-time not `POST /users`.
- [ ] `mustChangePassword`, token revocation version, session invalidation.
- [ ] `role` from DB not client; no `role=admin` registration.
- [ ] `authorizeRole` every sensitive endpoint; no UI-only security.
- [ ] Ownership `reportedBy`, `createdBy`, branch checks.
- [ ] SQL injection prevented, input size limits, rate limiting, CSRF not relevant pure bearer API, no unsafe CORS.
- [ ] HTTPS-only Android release; no production `10.0.2.2`.
- [ ] Secure error no stack/secrets.
- [ ] No debug endpoints reset/expire.
- [ ] HTTP 401 exact for invalid session; incorrect login policy (400 local) no accidental logout semantics.
- [ ] Backup/revoke admin.

### Fase 3 — evidencias durables (no puede permanecer límite actual)

Current app sends `photoUri=content://...` and `audioFilePath=/cache/...`. Backend cannot read those. Current `mock-api` only stores strings. **To claim working product, implement either:**

#### Option A `POST /evidencias`

Multipart:

```http
POST /evidencias
Authorization: Bearer ...
Content-Type: multipart/form-data
file=...
kind=image|audio
batchId=...
```

Response:

```json
{ "id":"evidence-uuid", "url":"https://.../evidence/file", "kind":"image" }
```

- image `.jpg` `image/jpeg`; audio `.m4a` `audio/mp4`.
- max size; safe server filename; streaming; no path traversal.
- storage S3/Firebase Storage private + signed access; no public unintended.
- scan security/product requirements.
- `ContentResolver.openInputStream(uri)`.
- Android adaptation: read bytes, upload first, then replace `photoUri`/`audioFilePath` with returned URL, only then POST `/lotes`/`/mermas`.
- Include evidence upload in offline queue and retry; don't mark synced until all uploaded.
- local temp cleanup after upload and after cancel; on failure retain retry safe temp; process death/orphan policy.
- no storage of original local path as production persistent field.
- access checks API for evidence.
- image/audio retention + deletion.

#### Option B signed URL

1. `POST /evidencias/upload-url` returns temporary PUT URL.
2. Android PUT bytes directly storage.
3. `POST /evidencias/{id}/confirm`.
4. Server verifies object before batch/merma.

No Android current signed URL flow. Choose one and update DTO only if needed; **not just backend change**.

### Fase 4 — FCM completo

#### Firebase Android

- Create Firebase project.
- Register Android package `com.example.appcrud` or final applicationId.
- Download `google-services.json` to `app/` (do not commit sensitive config? official `google-services.json` usually config not secret, but environment controlled; never commit service account).
- Add `com.google.gms:google-services` plugin and apply.
- Keep `FarmaStockMessagingService`, channel `fefo_alerts`, `POST_NOTIFICATIONS`.
- `POST_NOTIFICATIONS` Android13+, don't require notifications to use app.
- No FCM secrets in Kotlin/APK; `google-services.json` isn't Admin key.

#### Firebase backend

- Firebase Admin server SDK.
- `FIREBASE_PROJECT_ID`, `FIREBASE_CLIENT_EMAIL`, `FIREBASE_PRIVATE_KEY` secure env; production Google service account, no key in app.
- `devices` token per user, `onNewToken`, upsert `POST /devices`.
- Remove invalid/UNREGISTERED tokens.
- Delete/unassociate token `DELETE /devices/{token}` on logout + app update needed.
- Check user notification permission/role; server can't know OS permission reliably; FCM handles delivery.
- Events at least new merma -> admins, review -> reportedBy, FEFO warnings; not required for DB success.
- notification `data.title/body/batchId`, `farmastock://dashboard`, `farmastock://shrinkage/{batchId}`.
- Production scheduler for caducidad if required.
- `POST_NOTIFICATIONS` denied permanent dialog optional but app still works.
- Test real token foreground/background/killed/notification/deep link.
- Current mock only stores devices and doesn't send messages.

### Fase 5 — session/product features missing

- [ ] `mustChangePassword` + `POST /users/me/password`; current app does not force it.
- [ ] Password reset/forgot password if required; not current.
- [ ] Public register policy + name field if used.
- [ ] Staff editing/deactivation if required; current only create/list backend.
- [ ] remote logout token revocation + FCM unregister.
- [ ] Session persistence encryption + backup exclusion.
- [ ] Refresh token if expiry UX required.
- [ ] Reauthentication sensitive admin actions.
- [ ] 401 logic tested actual backend.
- [ ] No backend token role stale after role change; session invalidation.

### Fase 6 — Room/offline robust

Current basic satisfies offline cache + outbox for local testing, not guaranteed sync at scale:

- [ ] Room migration policy + schema version increments; no `fallbackToDestructiveMigration`.
- [ ] `exportSchema=true` in production with committed schemas.
- [ ] secure data at rest + backup rules.
- [ ] local DB no cross-user leakage: **currently session can change while cached batches/shrinkage remain; must clear per-user cache on logout/user change**, a production requirement.
- [ ] current pending local rows preserve ownership/user id; add `ownerUserId`; current schemas don't store it.
- [ ] `WorkManager` periodic/connected retry + backoff.
- [ ] no coroutine-only sync lost process death.
- [ ] evidence pending sync + local file retention.
- [ ] duplicate retry test kill process after server commit before client receives 2xx; stable id backend upsert.
- [ ] conflict policy server `revision`, `updatedAt`, `etag`; current local pending wins may need product choice.
- [ ] stale remote handling/deletion reconciliation; current merge does not clear remote removals.
- [ ] sequential sync order dependencies evidence -> batch -> shrinkage -> review.
- [ ] transactions server; no partial local sync.
- [ ] offline does not pretend contact sent or admin reviewed remote; current local review can `PENDING`, banner when available; production UI clarify.
- [ ] cached data vs confirmed synced visual `isSynced`.
- [ ] no fresh offline login claim; current cached session token can open UI but protected data can't sync.
- [ ] clear sensitive cache logout.
Current app already hides locally withdrawn and stores pending, but no explicit per-user currently.

### Fase 7 — hardware production

#### Camera

- CAMERA + FileProvider current.
- System `ActivityResultContracts.TakePicture`, no `TakePicturePreview`, no Activity injected.
- test permissions no/denied/permanent; cancel; camera app unavailable; low storage; temporary orphan cleanup; saved evidence.
- `cacheDir/images` can be cleared; after upload persistent URL.
- production user must not assume preview; UI says evidence captured.
- no compression currently, server limits can require adaptation.
- production real-device Android versions min26+.

#### GPS

- `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`; current accepts either; precision requirement product.
- no background location current.
- test no location provider, `SecurityException`, cancellation, poor accuracy, no fake `0,0`.
- production validate accuracy and define acceptable coordinates server-side.
- user location privacy retention; no location continuous UI current.
- core `ObserveLocationUseCase` `awaitClose`, app currently uses puntual; if used ensure cancel.
- current `FusedLocationProviderClient` requires Google Play Services on device; production fallback/error no crash, no LocationManager fallback current.

#### Audio

- RECORD_AUDIO.
- `.m4a`, `MediaRecorder`, API31 constructor, release/cancel.
- test start/stop quickly, permission denied, background/rotation, process destroy, disk full, stop invalid; release no leak.
- real audio retention upload; no speech-to-text current; no transcript claim.
- process death current in-memory recording not restored; production address.
- no duplicate start while recording current.
- cancel recording disabled? current dispose.

#### Permissions permanent

Current shared `PermissionSettingsDialog`, `shouldShowRequestPermissionRationale`, `Settings.ACTION_APPLICATION_DETAILS_SETTINGS`. Production should recheck on `Lifecycle.Event.ON_RESUME`, explain settings, preserve workflow, no endless loop. Android permission revocation while app background must not crash; hardware calls recheck.

### Fase 8 — production UI/UX

- Real app name, icon, splash/theme.
- `collectAsStateWithLifecycle`, loading/empty/error/retry/offline.
- Prevent double submit current buttons but production backend idempotency.
- Accessible labels, touch targets, scaling, contrast, TalkBack, keyboard, large fonts, dark theme policy (current light only).
- Password visibility current not toggle; no issue but UX.
- Contact real support; no placeholder `soporte@farmastock.mx`, phone `+529611234567`, WhatsApp.
- no demo photo URI seed prod.
- localized Spanish; production translations optional.
- `POST_NOTIFICATIONS`, privacy policy link.
- logout no backstack already.
- `401`, `403`, offline messages.
- production notification deep link safe id validation.
- no `content://` shown public.
- process death `SavedStateHandle` production.

### Fase 9 — testing complete

Android current 22 JVM + hardware mocks; Mock 7. Should add/run:

```powershell
./gradlew clean
./gradlew testDebugUnitTest
./gradlew testReleaseUnitTest
./gradlew lintRelease
./gradlew assembleRelease "-PAPI_BASE_URL=https://api.farmastock.example/"
```

`testReleaseUnitTest` availability depends Gradle generated variant; inspect `tasks`, don't claim it ran. Instrumented tests on physical devices/emulators + API integration staging. `connectedAndroidTest`.
- API tests `401`, `403`, `400`, `404`, `409`, role, `POST /users`, no secret.
- transaction idempotency process restart.
- offline kill network/restart/process; Room migration.
- hardware tests.
- FCM real.
- signed release install upgrade from previous version.
- Firebase/API config production dry-run without production writes.

### Fase 10 — operations

- CI `testDebugUnitTest`, `assembleRelease`, `lintRelease`, API integration staging.
- secrets scanner.
- environment separate local/staging/production, no mock prod.
- migrations rollback; DB backup restore; RPO/RTO.
- signed APK/AAB artifact reproducibility.
- API logging correlation, rate limit, alerts, uptime.
- crash/performance monitoring.
- security scan, privacy policy/data deletion.
- support, versionCode/versionName, rollback.
- no production seeds/reset.
- release checklist signoff.

## 5. Android production build detailed

### 5.1 Application identity

Current `applicationId="com.example.appcrud"`, `namespace="com.example.appcrud"`, versionCode1/versionName1.0. Production choose real ID. If changing:

- Change package where appropriate.
- Update Firebase Android app package + download `google-services.json`.
- Update FileProvider authority automatically `${applicationId}` but rebuild.
- Update intents/deep links package references.
- Update server allowed app checks.
- Clear old local test data; app id change creates separate app.

Do not rename `core` packages unnecessarily. 
Set real FarmaStock icon/splash and label.

### 5.2 Release signing outside repo

Generate once securely and **backup keystore**:

```powershell
keytool -genkeypair -v `
  -keystore "$env:HOME\secure\farmastock-release.keystore" `
  -alias farmastock `
  -keyalg RSA -keysize 4096 `
  -validity 10000
```

Do not reuse debug key. Do not commit keystore/passwords. Env:

```text
FARMASTOCK_KEYSTORE_PATH=...
FARMASTOCK_KEYSTORE_PASSWORD=...
FARMASTOCK_KEY_ALIAS=...
FARMASTOCK_KEY_PASSWORD=...
```

Recommended `app/build.gradle.kts`:

```kotlin
signingConfigs {
    create("release") {
        storeFile = file(System.getenv("FARMASTOCK_KEYSTORE_PATH"))
        storePassword = System.getenv("FARMASTOCK_KEYSTORE_PASSWORD")
        keyAlias = System.getenv("FARMASTOCK_KEY_ALIAS")
        keyPassword = System.getenv("FARMASTOCK_KEY_PASSWORD")
    }
}

android {
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("release")
        }
    }
}
```

Only execute release when env exists; don't add empty file paths. CI uses secrets. Prefer Play App Signing. Google Play AAB `bundleRelease`, direct APK `assembleRelease`. Backup signing key per policy. `keystore` `.gitignore` already but don't put in repo. Current project does not contain this snippet; implement before release. `isShrinkResources` requires minify. Test `lintRelease`. `versionCode++` every release, retain mapping/symbols.

### 5.3 Release network

```powershell
$env:JAVA_HOME = "C:\Users\Gigan\AppData\Local\Programs\Android Studio\jbr"
./gradlew assembleRelease "-PAPI_BASE_URL=https://api.farmastock.example/"
```

Use actual JBR on machine. `https`, final hostname no trailing localhost, no `10.0.2.2`, no credentials in URL. `NetworkModule` uses final BuildConfig. Release config no broad cleartext. Do not rely on debug resource. Rebuild after environment change. `API_BASE_URL` starts http/https requirement allows http current but production HTTPS policy. `apply plugin google services`. Final backend no dependency mock running.

### 5.4 Firebase files

`google-services.json` app-specific. It is not `FIREBASE_PRIVATE_KEY`; never confuse. Admin service account backend only. Put safe placeholders in docs not real secrets. Build `processGoogleServices` verify package. Production and staging separate Firebase projects.

## 6. Backend `POST /users` production specifics

This was just added; do not treat local mock as enough.

```http
POST /users
Authorization: Bearer admin-token
Content-Type: application/json
```

```json
{ "name":"María Trabajadora", "email":"maria@...", "password":"temporary...", "role":"operador" }
```

- `201`, safe `User`, no token for created.
- admin only `401/403`.
- temporary password securely transmitted out-of-band, hash.
- no seeds.
- `mustChangePassword=true`.
- password change endpoint recommended `POST /users/me/password`, **not implemented Android actual**. Current app will allow login with temporary password without forced change; if 100% required implement.
- no default `Admin123*`.
- `role` only admin actor; no self escalation.
- optional registration policy note.

## 7. What “100 % funcionando” acceptance means

### Session

- [ ] login admin/operator valid; invalid safe; no 500.
- [ ] reopen session role correct.
- [ ] `401` clears + backstack + login.
- [ ] `403` no crash/no logout.
- [ ] logout no back; remote/FCM revocation.
- [ ] no mock credentials prod.

### Staff

- [ ] first admin secure.
- [ ] admin creates no-seed operator/admin.
- [ ] duplicate/email/role tests.
- [ ] no secrets; password policy; change password if promised.

### FEFO

- [ ] GET/POST/PATCH backend prod.
- [ ] receive valid; no invalid.
- [ ] date calendar; correct `YYYY-MM-DD`.
- [ ] photo/GPS permission; real capture; durable evidence.
- [ ] FEFO boundary; sorted.
- [ ] retiro persistent.
- [ ] Room offline + sync no duplicate; UI states.

### Shrinkage

- [ ] audio+photo real + durable; M4A; release.
- [ ] valid; no offline pretend remote.
- [ ] admin-only review; no role escalation.
- [ ] sync/no reset review.
- [ ] FCM.

### Contact

- [ ] API success only after persistence.
- [ ] support; native intents.

### FCM

- [ ] Firebase configured; token registration; permission; event; channel; deep link; logout.
- [ ] real test.

### Production ops

- [ ] HTTPS signed release; no local secrets; no mock.
- [ ] DB persistent + migrations + backups.
- [ ] tests + QA + monitoring + privacy + rollback.

## 8. Current not-implemented vs production recommendations

### Actually required now for core app + current rubric

Cannot ignore API endpoints, Firebase/FCM, durable evidence if product promises, HTTPS signed release, production role security, session admin/user data isolation, no mock. 

### Not implemented currently, can disable feature if scope excludes

- `mustChangePassword` UI.
- password reset.
- staff edit.
- background sync.
- conflicts.
- pagination.
- multi-branch.
- real map/image preview.
- refresh token.
- advanced notifications preferences.
- multi-language/dark.

But **for 100 % with feature promised in docs, implement or explicitly remove claim**. No silent halfway.

## 9. Production-ready final verification document template

```text
Version / commit:
Application ID:
Release artifact:
JDK / Gradle / Android:
API base URL:
API migration version:
Room schema version:
Firebase project:
Signing key backup:

testDebugUnitTest:
testReleaseUnitTest:
lintRelease:
assembleRelease:
API integration:
E2E dispositivo:
FCM real:
Offline restart:
Security scan:
Backup restore:
Monitoring:
Rollback:

Known limitations:
Signoff Android:
Signoff Backend Sarid:
Signoff Product:
```

## 10. Official doc references inside repo

No internet search result needs to be trusted. Start with:

- `docs/FARMASTOCK_SARID_API_GUIDE.md`.
- `docs/farmastock-openapi.yaml`.
- `docs/FARMASTOCK_TECHNICAL_GUIDE.md`.
- `docs/FARMASTOCK_BUSINESS_RULES.md`.
- `docs/HARDWARE_STUDY_GUIDE.md`.
- `mock-api/README.md`.
- `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/network_security_config.xml`, `app/src/debug/res/xml/network_security_config.xml`.
- `gradle/libs.versions.toml`.
- `app/src/main/java/com/example/appcrud/features/notifications/FarmaStockMessagingService.kt`.
- `app/src/main/java/com/example/appcrud/core/storage/SessionStorage.kt`, `AppDatabase.kt`, `BatchDao.kt`, `ShrinkageDao.kt`.
- `app/src/main/java/com/example/appcrud/core/network/NetworkModule.kt`, `AuthInterceptor.kt`.
- `app/src/main/java/com/example/appcrud/features/*/data/*RepositoryImpl.kt`.

Production status is a checklist result, not simply build `BUILD SUCCESSFUL`.
