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

Running `build_doc.py` outputs `docs/SmartAlarm_Documentation.docx` (pass a custom path as the first argument, `--memory` to build strictly in RAM, or `--logs` to enable console + `docs/build_doc.log` output).

## Current Section Insertion Behavior
- Each present section `.md` file optionally inserts a page break **before** the section (controlled per-section via `DocSection.pageBreakBefore`, defaulting to `PAGE_BREAK_BEFORE_SECTION` = `True`, so section 1 breaks off the cover page onto Page 1).
- It then inserts `sectionTitle` (`Heading 1`, Arial), renders Markdown pipe-tables (`| ... |`) as bordered Word tables (with clickable store hyperlinks), renders `Tab.`/`Fig.` lines as `Caption`, bookmarks `[N] - ...` reference entries (`ref_N`), and links inline `[N]` / `[N, M]` citations directly to those bookmarks while transferring remaining prose lines using `Normal` (`Times New Roman` 12 pt, `1.15` spacing, justified).
