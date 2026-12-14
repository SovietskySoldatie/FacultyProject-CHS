"""Generate the formal Word (.docx) documentation for the SmartAlarm CHS project."""

from dataclasses import dataclass
import logging
from pathlib import Path
import sys

# python-docx high-level API: Document, alignment enum, and measurement/color helpers
from docx import Document
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.shared import Cm, Pt, RGBColor

# Low-level OOXML helpers (used for Word XML settings that python-docx doesn't expose directly,
# such as proofing language <w:lang>, page-number start <w:pgNumType>, and PAGE fields)
from docx.oxml import OxmlElement, parse_xml
from docx.oxml.ns import nsdecls, qn

# Anchor default paths to this script's folder (docs/), so running from repo root or docs/ works identically
SCRIPT_DIR = Path(__file__).resolve().parent
DEFAULT_OUTPUT = SCRIPT_DIR / "SmartAlarm_Documentation.docx"
DEFAULT_LOG = SCRIPT_DIR / "build_doc.log"
PROOFING_LANGUAGE = "ro-RO"


@dataclass(frozen=True)
class DocSection:
    """Represents a documentation section mapped to an external Markdown file."""

    sectionTitle: str
    sectionFile: Path


# Ordered list of documentation chapters; relative paths resolve against SCRIPT_DIR (docs/)
SECTIONS: list[DocSection] = [
    DocSection(sectionTitle="1. Introduction", sectionFile=Path("01_introduction.md")),
    DocSection(sectionTitle="2. State of the art", sectionFile=Path("02_state_of_the_art.md")),
    DocSection(sectionTitle="3. Design and implementation", sectionFile=Path("03_design_and_implementation.md")),
    DocSection(sectionTitle="4. Usage", sectionFile=Path("04_usage.md")),
    DocSection(sectionTitle="5. Results", sectionFile=Path("05_results.md")),
    DocSection(sectionTitle="References", sectionFile=Path("06_references.md")),
]


def _configure_logger(log_path: Path) -> logging.Logger:
    """Create a logger that writes warnings/info to both console and log_path."""
    log_path.parent.mkdir(parents=True, exist_ok=True)
    logger = logging.getLogger("smartalarm.docs")
    logger.setLevel(logging.INFO)
    logger.handlers.clear()
    logger.propagate = False

    formatter = logging.Formatter("%(levelname)s: %(message)s")

    console_handler = logging.StreamHandler(sys.stdout)
    console_handler.setFormatter(formatter)
    logger.addHandler(console_handler)

    file_handler = logging.FileHandler(log_path, mode="w", encoding="utf-8")
    file_handler.setFormatter(formatter)
    logger.addHandler(file_handler)

    return logger


def _set_style_language(style, lang_code: str = PROOFING_LANGUAGE) -> None:
    """Set Word proofing language (<w:lang w:val="..."/>) on a Word style.

    python-docx does not have a built-in property for spellcheck language, so we edit
    the style's underlying <w:rPr> (Run Properties) XML element directly.
    """
    rPr = style.element.get_or_add_rPr()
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
    # High-level python-docx font settings (stored in word/styles.xml)
    font = style.font
    font.name = font_name
    font.size = Pt(size_pt)
    font.bold = bold
    font.italic = italic
    if color is not None:
        font.color.rgb = color

    # Word uses separate font slots in <w:rFonts> (ascii, hAnsi for diacritics, cs for complex script).
    # Setting all three prevents Word from falling back to Calibri on characters like ș, ț, ă, î, â.
    rPr = style.element.get_or_add_rPr()
    rFonts = rPr.find(qn("w:rFonts"))
    if rFonts is None:
        rFonts = OxmlElement("w:rFonts")
        rPr.insert(0, rFonts)
    rFonts.set(qn("w:ascii"), font_name)
    rFonts.set(qn("w:hAnsi"), font_name)
    rFonts.set(qn("w:cs"), font_name)

    _set_style_language(style, lang_code)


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
        _set_style_font(title_style, font_name="Arial", size_pt=20, bold=True, color=RGBColor(0x00, 0x00, 0x00))
        title_style.paragraph_format.alignment = WD_ALIGN_PARAGRAPH.CENTER
        title_style.paragraph_format.space_after = Pt(12)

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

    # A new Document() starts with one default section in doc.sections (A4 size + standard 2.5 cm margins)
    for section in doc.sections:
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
    """Insert the cover/title page (app title, teammate names, and page break to Page 1).

    Intentionally left unimplemented for now.
    """
    pass


def insert_section(doc: Document, section: DocSection) -> None:
    """Insert a DocSection into the document.

    Intentionally left unimplemented for now.
    """
    pass


def build_document(
    output_path: Path = DEFAULT_OUTPUT,
    sections: list[DocSection] | None = None,
    log_path: Path = DEFAULT_LOG,
) -> Path:
    """Create a styled Word document and insert available sections."""
    logger = _configure_logger(log_path)
    output_path.parent.mkdir(parents=True, exist_ok=True)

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
        insert_section(doc, DocSection(sectionTitle=section.sectionTitle, sectionFile=resolved_file))

    doc.save(str(output_path))
    logger.info("Generated document: %s", output_path)
    return output_path


if __name__ == "__main__":
    target = Path(sys.argv[1]) if len(sys.argv) > 1 else DEFAULT_OUTPUT
    build_document(target)
