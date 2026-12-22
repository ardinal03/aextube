# System Architecture — AEXTube

## 1. Architectural Principles

1. **Zero Backend / API-Free Boundary**: All playlist parsing, EPG indexing, channel overrides, and playback state live strictly on the device. The app never communicates with any AEXTube backend, Xtream Codes server, or Stalker portal.
2. **Offline-First Local Persistence**: Room (SQLite) is the single source of truth for playlists, channels, groups, and EPG programs. UI screens observe reactive `Flow` streams from Room rather than holding large lists in memory.
3. **Unidirectional Data Flow (UDF)**: Compose TV screens render immutable `UiState` objects exposed by `ViewModel`s and emit typed `UiEvent` intents.
4. **Low-RAM Legacy STB Discipline**: Designed for 1GB–2GB RAM Android 6/7+ STBs—streaming I/O for parsing, bounded image caches, and hardware-accelerated video with FFmpeg software audio fallback.

---

## 2. High-Level Layered Architecture

```mermaid
flowchart TD
    subgraph UI["Presentation Layer (Jetpack Compose for TV)"]
        PlayerUI["Fullscreen Player + OSD + Channel Drawer"]
        EpgUI["EPG Grid Guide"]
        ImportUI["Onboarding / LAN QR Upload / Settings"]
    end

    subgraph Domain["Domain / State Layer"]
        VM["ViewModels (StateFlow / SharedFlow)"]
        UC["Use Cases (ImportPlaylist, SyncEpg, ZapChannel)"]
    end

    subgraph Data["Data & Engine Layer"]
        Repo["Repositories (Playlist, Channel, Epg, Settings)"]
        RoomDB["Room SQLite Database"]
        DataStore["Jetpack DataStore (Preferences)"]
        Parsers["Streaming Parsers (M3U / KODIPROP / XMLTV)"]
        Media3["Media3 ExoPlayer + FFmpeg Audio Extension"]
        LanServer["Embedded LAN HTTP Server (Ephemeral)"]
    end

    UI --> VM
    VM --> UC
    UC --> Repo
    Repo --> RoomDB
    Repo --> DataStore
    Repo --> Parsers
    VM --> Media3
    ImportUI --> LanServer
    LanServer --> Parsers
```

---

## 3. Project Structure (Single `:app` Module, Package-by-Feature)

To keep Gradle builds fast and avoid unnecessary multi-module boilerplate, AEXTube uses a **single `:app` module** organized cleanly by package boundaries:

```text
AEXTube/
└── app/
    ├── libs/                 # Prebuilt media3-decoder-ffmpeg.aar (armeabi-v7a + arm64-v8a)
    └── src/main/java/com/aextube/
        ├── app/              # Application entry, DI wiring, BootReceiver, TV Navigation Host
        ├── data/
        │   ├── model/        # Pure Kotlin domain models (Channel, Playlist, EpgProgram, DrmConfig)
        │   ├── db/           # Room entities, DAOs, migrations, indices
        │   ├── prefs/        # Preferences DataStore & Parental PIN hashing
        │   ├── parser/       # Streaming M3U/M3U8, #EXTVLCOPT, #KODIPROP, & XMLTV parsers
        │   └── lan/          # Ephemeral local HTTP server & QR payload generator
        ├── player/           # Media3 ExoPlayer wrapper, LoadControl profiles, FFmpeg & DRM setup
        └── ui/
            ├── player/       # Fullscreen player, OSD, Channel Drawer, numeric 0-9 zapper, Sleep Timer
            ├── epg/          # EPG Grid Guide & program details
            ├── onboarding/   # First-run & Add Playlist (LAN QR / USB / URL)
            └── settings/     # Playlists, Hidden items, Playback, STB Boot/Resume, Parental PIN
```

---

## 4. Legacy STB & Low-RAM Architecture Constraints

| Constraint | Architectural Mitigation |
| :--- | :--- |
| **10,000+ Channel M3U Files on 1GB RAM** | Never load the full M3U or XMLTV file into a `String` or DOM tree. Use line-by-line `BufferedReader` and `XmlPullParser` streaming with chunked Room inserts (500 rows/transaction). |
| **Channel Logo Memory Bloat** | Configure Coil `ImageLoader` with a strict memory cache cap (e.g., 10–15% of available heap) and downsample logos to target TV thumbnail size (e.g., `96x96` px). |
| **Missing `DocumentsUI` on AOSP STBs** | Many Chinese/operator STBs strip Android's Storage Access Framework picker. Provide an in-app fallback directory browser for `/storage/` and `/mnt/usb*` mounts. |
| **Background Work & Battery/Thermal** | Schedule optional URL playlist/EPG refreshes via `WorkManager` only when enabled, with `NetworkType.CONNECTED` constraints and cancellation support. |

---

## 5. Locked Architectural Decisions

- **Dependency Injection**: **Hilt** (via KSP) for compile-time safety and native integration with `ViewModel`, `WorkManager`, and `BootReceiver`.
- **Embedded LAN Server Engine**: **NanoHTTPD** (~50KB footprint, minimal RAM overhead on 1GB STBs).
- **Module Structure**: Single `:app` Gradle module organized cleanly package-by-feature.
