# AEXTube — Android TV IPTV Player (v1.0.0)

**AEXTube** is a standalone, **100% client-only, API-free** Android TV IPTV Player APK designed specifically for **Android TV, Google TV, and low-RAM legacy Android Set-Top Boxes (STBs)** such as HG680P and B860H. Part of the **AEX Ecosystem**, it shares the dark-slate glass visual language, Ubuntu typography, and engineering discipline of **AEXDeck**.

---

## Project Snapshot

| Attribute | Specification |
| :--- | :--- |
| **Product Type** | Standalone Android TV IPTV Player APK (Client-Only, Sideload-ready) |
| **External API Dependency** | **Zero** (No Xtream Codes, no Stalker/Ministra, no backend server, no cloud accounts) |
| **Target Devices** | Android TV, Google TV, and legacy Android Box / STB (10-foot UI, D-Pad + pointer/air-mouse ready) |
| **UI & Design System** | Native Kotlin + Jetpack Compose for TV (`tv-material`), AEXDeck dark-slate glass styling, Ubuntu & Ubuntu Mono fonts |
| **Media Engine** | AndroidX Media3 `1.9.0` (ExoPlayer) + Jellyfin Media3 FFmpeg Audio Decoder `1.9.0+1` + Smart HLS anti-micro-buffer parser |
| **Local Persistence** | Room `2.8.4` (SQLite) + Jetpack DataStore `1.2.1` + WorkManager `2.10.5` |
| **Playlist & EPG Sources** | **Hybrid Playlist Hub** (`iptv-org` FTA + custom `catalog.json`), **Companion LAN QR Upload** (NanoHTTPD + ZXing), **USB/Local Storage** (SAF + legacy fallback), and **Direct URL** |
| **Advanced Stream Support** | `#EXTINF`, `#EXTGRP`, `#EXTVLCOPT`, `#KODIPROP`, pipe-delimited URL headers, ClearKey & Widevine DRM, Online Dead-Channel Health Scanner |
| **SDK & ABI Targets** | `minSdk 23` (Android 6.0) / `targetSdk 35` / `compileSdk 36`; `armeabi-v7a` (~6.1 MB), `arm64-v8a` (~6.2 MB), `universal` (~11 MB) |

---

## Highlights (v1.0.0)

- **Zero-Blocker Remote UX**: 1-press `OK` Channel Drawer (auto-previews groups on focus), `DPAD_UP/DOWN` fast zapping (`220ms` debounce), `DPAD_LEFT` 1-press Quick Recall, `DPAD_RIGHT` icon-first OSD dock, and `0–9` numeric direct zapping.
- **Hybrid Playlist Hub (Copot-Pasang)**: Browse curated & live-synced public FTA playlists (`iptv-org` Featured / Countries / Categories) or add custom `catalog.json` repos. Nothing is pre-installed — channels only enter SQLite when you click **Install**, and can be removed in 1 click.
- **Anti-Micro-Buffer Live Engine**: Custom `SmartHlsPlaylistParserFactory` (normalizes inflated Wowza `#EXT-X-TARGETDURATION` headers), time-prioritized buffers, conservative ABR (`0.70f`), `WAKE_MODE_NETWORK`, fast-fail on permanent HTTP errors (`401/403/404/410/451`), and automatic 2-second dead-channel auto-skip.
- **Online Dead-Channel Scanner**: Probes channels concurrently (`5` workers), auto-hides unreachable streams, and supports re-checking hidden channels anytime.
- **Everyday STB Features**: 3-hour EPG Grid Guide + Now/Next banner, Sleep Timer (15–120m with 60s extend warning), Parental Control 4-digit PIN (salted SHA-256), Auto-Boot on STB startup, Auto-Resume last channel, and automatic Indonesian/Malay subtitle track preference.

---

## Building & Signing Locally

```bash
# Run unit tests & Lint
./gradlew testDebugUnitTest lintDebug

# Build Debug APK
./gradlew assembleDebug

# Build R8-minified Release APKs (armeabi-v7a, arm64-v8a, universal)
./gradlew assembleRelease
```

To sign release builds with your own keystore, copy [keystore.properties.example](./keystore.properties.example) to `keystore.properties` (git-ignored) and fill in your keystore path and passwords.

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
| **03 Specs** | [Media Player Engine](./docs/03-specs/media-player-engine.md) | Media3 pipeline, FFmpeg fallback, Smart HLS parser, DRM, buffer profiles, and reconnect |
| **03 Specs** | [LAN Companion Upload](./docs/03-specs/lan-companion-upload.md) | Embedded HTTP server, QR pairing flow, security boundaries, and USB import |
| **03 Specs** | [TV UX & D-Pad Keymap](./docs/03-specs/tv-ux-and-dpad-keymap.md) | 10-foot UI rules, AEXDeck styling, screen inventory, remote keymap, and STB features |
| **03 Specs** | [Playlist Hub Catalog Schema](./docs/PLAYLIST_HUB_SCHEMA.md) | Static `catalog.json` schema for hosting custom Playlist Hub repositories |
| **04 Engineering** | [Build & Release](./docs/04-engineering/build-and-release.md) | Gradle setup, ABI splits, FFmpeg native build, signing, TV manifest, sideload release |
| **04 Engineering** | [Testing & STB QA](./docs/04-engineering/testing-and-stb-qa.md) | Automated tests, real-device STB QA matrix, stream test vectors, RAM checks |
| **05 Roadmap** | [Milestones & Risks](./docs/05-roadmap/milestones.md) | Phased delivery roadmap (M0–M4 completed), risk register, and resolved decision tracker |
