# FarmaStock

Aplicación Android operativa para farmacias, clínicas y almacenes de insumos perecederos. Controla lotes con prioridad **FEFO**, evidencia de recepción con cámara y GPS, reportes de merma con nota de voz y operación offline mediante Room.

## Funcionalidad

- Login y registro con sesión persistente (`token + rol`).
- Roles `admin` y `operador`, con destinos y acciones diferenciadas.
- Dashboard FEFO con semáforo verde/ámbar/rojo, contadores de riesgo y retiro preventivo.
- Recepción de lotes con fotografía mediante `FileProvider` y coordenadas `FusedLocationProviderClient`.
- Reporte de mermas con `MediaRecorder`, fotografía y revisión administrativa.
- Caché y outbox Room para conservar cambios cuando la API no está disponible.
- Contacto por API e intents de correo, teléfono y WhatsApp.
- Servicio FCM, canal `fefo_alerts`, permiso de notificaciones y deep links.
- Cierre automático de sesión y regreso a Login ante cualquier HTTP `401`.

## Arquitectura

El proyecto usa Kotlin, Jetpack Compose Material 3, Clean Architecture por feature, Hilt, Retrofit 3, `kotlinx.serialization`, Room y corrutinas.

```text
core/
  hardware/{camera,location,audio}
  network/       Retrofit, OkHttp, JWT y manejo 401
  storage/       Room, DAOs, entidades y sesión
features/
  auth/          Login, registro y sesión
  fefo/          Dashboard, recepción y política FEFO
  shrinkage/     Reporte y aprobación de mermas
  contact/       Formulario de soporte
  notifications/ FCM y registro del dispositivo
ui/
  components/    Estados UI y permisos
  navigation/    Navegación por rol y deep links
  theme/         Sistema visual FarmaStock
```

Los Composables observan `StateFlow` con `collectAsStateWithLifecycle`. Los ViewModels consumen solamente casos de uso y los DTOs `@Serializable` permanecen en `data/`.

## Offline y sincronización

Los lotes y reportes se guardan primero en Room con un UUID estable. Las operaciones pendientes se reintentan durante la sincronización. Si una consulta remota responde mientras existen cambios locales pendientes, estos no se sobrescriben. El dashboard muestra un banner offline y mantiene disponibles los datos cacheados.

Las rutas locales de fotografías y audios todavía no sustituyen almacenamiento de servidor. La carga multipart o URLs persistentes de evidencias debe acordarse con el backend.

## API

La URL base se configura al compilar mediante `API_BASE_URL`. Para las pruebas locales, el valor predeterminado de esta rama es:

```text
http://10.0.2.2:3000/
```

El proyecto incluye `mock-api/`, una API Node.js independiente del backend final de Sarid, con todos los endpoints necesarios y datos semilla. Para iniciarla:

```powershell
cd mock-api
npm start
```

Cuenta del gerente: `gerente@farmastock.local` / `Admin123*`. Cuenta del operador: `operador@farmastock.local` / `Operador123*`. Consulta [`mock-api/README.md`](mock-api/README.md) para la guía completa, pruebas offline, teléfono físico y restablecimiento de datos.

Los contratos esperados por Android están en [`docs/FARMASTOCK_API_CONTRACT.md`](docs/FARMASTOCK_API_CONTRACT.md). Para usar el backend final, compila con `-PAPI_BASE_URL=https://API_FINAL/`.

El cliente ya incluye `app/google-services.json` para el proyecto de desarrollo (ignorado por Git) y el plugin de Google Services se aplica automáticamente. El backend carga `mock-api/.env` al iniciar y usa `FIREBASE_SERVICE_ACCOUNT_PATH` para el push; la cuenta de servicio vive fuera del repositorio. Sin ella la app compila y la API omite el envío sin romper los procesos.

## Documentación para Sarid

Paquete completo en **[`docs/FARMASTOCK_DOCUMENTATION.md`](docs/FARMASTOCK_DOCUMENTATION.md)**:

- [`FARMASTOCK_PRODUCTION_GUIDE.md`](docs/FARMASTOCK_PRODUCTION_GUIDE.md): requisitos y checklist para producción / funcionamiento al 100 %.
- [`FARMASTOCK_SARID_API_GUIDE.md`](docs/FARMASTOCK_SARID_API_GUIDE.md): implementación backend paso a paso.
- [`farmastock-openapi.yaml`](docs/farmastock-openapi.yaml): contrato importable.
- [`FARMASTOCK_TECHNICAL_GUIDE.md`](docs/FARMASTOCK_TECHNICAL_GUIDE.md): qué hace y por qué existe cada parte Android.
- [`FARMASTOCK_BUSINESS_RULES.md`](docs/FARMASTOCK_BUSINESS_RULES.md): roles, procesos, reglas FEFO, límites y aceptación.
- [`mock-api/README.md`](mock-api/README.md): API local temporal.

## Entregables de Unidad 4

- Reporte consolidado: [`2026.AD.U3.RD.Proyecto Movil.253457.pdf`](2026.AD.U3.RD.Proyecto Movil.253457.pdf), generado con `python scripts/generate_unit4_pdf.py`.
- Paquete documental editable: [`docs/unidad-4/00_LEEME.md`](docs/unidad-4/00_LEEME.md).
- Reporte original de Unidad 3: [`docs/unidad-3/2026.AD.U3.RD.Proyecto Movil.253457.pdf`](docs/unidad-3/2026.AD.U3.RD.Proyecto Movil.253457.pdf).

## Personal sin seeds

Un `admin` puede abrir **Administración de personal** y crear un trabajador `operador` u otro `admin`. Android llama a `POST /users`, que debe ser admin-only, validar datos, usar contraseña temporal segura, no devolver secretos y no permitir autoescalación. El primer admin de producción se provisiona separadamente. No se agregan usuarios a seeds para probar este flujo.

## Compilación y pruebas

En este equipo el JBR está instalado en el perfil del usuario:

```powershell
$env:JAVA_HOME = "C:\Users\Gigan\AppData\Local\Programs\Android Studio\jbr"
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

Si Android Studio está instalado en `C:\Program Files`, puede utilizarse su ruta `jbr` equivalente.

Resultado verificado:

- `testDebugUnitTest`: **22 pruebas, 0 fallos, 0 errores, 0 omitidas**.
- `assembleDebug`: **BUILD SUCCESSFUL**.
- APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Rama

La migración se realiza en `feat/farmastock-mvp`, partiendo de `feat/hardware-core` y conservando el núcleo de cámara, ubicación y audio.
