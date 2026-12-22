# AEXTube — Technical Documentation

**AEXTube** is a standalone, API-free Android TV IPTV Player APK designed specifically for **Android TV, Google TV, and Android Set-Top Boxes (STBs)**. It is engineered for remote/D-Pad-first navigation, low-RAM legacy hardware compatibility, and completely local, client-only playlist and EPG management.

---

## Project Snapshot

| Attribute | Specification |
| :--- | :--- |
| **Product Type** | Standalone Android TV IPTV Player APK (Client-Only) |
| **External API Dependency** | **Zero** (No Xtream Codes, no Stalker/Ministra, no backend server, no cloud accounts) |
| **Target Devices** | Android TV, Google TV, and Android Box / STB (10-foot UI, D-Pad/Remote-first; no mobile/tablet UI) |
| **UI & App Stack** | Native Kotlin + Jetpack Compose for TV (`tv-material`, `tv-foundation`) |
| **Media Engine** | AndroidX Media3 (ExoPlayer) + Media3 FFmpeg Audio Decoder Extension |
| **Local Persistence** | Room (SQLite) + Jetpack DataStore (Preferences) |
| **Playlist & EPG Sources** | M3U/M3U8 & XMLTV (`.xml` / `.xml.gz`) via Direct URL, Local/USB Storage, or Companion LAN QR Upload |
| **Advanced Stream Support** | `#EXTVLCOPT`, `#KODIPROP`, pipe-delimited URL headers, ClearKey & Widevine DRM |
| **Distribution** | Sideload / Self-distributed APK (GitHub Releases / direct APK) |
| **SDK & ABI Targets** | `minSdk 23` (Android 6.0) / `targetSdk 35`; `armeabi-v7a` + `arm64-v8a` |

---

## Documentation Map

| Section | Document | Purpose |
| :--- | :--- | :--- |
| **01 Product** | [Product Requirements Document (PRD)](./docs/01-product/prd.md) | Vision, personas, scope boundaries, functional & non-functional requirements |
| **01 Product** | [User Flows](./docs/01-product/user-flows.md) | End-to-end Android TV remote journeys (onboarding, zapping, EPG, channel management) |
| **02 Architecture** | [System Architecture](./docs/02-architecture/system-architecture.md) | Layered architecture, single-module package layout, and low-RAM STB constraints |
| **02 Architecture** | [Data & Storage](./docs/02-architecture/data-and-storage.md) | Room ER schema, indices, and DataStore preferences |
| **02 Architecture** | [ADR Index](./docs/02-architecture/adr/README.md) | Architecture Decision Record process, index, and template |
| **02 Architecture** | [ADR-0001: Compose TV & Media3](./docs/02-architecture/adr/0001-tech-stack-compose-tv-media3.md) | Decision rationale for Kotlin, Compose for TV, and Media3 + FFmpeg |
| **02 Architecture** | [ADR-0002: API-Free Ingestion & LAN QR](./docs/02-architecture/adr/0002-api-free-ingestion-and-lan-qr-upload.md) | Decision rationale for zero-API ingestion and embedded LAN upload server |
| **03 Specs** | [M3U & EPG Parser](./docs/03-specs/m3u-and-epg-parser.md) | Tag grammar (`#EXTINF`, `#EXTVLCOPT`, `#KODIPROP`), DRM keys, XMLTV streaming |
| **03 Specs** | [Media Player Engine](./docs/03-specs/media-player-engine.md) | Media3 pipeline, FFmpeg fallback, DRM, buffer profiles, and auto-reconnect |
| **03 Specs** | [LAN Companion Upload](./docs/03-specs/lan-companion-upload.md) | Embedded HTTP server, QR pairing flow, security boundaries, and USB import |
| **03 Specs** | [TV UX & D-Pad Keymap](./docs/03-specs/tv-ux-and-dpad-keymap.md) | 10-foot UI rules, screen inventory, remote keymap, and STB power-user features |
| **04 Engineering** | [Build & Release](./docs/04-engineering/build-and-release.md) | Gradle setup, ABI splits, FFmpeg native build, TV manifest, sideload release |
| **04 Engineering** | [Testing & STB QA](./docs/04-engineering/testing-and-stb-qa.md) | Automated tests, real-device STB QA matrix, stream test vectors, RAM checks |
| **05 Roadmap** | [Milestones & Risks](./docs/05-roadmap/milestones.md) | Phased delivery roadmap (M0–M4), risk register, and consolidated `[TBD]` tracker |

---

## Documentation Conventions

- **`[TBD]` Markers**: Any implementation detail, library version pin, or threshold requiring final confirmation during implementation is explicitly tagged with `[TBD]` and tracked in [Milestones & Risks](./docs/05-roadmap/milestones.md#consolidated-tbd-decision-tracker).
- **Architecture Decision Records (ADRs)**: Major technical choices are immutable records under [docs/02-architecture/adr/](./docs/02-architecture/adr/README.md). New architectural changes should be added as a new numbered ADR rather than overwriting historical decisions.
- **Strict API-Free Boundary**: No feature or specification in this repository may introduce a dependency on a proprietary backend, cloud relay, or third-party IPTV panel API (e.g., Xtream Codes, Stalker/Ministra).
