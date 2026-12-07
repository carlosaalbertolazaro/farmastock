# 02 · Wireframes y navegación — FarmaStock

**Propósito:** mostrar la estructura de las pantallas Must y el recorrido por rol antes de la implementación visual.  
**Naturaleza:** wireframes de baja fidelidad basados en la app Compose implementada. No son capturas de Figma ni diseño final.

---

## 1. Mapa de navegación

```text
                         ┌──────────────┐
                         │    Login     │
                         └──────┬───────┘
                                │ rol
             ┌──────────────────┴──────────────────┐
             │                                     │
   ┌─────────▼──────────┐               ┌──────────▼─────────┐
   │  Dashboard admin   │               │ Dashboard operador │
   │  alertas globales  │               │ acciones de piso   │
   └───┬───────┬────────┘               └───┬───────┬────────┘
       │       │                            │       │
       │       │                     ┌──────▼─┐  ┌──▼──────────┐
       │       │                     │Recibir │  │Retiro/Merma │
       │       │                     │ lote   │  │ de un lote  │
       │       │                     └────────┘  └──┬──────────┘
       │       │                                     │
       │  ┌────▼────────────┐               ┌────────▼─────────┐
       │  │Revisión mermas  │               │ Reportar merma   │
       │  └─────────────────┘               └──────────────────┘
       │
  ┌────▼────────────┐
  │Personal (staff) │
  └─────────────────┘

  Contacto está disponible desde ambos dashboards.
  Las notificaciones abren dashboard, revisión de mermas o reporte según el evento.
```

### Rutas reales de Navigation Compose

| Ruta | Pantalla | Rol |
|---|---|---|
| `login` | Login | Público |
| `register` | Registro | Público |
| `admin/dashboard` | Dashboard | Admin |
| `operador/dashboard` | Dashboard | Operador |
| `lotes/recepcion` | Recepción | Operador |
| `mermas/reporte/{batchId}` | Reportar merma | Operador |
| `mermas/revision` | Revisar mermas | Admin |
| `admin/staff` | Personal | Admin |
| `contacto` | Contacto | Ambos |

### Deep links

| URI | Destino |
|---|---|
| `farmastock://dashboard` | Dashboard del rol |
| `farmastock://shrinkage/{batchId}` | Reporte de merma del lote |
| `farmastock://mermas/revision` | Revisión de mermas |
| `farmastock://contacto` | Contacto |
| `farmastock://admin/staff` | Personal (solo admin) |

---

## 2. W-01 · Login

```text
┌──────────────────────────────────────┐
│              FARMASTOCK              │
│       Control FEFO de caducidades    │
│                                      │
│  Correo electrónico                  │
│  ┌────────────────────────────────┐  │
│  │ usuario@farmacia.mx            │  │
│  └────────────────────────────────┘  │
│  Contraseña                          │
│  ┌────────────────────────────────┐  │
│  │ ••••••••••                     │  │
│  └────────────────────────────────┘  │
│                                      │
│  [ Error del servidor si existe ]    │
│                                      │
│  ┌────────────────────────────────┐  │
│  │        INICIAR SESIÓN          │  │
│  └────────────────────────────────┘  │
│         ¿No tienes cuenta?           │
│            Crear cuenta              │
└──────────────────────────────────────┘
```

**Estados:** reposo, cargando (spinner dentro del botón), error inline, éxito → dashboard del rol.  
**Criterios:** validación local antes de llamar a la API; token guardado tras `200`.

---

## 3. W-02 · Registro

```text
┌──────────────────────────────────────┐
│  ←            Crear cuenta           │
│                                      │
│  Perfil de operador de almacén       │
│  Correo electrónico                  │
│  ┌────────────────────────────────┐  │
│  │                                │  │
│  └────────────────────────────────┘  │
│  Contraseña                          │
│  ┌────────────────────────────────┐  │
│  │                                │  │
│  └────────────────────────────────┘  │
│  Confirmar contraseña                │
│  ┌────────────────────────────────┐  │
│  │                                │  │
│  └────────────────────────────────┘  │
│  [ Error de validación / API ]       │
│  ┌────────────────────────────────┐  │
│  │       REGISTRAR OPERADOR       │  │
│  └────────────────────────────────┘  │
│         Ya tengo una cuenta          │
└──────────────────────────────────────┘
```

**Criterios:** el rol no se elige en el registro público; la API fuerza `operador`.

---

## 4. W-03 · Dashboard del operador

```text
┌──────────────────────────────────────┐
│ FarmaStock        [Online] 🔔 👤 🚪  │
│ Operador · Sucursal Centro           │
├──────────────────────────────────────┤
│ ┌──────────────┐ ┌─────────────────┐ │
│ │ Por vencer 2 │ │ Caducados 1     │ │
│ └──────────────┘ └─────────────────┘ │
│ [ Banner offline si aplica ]         │
│                                      │
│ Inventario FEFO · Prioridad de salida│
│ ┌──────────────────────────────────┐ │
│ │ 💊 Insulina NPH                  │ │
│ │ Lote LOT-RIESGO-002 · 18 cajas   │ │
│ │ Sucursal Centro                  │ │
│ │ [Vence en 12 días]               │ │
│ │ [Confirmar retiro] [Merma]       │ │
│ └──────────────────────────────────┘ │
│ ┌──────────────────────────────────┐ │
│ │ 💊 Suero oral                    │ │
│ │ Lote LOT-CADUCADO-003 · 7 cajas  │ │
│ │ [Caducado · Retirar]             │ │
│ └──────────────────────────────────┘ │
│                                      │
│                         [+ Recibir]  │
└──────────────────────────────────────┘
```

**Estados:** cargando, vacío, error con reintento, datos cacheados + banner offline.  
**Acciones:** recibir lote, retirar, reportar merma, contacto, notificaciones, logout.

---

## 5. W-04 · Dashboard del administrador

```text
┌──────────────────────────────────────┐
│ FarmaStock        [Online] 🔔 👤 🚪  │
│ Gerente · Alertas globales           │
├──────────────────────────────────────┤
│ ┌──────────────┐ ┌─────────────────┐ │
│ │ Por vencer 2 │ │ Caducados 1     │ │
│ └──────────────┘ └─────────────────┘ │
│                                      │
│ Inventario FEFO · Prioridad de salida│
│ ┌──────────────────────────────────┐ │
│ │ 💊 Insulina NPH                  │ │
│ │ Lote LOT-RIESGO-002 · 18 cajas   │ │
│ │ [Vence en 12 días]               │ │
│ └──────────────────────────────────┘ │
│                                      │
│ Acciones de gerente:                 │
│  ✔ Revisar mermas                    │
│  👤 Administración de personal       │
└──────────────────────────────────────┘
```

**Diferencia clave:** no muestra "Recibir lote" ni acciones de retiro/merma.

---

## 6. W-05 · Recepción de lote

```text
┌──────────────────────────────────────┐
│  ←        Recepción de Lote          │
├──────────────────────────────────────┤
│ Producto                             │
│ ┌────────────────────────────────┐   │
│ │                                │   │
│ └────────────────────────────────┘   │
│ Número de lote                       │
│ ┌────────────────────────────────┐   │
│ │                                │   │
│ └────────────────────────────────┘   │
│ Caducidad            Cantidad        │
│ ┌──────────────────┐ ┌─────────────┐ │
│ │ Seleccionar  📅  │ │             │ │
│ └──────────────────┘ └─────────────┘ │
│                                      │
│ ┌────────────────────────────────┐   │
│ │ 📷 Adjuntar foto del empaque   │   │
│ └────────────────────────────────┘   │
│ ┌────────────────────────────────┐   │
│ │ 📍 Sellar ubicación GPS        │   │
│ └────────────────────────────────┘   │
│                                      │
│ [ Error de validación ]              │
│ ┌────────────────────────────────┐   │
│ │       GUARDAR RECEPCIÓN        │   │
│ └────────────────────────────────┘   │
└──────────────────────────────────────┘
```

**Estados:** fecha seleccionada, foto capturada, GPS cargando/obtenido/error, guardando, éxito → dashboard.  
**Diálogo de permisos:** explicación + botón Ajustes si la denegación es permanente.

---

## 7. W-06 · Reportar merma

```text
┌──────────────────────────────────────┐
│  ←         Reportar Merma            │
│  Insulina NPH · LOT-RIESGO-002       │
├──────────────────────────────────────┤
│ Motivo de merma                      │
│ [Cadena de frío] [Empaque dañado]    │
│                                      │
│ ┌────────────────────────────────┐   │
│ │ 🎙 Nota de voz manos libres    │   │
│ │  ( ) Grabar / (■) Detener      │   │
│ └────────────────────────────────┘   │
│ ┌────────────────────────────────┐   │
│ │ 📷 Adjuntar foto del daño      │   │
│ └────────────────────────────────┘   │
│ Observaciones adicionales            │
│ ┌────────────────────────────────┐   │
│ │                                │   │
│ └────────────────────────────────┘   │
│ [ Error ]                            │
│ ┌────────────────────────────────┐   │
│ │     ENVIAR REPORTE DE MERMA    │   │
│ └────────────────────────────────┘   │
└──────────────────────────────────────┘
```

**Criterios:** audio y foto obligatorios; al salir se liberan los recursos; el reporte queda `PENDING` si no hay red.

---

## 8. W-07 · Revisión de mermas (admin)

```text
┌──────────────────────────────────────┐
│  ←       Aprobación de Mermas        │
├──────────────────────────────────────┤
│ ┌──────────────────────────────────┐ │
│ │ Suero oral · LOT-CADUCADO-003    │ │
│ │ Empaque dañado                   │ │
│ │ "Envases con pérdida de sellado" │ │
│ │ [Pendiente]                      │ │
│ │ [ Aprobar ]      [ Rechazar ]    │ │
│ └──────────────────────────────────┘ │
│ ┌──────────────────────────────────┐ │
│ │ Insulina NPH · LOT-RIESGO-002    │ │
│ │ Cadena de frío                   │ │
│ │ [Aprobada]                       │ │
│ └──────────────────────────────────┘ │
└──────────────────────────────────────┘
```

**Estados:** cargando, vacío, error con reintento, banner offline.  
**Criterio:** solo admin; la API responde `403` a un operador.

---

## 9. W-08 · Administración de personal (admin)

```text
┌──────────────────────────────────────┐
│  ←     Administración de personal    │
├──────────────────────────────────────┤
│ Crear cuenta sin seed                │
│ Solo un gerente puede crear cuentas. │
│                                      │
│ Nombre del trabajador                │
│ ┌────────────────────────────────┐   │
│ │                                │   │
│ └────────────────────────────────┘   │
│ Correo electrónico                   │
│ ┌────────────────────────────────┐   │
│ │                                │   │
│ └────────────────────────────────┘   │
│ Rol                                  │
│ [Operador] [Gerente / Admin]         │
│ Contraseña temporal                  │
│ ┌────────────────────────────────┐   │
│ │ ••••••••                       │   │
│ └────────────────────────────────┘   │
│ Confirmar contraseña temporal        │
│ ┌────────────────────────────────┐   │
│ │ ••••••••                       │   │
│ └────────────────────────────────┘   │
│ [ Error / confirmación ]             │
│ ┌────────────────────────────────┐   │
│ │          CREAR CUENTA          │   │
│ └────────────────────────────────┘   │
└──────────────────────────────────────┘
```

**Criterio:** la respuesta no muestra contraseña ni hash; el primer admin no se crea aquí.

---

## 10. W-09 · Contacto

```text
┌──────────────────────────────────────┐
│  ←      Contáctame                  │
│         Soporte y Proveedores        │
├──────────────────────────────────────┤
│ Asunto                               │
│ ┌────────────────────────────────┐   │
│ │                                │   │
│ └────────────────────────────────┘   │
│ Mensaje                              │
│ ┌────────────────────────────────┐   │
│ │                                │   │
│ │                                │   │
│ └────────────────────────────────┘   │
│ [ Éxito / error ]                    │
│ ┌────────────────────────────────┐   │
│ │        ENVIAR A SOPORTE        │   │
│ └────────────────────────────────┘   │
│ Canales directos                     │
│ [ Correo ] [ Llamar ] [ WhatsApp ]   │
└──────────────────────────────────────┘
```

**Criterios:** el formulario va a la API; los botones abren Intents y no cierran la app si no hay app compatible.

---

## 11. Estados comunes

| Estado | Representación | Dónde |
|---|---|---|
| Carga | Spinner centrado o dentro del botón | Dashboard, mermas, recepción |
| Vacío | Mensaje con icono | Dashboard sin lotes, revisión sin mermas |
| Error sin caché | Tarjeta con mensaje y "Reintentar" | Dashboard, revisión |
| Error con caché | Datos visibles + banner offline | Dashboard |
| Permiso denegado | Diálogo explicativo | Cámara, GPS, micrófono, notificaciones |
| Permiso permanente | Diálogo con acceso a Ajustes | Cámara, GPS, micrófono |
| Éxito | Navegación de regreso o mensaje verde | Recepción, merma, personal, contacto |

---

## 12. Accesibilidad y consistencia

- Todos los iconos de acción tienen `contentDescription`.
- Los botones principales usan texto, no solo color.
- El semáforo se acompaña de etiqueta ("Vence en 12 días", "Caducado").
- Los formularios usan etiquetas visibles y teclado adecuado.
- Los estados de error no dependen únicamente del color.
- La app usa Material 3 y un tema teal consistente.
