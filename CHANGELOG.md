# Changelog — AEXTube (`com.aextube.tv`)

All notable releases of **AEXTube** (AEX Ecosystem) are documented in this file.

## [1.0.0] - 2026-12-31

Initial public release of **AEXTube** — a standalone, 100% client-only Android TV IPTV player built for Android TV, Google TV, and 1 GB RAM legacy Set-Top Boxes (HG680P, B860H).

### Added
- **10-Foot Android TV Remote UX:** 1-press `OK` Channel Drawer (auto-previews groups on focus), `DPAD_UP/DOWN` (`CH+/CH-`) fast zapping (`220ms` debounce), `DPAD_LEFT` (`LAST_CHANNEL`) Quick Recall, `DPAD_RIGHT` (`MENU`) icon-first OSD dock, `0-9` numeric direct channel jump, plus dedicated `GUIDE`, `SEARCH`, and `INFO` keys.
- **Hybrid Playlist Hub:** Browse public FTA playlists (`iptv-org` Featured / Countries / Categories) or plug in custom static `catalog.json` repositories with 1-click install and removal.
- **Companion LAN QR Upload & USB Import:** Embedded NanoHTTPD server + ZXing QR pairing on local Wi-Fi for uploading `.m3u/.m3u8`, `.xml/.xml.gz` EPG files, or pasting playlist URLs from a phone browser, alongside SAF and legacy AOSP STB USB fallback (`API <= 32`).
- **Media3 1.9.0 + Jellyfin FFmpeg Audio Engine:** Hardware video decode + broad software audio decode, `SmartHlsPlaylistParserFactory` (normalizing inflated Wowza `#EXT-X-TARGETDURATION` headers), time-prioritized buffers, conservative ABR (`0.70f`), `WAKE_MODE_NETWORK`, ClearKey & Widevine DRM (`#KODIPROP`), custom headers (`#EXTVLCOPT` & pipe-delimited URLs), fast-fail HTTP error handling, and 2-second dead-channel auto-skip.
- **Online Dead-Channel Health Scanner:** Concurrent 5-worker cancellable OkHttp stream prober that auto-hides unreachable channels and supports re-checking hidden streams anytime.
- **Everyday STB Features:** 3-hour XMLTV EPG Grid + Now/Next banner, Sleep Timer (`15-120m` with 60s extend prompt), Parental Control 4-digit PIN (salted `SHA-256`), opt-in Auto-Boot on STB startup, Auto-Resume last channel, WorkManager background playlist refresh, and Indonesian/Malay subtitle preference.
- **Multi-ABI Releases & GitHub Showcase:** R8-minified APK splits (`armeabi-v7a`, `arm64-v8a`, `universal`), GPL-3.0 license, GitHub Actions CI/Pages/Release workflows, Dependabot, Fastlane metadata, and interactive GitHub Pages showcase (`site/`).

### Hardened
- **1 GB RAM STB Memory Budget:** Enabled `RGB_565` Coil decoding, tightened logo memory cache to `10%`, and added `onTrimMemory` cache clearing in `AexTubeApplication`.
- **XMLTV & LAN Security:** Replaced `SimpleDateFormat` with a zero-allocation UTC timestamp parser and `50 MB` `BoundedInputStream` GZIP-bomb guard in `XmltvParser`; added scoped temp directory cleanup and pre-parse `Content-Length` payload caps (`64 KB` JSON / `50 MB` uploads) in `LanUploadServer`.
- **Opt-In Boot Receiver:** Kept `BootReceiver` disabled in `AndroidManifest.xml` until Auto-Boot is explicitly enabled by the user.
