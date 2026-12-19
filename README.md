# विदेश (BIDESH) — नेपाली नागरिकका लागि पूर्ण अफलाइन भिसा, खर्च र ठगी जाँच प्लेटफर्म

**विदेश (BIDESH)** नेपाली नागरिकहरूका लागि **१००% अफलाइन-प्रथम (Offline-First)** र **डिजिटल हस्ताक्षर (Ed25519) प्रमाणित** भिसा मार्गदर्शन, कानुनी खर्च लेखापरीक्षण, SOP/GS स्टुडियो र कागजात ठगी (Red Flag) जाँच अनुप्रयोग हो।

> **गैर-सरकारी घोषणा (Non-Affiliation Disclaimer):** विदेश (BIDESH) एक स्वतन्त्र नागरिक सचेतना र मार्गदर्शन प्लेटफर्म हो। यो नेपाल सरकार वा कुनै विदेशी दूतावाससँग आबद्ध छैन। सबै आधिकारिक प्रक्रिया र शुल्कहरू सम्बन्धित सरकारी पोर्टलहरूमा मात्र रुजु गर्नुहोस्।

## Real Device Screenshots (`v1.0.1` on Android 15)

| गृह र अफलाइन ३डी ग्लोब (Home & 3D Globe) | देश र भिसा निर्देशिका (195 Countries) | खर्च र एजेन्ट अडिट (Cost Auditor & SOP) |
| :---: | :---: | :---: |
| ![Home & 3D Globe](docs/screenshots/home_globe.jpg) | ![195 Countries Explorer](docs/screenshots/country_explorer.jpg) | ![Cost Auditor & SOP Studio](docs/screenshots/cost_auditor.jpg) |

## Download Latest Verified APK
- **Release `v1.0.1`:** [`dist/Bidesh-v1.0.1.apk`](dist/Bidesh-v1.0.1.apk) (or download from [GitHub Releases](https://github.com/scratchmess-hue/bidesh-nepal/releases/tag/v1.0.1))

## Monorepo Layout
- `apps/android/` — Native Android App (Kotlin, Jetpack Compose Material3, AGSL Shaders, SQLite FTS4, Ed25519, Android `PdfDocument`, `BiometricPrompt`, Nepali TTS `ne-NP`)
- `tools/content-pack-builder/` — Python CLI with Pydantic v2 validation, Official `.gov` Domain Allowlist Gate, Zero-Guess Gate, Ed25519 Signer & SQLite Packager
- `data/schema/` — Strict JSON Schemas with mandatory provenance fields
- `data/seed/` — Verified 195 UN-recognized countries, 30+ MoFA Nepali diplomatic missions & concurrent accreditation, Nepal statutory authorities, Tier-1 corridor rules
- `data/geo/` — Simplified offline Natural Earth 110m GeoJSON for the 3D Flight Globe
- `packages/forensic_rules/` — Shared deterministic test vectors for MRZ, QR spoofing, PDF metadata, and FEA 2064 checks
