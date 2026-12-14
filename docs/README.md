# Documentation (`docs/`)

This folder holds the modular Markdown sources and Python generator script for the formal CHS project documentation.

## Policy
- **Generated binaries are not committed**: `.docx` and `.pdf` files are ignored by the root `.gitignore`. Always regenerate locally instead of committing Word or PDF outputs.
- **Modular sections**: Each chapter/section is authored in its own `.md` file:
  1. Introduction
  2. State of the art
  3. Design and implementation
  4. Usage
  5. Results
  6. References

## Requirements
- Python 3.x
- `python-docx>=1.2.0`

## How to Generate
```powershell
pip install "python-docx>=1.2.0"
python docs/build_doc.py
```

Running `build_doc.py` outputs `docs/SmartAlarm_Documentation.docx` (or pass a custom output path as the first CLI argument).
