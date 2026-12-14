"""Generate an empty Word (.docx) documentation file for SmartAlarm."""

from pathlib import Path
import sys
from docx import Document

DEFAULT_OUTPUT = Path(__file__).resolve().parent / "SmartAlarm_Documentation.docx"


def create_empty_document(output_path: Path = DEFAULT_OUTPUT) -> Path:
    """Create and save an empty .docx file at output_path."""
    output_path.parent.mkdir(parents=True, exist_ok=True)
    doc = Document()
    doc.save(str(output_path))
    return output_path


if __name__ == "__main__":
    target = Path(sys.argv[1]) if len(sys.argv) > 1 else DEFAULT_OUTPUT
    created = create_empty_document(target)
    print(f"Created empty document: {created}")
