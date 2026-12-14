## TO-DOs:
- [ ] Add specs & reqs & docs
    - [x] Add original specifications (`specs/original specs.txt`)
    - [x] Decompose specifications into formal specs (`specs/formal specs.md`)
    - [x] Add and decompose project requirements (`reqs/requirements.md`)
    - [x] Decompose specifications into formal specs (`specs/formal specs.md`)
    - [ ] Add and decompose project requirements (`reqs/reqs.md`)
    - [ ] Add formal documentations (`docs`)
        - [x] Add root `.gitignore` excluding generated `.docx`/`.pdf` documentation artifacts
        - [x] Add `python-docx` generator script (`docs/build_doc.py`) and document workflow (`docs/README.md`)
        - [ ] Capture each documentation section in a separate `.md` file inside `docs/`:
            1. Introduction
            2. State of the art
            3. Design and implementation
            4. Usage
            5. Results
            6. References
        - [ ] Extend `docs/build_doc.py` to compile section `.md` files into `docs/SmartAlarm_Documentation.docx` with per-section formatting
- [ ] Define project architecture
    - [ ] Hardware-Software codesign partitioning
        - [ ] Identify hardware architecture and platform constraints (sensors, camera, NPU/GPU acceleration, power/wake-locks)
        - [ ] Define software architecture (background services, local VLM inference pipeline, multi-modal verification)
            - [ ] Add UML diagrams for:
                - [ ] Use cases
                - [ ] Components
                - [ ] Main states
                - [x] Use cases (`reqs/reqs.md`)
                - [x] Components (`reqs/reqs.md`)
                - [x] Main states (`reqs/reqs.md`)
                - [ ] Sequence flows
        - [ ] Merge HW & SW architectures
    - [ ] Create package and module structure
    - [ ] Review package structure
    - [ ] Improve package structure (if needed)
    - [ ] Create interfaces & base contracts
    - [ ] Document architecture
        - [ ] Add diagrams (Mermaid architecture diagrams, state machines, and sequence flows)
        - [ ] Keep architecture up-to-date as both members merge their interfaces
- [ ] Define software & hardware design
    - [ ] Define hardware abstraction layer (Camera, Sensors, Audio, Power/WakeLock)
    - [ ] Define data models, schemas, and persistence contracts
- [ ] Implement code
    - [ ] Initial ramp-up
        - [ ] Define interfaces and contracts
        - [ ] Implement base app logic and lifecycle services
    - [ ] Prepare demo
        - [ ] Implement working prototype (alarm triggering, local VLM verification, and emergency bypass)
    - TBA
- [ ] Implement tests
    - TBA
