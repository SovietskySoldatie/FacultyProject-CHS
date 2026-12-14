"""Generate the formal Word (.docx) documentation for the SmartAlarm CHS project."""

import argparse
from dataclasses import dataclass
import io
import logging
from pathlib import Path
import re
import sys
from typing import BinaryIO

# python-docx high-level API: Document, section orientation, alignment/table enums, and unit helpers
from docx import Document
from docx.enum.section import WD_ORIENT
from docx.enum.table import WD_ALIGN_VERTICAL, WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.shared import Cm, Pt, RGBColor

# Low-level OOXML helpers (used for Word XML settings that python-docx doesn't expose directly,
# such as proofing language <w:lang>, page-number start <w:pgNumType>, hyperlinks, and PAGE fields)
from docx.oxml import OxmlElement, parse_xml
from docx.oxml.ns import nsdecls, qn
from docx.opc.constants import RELATIONSHIP_TYPE as RT

# Anchor default paths to this script's folder (docs/), so running from repo root or docs/ works identically
SCRIPT_DIR = Path(__file__).resolve().parent
DEFAULT_OUTPUT = SCRIPT_DIR / "SmartAlarm_Documentation.docx"
DEFAULT_LOG = SCRIPT_DIR / "build_doc.log"
PROOFING_LANGUAGE = "ro-RO"

# Cover / Title Page metadata (edit placeholders in brackets to match your exact faculty/program)
APP_TITLE = "Smart Alarm Clock"
UNIVERSITY_NAME = "Universitatea Politehnica Timișoara"
FACULTY_NAME = "Facultatea de Automatică și Calculatoare"
PROGRAM_NAME = "CTI-RO"
YEAR_OF_STUDY = "Anul 4"
COURSE_NAME = "Codesign Hardware-Software (CHS)"
TEAM_MEMBERS = [
    "Iordăchescu Vlad-Alexandru",
    "Szatmari Alex-Levente",
]


PAGE_BREAK_BEFORE_SECTION = True  # Easily toggle page break inserted before subsequent sections


@dataclass(frozen=True)
class DocSection:
    """Represents a documentation section mapped to an external Markdown file."""

    sectionTitle: str
    sectionFile: Path
    pageBreakBefore: bool = PAGE_BREAK_BEFORE_SECTION


# Ordered list of documentation chapters; relative paths resolve against SCRIPT_DIR (docs/)
SECTIONS: list[DocSection] = [
    DocSection(sectionTitle="1. Introducere", sectionFile=Path("01_introduction.md")),
    DocSection(sectionTitle="2. State of the art", sectionFile=Path("02_state_of_the_art.md")),
    DocSection(sectionTitle="3. Design și implementare", sectionFile=Path("03_design_and_implementation.md")),
    DocSection(sectionTitle="4. Utilizare", sectionFile=Path("04_usage.md")),
    DocSection(sectionTitle="5. Rezultate și concluzii", sectionFile=Path("05_results.md")),
    DocSection(sectionTitle="Referințe", sectionFile=Path("06_references.md")),
]


def _configure_logger(log_path: Path, enable_logs: bool = False) -> logging.Logger:
    """Create a logger; when enable_logs is False (default), silence all console and file output."""
    logger = logging.getLogger("smartalarm.docs")
    logger.setLevel(logging.INFO)
    logger.handlers.clear()
    logger.propagate = False

    if not enable_logs:
        logger.addHandler(logging.NullHandler())
        return logger

    log_path.parent.mkdir(parents=True, exist_ok=True)
    formatter = logging.Formatter("%(levelname)s: %(message)s")

    console_handler = logging.StreamHandler(sys.stdout)
    console_handler.setFormatter(formatter)
    logger.addHandler(console_handler)

    file_handler = logging.FileHandler(log_path, mode="w", encoding="utf-8")
    file_handler.setFormatter(formatter)
    logger.addHandler(file_handler)

    return logger


def _apply_rpr_font_and_lang(element, font_name: str, lang_code: str = PROOFING_LANGUAGE) -> None:
    """Set <w:rFonts> and <w:lang> on a style or run element's <w:rPr> XML node.

    Setting ascii, hAnsi, and cs prevents Word from falling back to Calibri on Romanian diacritics
    (ș, ț, ă, î, â), and <w:lang> tells Word which spellcheck dictionary to apply.
    """
    rPr = element.get_or_add_rPr()

    rFonts = rPr.find(qn("w:rFonts"))
    if rFonts is None:
        rFonts = OxmlElement("w:rFonts")
        rPr.insert(0, rFonts)
    rFonts.set(qn("w:ascii"), font_name)
    rFonts.set(qn("w:hAnsi"), font_name)
    rFonts.set(qn("w:cs"), font_name)

    lang = rPr.find(qn("w:lang"))
    if lang is None:
        lang = OxmlElement("w:lang")
        rPr.append(lang)
    lang.set(qn("w:val"), lang_code)


def _set_style_font(
    style,
    font_name: str,
    size_pt: float,
    bold: bool = False,
    italic: bool = False,
    color: RGBColor | None = None,
    lang_code: str = PROOFING_LANGUAGE,
) -> None:
    """Apply font family, typography, and proofing language to a python-docx style."""
    font = style.font
    font.name = font_name
    font.size = Pt(size_pt)
    font.bold = bold
    font.italic = italic
    if color is not None:
        font.color.rgb = color

    _apply_rpr_font_and_lang(style.element, font_name, lang_code)


def _add_styled_run(
    paragraph,
    text: str,
    font_name: str,
    size_pt: float,
    bold: bool = False,
    italic: bool = False,
    color: RGBColor = RGBColor(0x00, 0x00, 0x00),
    lang_code: str = PROOFING_LANGUAGE,
):
    """Append a formatted text run to a paragraph with explicit font and proofing language."""
    run = paragraph.add_run(text)
    run.font.name = font_name
    run.font.size = Pt(size_pt)
    run.font.bold = bold
    run.font.italic = italic
    run.font.color.rgb = color
    _apply_rpr_font_and_lang(run._r, font_name, lang_code)
    return run


def _set_page_number_start(section, start: int = 0) -> None:
    """Configure Arabic page numbering starting at `start` on a Word section.

    python-docx represents page layout blocks as `section` objects backed by <w:sectPr> XML.
    Adding <w:pgNumType w:fmt="decimal" w:start="0"/> tells Word to start numbering at 0
    (so the cover page is page 0, and the first content page displays 1).
    """
    sectPr = section._sectPr
    existing = sectPr.find(qn("w:pgNumType"))
    if existing is not None:
        sectPr.remove(existing)
    pg_num_type = parse_xml(f'<w:pgNumType {nsdecls("w")} w:fmt="decimal" w:start="{start}"/>')
    sectPr.append(pg_num_type)


def _add_page_number_field(paragraph) -> None:
    """Insert a dynamic Word PAGE field into a footer/header paragraph.

    In Word XML, dynamic fields (like Page Number or TOC) are built from 5 consecutive runs:
    1) fldChar begin -> 2) instrText (" PAGE ") -> 3) fldChar separate -> 4) placeholder text -> 5) fldChar end.
    Word replaces the placeholder text with the real page number when the document opens.
    """
    run_begin = paragraph.add_run()
    run_begin.font.name = "Times New Roman"
    run_begin.font.size = Pt(11)
    fld_begin = parse_xml(f'<w:fldChar {nsdecls("w")} w:fldCharType="begin"/>')
    run_begin._r.append(fld_begin)

    run_instr = paragraph.add_run()
    run_instr.font.name = "Times New Roman"
    run_instr.font.size = Pt(11)
    instr_text = parse_xml(f'<w:instrText {nsdecls("w")} xml:space="preserve"> PAGE </w:instrText>')
    run_instr._r.append(instr_text)

    run_sep = paragraph.add_run()
    run_sep.font.name = "Times New Roman"
    run_sep.font.size = Pt(11)
    fld_sep = parse_xml(f'<w:fldChar {nsdecls("w")} w:fldCharType="separate"/>')
    run_sep._r.append(fld_sep)

    run_val = paragraph.add_run("1")
    run_val.font.name = "Times New Roman"
    run_val.font.size = Pt(11)

    run_end = paragraph.add_run()
    run_end.font.name = "Times New Roman"
    run_end.font.size = Pt(11)
    fld_end = parse_xml(f'<w:fldChar {nsdecls("w")} w:fldCharType="end"/>')
    run_end._r.append(fld_end)


def configure_general_style(doc: Document) -> None:
    """Configure document-wide typography, spacing, alignment, proofing language, and page numbering.

    Follows the CHS documentation formatting rules:
    - Body text: Times New Roman 12 pt, 1.15 line spacing, justified alignment, ro-RO proofing.
    - Chapter/section headings: sans-serif (Arial).
    - Page layout: Portrait A4 (21.0 x 29.7 cm), 2.5 cm margins.
    - Page numbering: Arabic numerals bottom-center, different first page, starting at 0.
    """
    # doc.styles holds named Word styles (editing "Normal" affects all default body paragraphs)
    normal = doc.styles["Normal"]
    _set_style_font(normal, font_name="Times New Roman", size_pt=12, color=RGBColor(0x00, 0x00, 0x00))
    normal.paragraph_format.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    normal.paragraph_format.line_spacing = 1.15  # Float value = line-spacing multiplier (1.15x)
    normal.paragraph_format.space_before = Pt(0)
    normal.paragraph_format.space_after = Pt(6)

    if "Title" in doc.styles:
        title_style = doc.styles["Title"]
        _set_style_font(title_style, font_name="Arial", size_pt=28, bold=True, color=RGBColor(0x00, 0x00, 0x00))
        title_style.paragraph_format.alignment = WD_ALIGN_PARAGRAPH.CENTER
        title_style.paragraph_format.space_after = Pt(8)

    # Headings use sans-serif Arial; keep_with_next prevents orphan headings at the bottom of a page
    heading_specs = [
        ("Heading 1", 15, Pt(14), Pt(6)),
        ("Heading 2", 13, Pt(10), Pt(4)),
        ("Heading 3", 12, Pt(8), Pt(2)),
    ]
    for style_name, size_pt, before, after in heading_specs:
        if style_name in doc.styles:
            h_style = doc.styles[style_name]
            _set_style_font(h_style, font_name="Arial", size_pt=size_pt, bold=True, color=RGBColor(0x00, 0x00, 0x00))
            h_style.paragraph_format.alignment = WD_ALIGN_PARAGRAPH.LEFT
            h_style.paragraph_format.space_before = before
            h_style.paragraph_format.space_after = after
            h_style.paragraph_format.keep_with_next = True

    if "Caption" in doc.styles:
        caption_style = doc.styles["Caption"]
        _set_style_font(caption_style, font_name="Times New Roman", size_pt=10, italic=True, color=RGBColor(0x33, 0x33, 0x33))
        caption_style.paragraph_format.alignment = WD_ALIGN_PARAGRAPH.CENTER
        caption_style.paragraph_format.space_before = Pt(3)
        caption_style.paragraph_format.space_after = Pt(8)

    # All pages use Portrait A4 (21.0 x 29.7 cm) with 2.5 cm margins
    for section in doc.sections:
        section.orientation = WD_ORIENT.PORTRAIT
        section.page_width = Cm(21.0)
        section.page_height = Cm(29.7)
        section.top_margin = Cm(2.5)
        section.bottom_margin = Cm(2.5)
        section.left_margin = Cm(2.5)
        section.right_margin = Cm(2.5)

        # Enables a separate header/footer on page 0 (cover page) so no page number appears on it
        section.different_first_page_header_footer = True
        _set_page_number_start(section, start=0)

        # Unlink headers/footers from any previous section and leave first-page header/footer blank
        section.first_page_header.is_linked_to_previous = False
        section.first_page_footer.is_linked_to_previous = False

        # Every section starts with one empty paragraph in section.footer[0]; reuse it for the PAGE field
        footer = section.footer
        footer.is_linked_to_previous = False
        p = footer.paragraphs[0] if footer.paragraphs else footer.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        p.paragraph_format.space_before = Pt(0)
        p.paragraph_format.space_after = Pt(0)
        _add_page_number_field(p)


def resolve_section_path(section: DocSection) -> Path:
    """Resolve sectionFile relative to the script directory if it is not absolute."""
    return section.sectionFile if section.sectionFile.is_absolute() else SCRIPT_DIR / section.sectionFile


def insert_title_page(doc: Document) -> None:
    """Insert the cover/title page (Page 0) followed by a page break to Page 1."""
    # Main Title: larger Arial, horizontally centered, positioned slightly above vertical center on A4
    title_p = doc.add_paragraph(style="Title")
    title_p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    title_p.paragraph_format.space_before = Pt(240)
    title_p.paragraph_format.space_after = Pt(0)
    _add_styled_run(title_p, APP_TITLE, font_name="Arial", size_pt=28, bold=True)

    # Academic institution/program block positioned right above the student names
    meta_p = doc.add_paragraph()
    meta_p.alignment = WD_ALIGN_PARAGRAPH.RIGHT
    meta_p.paragraph_format.line_spacing = 1.15
    meta_p.paragraph_format.space_before = Pt(170)
    meta_p.paragraph_format.space_after = Pt(10)
    _add_styled_run(meta_p, f"{UNIVERSITY_NAME}\n", font_name="Times New Roman", size_pt=12, bold=True)
    _add_styled_run(meta_p, f"{FACULTY_NAME}\n", font_name="Times New Roman", size_pt=12)
    _add_styled_run(meta_p, f"{PROGRAM_NAME} — {YEAR_OF_STUDY}\n", font_name="Times New Roman", size_pt=12)
    _add_styled_run(meta_p, f"{COURSE_NAME}", font_name="Times New Roman", size_pt=12)

    # Team members block directly beneath the academic details (Surname First-Middle format)
    authors_p = doc.add_paragraph()
    authors_p.alignment = WD_ALIGN_PARAGRAPH.RIGHT
    authors_p.paragraph_format.line_spacing = 1.15
    authors_p.paragraph_format.space_before = Pt(0)
    authors_p.paragraph_format.space_after = Pt(0)
    _add_styled_run(authors_p, "Membrii echipei:\n", font_name="Times New Roman", size_pt=12, bold=True)
    _add_styled_run(authors_p, "\n".join(TEAM_MEMBERS), font_name="Times New Roman", size_pt=12)


_MD_LINK_RE = re.compile(r"\[([^\]]+)\]\((https?://[^)]+)\)")
_TABLE_SEP_RE = re.compile(r"^\|?(?:\s*:?-+:?\s*\|)+\s*:?-+:?\s*\|?$")


def _add_hyperlink(paragraph, label: str, url: str, font_name: str = "Times New Roman", size_pt: float = 11) -> None:
    """Insert a clickable Word hyperlink run styled in classic blue underline."""
    r_id = paragraph.part.relate_to(url, RT.HYPERLINK, is_external=True)
    hyperlink = OxmlElement("w:hyperlink")
    hyperlink.set(qn("r:id"), r_id)

    new_run = OxmlElement("w:r")
    rPr = OxmlElement("w:rPr")
    rFonts = OxmlElement("w:rFonts")
    rFonts.set(qn("w:ascii"), font_name)
    rFonts.set(qn("w:hAnsi"), font_name)
    rFonts.set(qn("w:cs"), font_name)
    rPr.append(rFonts)

    color = OxmlElement("w:color")
    color.set(qn("w:val"), "0563C1")
    rPr.append(color)

    underline = OxmlElement("w:u")
    underline.set(qn("w:val"), "single")
    rPr.append(underline)

    sz = OxmlElement("w:sz")
    sz.set(qn("w:val"), str(int(size_pt * 2)))
    szCs = OxmlElement("w:szCs")
    szCs.set(qn("w:val"), str(int(size_pt * 2)))
    rPr.append(sz)
    rPr.append(szCs)

    new_run.append(rPr)
    text_el = OxmlElement("w:t")
    text_el.text = label
    new_run.append(text_el)
    hyperlink.append(new_run)
    paragraph._p.append(hyperlink)


def _split_md_table_row(line: str) -> list[str]:
    """Split a Markdown pipe-table row into trimmed cell strings."""
    stripped = line.strip()
    if stripped.startswith("|"):
        stripped = stripped[1:]
    if stripped.endswith("|"):
        stripped = stripped[:-1]
    return [cell.strip() for cell in stripped.split("|")]


def _insert_markdown_table(doc: Document, table_lines: list[str]) -> None:
    """Render a Markdown pipe-table as a bordered Word table matching the CHS style."""
    if len(table_lines) < 2:
        return
    headers = _split_md_table_row(table_lines[0])
    # Skip the | :--- | :---: | separator line when present
    data_start = 2 if _TABLE_SEP_RE.match(table_lines[1].strip()) else 1
    rows_data = [_split_md_table_row(line) for line in table_lines[data_start:]]
    num_cols = len(headers)

    table = doc.add_table(rows=1 + len(rows_data), cols=num_cols)
    table.style = "Table Grid"
    table.alignment = WD_TABLE_ALIGNMENT.CENTER

    # First column (feature names) is wider; remaining app columns share the rest of the 16 cm printable width
    first_col_width = Cm(6.0)
    other_col_width = Cm(10.0 / max(1, num_cols - 1))

    all_rows = [headers] + rows_data
    for r_idx, row_values in enumerate(all_rows):
        is_header = r_idx == 0
        row_cells = table.rows[r_idx].cells
        # Repeat header row automatically if table spans a page break
        if is_header:
            trPr = table.rows[r_idx]._tr.get_or_add_trPr()
            trPr.append(OxmlElement("w:tblHeader"))

        for c_idx in range(num_cols):
            cell = row_cells[c_idx]
            cell.width = first_col_width if c_idx == 0 else other_col_width
            cell.vertical_alignment = WD_ALIGN_VERTICAL.CENTER

            p = cell.paragraphs[0]
            p.alignment = WD_ALIGN_PARAGRAPH.LEFT if (c_idx == 0 and not is_header) else WD_ALIGN_PARAGRAPH.CENTER
            p.paragraph_format.space_before = Pt(2)
            p.paragraph_format.space_after = Pt(2)
            p.paragraph_format.line_spacing = 1.0

            val = row_values[c_idx] if c_idx < len(row_values) else ""
            match = _MD_LINK_RE.fullmatch(val)
            if match:
                _add_hyperlink(p, label=match.group(1), url=match.group(2), size_pt=11)
            else:
                _add_styled_run(
                    p,
                    val,
                    font_name="Times New Roman",
                    size_pt=11,
                    bold=is_header,
                )


def insert_section(doc: Document, section: DocSection) -> None:
    """Insert a DocSection into the document.

    Behavior:
    - Inserts a page break BEFORE the section when `section.pageBreakBefore` is True.
    - Adds `section.sectionTitle` as a chapter heading (`Heading 1`, sans-serif Arial).
    - Parses Markdown pipe-tables (`| ... |`) into bordered Word tables and renders `Tab.`/`Fig.`
      captions with the `Caption` style; remaining prose lines are transferred verbatim using
      the document's `Normal` style (one paragraph per line, preserving newlines).
    """
    if section.pageBreakBefore:
        doc.add_page_break()

    # Chapter/section subtitle using the configured sans-serif Heading 1 style
    doc.add_paragraph(section.sectionTitle, style="Heading 1")

    lines = section.sectionFile.read_text(encoding="utf-8").splitlines()
    idx = 0
    while idx < len(lines):
        line = lines[idx]
        stripped = line.strip()

        # Detect Markdown pipe-table blocks (header row + separator row)
        if stripped.startswith("|") and idx + 1 < len(lines) and _TABLE_SEP_RE.match(lines[idx + 1].strip()):
            table_lines = [line, lines[idx + 1]]
            idx += 2
            while idx < len(lines) and lines[idx].strip().startswith("|"):
                table_lines.append(lines[idx])
                idx += 1
            _insert_markdown_table(doc, table_lines)
            continue

        # Render Tab. / Fig. captions using the Caption style
        if stripped.startswith("Tab. ") or stripped.startswith("Fig. "):
            cap_p = doc.add_paragraph(stripped, style="Caption")
            cap_p.paragraph_format.keep_with_next = stripped.startswith("Tab. ")
            idx += 1
            continue

        doc.add_paragraph(line, style="Normal")
        idx += 1


def build_document(
    output: Path | BinaryIO = DEFAULT_OUTPUT,
    sections: list[DocSection] | None = None,
    log_path: Path = DEFAULT_LOG,
    enable_logs: bool = False,
) -> Path | BinaryIO:
    """Create a styled Word document and write it to a file Path or an in-memory BinaryIO stream."""
    logger = _configure_logger(log_path, enable_logs=enable_logs)

    # Document() initializes a blank .docx in memory using python-docx's built-in default template
    doc = Document()
    configure_general_style(doc)
    insert_title_page(doc)

    active_sections = SECTIONS if sections is None else sections
    for section in active_sections:
        resolved_file = resolve_section_path(section)
        if not resolved_file.is_file():
            logger.warning(
                "Missing section file for '%s': %s - skipping.",
                section.sectionTitle,
                resolved_file,
            )
            continue
        insert_section(
            doc,
            DocSection(
                sectionTitle=section.sectionTitle,
                sectionFile=resolved_file,
                pageBreakBefore=section.pageBreakBefore,
            ),
        )

    if isinstance(output, Path):
        output.parent.mkdir(parents=True, exist_ok=True)
        doc.save(str(output))
        logger.info("Generated document: %s", output)
    else:
        # python-docx can write the entire .docx ZIP archive directly into a BinaryIO stream (e.g. io.BytesIO)
        doc.save(output)
        if output.seekable():
            output.seek(0)
        size_bytes = output.getbuffer().nbytes if isinstance(output, io.BytesIO) else -1
        logger.info("Generated document in memory (%d bytes).", size_bytes)

    return output


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="Generate the SmartAlarm Word documentation.")
    parser.add_argument(
        "output",
        nargs="?",
        type=Path,
        default=DEFAULT_OUTPUT,
        help="Output .docx path (ignored when --memory is set).",
    )
    parser.add_argument(
        "--memory",
        action="store_true",
        help="Build the .docx strictly in RAM (io.BytesIO) without writing a .docx file to disk.",
    )
    parser.add_argument(
        "--logs",
        action=argparse.BooleanOptionalAction,
        default=False,
        help="Enable console and file logging (docs/build_doc.log). Disabled by default.",
    )
    args = parser.parse_args()
    build_document(io.BytesIO() if args.memory else args.output, enable_logs=args.logs)
