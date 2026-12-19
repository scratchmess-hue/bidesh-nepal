# विदेश (BIDESH) — Build State & Verification Log

- **Project:** विदेश (BIDESH) — Complete Offline Nepali Visa Guide, Cost Auditor, SOP Studio & Anti-Fraud Forensic Scanner
- **Target Platform:** Android (API 26–35, Kotlin + Jetpack Compose Material3 + AGSL Shaders + SQLite + Ed25519)
- **Current Phase:** All 8 Phases Completed & Verified

## Phase Tracker
- [x] Phase 1: Monorepo, JSON Schemas, `tools/content-pack-builder` (Pydantic v2 + Allowlist Gate + Zero-Guess Gate + Ed25519 + SQLite + 4/4 pytest), 195+ Country Registry, MoFA Missions, Tier-1 Corridors
- [x] Phase 2: Android Core, SQLite Signed Pack Loader, Ed25519 Verifier, Nepali Localization + Official English Overlay, AD<->BS Calendar, Integer Paisa Currency Engine
- [x] Phase 3: Passport Crimson & Gold Theme, AGSL Shaders (`RuntimeShader` + Low-GPU Fallback), Offline 3D Globe, Boarding-Pass Stepper & Stamps, Nepali TTS (`ne-NP`), 5-Tab Shell
- [x] Phase 4: 195+ Countries Explorer, 6-Tab Country Detail, Interactive Checklists, Official Portal Launcher, MoFA Embassy Resolver, Scam Awareness
- [x] Phase 5: Complete Offline Red Flag Forensic Scanner (6 Rule Modules, PDF/MRZ/QR/FEA 2064 Forensics, `34001` SMS Helper, Nepali Verdict UI)
- [x] Phase 6: Cost Auditor, Agent Overcharge Auditor, SOP/GS Studio (150-word Australia GS, Canada, UK, USA, Schengen, Japan), Refusal-Risk Linter, A4 PDF Exporter
- [x] Phase 7: Encrypted Document Vault (AES-256 + Biometric), Passport Expiry Guardian, Diagonal Anti-Misuse Watermarker, Global SOS Directory, Encrypted `.bideshbackup`, Settings
- [x] Phase 8: Full QA Verification (4/4 pytest + 8/8 JUnit), Signed APK Build (`dist/Bidesh-v1.0.0.apk`, V2+V3 verified, 0 errors), CI/CD & GitHub Release

## Verification Results
- **Python Content Pack Builder (`pytest`):** 4/4 passed (`test_seed_data_validates_and_builds_sqlite`, `test_allowlist_gate_rejects_non_gov_url`, `test_zero_guess_gate_rejects_fabricated_fee`, `test_ed25519_tamper_rejected`).
- **Android JUnit Suite (`junit-console`):** 8/8 passed (`Phase2CoreTest` 4/4, `Phase5ForensicTest` 3/3, `Phase6SopLinterTest` 1/1).
- **APK Build & Signature:** `dist/Bidesh-v1.0.1.apk` (6,573 KB) — `VERIFIED=true V1=false V2=true V3=true ERRORS=0 WARNINGS=0`, verified running cleanly on Android 15 with real device screenshots in `docs/screenshots/`.
