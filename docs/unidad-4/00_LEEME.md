# FarmaStock — paquete documental Unidad 4

**Versión:** 2.0  
**Fecha:** 6 de diciembre de 2026  
**Modalidad:** individual  
**Propósito:** reunir los entregables de requerimientos, wireframes, arquitectura, backend y evidencias del MVP FarmaStock.

> Estos documentos describen el **MVP implementado** en la rama `main` (merge de `feat/farmastock-mvp`). La cuenta de servicio de Firebase ya está configurada en el entorno de desarrollo; el despliegue HTTPS público sigue como **configuración pendiente**, no como funcionalidad demostrada.

## Archivos

| Archivo | Contenido | Audiencia |
| --- | --- | --- |
| `01_INGENIERIA_DE_REQUERIMIENTOS.md` | Negocio, roles, matriz rol × funcionalidad, tres procesos, 19 historias con criterios, MoSCoW y trazabilidad. | Profesor y evaluación |
| `02_WIREFRAMES_Y_NAVEGACION.md` | Wireframes de las pantallas Must, rutas reales, deep links, estados UI y accesibilidad. | Profesor y diseño |
| `03_ARQUITECTURA_Y_CONTRATOS.md` | Clean Architecture, MVVM, Hilt, Room, Retrofit, JWT, contratos REST, FEFO, hardware y FCM. | Android y backend |
| `04_GUIA_DE_IMPLEMENTACION_BACKEND.md` | Puesta en marcha de la API, variables, Firebase Admin, despliegue y verificación. | Backend y demostración |
| `05_SEGUIMIENTO_Y_EVIDENCIAS.md` | Matriz de rúbrica, checklist de evidencias, estado real y guion de demostración. | Equipo y profesor |
| `06_GUIA_EXPOSICION.md` | Guía personal detallada: funcionamiento completo, hardware, API, FCM, pruebas, credenciales, guion y preguntas de defensa. | Estudiante y exposición |

## Entregable PDF

El reporte consolidado de Unidad 4 se genera desde este paquete documental:

```powershell
python scripts/generate_unit4_pdf.py
```

La salida es `2026.AD.U3.RD.Proyecto Movil.253457.pdf`, en la raíz del repositorio, con el nombre solicitado por el curso. El reporte original de Unidad 3 quedó archivado en `docs/unidad-3/2026.AD.U3.RD.Proyecto Movil.253457.pdf`.

## Documentos de apoyo en la raíz de `docs/`

| Archivo | Uso |
| --- | --- |
| `farmastock-openapi.yaml` | Contrato OpenAPI 3 de la API. |
| `FARMASTOCK_API_CONTRACT.md` | Resumen legible del contrato. |
| `FARMASTOCK_BUSINESS_RULES.md` | Reglas de negocio detalladas. |
| `FARMASTOCK_TECHNICAL_GUIDE.md` | Guía técnica del código Android. |
| `FARMASTOCK_PRODUCTION_GUIDE.md` | Brechas y pasos hacia producción. |
| `GUIA_ESTUDIO_EXAMEN_FARMASTOCK.md` | Guía de estudio para la defensa. |

## Qué se puede demostrar hoy

- Login y registro contra la API con JWT.
- Roles `admin` y `operador` con autorización en servidor.
- Dashboard FEFO con semáforo y acciones distintas por rol.
- Recepción de lote con fecha, foto, GPS y persistencia Room.
- Retiro preventivo, reporte de merma y revisión por el gerente.
- Administración de personal sin usuarios semilla.
- Contacto por formulario y canales directos.
- Funcionamiento sin conexión con estados pendientes y reintento.
- Registro y baja del token FCM con la cuenta de servicio configurada.

## Qué requiere configuración externa

| Capacidad | Requisito | Estado |
| --- | --- | --- |
| Push real | `app/google-services.json` + cuenta de servicio en el servidor | Cliente y cuenta de servicio configurados en `mock-api/.env`; falta demostrar la entrega en un dispositivo. |
| HTTPS público | Cuenta en Render/Railway o similar + dominio | Archivos `Dockerfile`, `.env.example` y `render.yaml` listos; falta desplegar. |
| Evidencia durable | Almacenamiento de objetos (S3, GCS, etc.) | Fuera del alcance del MVP; las rutas son locales. |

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
