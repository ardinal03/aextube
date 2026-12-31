# Changelog — AEXTube (`com.aextube.tv`)

All notable releases of **AEXTube** (*by AEX*) are documented in this file.

## [Unreleased]

### Hardened
- **1 GB RAM STB Memory Budget**: Enabled `RGB_565` Coil decoding, tightened logo memory cache to `10%`, and added `onTrimMemory` cache clearing in `AexTubeApplication`.
- **XMLTV & LAN Security Hardening**: Replaced `SimpleDateFormat` with a zero-allocation UTC timestamp parser and `50 MB` `BoundedInputStream` GZIP-bomb guard in `XmltvParser`; added scoped temp directory cleanup and pre-parse `Content-Length` payload caps (`64 KB` JSON / `50 MB` uploads) in `LanUploadServer`.
- **Health Scanner & Boot Receiver**: Refactored `ChannelHealthScanner` to cancellable OkHttp coroutines and disabled `BootReceiver` in the manifest until Auto-Boot is explicitly opted into.
- **Repository & CI/CD Standards**: Added GPL-3.0 license, GitHub Actions CI & multi-ABI Release APK workflows, Dependabot, Issue/PR templates, Fastlane metadata, and aligned documentation with the AEX Ecosystem.

## [1.0.0] — 2026-12-23

Initial production release — standalone, **100% client-only, API-free** Android TV IPTV Player engineered for Android TV, Google TV, and 1 GB RAM legacy STBs (HG680P, B860H).

### Added
- **Zero-Blocker Android TV Remote UX**: 1-press `OK` Channel Drawer (auto-previews groups on focus), `DPAD_UP/DOWN` fast zapping (`220ms` debounce), `DPAD_LEFT` 1-press Quick Recall, `DPAD_RIGHT` icon-first OSD dock, and `0–9` numeric direct zapping.
- **Hybrid Playlist Hub (Copot-Pasang)**: Browse curated & live-synced public FTA playlists (`iptv-org` Featured / Countries / Categories) or add custom `catalog.json` repositories with 1-click install and removal.
- **Companion LAN QR Upload**: Embedded NanoHTTPD server + ZXing QR pairing on local Wi-Fi/LAN for uploading `.m3u/.m3u8`, `.xml/.xml.gz` EPG files, or pasting playlist URLs straight from a phone browser.
- **USB & Direct URL Ingestion**: Storage Access Framework (SAF) + legacy AOSP STB USB fallback (`API <= 32`) alongside direct HTTP/HTTPS URL import.
- **Anti-Micro-Buffer Media3 + FFmpeg Engine**: AndroidX Media3 `1.9.0` + Jellyfin FFmpeg Audio Decoder, custom `SmartHlsPlaylistParserFactory` (normalizing inflated Wowza `#EXT-X-TARGETDURATION` headers), time-prioritized buffers, conservative ABR (`0.70f`), `WAKE_MODE_NETWORK`, ClearKey & Widevine DRM (`#KODIPROP`), custom headers (`#EXTVLCOPT` & pipe-delimited URLs), fast-fail HTTP error handling, and 2-second dead-channel auto-skip.
- **Online Dead-Channel Health Scanner**: Concurrent 5-worker stream prober that auto-hides unreachable channels and supports re-checking hidden streams anytime.
- **Everyday STB Features**: 3-hour XMLTV EPG Grid Guide + Now/Next banner, Sleep Timer (`15–120m` with 60s extend warning), Parental Control 4-digit PIN (salted SHA-256), Auto-Boot on STB startup, Auto-Resume last channel, WorkManager background playlist refresh, and Indonesian/Malay subtitle preference.
- **AEX Ecosystem Brand & Multi-ABI Splits**: Dark-slate glass UI with Ubuntu & Ubuntu Mono typography, Leanback TV banner + adaptive icon, and R8-minified APK splits (`armeabi-v7a` ~6.1 MB, `arm64-v8a` ~6.2 MB, `universal` ~11 MB).
