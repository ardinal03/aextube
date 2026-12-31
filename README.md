<div align="center">

<p align="center">
  <img src="site/assets/readme-banner.png" alt="AEXTube - Client-Only IPTV Player for Android TV and 1 GB RAM STBs" width="100%" />
</p>

**A 6 MB IPTV player built for Android TV and 1 GB RAM living-room STBs. Load playlists by scanning a QR code from your phone, skip dead streams automatically, and just watch TV.**

[![Website](https://img.shields.io/badge/Showcase-v1.0.0-4F8CFF?style=flat)](https://ardinal03.github.io/aextube/)
[![Obtainium](https://img.shields.io/badge/Android-Obtainium-8B5CF6?style=flat)](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/ardinal03/aextube)
[![Platform](https://img.shields.io/badge/Platform-Android%20TV%206.0%2B%20(API%2023%2B)-3DDC84?style=flat)](https://developer.android.com/tv)
[![Stack](https://img.shields.io/badge/Stack-Kotlin%20%C2%B7%20Compose%20TV%20%C2%B7%20Media3%201.9-38BDF8?style=flat)](docs/03-specs/media-player-engine.md)
[![CI](https://github.com/ardinal03/aextube/actions/workflows/ci.yml/badge.svg)](https://github.com/ardinal03/aextube/actions/workflows/ci.yml)
[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-F59E0B?style=flat)](LICENSE)

</div>

---

Living-room set-top boxes with 1 GB of RAM choke fast on 35 MB IPTV apps loaded with ads and paywalls. **AEXTube** keeps everything local inside Room SQLite in a ~6 MB APK: **Jetpack Compose for TV**, **Media3 1.9.0 + Jellyfin FFmpeg Audio**, a **Smart HLS parser** for finicky Wowza streams, **LAN QR Upload** from your phone browser, and an opt-in **Hybrid Playlist Hub**. Zero accounts, zero ads, zero tracking, zero external IPTV backend APIs.

> Interactive showcase, Remote D-Pad Explorer & STB ABI Picker: [https://ardinal03.github.io/aextube/](https://ardinal03.github.io/aextube/)
>
> **Content Disclaimer:** AEXTube is strictly a media player. It ships with zero pre-installed channels and does not host, provide, or endorse copyrighted streams. You supply your own legal M3U/M3U8 playlists, XMLTV EPG files, or opt-in public Free-To-Air (FTA) sources.

---

## Why AEXTube?

| Capability | AEXTube | TiviMate (Free / Pro) | Kodi + IPTV Simple | Televizo / OTT Navigator |
| :--- | :--- | :--- | :--- | :--- |
| **APK Size & 1 GB STB RAM** | ~5.6 MB (`armeabi-v7a`), tuned for HG680P / B860H (`RGB_565` Coil, 10% logo cache) | ~25-35 MB | ~70-100+ MB | ~25-40 MB |
| **Playlist Input on TV** | Phone LAN QR Upload, USB flashdisk, Hybrid Hub, Direct URL | Manual TV typing / companion | Manual path / add-on config | Manual TV typing / sync |
| **Playback & Health** | Smart HLS Wowza fix, 2s dead-channel auto-skip, 5-worker Health Scanner | Standard ExoPlayer | FFmpeg (heavy) | Standard ExoPlayer |
| **License & Privacy** | GPL-3.0 Open Source · Free · Zero Ads · Zero Accounts | Closed source · Paywall | GPL Open Source | Closed source · Ads / Paywall |

---

## Highlights

### Couch-First 10-Foot Remote UX
Every everyday action is one button press away on any standard TV D-Pad remote, STB IR remote, or air-mouse.

<details>
  <summary><strong>TV Remote &amp; D-Pad Keymap</strong> (verified against <code>PlayerScreen.kt</code>)</summary>
  <br />

| Key | Action |
| :--- | :--- |
| `OK` / `DPAD_CENTER` / `ENTER` | Open **Channel Drawer** (focus auto-previews groups), or jump immediately when typing digits |
| `DPAD_UP` / `CHANNEL_UP` | Zap to next channel (`220ms` debounce) |
| `DPAD_DOWN` / `CHANNEL_DOWN` | Zap to previous channel (`220ms` debounce) |
| `DPAD_LEFT` / `LAST_CHANNEL` | 1-press **Quick Recall** back to the last watched channel |
| `DPAD_RIGHT` / `MENU` | Open icon-first **OSD Quick Dock** (EPG, Search, Hub, Scanner, Settings) |
| `0` - `9` (or Numpad) | Direct numeric channel jump |
| `GUIDE` | Open 3-hour XMLTV **EPG Grid** |
| `SEARCH` | Open **Channel Search** overlay |
| `INFO` | Toggle **Now/Next Zap Banner** |
| `BACK` | Dismiss overlay, or double-press back guard to exit |

</details>

### Hybrid Playlist Hub
- Browse public Free-To-Air playlists (`iptv-org` Featured, Countries, Categories) or add your own static `catalog.json` repo (see [`docs/PLAYLIST_HUB_SCHEMA.md`](docs/PLAYLIST_HUB_SCHEMA.md)).
- Nothing enters local SQLite until you hit **Install**, and removing a playlist takes one click.

### Companion LAN QR Upload & USB Import
- Nobody enjoys typing `.m3u8` URLs with a TV D-Pad. Open **LAN Upload** on the TV, scan the QR code from your phone on the same Wi-Fi, and push `.m3u/.m3u8` playlists, `.xml/.xml.gz` EPG guides, or pasted URLs directly to the TV.
- Also supports Storage Access Framework (SAF), legacy AOSP STB USB import (`API <= 32`), and WorkManager background playlist refresh.

### Media3 1.9 + Jellyfin FFmpeg Engine
- **Broad Codec Coverage:** AndroidX Media3 `1.9.0` (ExoPlayer) paired with Jellyfin FFmpeg Audio Decoder `1.9.0+1` (AC3, EAC3, DTS, AAC, MP2/MP3) alongside hardware video decode.
- **Smart HLS Parser:** `SmartHlsPlaylistParserFactory` normalizes inflated Wowza `#EXT-X-TARGETDURATION` headers that otherwise cause periodic micro-buffering on regional broadcasts.
- **Resilient Live Playback:** Time-prioritized buffers, conservative ABR (`0.70f`), `WAKE_MODE_NETWORK`, fast-fail on permanent HTTP errors (`401/403/404/410/451`), and 2-second dead-channel auto-skip.
- **Full M3U & DRM Support:** `#EXTINF`, `#EXTGRP`, `#EXTVLCOPT`, `#KODIPROP`, pipe-delimited headers (`|User-Agent=...&Referer=...`), plus ClearKey and Widevine DRM.

### Dead-Channel Scanner & Everyday STB Tools
- **Online Health Scanner:** 5-worker cancellable OkHttp prober that auto-hides dead streams and lets you re-check hidden channels anytime.
- **3-Hour XMLTV EPG Grid:** Zero-allocation streaming UTC parser (`.xml` and `.xml.gz` with a `50 MB` GZIP-bomb cap) powering the Now/Next banner and 3-hour guide.
- **Living-Room Essentials:** Sleep Timer (`15-120m` with 60s extend prompt), Parental Control 4-digit PIN (salted `SHA-256`), opt-in Auto-Boot on STB startup, Auto-Resume last channel, and Indonesian/Malay subtitle preference.

---

## Target Hardware & ABI Matrix

| Tier | Devices | Recommended APK | Approx. Size |
| :--- | :--- | :--- | :---: |
| **Tier 1 (Legacy STB)** | **HG680P, ZTE B860H**, 1 GB RAM AOSP Android 6-10 STBs | `aextube-v1.0.0-armeabi-v7a.apk` | ~5.6 MB |
| **Tier 2 (Modern TV)** | **Android TV, Google TV**, Chromecast, Mi Box, NVIDIA Shield (64-bit) | `aextube-v1.0.0-arm64-v8a.apk` | ~5.7 MB |
| **Universal** | Any Android 6.0+ (`API 23+`) TV, STB, or tablet (unsure of ABI) | `aextube-v1.0.0-universal.apk` | ~11 MB |

---

## Installation

### Option A: Signed APK (GitHub Releases)
1. Download the matching APK (`armeabi-v7a`, `arm64-v8a`, or `universal`) and `SHA256SUMS.txt` from [GitHub Releases](https://github.com/ardinal03/aextube/releases/latest).
2. Verify checksum:
   ```bash
   sha256sum -c SHA256SUMS.txt
   ```
3. Install via USB flashdisk / TV file manager, or sideload over ADB:
   ```bash
   adb install -r aextube-v1.0.0-armeabi-v7a.apk
   ```

### Option B: Automatic Updates via Obtainium
Add `https://github.com/ardinal03/aextube` in **Obtainium** (or use the [one-tap redirect](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/ardinal03/aextube)) to track signed GitHub Releases automatically.

---

## Privacy & Permissions

Every permission below matches `app/src/main/AndroidManifest.xml`:

| Permission | Usage | Optional? |
| :--- | :--- | :---: |
| `INTERNET` / `ACCESS_NETWORK_STATE` / `ACCESS_WIFI_STATE` | Stream playback, playlist/EPG fetch, and local LAN QR upload server | Required |
| `WAKE_LOCK` | Keep TV/STB awake (`WAKE_MODE_NETWORK`) during live playback | Required |
| `RECEIVE_BOOT_COMPLETED` / `SYSTEM_ALERT_WINDOW` | Opt-in Auto-Boot on STB startup (`BootReceiver` stays disabled until enabled in Settings) | Optional |
| `READ_EXTERNAL_STORAGE` (`maxSdkVersion=32`) | Legacy AOSP STB USB flashdisk playlist/EPG import fallback | Optional |

- **No telemetry, no cloud accounts, no ads:** zero analytics or tracking SDKs; `allowBackup="false"`.
- **Hardened LAN Server:** binds only to private LAN (`RFC1918`), requires a per-session QR bearer token, caps payloads (`64 KB` JSON / `50 MB` uploads), and cleans up temp files automatically.
- **GZIP-Bomb Protected EPG Parser:** `BoundedInputStream` enforces a `50 MB` decoded cap on `.xml.gz` feeds.

See [SECURITY.md](SECURITY.md) for the full privacy and threat model.

---

## Architecture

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
├── site/             # Static GitHub Pages showcase (https://ardinal03.github.io/aextube/)
├── fastlane/         # F-Droid / IzzyOnDroid store metadata
├── .github/          # CI, Pages, Multi-ABI Release APK workflows, Dependabot, Issue & PR templates
├── AGENTS.md         # Agent context router, build/test commands & core invariants
└── docs/             # Product PRD, Architecture ADRs, Parser/Engine/UX specs & Playlist Hub schema
```

---

## Local Development & Verification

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

## Troubleshooting

- **Audio plays with a black screen (or vice versa):** Check that you installed the APK matching your STB ABI (`armeabi-v7a` for 32-bit HG680P/B860H, `arm64-v8a` for 64-bit Android TV) so native FFmpeg audio codecs load properly.
- **Phone cannot reach LAN QR Upload URL:** Confirm your phone and TV/STB are on the same local Wi-Fi/LAN subnet with AP client isolation disabled.
- **Dead channels cluttering public playlists:** Open the OSD dock (`DPAD_RIGHT`) and run the **Dead-Channel Scanner** to auto-hide unreachable streams without deleting the playlist.
- **Filing a bug report:** Use the [Bug Report template](.github/ISSUE_TEMPLATE/bug_report.yml) with your TV/STB model, Android version, APK ABI, and stream format.

---

## Documentation

See also [CHANGELOG.md](CHANGELOG.md), [SECURITY.md](SECURITY.md), and [CONTRIBUTING.md](CONTRIBUTING.md).

| Section | Document | Purpose |
| :--- | :--- | :--- |
| **Agent Guide** | [AGENTS.md](AGENTS.md) | Build/verify commands, 1 GB STB memory constraints & core invariants |
| **01 Product** | [Product Requirements Document (PRD)](docs/01-product/prd.md) | Vision, personas, scope boundaries, functional & non-functional requirements |
| **01 Product** | [User Flows](docs/01-product/user-flows.md) | End-to-end Android TV remote journeys (onboarding, zapping, EPG, channel management) |
| **02 Architecture** | [System Architecture](docs/02-architecture/system-architecture.md) | Layered architecture, package layout, and 1 GB RAM STB constraints |
| **02 Architecture** | [Data & Storage](docs/02-architecture/data-and-storage.md) | Room ER schema, indices, and DataStore preferences |
| **02 Architecture** | [ADR Index](docs/02-architecture/adr/README.md) | Architecture Decision Records ([ADR-0001](docs/02-architecture/adr/0001-tech-stack-compose-tv-media3.md), [ADR-0002](docs/02-architecture/adr/0002-api-free-ingestion-and-lan-qr-upload.md)) |
| **03 Specs** | [M3U & EPG Parser](docs/03-specs/m3u-and-epg-parser.md) | Tag grammar (`#EXTINF`, `#EXTVLCOPT`, `#KODIPROP`), DRM keys, XMLTV streaming |
| **03 Specs** | [Media Player Engine](docs/03-specs/media-player-engine.md) | Media3 pipeline, FFmpeg fallback, Smart HLS parser, DRM, buffer profiles, reconnect |
| **03 Specs** | [LAN Companion Upload](docs/03-specs/lan-companion-upload.md) | Embedded HTTP server, QR pairing flow, security boundaries, USB import |
| **03 Specs** | [TV UX & D-Pad Keymap](docs/03-specs/tv-ux-and-dpad-keymap.md) | 10-foot UI rules, styling, screen inventory, remote keymap, STB features |
| **03 Specs** | [Playlist Hub Catalog Schema](docs/PLAYLIST_HUB_SCHEMA.md) | Static `catalog.json` schema for hosting custom Playlist Hub repositories |
| **04 Engineering** | [Build & Release](docs/04-engineering/build-and-release.md) | Gradle setup, ABI splits, FFmpeg native build, signing, TV manifest, sideload release |
| **04 Engineering** | [Testing & STB QA](docs/04-engineering/testing-and-stb-qa.md) | Automated tests, real-device STB QA matrix, stream test vectors, RAM checks |
| **05 Roadmap** | [Milestones & Risks](docs/05-roadmap/milestones.md) | Phased delivery roadmap (M0-M4 completed), risk register, and resolved decisions |

---

## Part of the AEX Ecosystem

Small, local-first tools built for daily Android and Ubuntu GNOME workflows under [ardinal03.github.io](https://ardinal03.github.io/) — headlined by **Gekka**. No accounts, no cloud relays, no subscription nags.

| Project | What it does | Stack | Showcase |
|---|---|---|---|
| **[Gekka](https://github.com/ardinal03/gekka)** *(featured)* | **100% offline film & digicam camera studio with 17 bundled 3D LUTs and 4K 60fps Live-LUT video for Galaxy flagships** | Kotlin · Camera2 · OpenGL ES | [ardinal03.github.io/gekka](https://ardinal03.github.io/gekka/) |
| **[AEXDeck](https://github.com/ardinal03/aexdeck)** | Turn an Android phone/tablet into a LAN control deck for Ubuntu GNOME | Go · Kotlin · GTK3 | [ardinal03.github.io/aexdeck](https://ardinal03.github.io/aexdeck/) |
| **[AEXFan](https://github.com/ardinal03/aexfan)** | Linear ACPI EC fan curves, thermal guard, and native GTK4 dashboard for HP OMEN on Linux | Python · GTK4 · systemd | [ardinal03.github.io/aexfan](https://ardinal03.github.io/aexfan/) |
| **[AEXPack](https://github.com/ardinal03/aexpack)** | Find and safely clean Snap, APT, and Flatpak storage bloat on Ubuntu GNOME | Python · GTK4 · Polkit | [ardinal03.github.io/aexpack](https://ardinal03.github.io/aexpack/) |
| **AEXTube** *(this repo)* | 6 MB client-only IPTV player for Android TV and 1 GB RAM STBs with LAN QR playlist upload | Kotlin · Compose TV · Media3 | [ardinal03.github.io/aextube](https://ardinal03.github.io/aextube/) |
| **[AEX TV OS](https://github.com/ardinal03/aextv)** | Fast, ad-free custom Android TV OS for legacy 1 GB RAM STBs (ZTE B860H v1.1) | Kotlin · C · AOSP 6 | [ardinal03.github.io/aextv](https://ardinal03.github.io/aextv/) |

---

## License

Licensed under the [GNU General Public License v3.0 (GPL-3.0)](LICENSE). Copyright (c) 2026 **ardinal03** (AEX Ecosystem).
