# Contributing to AEXTube

Thank you for your interest in contributing to **AEXTube** (*by AEX*)!

## Development Prerequisites

- **JDK 21** (JetBrains Runtime / Temurin 21)
- **Android SDK** (`compileSdk 36`, `minSdk 23`, `targetSdk 35`) configured via `local.properties` (`sdk.dir=/path/to/Android/Sdk`)
- **Gradle Wrapper** (`./gradlew`)

## Architecture & Guardrails

AEXTube uses a clean, single-module layered architecture designed specifically for **1 GB RAM Android TV STBs** (HG680P, B860H) and modern Google TV devices:

- `app/` — `Application`, `MainActivity`, `BootReceiver`, Hilt DI (`di/`), and WorkManager (`worker/`)
- `data/` — Room SQLite schema & DAOs (`db/`), DataStore preferences, streaming `M3uParser` & `XmltvParser` (`parser/`), embedded `LanUploadServer` (`lan/`), and repositories + `ChannelHealthScanner` (`repository/`)
- `player/` — Media3 ExoPlayer factory, FFmpeg audio extension, `SmartHlsPlaylistParserFactory`, DRM & reconnect policy (`LivePlayerController`, `PlayerConfig`)
- `ui/` — Jetpack Compose for TV (`tv-material`) 10-foot UI, D-Pad focus navigation, EPG grid, Search, Settings, and Onboarding/Playlist Hub

Key engineering invariants:
1. **100% Client-Only & API-Free**: Never add proprietary IPTV panel APIs (Xtream Codes, Stalker/Ministra), backend servers, cloud accounts, or telemetry/analytics SDKs.
2. **1 GB RAM STB Discipline**: Keep parsers strictly streaming (avoid loading full M3U/XMLTV files into heap), cap caches conservatively, and avoid heavy animations on low-end GPUs.
3. **10-Foot Remote Ergonomics**: Every interactive screen must remain fully navigable via TV D-Pad (`UP/DOWN/LEFT/RIGHT/OK/BACK`) as well as air-mouse/pointer devices.
4. **Zero Pre-Installed Channels**: Do not bundle hardcoded channel lists or copyrighted streams; Playlist Hub entries must remain opt-in user-installed sources.
5. **Documentation Sync**: Keep matching specs under [`docs/`](docs/) updated when modifying parsers, player behavior, keymaps, or catalog schemas.

## Local Verification Checklist

Before opening a pull request, run:

```bash
./gradlew testDebugUnitTest lintDebug --no-daemon
```

And verify R8 release compilation:

```bash
./gradlew assembleRelease --no-daemon
```

## Release Signing & Publishing (Maintainers)

Multi-ABI release APKs (`armeabi-v7a`, `arm64-v8a`, `universal`), ProGuard `mapping.txt`, and `SHA256SUMS.txt` are built and published automatically when pushing a SemVer tag (`vX.Y.Z`) via [`.github/workflows/release.yml`](.github/workflows/release.yml).

For local release signing, copy [`keystore.properties.example`](keystore.properties.example) to `keystore.properties` (git-ignored) and populate your keystore credentials. For CI signing, configure `AEXTUBE_KEYSTORE_BASE64`, `AEXTUBE_KEYSTORE_PASSWORD`, `AEXTUBE_KEY_ALIAS`, and `AEXTUBE_KEY_PASSWORD` in GitHub Repository Secrets.

See [`docs/04-engineering/build-and-release.md`](docs/04-engineering/build-and-release.md) for full build and release details.
