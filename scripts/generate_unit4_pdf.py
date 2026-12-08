#!/usr/bin/env python3
"""Genera el reporte PDF de Unidad 4 a partir de docs/unidad-4.

Uso:
    python scripts/generate_unit4_pdf.py [salida.pdf]

El PDF resultante es el entregable ``2026.AD.U3.RD.Proyecto Movil.253457.pdf``.
Requiere reportlab y las fuentes Segoe UI / Consolas de Windows.
"""

from __future__ import annotations

import re
import sys
from pathlib import Path
from xml.sax.saxutils import escape

from reportlab.lib import colors
from reportlab.lib.enums import TA_JUSTIFY, TA_LEFT
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle
from reportlab.lib.units import mm
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.platypus import (
    BaseDocTemplate,
    Frame,
    HRFlowable,
    PageBreak,
    PageTemplate,
    Paragraph,
    Preformatted,
    Spacer,
    Table,
    TableStyle,
)
from reportlab.platypus.tableofcontents import TableOfContents

ROOT = Path(__file__).resolve().parent.parent
DOCS = ROOT / "docs" / "unidad-4"
OUTPUT = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "2026.AD.U3.RD.Proyecto Movil.253457.pdf"

PAGE_W, PAGE_H = A4
LM = RM = 20 * mm
TM = 24 * mm
BM = 20 * mm
CONTENT_W = PAGE_W - LM - RM

GREEN_DARK = colors.HexColor("#0B3D2E")
GREEN = colors.HexColor("#1B5E20")
GREEN_MID = colors.HexColor("#2E7D32")
GREEN_LIGHT = colors.HexColor("#7CB342")
INK = colors.HexColor("#263238")
MUTED = colors.HexColor("#607D8B")
LINE = colors.HexColor("#CFD8DC")
CODE_BG = colors.HexColor("#F4F6F5")
TABLE_HEAD = colors.HexColor("#E8F5E9")
TABLE_ALT = colors.HexColor("#FAFCFA")

EMOJI_WORDS = {
    "\U0001F464": "usuario",
    "\U0001F48A": "medicamento",
    "\U0001F514": "alerta",
    "\U0001F6AA": "salir",
    "\U0001F4F7": "cámara",
    "\U0001F4C5": "fecha",
    "\U0001F4CD": "ubicación",
    "\U0001F399": "audio",
    "\u2714": "OK",
}

# En los wireframes los emojis ocupan dos columnas visuales aunque en el
# archivo cuenten como un solo carácter. Se reemplazan por dos caracteres
# para conservar la alineación de las cajas de texto.
EMOJI_CODE = {
    "\U0001F464": "U ",
    "\U0001F48A": "* ",
    "\U0001F514": "N ",
    "\U0001F6AA": "S ",
    "\U0001F4F7": "C ",
    "\U0001F4C5": "D ",
    "\U0001F4CD": "P ",
    "\U0001F399": "M ",
    "\u2714": "OK",
}


def register_fonts() -> None:
    fonts = Path("C:/Windows/Fonts")
    pdfmetrics.registerFont(TTFont("SegoeUI", str(fonts / "segoeui.ttf")))
    pdfmetrics.registerFont(TTFont("SegoeUIBold", str(fonts / "segoeuib.ttf")))
    pdfmetrics.registerFont(TTFont("SegoeUIItalic", str(fonts / "segoeuii.ttf")))
    pdfmetrics.registerFont(TTFont("SegoeUIBoldItalic", str(fonts / "segoeuiz.ttf")))
    pdfmetrics.registerFontFamily(
        "SegoeUI",
        normal="SegoeUI",
        bold="SegoeUIBold",
        italic="SegoeUIItalic",
        boldItalic="SegoeUIBoldItalic",
    )
    pdfmetrics.registerFont(TTFont("Consolas", str(fonts / "consola.ttf")))
    pdfmetrics.registerFont(TTFont("ConsolasBold", str(fonts / "consolab.ttf")))


def build_styles() -> dict[str, ParagraphStyle]:
    base = dict(fontName="SegoeUI", textColor=INK)
    return {
        "Body": ParagraphStyle(
            "Body", fontSize=9.6, leading=14.2, spaceAfter=6.5, alignment=TA_JUSTIFY, **base
        ),
        "BodyLeft": ParagraphStyle(
            "BodyLeft", fontName="SegoeUI", fontSize=9.6, leading=14.2,
            textColor=INK, spaceAfter=4, alignment=TA_LEFT,
        ),
        "H1": ParagraphStyle(
            "H1", fontName="SegoeUIBold", fontSize=19, leading=23, textColor=GREEN_DARK,
            spaceBefore=2, spaceAfter=2, keepWithNext=True,
        ),
        "H2": ParagraphStyle(
            "H2", fontName="SegoeUIBold", fontSize=13, leading=17, textColor=GREEN_MID,
            spaceBefore=13, spaceAfter=5, keepWithNext=True,
        ),
        "H3": ParagraphStyle(
            "H3", fontName="SegoeUIBold", fontSize=10.8, leading=14, textColor=colors.HexColor("#37474F"),
            spaceBefore=10, spaceAfter=3, keepWithNext=True,
        ),
        "H4": ParagraphStyle(
            "H4", fontName="SegoeUIBoldItalic", fontSize=9.8, leading=13, textColor=MUTED,
            spaceBefore=8, spaceAfter=2, keepWithNext=True,
        ),
        "TOCHeading": ParagraphStyle(
            "TOCHeading", fontName="SegoeUIBold", fontSize=24, leading=28, textColor=GREEN_DARK,
            spaceAfter=4,
        ),
        "TOC0": ParagraphStyle(
            "TOC0", fontName="SegoeUIBold", fontSize=10.6, leading=18, textColor=GREEN,
            spaceBefore=5, leftIndent=0,
        ),
        "TOC1": ParagraphStyle(
            "TOC1", fontName="SegoeUI", fontSize=9.2, leading=14, textColor=colors.HexColor("#455A64"),
            leftIndent=18,
        ),
        "TableHead": ParagraphStyle(
            "TableHead", fontName="SegoeUIBold", fontSize=8.0, leading=10.5, textColor=GREEN_DARK,
        ),
        "TableCell": ParagraphStyle(
            "TableCell", fontName="SegoeUI", fontSize=8.0, leading=10.8, textColor=INK,
        ),
        "Code": ParagraphStyle(
            "Code", fontName="Consolas", fontSize=8.0, leading=9.8, textColor=colors.HexColor("#37474F"),
        ),
        "Quote": ParagraphStyle(
            "Quote", fontName="SegoeUIItalic", fontSize=9.2, leading=13.2,
            textColor=colors.HexColor("#455A64"), leftIndent=14, rightIndent=12,
            spaceBefore=7, spaceAfter=10, backColor=colors.HexColor("#F1F8E9"),
            borderPadding=8, borderWidth=0,
        ),
        "Bullet": ParagraphStyle(
            "Bullet", fontName="SegoeUI", fontSize=9.6, leading=13.8, textColor=INK,
            leftIndent=16, bulletIndent=4, spaceAfter=3,
            bulletFontName="SegoeUI", bulletFontSize=8,
        ),
        "CoverKicker": ParagraphStyle(
            "CoverKicker", fontName="SegoeUIBold", fontSize=9.5, leading=12, textColor=GREEN_MID,
            spaceAfter=10,
        ),
        "CoverTitle": ParagraphStyle(
            "CoverTitle", fontName="SegoeUIBold", fontSize=25, leading=31, textColor=GREEN_DARK,
            spaceAfter=12,
        ),
        "CoverSub": ParagraphStyle(
            "CoverSub", fontName="SegoeUI", fontSize=11.2, leading=16, textColor=MUTED,
            spaceAfter=20,
        ),
        "CoverNote": ParagraphStyle(
            "CoverNote", fontName="SegoeUIItalic", fontSize=8.8, leading=12.5,
            textColor=colors.HexColor("#33691E"),
        ),
        "CoverLabel": ParagraphStyle(
            "CoverLabel", fontName="SegoeUIBold", fontSize=8.6, leading=12, textColor=MUTED,
        ),
        "CoverValue": ParagraphStyle(
            "CoverValue", fontName="SegoeUI", fontSize=9.4, leading=13, textColor=INK,
        ),
    }


def inline(text: str, code_size: float = 8.5) -> str:
    for emoji, word in EMOJI_WORDS.items():
        text = text.replace(emoji, word)
    text = escape(text)
    text = re.sub(
        r"`([^`]+)`",
        lambda m: f'<font face="Consolas" size="{code_size}" color="#37474F">{m.group(1)}</font>',
        text,
    )
    text = re.sub(r"\*\*(.+?)\*\*", r"<b>\1</b>", text)
    text = re.sub(r"(?<!\*)\*([^*\n]+)\*(?!\*)", r"<i>\1</i>", text)
    text = re.sub(
        r"\[([^\]]+)\]\(([^)]+)\)",
        r'<link href="\2" color="#1565C0">\1</link>',
        text,
    )
    return text


BULLET_RE = re.compile(r"^(\s*)[-*+]\s+(.*)$")
NUMBER_RE = re.compile(r"^(\s*)(\d+)\.\s+(.*)$")


def is_table_separator(line: str) -> bool:
    stripped = line.strip()
    return bool(
        stripped.startswith("|")
        and "-" in stripped
        and re.fullmatch(r"\|?[\s:|-]+\|?", stripped)
    )


def split_row(line: str) -> list[str]:
    stripped = line.strip()
    if stripped.startswith("|"):
        stripped = stripped[1:]
    if stripped.endswith("|"):
        stripped = stripped[:-1]
    return [cell.strip() for cell in stripped.split("|")]


def code_flowable(text: str, styles: dict[str, ParagraphStyle], lang: str = ""):
    text = text.replace("Seleccionar  \U0001F4C5  ", "Seleccionar fecha ")
    for emoji, replacement in EMOJI_CODE.items():
        text = text.replace(emoji, replacement)
    max_len = max((len(line) for line in text.splitlines()), default=1)
    size = min(8.0, (CONTENT_W - 18) / (max_len * 0.55)) if max_len else 8.0
    size = max(6.0, size)
    code_style = ParagraphStyle(
        "CodeDyn",
        parent=styles["Code"],
        fontSize=size,
        leading=size * 1.22,
    )
    pre = Preformatted(text, code_style)
    # Los wireframes y diagramas son angostos: se centran en una caja del
    # ancho natural para que no quede un fondo gris vacío a la derecha.
    natural_width = max_len * size * 0.55 + 18
    if lang == "text" and max_len <= 70:
        width = min(CONTENT_W, max(240.0, natural_width))
        alignment = "CENTER"
    else:
        width = CONTENT_W
        alignment = "LEFT"
    table = Table([[pre]], colWidths=[width], hAlign=alignment)
    table.setStyle(
        TableStyle(
            [
                ("BACKGROUND", (0, 0), (-1, -1), CODE_BG),
                ("BOX", (0, 0), (-1, -1), 0.5, colors.HexColor("#DDE3E0")),
                ("LEFTPADDING", (0, 0), (-1, -1), 8),
                ("RIGHTPADDING", (0, 0), (-1, -1), 8),
                ("TOPPADDING", (0, 0), (-1, -1), 6),
                ("BOTTOMPADDING", (0, 0), (-1, -1), 6),
            ]
        )
    )
    return table


def table_flowable(header: list[str], rows: list[list[str]], styles: dict[str, ParagraphStyle]):
    columns = len(header)
    rows = [(row + [""] * columns)[:columns] for row in rows]
    weights = []
    for index in range(columns):
        values = [header[index]] + [row[index] for row in rows]
        longest = max(len(value) for value in values)
        weights.append(min(max(longest, 8), 48))
    total = sum(weights)
    widths = [max(46.0, weight / total * CONTENT_W) for weight in weights]
    scale = CONTENT_W / sum(widths)
    widths = [width * scale for width in widths]

    data = [[Paragraph(inline(cell, 7.4), styles["TableHead"]) for cell in header]]
    for row in rows:
        data.append([Paragraph(inline(cell, 7.4), styles["TableCell"]) for cell in row])

    table = Table(data, colWidths=widths, repeatRows=1)
    table.setStyle(
        TableStyle(
            [
                ("BACKGROUND", (0, 0), (-1, 0), TABLE_HEAD),
                ("GRID", (0, 0), (-1, -1), 0.4, LINE),
                ("VALIGN", (0, 0), (-1, -1), "TOP"),
                ("LEFTPADDING", (0, 0), (-1, -1), 4),
                ("RIGHTPADDING", (0, 0), (-1, -1), 4),
                ("TOPPADDING", (0, 0), (-1, -1), 3.5),
                ("BOTTOMPADDING", (0, 0), (-1, -1), 3.5),
                ("ROWBACKGROUNDS", (0, 1), (-1, -1), [colors.white, TABLE_ALT]),
            ]
        )
    )
    return table


def markdown_to_flowables(
    markdown: str,
    styles: dict[str, ParagraphStyle],
    *,
    skip_first_h1: bool = True,
) -> list:
    flowables: list = []
    lines = markdown.splitlines()
    index = 0
    skipped_h1 = False

    while index < len(lines):
        raw = lines[index]
        stripped = raw.strip()

        if not stripped:
            index += 1
            continue

        if stripped.startswith("```"):
            lang = stripped[3:].strip().lower()
            index += 1
            buffer: list[str] = []
            while index < len(lines) and not lines[index].strip().startswith("```"):
                buffer.append(lines[index].rstrip())
                index += 1
            index += 1
            flowables.append(code_flowable("\n".join(buffer), styles, lang))
            flowables.append(Spacer(1, 8))
            continue

        if stripped in ("---", "***", "___"):
            flowables.append(HRFlowable(width="100%", thickness=0.6, color=LINE,
                                        spaceBefore=4, spaceAfter=8))
            index += 1
            continue

        heading = re.match(r"^(#{1,6})\s+(.*)$", stripped)
        if heading:
            level = len(heading.group(1))
            text = heading.group(2).strip()
            if level == 1 and skip_first_h1 and not skipped_h1:
                skipped_h1 = True
                index += 1
                continue
            style_name = {1: "H1", 2: "H2", 3: "H3"}.get(level, "H4")
            flowables.append(Paragraph(inline(text), styles[style_name]))
            if level == 1:
                flowables.append(
                    HRFlowable(width="100%", thickness=1.1, color=GREEN_LIGHT,
                               spaceBefore=2, spaceAfter=12)
                )
            index += 1
            continue

        if stripped.startswith("|") and index + 1 < len(lines) and is_table_separator(lines[index + 1]):
            header = split_row(stripped)
            index += 2
            rows: list[list[str]] = []
            while index < len(lines) and lines[index].strip().startswith("|"):
                rows.append(split_row(lines[index]))
                index += 1
            flowables.append(table_flowable(header, rows, styles))
            flowables.append(Spacer(1, 9))
            continue

        bullet = BULLET_RE.match(raw)
        number = NUMBER_RE.match(raw)
        if bullet or number:
            match = bullet or number
            indent = len(match.group(1))
            marker = "•" if bullet else f"{number.group(2)}."
            text = (match.group(2) if bullet else number.group(3)).strip()
            if bullet and text.startswith("[ ] "):
                marker, text = "□", text[4:]
            elif bullet and text.lower().startswith("[x] "):
                marker, text = "■", text[4:]
            index += 1
            extra: list[str] = []
            while index < len(lines):
                following = lines[index]
                if not following.strip():
                    break
                if (
                    BULLET_RE.match(following)
                    or NUMBER_RE.match(following)
                    or following.strip().startswith("#")
                    or following.strip().startswith("```")
                    or following.strip().startswith("|")
                    or following.strip().startswith(">")
                    or following.strip() in ("---", "***", "___")
                ):
                    break
                extra.append(following.strip())
                index += 1
            if extra:
                text = f"{text} {' '.join(extra)}"
            style = ParagraphStyle(
                f"Bullet{indent}",
                parent=styles["Bullet"],
                leftIndent=14 + min(indent, 12) * 1.5,
                bulletIndent=4 + min(indent, 12) * 1.5,
                bulletFontName="SegoeUI",
            )
            # Mantiene unida la lista para no dejar un ítem huérfano al
            # inicio de la página siguiente.
            if index < len(lines) and (
                BULLET_RE.match(lines[index]) or NUMBER_RE.match(lines[index])
            ):
                style.keepWithNext = True
            flowables.append(Paragraph(inline(text), style, bulletText=marker))
            continue

        if stripped.startswith(">"):
            quote_lines: list[str] = []
            while index < len(lines) and lines[index].strip().startswith(">"):
                quote_lines.append(lines[index].strip()[1:].strip())
                index += 1
            flowables.append(Paragraph(inline(" ".join(quote_lines)), styles["Quote"]))
            continue

        segments = [(stripped, raw.endswith("  "))]
        index += 1
        while index < len(lines):
            candidate = lines[index]
            candidate_stripped = candidate.strip()
            if (
                not candidate_stripped
                or candidate_stripped.startswith("#")
                or candidate_stripped.startswith("```")
                or candidate_stripped.startswith("|")
                or candidate_stripped.startswith(">")
                or BULLET_RE.match(candidate)
                or NUMBER_RE.match(candidate)
                or candidate_stripped in ("---", "***", "___")
            ):
                break
            segments.append((candidate_stripped, candidate.endswith("  ")))
            index += 1
        joined = ""
        for position, (segment, hard_break) in enumerate(segments):
            joined += segment
            if position < len(segments) - 1:
                joined += "§BR§" if hard_break else " "
        flowables.append(
            Paragraph(inline(joined).replace("§BR§", "<br/>"), styles["Body"])
        )

    return flowables


RESUMEN = """
## Problema

Las farmacias, clínicas y almacenes que manejan insumos perecederos necesitan que el inventario rote por fecha de caducidad (FEFO, *First Expired, First Out*). Cuando los lotes próximos a vencer se mezclan con inventario vigente se producen retiros tardíos, mermas no documentadas y pérdida de trazabilidad sobre quién recibió, retiró o reportó cada producto.

## Solución

FarmaStock es una aplicación Android nativa con backend REST propio que:

- clasifica los lotes con semáforo FEFO: rojo si ya venció, ámbar si vence en 30 días o menos, verde si vence después;
- registra la recepción con fecha de caducidad, foto del empaque y coordenadas GPS;
- permite el retiro preventivo con confirmación y conserva el historial local;
- documenta mermas con foto y nota de voz, y las somete a revisión del gerente;
- administra personal con dos roles: `admin` y `operador`;
- registra el token FCM al iniciar sesión, lo elimina al cerrar sesión y abre la pantalla correspondiente al tocar una notificación.

## Alcance implementado

| Área | Implementación |
| --- | --- |
| Requerimientos | 19 historias en formato «Como… quiero… para…», criterios de aceptación, MoSCoW y matriz rol × funcionalidad. |
| Procesos | P-01 inventario FEFO, P-02 merma y revisión, P-03 personal y roles. |
| Pantallas Must | Login, Registro, Contacto, Dashboard FEFO, Recepción de lote, Reporte de merma, Revisión de merma y Administración de personal. |
| Arquitectura | Clean Architecture por feature, MVVM, Compose Material 3, Navigation Compose, Hilt, Room y Retrofit 3 con kotlinx.serialization. |
| Seguridad | HTTPS, JWT HS256, contraseñas con scrypt y salt, autorización por rol en el servidor. |
| FCM | Registro token + baja, canal `fefo_alerts`, historial Room `app_notifications`, leído/no leído, data-only, deep links, eventos de lote/merma. |
| Hardware | Cámara, GPS y micrófono detrás de interfaces de dominio, con permisos en runtime y liberación de recursos. |

## Verificación

| Comprobación | Resultado |
| --- | --- |
| Compilación debug | `assembleDebug` exitosa; APK generado. |
| Pruebas unitarias Android | 24 de 24. |
| Pruebas de integración de la API | 11 de 11. |
| Android Lint + build | Correcto. |
| API + FCM | Render Live; eventos verificados hasta Firebase con token inválido; falta token FCM real. |
| Dispositivo físico o emulador | `adb` no disponible en el entorno de construcción. |

## Configuración externa pendiente

- **Recepción FCM real:** falta probar token FCM real registrado por Android; `google-services.json`, cuenta de servicio, `FIREBASE_SERVICE_ACCOUNT_PATH`, `POST_NOTIFICATIONS` son necesarios. Push no bloquea proceso.
- **HTTPS público:** API HTTPS Render Free activa; `render.free` no persistente. Custom/dominio permanente + `render.yaml` + disco/object storage + backups + secretos producción pendientes.
- **Evidencia durable:** foto de lote base64 compartida en `photoUri`, pero no object storage; audio + evidencia merma local. Carga durable object storage + URLs queda fuera del MVP.
"""

ANEXO = """
## Comandos ejecutados

| Comando | Resultado |
| --- | --- |
| `./gradlew assembleDebug` | BUILD SUCCESSFUL; APK generado. |
| `./gradlew testDebugUnitTest` | 24 pruebas, 0 fallos. |
| `npm test` en `mock-api/` | 11 pruebas, 0 fallos. |
| `./gradlew lintDebug` | 0 errores, 46 advertencias. |

## Cobertura de pruebas Android

| Suite | Qué valida |
| --- | --- |
| `AudioRepositoryImplTest` | Grabación, cancelación y liberación del micrófono. |
| `CameraRepositoryImplTest` | Creación de URI temporal y borrado de fotos. |
| `LocationRepositoryImplTest` | Lectura de ubicación y liberación de recursos. |
| `ReceiveBatchUseCaseTest` | Validaciones de lote y fecha FEFO. |
| `SubmitShrinkageReportUseCaseTest` | Reglas del reporte de merma. |
| `CreateStaffMemberUseCaseTest` | Validación y creación de personal. |
| `FefoDashboardViewModelTest` | Semáforo, filtros y estados de la pantalla. |
| `BatchReceptionViewModelTest` | Estado del formulario de recepción. |

## Cobertura de pruebas de la API

| Prueba | Qué valida |
| --- | --- |
| Health y login | Roles `admin` y `operador`. |
| Lotes | Token obligatorio y orden FEFO. |
| Recepción y retiro | Idempotencia de las operaciones. |
| Mermas | Solo `admin` aprueba; el operador ve sus reportes. |
| Hash y JWT | Contraseñas con scrypt y rechazo de JWT alterado. |
| Contacto y dispositivos | Persistencia y alias `/contact`. |
| Registro y `/users/me` | Alta de operador y perfil autenticado. |
| Personal y roles | El gerente crea personal; no hay autoescalado. |
| Expiración y push | JWT expirado y omisión del push sin cuenta de servicio. |

## Limitaciones del entorno

No se ejecutaron pruebas instrumentadas ni una demostración en dispositivo porque `adb` no está disponible. El APK compila y las pruebas JVM/API pasan. Se verificó en Render imagen `data:image`, `PATCH`, eventos FCM y logs; **falta recepción con token FCM real + dos dispositivos Android**. Render Free no garantiza persistencia.
"""

CHAPTERS = [
    ("Resumen ejecutivo", RESUMEN),
    ("Ingeniería de requerimientos", (DOCS / "01_INGENIERIA_DE_REQUERIMIENTOS.md").read_text(encoding="utf-8")),
    ("Wireframes y navegación", (DOCS / "02_WIREFRAMES_Y_NAVEGACION.md").read_text(encoding="utf-8")),
    ("Arquitectura, seguridad y contratos", (DOCS / "03_ARQUITECTURA_Y_CONTRATOS.md").read_text(encoding="utf-8")),
    ("Guía de implementación del backend", (DOCS / "04_GUIA_DE_IMPLEMENTACION_BACKEND.md").read_text(encoding="utf-8")),
    ("Seguimiento, rúbrica y evidencias", (DOCS / "05_SEGUIMIENTO_Y_EVIDENCIAS.md").read_text(encoding="utf-8")),
    ("Cambios implementados y funcionamiento", (DOCS / "06_CAMBIOS_Y_FUNCIONAMIENTO.md").read_text(encoding="utf-8")),
    ("Anexo A — Evidencias de verificación", ANEXO),
]


class Unit4Doc(BaseDocTemplate):
    def __init__(self, filename: str, **kwargs):
        super().__init__(filename, **kwargs)
        frame = Frame(
            LM, BM, CONTENT_W, PAGE_H - TM - BM,
            id="body", leftPadding=0, rightPadding=0, topPadding=0, bottomPadding=0,
        )
        self.addPageTemplates([PageTemplate(id="main", frames=[frame], onPage=self._decorate)])

    def handle_documentBegin(self):
        # Las claves del TOC deben ser estables entre pasadas de multiBuild.
        self._toc_key = 0
        super().handle_documentBegin()

    def _decorate(self, canvas, doc):
        canvas.saveState()
        canvas.setTitle("FarmaStock — Reporte de proyecto Unidad 4")
        canvas.setAuthor("Matrícula 253457")
        canvas.setSubject("MVP Android con API REST, FCM y hardware")
        if doc.page == 1:
            canvas.setFillColor(GREEN_DARK)
            canvas.rect(0, PAGE_H - 175, PAGE_W, 175, fill=1, stroke=0)
            canvas.setFillColor(GREEN_LIGHT)
            canvas.rect(0, PAGE_H - 182, PAGE_W, 7, fill=1, stroke=0)
            canvas.setFillColor(colors.white)
            canvas.setFont("SegoeUIBold", 38)
            canvas.drawString(LM, PAGE_H - 96, "FarmaStock")
            canvas.setFont("SegoeUI", 12.5)
            canvas.setFillColor(colors.HexColor("#C5E1A5"))
            canvas.drawString(LM, PAGE_H - 124, "Control de caducidades FEFO para farmacias y almacenes")
            canvas.setFont("SegoeUIBold", 9)
            canvas.setFillColor(colors.HexColor("#A5D6A7"))
            canvas.drawString(LM, PAGE_H - 150, "REPORTE DE PROYECTO  ·  UNIDAD 4  ·  MATRÍCULA 253457")
        else:
            canvas.setFont("SegoeUI", 8)
            canvas.setFillColor(MUTED)
            canvas.drawString(LM, PAGE_H - 32, "FarmaStock · Reporte de proyecto Unidad 4")
            canvas.drawRightString(PAGE_W - RM, PAGE_H - 32, "Matrícula 253457")
            canvas.setStrokeColor(LINE)
            canvas.setLineWidth(0.5)
            canvas.line(LM, PAGE_H - 38, PAGE_W - RM, PAGE_H - 38)
            canvas.setFont("SegoeUI", 8)
            canvas.setFillColor(MUTED)
            canvas.drawString(LM, 26, "6 de diciembre de 2026")
            canvas.drawRightString(PAGE_W - RM, 26, f"Página {doc.page}")
        canvas.restoreState()

    def afterFlowable(self, flowable):
        if not isinstance(flowable, Paragraph):
            return
        level = {"H1": 0, "H2": 1, "H3": 2}.get(flowable.style.name)
        if level is None:
            return
        text = flowable.getPlainText()
        self._toc_key = getattr(self, "_toc_key", 0) + 1
        key = f"toc-{self._toc_key}"
        self.canv.bookmarkPage(key)
        self.canv.addOutlineEntry(text[:90], key, level=level, closed=level > 0)
        if level <= 1:
            self.notify("TOCEntry", (level, text, self.page, key))


def cover(styles: dict[str, ParagraphStyle]) -> list:
    details = [
        ["Asignatura", "Desarrollo de aplicaciones móviles · Android nativo"],
        ["Modalidad", "Individual"],
        ["Matrícula", "253457"],
        ["Versión del documento", "2.0"],
        ["Fecha", "6 de diciembre de 2026"],
        ["Repositorio", "github.com/carlosaalbertolazaro/farmastock"],
        ["Rama integrada", "main (merge de feat/farmastock-mvp)"],
    ]
    detail_rows = [
        [Paragraph(label, styles["CoverLabel"]), Paragraph(inline(value), styles["CoverValue"])]
        for label, value in details
    ]
    detail_table = Table(detail_rows, colWidths=[120, CONTENT_W - 120])
    detail_table.setStyle(
        TableStyle(
            [
                ("VALIGN", (0, 0), (-1, -1), "TOP"),
                ("LINEBELOW", (0, 0), (-1, -2), 0.4, colors.HexColor("#E0E6E3")),
                ("TOPPADDING", (0, 0), (-1, -1), 4),
                ("BOTTOMPADDING", (0, 0), (-1, -1), 4),
                ("LEFTPADDING", (0, 0), (-1, -1), 0),
            ]
        )
    )

    note = Table(
        [[Paragraph(
            "Este documento describe el <b>MVP implementado</b>. Las capacidades que dependen de "
            "credenciales externas —push real y HTTPS público— se identifican como "
            "<b>configuración pendiente</b>, no como funcionalidad demostrada.",
            styles["CoverNote"],
        )]],
        colWidths=[CONTENT_W],
    )
    note.setStyle(
        TableStyle(
            [
                ("BACKGROUND", (0, 0), (-1, -1), colors.HexColor("#F1F8E9")),
                ("LINEBEFORE", (0, 0), (0, -1), 3, GREEN_LIGHT),
                ("LEFTPADDING", (0, 0), (-1, -1), 10),
                ("RIGHTPADDING", (0, 0), (-1, -1), 10),
                ("TOPPADDING", (0, 0), (-1, -1), 8),
                ("BOTTOMPADDING", (0, 0), (-1, -1), 8),
            ]
        )
    )

    return [
        Spacer(1, 128),
        Paragraph("DOCUMENTO DE ENTREGA · VERSIÓN 2.0", styles["CoverKicker"]),
        Paragraph("Aplicación móvil MVP para el<br/>control de caducidades FEFO", styles["CoverTitle"]),
        Paragraph(
            "Requerimientos, wireframes, arquitectura, contratos REST, backend, "
            "notificaciones push y evidencias de verificación.",
            styles["CoverSub"],
        ),
        detail_table,
        Spacer(1, 20),
        note,
    ]


def main() -> None:
    register_fonts()
    styles = build_styles()

    doc = Unit4Doc(
        str(OUTPUT),
        pagesize=A4,
        leftMargin=LM,
        rightMargin=RM,
        topMargin=TM,
        bottomMargin=BM,
        title="FarmaStock — Reporte de proyecto Unidad 4",
        author="Matrícula 253457",
    )

    toc = TableOfContents()
    toc.levelStyles = [styles["TOC0"], styles["TOC1"]]
    toc.dotsMinLevel = 0

    story: list = []
    story.extend(cover(styles))
    story.append(PageBreak())
    story.append(Paragraph("Contenido", styles["TOCHeading"]))
    story.append(HRFlowable(width="100%", thickness=1.1, color=GREEN_LIGHT,
                            spaceBefore=2, spaceAfter=14))
    story.append(toc)
    story.append(PageBreak())

    for number, (title, markdown) in enumerate(CHAPTERS, start=1):
        story.append(Paragraph(inline(title), styles["H1"]))
        story.append(HRFlowable(width="100%", thickness=1.1, color=GREEN_LIGHT,
                                spaceBefore=2, spaceAfter=12))
        story.extend(markdown_to_flowables(markdown, styles))
        if number != len(CHAPTERS):
            story.append(PageBreak())

    doc.multiBuild(story)
    print(f"PDF generado: {OUTPUT}")


if __name__ == "__main__":
    main()
