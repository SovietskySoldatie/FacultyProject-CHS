# FacultyProject-CHS
HSC (ro. CHS) project - Year 4, Sem 1

This is a faculty project for the Hardware-Software Codesign (en. HSC, ro. CHS) course at Politehnica University of Timișoara.
This project is designed and intended to be completed by two students, those being the owners of this repo (SovietskySoldatie & Levy4545).

Chosen project theme: Smart Alarm Clock, disabled by scanning custom configured items

## Documentation Generation

Formal project documentation is maintained as modular Markdown sources inside `docs/` and compiled into a formatted Word document (`.docx`) on demand. Generated `.docx` and `.pdf` outputs are excluded via `.gitignore` and must not be committed.

1. **Source structure (`docs/`)**: Each chapter/section is stored as a separate `.md` file (Introduction, State of the art, Design and implementation, Usage, Results, References).
2. **Build tool & requirement**: `docs/build_doc.py` requires `python-docx>=1.2.0` to assemble the sections into `docs/SmartAlarm_Documentation.docx` with per-section formatting.
3. **Generate locally**:
   ```powershell
   pip install "python-docx>=1.2.0"
   python docs/build_doc.py
   ```
