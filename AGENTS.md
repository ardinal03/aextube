# AGENTS.md — AEXTube (`com.aextube.tv`)

Concise repository router and non-negotiable invariants for contributors and coding agents.

## Project Summary
- **App ID:** `com.aextube.tv` (`minSdk 23`, `targetSdk 35`, `compileSdk 36`)
- **Stack:** Kotlin, Jetpack Compose for TV, Hilt, Room SQLite, DataStore, WorkManager, AndroidX Media3 `1.9.0`, Jellyfin FFmpeg Audio Decoder `1.9.0+1`, NanoHTTPD + ZXing (LAN QR Upload).
- **Primary Targets:** Android TV, Google TV, and 1 GB RAM legacy AOSP STBs (`HG680P`, `B860H`).

## Non-Negotiable Invariants
1. **100% Client-Only & Zero Pre-Installed Channels:** Never bundle streams, external IPTV panel APIs, analytics, or ad SDKs.
2. **1 GB RAM STB Discipline:** Keep Coil image decoding on `RGB_565` with bounded memory cache (`10%`), clear caches on `onTrimMemory`, and avoid allocating large DOM trees for M3U/XMLTV feeds.
3. **LAN & Parser Safety:** Keep `LanUploadServer` bound to private RFC1918 LAN with per-session bearer token and strict payload caps (`64 KB` JSON / `50 MB` uploads). Keep `XmltvParser` protected by `50 MB` `BoundedInputStream`.
4. **Opt-In Boot Receiver:** Keep `BootReceiver` `android:enabled="false"` in `AndroidManifest.xml` until the user opts in via Settings.
5. **10-Foot Remote Parity:** All screens and dialogs must stay fully navigable with TV D-Pad (`DPAD_UP/DOWN/LEFT/RIGHT`, `DPAD_CENTER`, `BACK`) with zero touch-only traps.

## Verification Commands
```bash
# Unit tests & Android Lint
./gradlew testDebugUnitTest lintDebug --no-daemon

# Debug & R8 Multi-ABI Release builds (armeabi-v7a, arm64-v8a, universal)
./gradlew assembleDebug assembleRelease --no-daemon
```

## Key Docs
- [docs/01-product/prd.md](docs/01-product/prd.md)
- [docs/02-architecture/system-architecture.md](docs/02-architecture/system-architecture.md)
- [docs/03-specs/tv-ux-and-dpad-keymap.md](docs/03-specs/tv-ux-and-dpad-keymap.md)
- [docs/03-specs/media-player-engine.md](docs/03-specs/media-player-engine.md)
- [docs/03-specs/lan-companion-upload.md](docs/03-specs/lan-companion-upload.md)
- [docs/04-engineering/build-and-release.md](docs/04-engineering/build-and-release.md)
