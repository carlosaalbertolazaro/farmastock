# FarmaStock — paquete documental Unidad 4

**Versión:** 3.0

**Fecha:** 8 de diciembre de 2026

**Modalidad:** individual

**Propósito:** reunir los entregables de requerimientos, wireframes, arquitectura, backend y evidencias del MVP FarmaStock.

> Estos documentos describen el **MVP implementado** en la rama `main`. La cuenta de servicio de Firebase está configurada en el entorno de desarrollo y en Render; API pública `https://farmastock-api-rqbc.onrender.com`. **Render Free no es persistencia producción.** HTTPS público custom/dominio permanente y despliegue producción siguen como **configuración pendiente**, no como funcionalidad demostrada.

## Archivos

| Archivo | Contenido | Audiencia |
| --- | --- | --- |
| `01_INGENIERIA_DE_REQUERIMIENTOS.md` | Negocio, roles, matriz rol × funcionalidad, tres procesos, 19 historias con criterios, MoSCoW y trazabilidad. | Profesor y evaluación |
| `02_WIREFRAMES_Y_NAVEGACION.md` | Wireframes de las pantallas Must, rutas reales, deep links, estados UI y accesibilidad. | Profesor y diseño |
| `03_ARQUITECTURA_Y_CONTRATOS.md` | Clean Architecture, MVVM, Hilt, Room, Retrofit, JWT, contratos REST, FEFO, hardware y FCM. | Android y backend |
| `04_GUIA_DE_IMPLEMENTACION_BACKEND.md` | Puesta en marcha de la API, variables, Firebase Admin, despliegue y verificación. | Backend y demostración |
| `05_SEGUIMIENTO_Y_EVIDENCIAS.md` | Matriz de rúbrica, checklist de evidencias, estado real y guion de demostración. | Equipo y profesor |
| `06_CAMBIOS_Y_FUNCIONAMIENTO.md` | Cambios recientes, implementación detallada, contratos, flujos, FCM, imágenes, verificación y límites. | Profesor, evaluación y equipo |

## Entregable PDF

El reporte consolidado de Unidad 4 se genera desde este paquete documental:

```powershell
python scripts/generate_unit4_pdf.py
```

La salida es `2026.AD.U3.RD.Proyecto Movil.253457.pdf`, en la raíz del repositorio, con el nombre solicitado por el curso.

## Documentos de apoyo en la raíz de `docs/`

| Archivo | Uso |
| --- | --- |
| `farmastock-openapi.yaml` | Contrato OpenAPI 3 de la API. |
| `FARMASTOCK_API_CONTRACT.md` | Resumen legible del contrato. |
| `FARMASTOCK_BUSINESS_RULES.md` | Reglas de negocio detalladas. |

## Qué se puede demostrar hoy

- Login y registro contra la API con JWT.
- Roles `admin` y `operador` con autorización en servidor.
- Dashboard FEFO con semáforo y acciones distintas por rol, imagen compartida, **Detalles**, **Editar** solo operador y filtros `Todos`, `Por vencer`, `Caducados`, `Vigentes`.
- Recepción de lote con fecha, foto, GPS y persistencia Room; foto recomprimida base64 `data:image`, entregada a otros dispositivos si backend persiste.
- Retiro preventivo, reporte de merma y revisión por el gerente.
- Administración de personal sin usuarios semilla.
- Contacto por formulario y canales directos.
- Funcionamiento sin conexión con estados pendientes y reintento.
- Registro y baja del token FCM con la cuenta de servicio configurada.
- Notificaciones recibidas persistentes, leído/no leído, reapertura, marcar leída, marcar todas, deep links; FCM data-only + canal `fefo_alerts`; push `POST /mermas`, `PATCH /mermas`, `POST /lotes`.

## Qué requiere configuración externa

| Capacidad | Requisito | Estado |
| --- | --- | --- |
| Push real | `app/google-services.json` + cuenta de servicio en el servidor | Cliente + servidor + Render `FIREBASE_SERVICE_ACCOUNT_PATH`; eventos + Firebase verificados con token inválido; **falta recepción con token FCM real**. |
| HTTPS público | HTTPS Render activo + dominio producción opcional | API `https://farmastock-api-rqbc.onrender.com`; `render.free` Free, sin persistencia; `Dockerfile`, `.env.example`, `render.yaml`; custom/dominio permanente pendiente. |
| Evidencia durable | Almacenamiento de objetos (S3, GCS, etc.) | Foto de lote base64 compartida en `photoUri`; evidencia de merma local; object storage + URLs persistente fuera del MVP. |

## Convenciones

- Prioridades: **Must**, **Should**, **Could**, **Won't**.
- Historias: `HU-01` a `HU-19`.
- Procesos: `P-01` inventario FEFO, `P-02` merma y revisión, `P-03` personal y roles.
- Wireframes: `W-01` a `W-09`.
- Reglas de negocio: `RN-01` a `RN-15`.
- Roles técnicos: `admin` y `operador`; el valor legado `user` se interpreta como `operador`.
- Fechas de negocio: `AAAA-MM-DD`; fechas de auditoría: ISO 8601 UTC.

## Fuentes

- `Rubrica_Proyecto_Unidad4.pdf`, 40 puntos.
- `Proyecto_Unidad4_App_MVP.pdf`, versión 1.0, noviembre de 2026.
- Código Android, API y pruebas del repositorio `farmastock`, diciembre de 2026.
