# Product Requirements Document (PRD) — AEXTube

## 1. Executive Summary & Problem Statement

Many Android TV and legacy Android Set-Top Box (STB) IPTV players suffer from one or more of the following issues:
- **Heavy Backend Coupling**: Rely on Xtream Codes, Stalker/Ministra APIs, or proprietary cloud activation servers.
- **Poor Legacy STB Performance**: Bloated UIs, mobile-first touch layouts wrapped poorly for TV, or high memory usage that causes Out-Of-Memory (OOM) crashes on 1GB–2GB RAM boxes (e.g., HG680P, B860H, or older AOSP TV boxes).
- **Frustrating Playlist Input on TV**: Forcing users to type long M3U/XMLTV URLs using an on-screen TV keyboard and a 4-way D-Pad.
- **Incomplete M3U Directive Support**: Failing to parse `#EXTVLCOPT`, `#KODIPROP`, pipe-delimited HTTP headers, or ClearKey/Widevine DRM tags commonly used in modern M3U playlists.

**AEXTube** solves these problems by delivering a **100% client-only, API-free Android TV IPTV Player APK** built natively in Kotlin with Jetpack Compose for TV and AndroidX Media3 (with FFmpeg audio fallback), featuring seamless LAN QR playlist upload, USB/local file import, and power-user STB controls.

---

## 2. Target Personas

| Persona | Profile | Primary Needs |
| :--- | :--- | :--- |
| **Legacy STB Household User** | Uses an older Android 6/7/9 TV box (1GB–2GB RAM) with a standard IR/Bluetooth TV remote. | Fast boot-to-TV, `0–9` numeric channel entry, `CH+`/`CH-` zapping, reliable audio (AC3/DTS) without silent channels, simple parental PIN lock. |
| **Power-User Playlist Curator** | Maintains custom M3U/M3U8 playlists with `#KODIPROP` DRM keys, custom `User-Agent`/`Referer` headers, and XMLTV EPG files. | Easy upload from phone via QR code over LAN, multi-playlist switching, favorites, and hiding unwanted groups/channels. |

---

## 3. Scope Matrix

### In-Scope (v1.0 — Simple & Focused Live TV)

| Area | Included Capabilities |
| :--- | :--- |
| **Platform** | Android TV, Google TV, and generic AOSP Android TV Box / STB (10-foot UI, D-Pad/Remote-first) |
| **Ingestion** | **Hybrid Playlist Hub** (`iptv-org` FTA + custom `catalog.json`, copot-pasang 1-click install/remove), M3U/M3U8 via Direct URL, Local/USB Storage, and Embedded LAN HTTP Server + QR Code; 1 XMLTV EPG source (`.xml` / `.xml.gz`) per playlist |
| **M3U Directives** | `#EXTINF` attributes, `#EXTGRP`, `#EXTVLCOPT`, `#KODIPROP`, URL pipe headers (`|User-Agent=...`), ClearKey & Widevine DRM |
| **Playback** | Live TV (HLS, MPEG-DASH, MPEG-TS), hardware video + FFmpeg software audio fallback, track selection, aspect ratio, buffer profiles, auto-reconnect |
| **EPG** | Now/Next OSD banner and full timeline EPG Grid Guide |
| **STB Power-User UX** | `0–9` numeric channel zapping, `CH+`/`CH-`, Recent Channels & Quick Recall (previous channel), Sleep Timer, Auto-boot on device startup, Last-channel auto-resume, Parental PIN lock |
| **Management** | Multi-playlist switching, Favorites, Hide groups & channels, Local Search |

### Explicit Non-Goals

- **No External Backend / APIs**: Strictly no Xtream Codes API, Stalker/Ministra MAC portals, cloud sync, user accounts, update-check APIs, or telemetry servers.
- **No Mobile / Tablet Touch UI**: No phone/tablet layouts or touch-gesture-dependent controls.
- **No VOD / DVR / Timeshift**: Recording live streams, timeshift buffering, and dedicated VOD seek/resume workflows are out of scope (Live TV focus).
- **No Multi-View / PiP**: Split-screen multi-channel viewing and Picture-in-Picture are out of scope.
- **No Over-Engineered Settings**: No Auto Frame Rate (AFR) HDMI switching, custom remote key-remapping editor, external player handoff, drag-to-reorder D-Pad mode, or ZIP backup/restore bundles (LAN QR upload makes setup effortless).
- **No Play Store Billing / Monetization**: Distributed as a free/personal/open-source sideload APK.

---

## 4. Functional Requirements

| ID | Category | Requirement | Priority |
| :--- | :--- | :--- | :--- |
| **FR-01** | Ingestion | Import M3U/M3U8 playlists from HTTP/HTTPS URLs with optional auto-refresh interval. | Must |
| **FR-02** | Ingestion | Import M3U/M3U8 and XMLTV files from local storage or USB drives (SAF + legacy path fallback). | Must |
| **FR-03** | Ingestion | Start an ephemeral local HTTP server on the TV and display a QR code so a phone on the same LAN can upload M3U/XMLTV files or push URLs. | Must |
| **FR-04** | Parser | Parse `#EXTINF` (`tvg-id`, `tvg-name`, `tvg-logo`, `group-title`, `tvg-chno`, `tvg-shift`) and `#EXTGRP`. | Must |
| **FR-05** | Parser | Parse `#EXTVLCOPT` (`http-user-agent`, `http-referrer`) and pipe-delimited URL headers (`|User-Agent=...&Referer=...`). | Must |
| **FR-06** | Parser | Parse `#KODIPROP` (`manifest_type`, `license_type`, `license_key`, `stream_headers`) for ClearKey and Widevine DRM. | Must |
| **FR-07** | EPG | Parse XMLTV (`.xml` and `.xml.gz`) per playlist (from `#EXTM3U url-tvg` or user-provided URL/file) and match programs to channels via `tvg-id` (with normalized `tvg-name` fallback). | Should |
| **FR-08** | Playback | Play HLS, MPEG-DASH, and MPEG-TS live streams using Media3 with FFmpeg audio extension fallback (AC3/E-AC3/DTS/MP2). | Must |
| **FR-09** | Playback | Provide in-player OSD for audio track selection, subtitle track selection, and aspect ratio/resize modes. | Must |
| **FR-10** | Playback | Support configurable buffer profiles and automatic exponential-backoff reconnect on transient network drops. | Must |
| **FR-11** | STB UX | Support `CH+`/`CH-` zapping and `0–9` numeric keypad direct channel entry with on-screen digit buffer. | Must |
| **FR-12** | STB UX | Support optional Auto-Boot (launch on `BOOT_COMPLETED`) and Last-Channel Auto-Resume on app start. | Should |
| **FR-13** | STB UX | Support 4-digit Parental Control PIN to lock/unlock specific groups or channels. | Should |
| **FR-14** | Management | Support multiple playlists, switching active playlist, Favorites, hiding unwanted groups & channels, and local channel search. | Must |
| **FR-15** | STB UX | Track recently watched channels and provide single-key Quick Recall (jump back to previous channel) plus a "Recent" list in the Channel Drawer. | Should |
| **FR-16** | STB UX | Provide a simple Sleep Timer (15–120 min) accessible from Player OSD and Settings to stop playback automatically after countdown. | Should |
| **FR-17** | Ingestion | Provide a Hybrid Playlist Hub (public FTA `iptv-org` packs + user-added `catalog.json` repos) with 1-click Install / Watch / Remove and zero pre-installed channel bloat. | Should |
| **FR-18** | Maintenance | Provide an online Dead-Channel Health Scanner (concurrent HTTP probing) that auto-hides unreachable streams and allows re-checking hidden channels. | Should |

---

## 5. Non-Functional Requirements

| ID | Metric / Attribute | Target (Verified in v1.0.0) |
| :--- | :--- | :--- |
| **NFR-01** | **Cold Start to Playback** | `< 3.0s` from app launch to last-channel stream buffering on mid-range STB. |
| **NFR-02** | **Channel Zap Latency** | UI overlay + Media3 switch initiation `< 300ms` (`220ms` rapid-surf debounce). |
| **NFR-03** | **Memory Ceiling (1GB RAM STB)** | Peak PSS RAM `< 220 MB` (verified: `69.5 MB` idle release / `184.6 MB` live HD + Settings); zero OOM on streaming 10,000-channel M3U import. |
| **NFR-04** | **Offline Resilience** | Previously imported playlists, channel overrides, and cached EPG remain browsable without internet access. |
| **NFR-05** | **Zero Unsolicited Network Calls** | App makes **zero** network requests except user-initiated Playlist Hub syncs, user-configured playlist/EPG URLs, channel logos, and stream URLs/DRM license servers. |
| **NFR-06** | **100% D-Pad Navigability** | Every screen, dialog, and player control is operable via standard 5-way D-Pad + Back + Menu/OK, plus air-mouse/pointer clicks via unified `TvFocusCard`. |
