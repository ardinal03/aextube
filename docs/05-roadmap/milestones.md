# Delivery Roadmap, Risks & Decision Tracker — AEXTube

## 1. Phased Delivery Milestones (All Completed — `v1.0.0`)

| Milestone | Status | Scope & Deliverables |
| :--- | :--- | :--- |
| **M0: Project Bootstrap & Build Pipeline** | **Done** | Gradle 8.13 / AGP 8.13.2 / Kotlin 2.3.0, Compose for TV, Hilt 2.58 (KSP), Room 2.8.4 + DataStore 1.2.1, Media3 1.9.0 + Jellyfin FFmpeg `1.9.0+1` (`armeabi-v7a` & `arm64-v8a`), TV Manifest. |
| **M1: Core M3U Parser & Live TV Player** | **Done** | Streaming M3U parser (`#EXTINF`, `#EXTGRP`, `#EXTVLCOPT`, `#KODIPROP`, pipe headers, ClearKey/Widevine), Media3 playback, Smart HLS anti-micro-buffer parser, buffer profiles, fast-fail auto-reconnect, icon-first OSD, Channel Drawer, `CH+`/`CH-` zapping, unified `TvFocusCard`. |
| **M2: Ingestion, Playlist Hub & EPG Grid** | **Done** | **Hybrid Playlist Hub** (`iptv-org` FTA + custom `catalog.json`, 1-click copot-pasang), Direct URL import, USB/Local file import (SAF + runtime-permitted legacy fallback), Embedded LAN QR Companion server (NanoHTTPD + ZXing), streaming XMLTV (`.xml`/`.xml.gz`) parser, 3-hour EPG Grid Guide, Online Dead-Channel Health Scanner. |
| **M3: STB Everyday UX & Multi-Playlist** | **Done** | `0–9` numeric zapping, Recent Channels & 1-press Quick Recall (`DPAD_LEFT`), Sleep Timer (15–120m + 60s warning), Auto-Boot (`BOOT_COMPLETED` + API 29+ overlay guard), Last-Channel auto-resume, Multi-playlist switcher, Favorites, Hide groups & channels, Local Search, 4-digit Parental PIN (salted SHA-256), auto-prefer `id/ind/ms` subtitles. |
| **M4: Hardening, AEXDeck Branding & v1.0 Release** | **Done** | Security & 1GB STB memory hardening (`BoundedInputStream`, constant-time LAN token, streaming refresh, startup EPG prune), AEXDeck-aligned branding (icons, TV banner, Ubuntu/Ubuntu Mono fonts, frosted glass surfaces), optional `keystore.properties` signing, R8 shrinking, 33/33 unit tests, Lint clean, release APKs + SHA-256 checksums. |

---

## 2. Technical Risk Register

| Risk | Impact | Likelihood | Mitigation (Implemented) |
| :--- | :--- | :--- | :--- |
| **Legacy AOSP STBs missing `DocumentsUI`** | High | High | Catches `ActivityNotFoundException` on `ACTION_OPEN_DOCUMENT`, requests `READ_EXTERNAL_STORAGE` on API 23–32, and launches in-app `LocalFileBrowserDialog`. |
| **Inflated Wowza HLS `#EXT-X-TARGETDURATION`** | High | Medium | `SmartHlsPlaylistParserFactory` normalizes inflated live target durations so HLS segment reloads never starve 3-segment live windows. |
| **Compose UI frame drops on Android 6/7 GPUs** | Medium | Medium | Uses cached `drawWithCache` ambient backdrops (`aexAmbientBackdrop`), stable `LazyColumn` keys, and downsampled Coil channel logos with monogram fallbacks. |
| **Large M3U / XMLTV / JSON files causing OOM on 1GB STBs** | Medium | Medium | `BoundedInputStream` caps (`50 MB` M3U, `150 MB` EPG, `2 MB` Hub JSON), 500-row streaming batch inserts, 500-item custom Hub cap, and automatic expired EPG pruning on startup. |
| **Android 10+ `BOOT_COMPLETED` launch restrictions** | Low | High | `BootReceiver` checks `Settings.canDrawOverlays` on API 29+, and Settings guides the user to grant overlay permission when toggling Auto-Boot. |

---

## 3. Resolved Decision Tracker

| ID | Topic | Final Resolution (`v1.0.0`) |
| :--- | :--- | :--- |
| **TBD-01** | Performance Budgets | Verified on physical hardware: Release idle PSS **`69.5 MB`**, Live HD + Settings PSS **`184.6 MB`** (`< 220 MB` 1GB STB budget), cold start `< 3.0s`, R8 ABI-split APK **`6.1 MB`** (`armeabi-v7a`) / **`6.2 MB`** (`arm64-v8a`). |
| **M0-Stack** | Core Toolchain & DI | `minSdk 23`, `targetSdk 35`, `compileSdk 36`, Single `:app` module, Kotlin `2.3.0`, Hilt `2.58` (KSP), NanoHTTPD `2.3.1`, Media3 `1.9.0` + Jellyfin FFmpeg `1.9.0+1`. |
