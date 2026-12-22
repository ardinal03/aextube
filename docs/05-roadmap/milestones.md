# Delivery Roadmap, Risks & Decision Tracker — AEXTube

## 1. Phased Delivery Milestones

| Milestone | Scope & Deliverables | Exit Criteria |
| :--- | :--- | :--- |
| **M0: Project Bootstrap & Build Pipeline** | Gradle setup, Compose for TV dependencies, Room + DataStore skeleton, Media3 + compiled FFmpeg `.aar` (`armeabi-v7a` & `arm64-v8a`), TV Manifest. | Release APK builds cleanly for both ABIs and launches on a physical Android TV / STB. |
| **M1: Core M3U Parser & Live TV Player** | Streaming M3U parser (`#EXTINF`, `#EXTVLCOPT`, `#KODIPROP`, pipe headers, ClearKey/Widevine), Media3 playback, buffer profiles, auto-reconnect, OSD (Audio/Sub/Aspect), Channel Drawer, `CH+`/`CH-` zapping. | Plays HLS, DASH (DRM), and TS (AC3/DTS via FFmpeg) streams reliably via D-Pad. |
| **M2: Ingestion & EPG Grid Guide** | Direct URL import, USB/Local file import (SAF + legacy STB fallback), Embedded LAN QR Companion upload server, streaming XMLTV (`.xml`/`.xml.gz`) parser (1 EPG per playlist), EPG Grid Guide. | Phone-to-TV QR upload and 3-hour EPG Grid browsing work smoothly on 2GB/1GB STBs. |
| **M3: STB Everyday UX & Multi-Playlist** | `0–9` numeric zapping, **Recent Channels & Quick Recall**, **Sleep Timer**, Auto-Boot (`BOOT_COMPLETED`), Last-Channel auto-resume, Multi-playlist switcher, Favorites, Hide groups & channels, Search, Parental PIN. | All everyday STB workflows pass unit and D-Pad UI tests. |
| **M4: Legacy STB Hardening & v1.0 Release** | 1GB RAM PSS profiling, Compose frame-pacing fixes on Android 6/7, full Real-Device QA Matrix sign-off, R8 shrinking, GitHub Releases sideload APKs + SHA-256 checksums. | Zero OOMs on 10k-channel stress test; all QA Matrix devices signed off; **v1.0.0** shipped. |

---

## 2. Technical Risk Register

| Risk | Impact | Likelihood | Mitigation |
| :--- | :--- | :--- | :--- |
| **Legacy AOSP STBs missing `DocumentsUI`** | High | High | Catch `ActivityNotFoundException` on `ACTION_OPEN_DOCUMENT` and launch an in-app TV USB/storage directory browser. |
| **Media3 FFmpeg native `.so` build complexity** | Medium | Medium | Build and pin the `media3-decoder-ffmpeg` AAR early in M0 using reproducible NDK scripts. |
| **Compose UI frame drops on Android 6/7 GPUs** | Medium | Medium | Avoid expensive `blur`/shadow modifiers in scrolling lists; use `LazyColumn`/`TvLazyColumn` with stable keys and profile on 1GB STB early. |
| **Large XMLTV files bloating Room DB / storage** | Medium | Medium | Stream with `XmlPullParser`, skip programs older than 24h on insert, and prune expired rows on startup. |
| **Android 10+ `BOOT_COMPLETED` launch restrictions** | Low | High | Detect API 29+ in Settings and guide users to grant `SYSTEM_ALERT_WINDOW` when enabling Auto-Boot. |

---

## 3. Consolidated `[TBD]` Decision Tracker

| ID | Topic | Open Question | Owner Doc |
| :--- | :--- | :--- | :--- |
| **TBD-01** | Performance Budgets | Finalize cold start (`< 3.0s`), PSS RAM ceiling (`< 220 MB`), and APK size targets on reference 1GB STB. | [PRD](../01-product/prd.md), [Testing & STB QA](../04-engineering/testing-and-stb-qa.md) |

*(Resolved in M0: `minSdk = 23`, `compileSdk = 36`, `targetSdk = 35`, DI = **Hilt 2.58 (KSP)**, Embedded LAN Server = **NanoHTTPD 2.3.1**, Single `:app` module, Kotlin `2.3.0`, Media3 `1.9.0` + Jellyfin prebuilt FFmpeg decoder `1.9.0+1`.)*
