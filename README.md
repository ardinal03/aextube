<div align="center">

<p align="center">
  <img src="docs/assets/readme-banner.png" alt="AEXTube — Zero-Bloat, API-Free IPTV Player for Android TV & 1GB STBs" width="100%" />
</p>

**Zero-Bloat, API-Free IPTV Player — a standalone, 100% client-only Android TV APK engineered for Android TV, Google TV, and 1 GB RAM legacy STBs (HG680P, B860H).**

[![Obtainium](https://img.shields.io/badge/Get%20it%20on-Obtainium-8B5CF6?logo=android&logoColor=white)](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/ardinal03/aextube)
[![Android TV](https://img.shields.io/badge/Android%20TV-6.0%2B%20(API%2023%2B)-3DDC84?logo=android&logoColor=black)](https://developer.android.com/tv)
[![Kotlin](https://img.shields.io/badge/Kotlin%20%2B-Compose%20for%20TV-7F52FF?logo=kotlin&logoColor=white)](https://developer.android.com/training/tv/playback/compose)
[![Engine](https://img.shields.io/badge/Engine-Media3%201.9%20%2B%20FFmpeg-38BDF8)](docs/03-specs/media-player-engine.md)
[![Privacy](https://img.shields.io/badge/Architecture-Client--Only%20%C2%B7%20Zero%20API-10B981)](SECURITY.md)
[![CI](https://github.com/ardinal03/aextube/actions/workflows/ci.yml/badge.svg)](https://github.com/ardinal03/aextube/actions/workflows/ci.yml)
[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-F59E0B.svg)](LICENSE)

</div>

---

**AEXTube** (*by AEX*) is built specifically for living-room TVs and resource-constrained Android Set-Top Boxes where bloated IPTV apps stutter, crash, or nag for subscriptions. Part of the **AEX Ecosystem** alongside [AEXDeck](https://github.com/ardinal03/aexdeck), [AEXFan](https://github.com/ardinal03/aexfan), and [Gekka](https://github.com/ardinal03/gekka), it combines native **Jetpack Compose for TV**, **Media3 + Jellyfin FFmpeg Audio**, a **Smart HLS anti-micro-buffer parser**, **Companion LAN QR Upload**, and a **Hybrid Playlist Hub** into a lean **~6 MB** APK — with **zero ads, zero accounts, zero telemetry, and zero external IPTV panel APIs**.

> **Content Disclaimer:** AEXTube is strictly a media player. It ships with **zero pre-installed channels** and does not host, provide, or endorse any copyrighted streams. Users supply their own legal M3U/M3U8 playlists, XMLTV EPG guides, or opt-in public Free-To-Air (FTA) sources.

---

## ⚡ Why AEXTube?

| Capability | AEXTube | TiviMate (Free / Pro) | Kodi + IPTV Simple | Televizo / OTT Navigator |
| :--- | :--- | :--- | :--- | :--- |
| **APK Size & 1 GB STB RAM** | **~6.1 MB (`armeabi-v7a`)** · Tuned for HG680P / B860H | ~25–35 MB | ~70–100+ MB (heavy startup) | ~25–40 MB |
| **Playlist Input on TV** | **LAN QR Upload from Phone**, USB Flashdisk, Hybrid Hub, Direct URL | Manual TV typing / companion | Manual path / add-on config | Manual TV typing / sync |
| **Anti-Micro-Buffer & Health** | **Smart HLS Wowza fix**, 2s dead-channel auto-skip, **Online Health Scanner** | Standard ExoPlayer | FFmpeg (heavy) | Standard ExoPlayer |
| **License, Ads & Privacy** | **GPL-3.0 Open Source · 100% Free · Zero Ads · Zero Accounts** | Closed source · Freemium paywall | GPL Open Source | Closed source · Ads / Paywall |

---

## ✨ Highlights

### 🎮 Zero-Blocker 10-Foot Remote UX
Designed for effortless couch control using any standard TV D-Pad remote, STB IR remote, or air-mouse — no nested menus blocking live video.

<details>
  <summary><strong>View TV Remote &amp; D-Pad Keymap</strong> (OK, Up/Down, Left/Right, 0–9, Back)</summary>
  <br />

| Key | Action |
| :--- | :--- |
| `OK` / `DPAD_CENTER` | Open **Channel Drawer** (auto-previews groups on focus — zero extra click) |
| `DPAD_UP` / `DPAD_DOWN` | Instant fast channel zapping (`220ms` debounce) |
| `DPAD_LEFT` | 1-press **Quick Recall** (toggle back to previous channel) |
| `DPAD_RIGHT` | Open compact icon-first **OSD Quick Dock** (EPG, Search, Hub, Scanner, Settings) |
| `0` – `9` | Numeric direct channel number zapping |
| `BACK` | Dismiss overlay or double-press back guard to exit |

</details>

### 📡 Hybrid Playlist Hub (*Copot-Pasang*)
- Browse curated &amp; live-synced public FTA playlists (`iptv-org` Featured, Countries, Categories) or plug in your own static `catalog.json` repository (see [`docs/PLAYLIST_HUB_SCHEMA.md`](docs/PLAYLIST_HUB_SCHEMA.md)).
- Nothing is pre-installed by default — channels only enter local Room SQLite when you click **Install**, and can be cleanly removed in **1 click**.

### 📱 Companion LAN QR Upload &amp; USB Import
- Hate typing long `.m3u8` or `.xml.gz` URLs with a TV remote? Open **LAN Upload** on your TV, scan the QR code with your phone browser over local Wi-Fi, and upload `.m3u/.m3u8`, `.xml/.xml.gz`, or paste URLs directly into AEXTube.
- Includes Storage Access Framework (SAF) + legacy AOSP STB **USB Flashdisk fallback** (`API <= 32`) and direct HTTP/HTTPS URL import with WorkManager background auto-refresh.

### 🎬 Anti-Micro-Buffer Media3 + FFmpeg Engine
- **Media3 `1.9.0` (ExoPlayer) + Jellyfin FFmpeg Audio Decoder `1.9.0+1`**: Hardware video decode paired with broad software audio codec coverage (AC3, EAC3, DTS, AAC, MP2/MP3).
- **Smart HLS Parser**: Custom `SmartHlsPlaylistParserFactory` normalizes inflated Wowza `#EXT-X-TARGETDURATION` headers that cause periodic micro-buffering on regional FTA broadcasts.
- **Resilient Live Streaming**: Time-prioritized buffers, conservative ABR (`0.70f`), `WAKE_MODE_NETWORK`, fast-fail on permanent HTTP errors (`401/403/404/410/451`), and automatic **2-second dead-channel auto-skip**.
- **Full M3U &amp; DRM Grammar**: Supports `#EXTINF`, `#EXTGRP`, `#EXTVLCOPT`, `#KODIPROP`, pipe-delimited URL headers (`|User-Agent=...&Referer=...`), and **ClearKey / Widevine DRM**.

### 🩺 Online Dead-Channel Scanner &amp; Everyday STB Tools
- **Dead-Channel Health Scanner**: Concurrent 5-worker cancellable OkHttp prober that detects dead/unreachable streams, auto-hides them from your list, and lets you re-check hidden channels anytime.
- **3-Hour XMLTV EPG Grid**: Zero-allocation streaming XMLTV parser (`.xml` &amp; `.xml.gz`) with Now/Next banner and 3-hour program guide.
- **Living-Room Essentials**: Sleep Timer (`15–120m` with 60s extend prompt), Parental Control 4-digit PIN (salted `SHA-256`), opt-in **Auto-Boot** on STB power-on, **Auto-Resume** last watched channel, and automatic Indonesian/Malay subtitle track preference.

---

## 📺 Target Hardware &amp; ABI Matrix

| Tier | Devices | Recommended APK | Approx. Size |
| :--- | :--- | :--- | :---: |
| **Tier 1 (Legacy STB)** | **HG680P, ZTE B860H**, 1 GB RAM AOSP Android 6–10 STBs | `aextube-v1.0.0-armeabi-v7a.apk` | `~6.1 MB` |
| **Tier 2 (Modern TV)** | **Android TV, Google TV**, Chromecast, Mi Box, NVIDIA Shield (64-bit) | `aextube-v1.0.0-arm64-v8a.apk` | `~6.2 MB` |
| **Universal** | Any Android 6.0+ (`API 23+`) TV, STB, or tablet (unsure of ABI) | `aextube-v1.0.0-universal.apk` | `~11 MB` |

---

## 📦 Installation

### Option A — Signed APK (GitHub Releases)
1. Download the matching APK (`armeabi-v7a`, `arm64-v8a`, or `universal`) and `SHA256SUMS.txt` from [GitHub Releases](https://github.com/ardinal03/aextube/releases/latest).
2. Verify integrity:
   ```bash
   sha256sum -c SHA256SUMS.txt
   ```
3. Install via USB flashdisk / TV file manager, or sideload over ADB:
   ```bash
   adb install -r aextube-v1.0.0-armeabi-v7a.apk
   ```

### Option B — Automatic Updates via Obtainium
Tap the **Obtainium** badge above or add `https://github.com/ardinal03/aextube` in **Obtainium** to track signed GitHub Releases automatically.

---

## 🔒 Privacy &amp; Permissions Guarantee

| Permission | Usage | Optional? |
| :--- | :--- | :---: |
| `INTERNET` / `ACCESS_NETWORK_STATE` / `ACCESS_WIFI_STATE` | Stream playback, playlist/EPG fetch, and local LAN QR upload server | Required |
| `WAKE_LOCK` | Keep TV/STB awake (`WAKE_MODE_NETWORK`) during live playback | Required |
| `RECEIVE_BOOT_COMPLETED` / `SYSTEM_ALERT_WINDOW` | Optional Auto-Boot on STB startup (`BootReceiver` disabled until opted in) | Optional |
| `READ_EXTERNAL_STORAGE` (`maxSdkVersion=32`) | Legacy AOSP STB USB flashdisk playlist/EPG import fallback | Optional |

- **Zero Telemetry, Zero Cloud Accounts, Zero Ads** — no analytics or tracking SDKs.
- **Hardened LAN Server** — binds only to local private LAN (`RFC1918`), enforces a per-session QR bearer token, caps upload payloads (`64 KB` JSON / `50 MB` M3U &amp; EPG), and cleans up temporary files automatically.
- **GZIP-Bomb Protected EPG Parser** — `BoundedInputStream` enforces a `50 MB` decoded ceiling on `.xml.gz` feeds.

See [SECURITY.md](SECURITY.md) for the full privacy &amp; threat model.

---

## 🏗️ Architecture

```mermaid
flowchart LR
    subgraph Sources["Ingestion (Zero External API)"]
        HUB["Hybrid Playlist Hub\n(iptv-org / catalog.json)"]
        LAN["LAN QR Upload\n(NanoHTTPD + ZXing)"]
        USB["USB / SAF / Direct URL"]
    end

    subgraph Data["Local Persistence & Streaming Parsers"]
        PARS["Streaming M3U & XMLTV Parsers\n(Zero-Alloc · 50 MB Guard)"]
        ROOM["Room SQLite + DataStore\n+ WorkManager Auto-Refresh"]
        SCAN["Dead-Channel Health Scanner\n(5-Worker OkHttp Pool)"]
    end

    subgraph Playback["10-Foot TV UI & Media Engine"]
        UI["Jetpack Compose for TV\n(Drawer · EPG Grid · OSD · Search)"]
        ENG["Media3 1.9 + Jellyfin FFmpeg\n(Smart HLS · ClearKey/Widevine)"]
    end

    HUB --> PARS
    LAN --> PARS
    USB --> PARS
    PARS --> ROOM
    ROOM <--> SCAN
    ROOM --> UI
    UI <--> ENG
```

```text
├── app/src/main/java/com/aextube/tv/
│   ├── app/          # Application (RGB_565 low-RAM Coil), MainActivity, BootReceiver, Hilt DI, WorkManager
│   ├── data/         # Room SQLite DAOs, DataStore, M3U/XMLTV parsers, NanoHTTPD LAN server, Health Scanner
│   ├── player/       # Media3 ExoPlayer factory, FFmpeg audio, SmartHlsPlaylistParserFactory, DRM & reconnect
│   └── ui/           # Compose for TV 10-foot UI (Player, Channel Drawer, EPG Grid, Search, Hub, Settings)
├── fastlane/         # Bilingual (en-US / id) F-Droid / IzzyOnDroid / store metadata
├── .github/          # CI, Multi-ABI Release APK workflow, Dependabot, Issue & PR templates
└── docs/             # Product PRD, Architecture ADRs, Parser/Engine/UX specs & Playlist Hub schema
```

---

## 🛠️ Local Development &amp; Verification

**Requirements:** JDK 21, Android SDK (`compileSdk 36`, `minSdk 23`, `targetSdk 35`), Gradle Wrapper (`./gradlew`).

```bash
# Run unit tests & Android Lint
./gradlew testDebugUnitTest lintDebug --no-daemon

# Build Debug APK
./gradlew assembleDebug --no-daemon

# Build R8-minified Multi-ABI Release APKs (armeabi-v7a, arm64-v8a, universal)
./gradlew assembleRelease --no-daemon
```

To sign release builds locally, copy [`keystore.properties.example`](keystore.properties.example) to `keystore.properties` (git-ignored) and fill in your keystore credentials. See [CONTRIBUTING.md](CONTRIBUTING.md) and [`docs/04-engineering/build-and-release.md`](docs/04-engineering/build-and-release.md) for CI signing secrets and release details.

---

## 🩺 Troubleshooting

- **Channel plays audio with a black screen (or vice versa):** Verify you installed the APK matching your STB ABI (`armeabi-v7a` for 32-bit HG680P/B860H, `arm64-v8a` for 64-bit Android TV) so native FFmpeg audio codecs load cleanly.
- **Phone cannot reach LAN QR Upload URL:** Confirm your phone and TV/STB are on the same local Wi-Fi/LAN subnet with AP/client isolation disabled on your router.
- **Dead channels cluttering public playlists:** Open the OSD dock (`DPAD_RIGHT`) and run the **Dead-Channel Scanner** to auto-hide unreachable streams without deleting the playlist.
- **Filing a bug report:** Use our structured [Bug Report template](.github/ISSUE_TEMPLATE/bug_report.yml) with your TV/STB model, Android version, APK ABI, and stream format.

---

## 📚 Documentation

See also [CHANGELOG.md](CHANGELOG.md), [SECURITY.md](SECURITY.md), and [CONTRIBUTING.md](CONTRIBUTING.md).

| Section | Document | Purpose |
| :--- | :--- | :--- |
| **01 Product** | [Product Requirements Document (PRD)](docs/01-product/prd.md) | Vision, personas, scope boundaries, functional &amp; non-functional requirements |
| **01 Product** | [User Flows](docs/01-product/user-flows.md) | End-to-end Android TV remote journeys (onboarding, zapping, EPG, channel management) |
| **02 Architecture** | [System Architecture](docs/02-architecture/system-architecture.md) | Layered architecture, single-module package layout, and 1 GB RAM STB constraints |
| **02 Architecture** | [Data &amp; Storage](docs/02-architecture/data-and-storage.md) | Room ER schema, indices, and DataStore preferences |
| **02 Architecture** | [ADR Index](docs/02-architecture/adr/README.md) | Architecture Decision Records ([ADR-0001](docs/02-architecture/adr/0001-tech-stack-compose-tv-media3.md), [ADR-0002](docs/02-architecture/adr/0002-api-free-ingestion-and-lan-qr-upload.md)) |
| **03 Specs** | [M3U &amp; EPG Parser](docs/03-specs/m3u-and-epg-parser.md) | Tag grammar (`#EXTINF`, `#EXTVLCOPT`, `#KODIPROP`), DRM keys, XMLTV streaming |
| **03 Specs** | [Media Player Engine](docs/03-specs/media-player-engine.md) | Media3 pipeline, FFmpeg fallback, Smart HLS parser, DRM, buffer profiles, reconnect |
| **03 Specs** | [LAN Companion Upload](docs/03-specs/lan-companion-upload.md) | Embedded HTTP server, QR pairing flow, security boundaries, USB import |
| **03 Specs** | [TV UX &amp; D-Pad Keymap](docs/03-specs/tv-ux-and-dpad-keymap.md) | 10-foot UI rules, AEXDeck styling, screen inventory, remote keymap, STB features |
| **03 Specs** | [Playlist Hub Catalog Schema](docs/PLAYLIST_HUB_SCHEMA.md) | Static `catalog.json` schema for hosting custom Playlist Hub repositories |
| **04 Engineering** | [Build &amp; Release](docs/04-engineering/build-and-release.md) | Gradle setup, ABI splits, FFmpeg native build, signing, TV manifest, sideload release |
| **04 Engineering** | [Testing &amp; STB QA](docs/04-engineering/testing-and-stb-qa.md) | Automated tests, real-device STB QA matrix, stream test vectors, RAM checks |
| **05 Roadmap** | [Milestones &amp; Risks](docs/05-roadmap/milestones.md) | Phased delivery roadmap (M0–M4 completed), risk register, and resolved decisions |

---

## 📄 License

This project is licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see the [LICENSE](LICENSE) file for details.
