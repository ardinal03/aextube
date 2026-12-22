# Media Player Engine Specification — AEXTube

## 1. Media3 Pipeline Architecture

AEXTube uses **AndroidX Media3 (ExoPlayer)** with a custom `DefaultRenderersFactory` configured to prefer hardware video decoders while enabling the **Media3 FFmpeg Audio Decoder Extension** as a fallback (`EXTENSION_RENDERER_MODE_ON`).

```mermaid
flowchart LR
    Source["Channel Metadata (URL, Headers, DRM)"] --> HttpDS["OkHttp / DefaultHttpDataSource (Custom UA, Referer, Cookie)"]
    HttpDS --> MediaSrc["MediaSourceFactory (HLS / DASH / Progressive TS)"]
    MediaSrc --> DRM["DefaultDrmSessionManager (ClearKey / Widevine)"]
    DRM --> VideoDec["Hardware MediaCodec Video Decoder"]
    DRM --> AudioDec["MediaCodec Audio -> FFmpeg Audio Fallback (AC3/E-AC3/DTS/MP2)"]
    VideoDec --> Surface["SurfaceView (Fullscreen TV Surface)"]
    AudioDec --> AudioSink["AudioTrack Output"]
```

---

## 2. Supported Formats, Codecs & DRM

| Category | Supported Formats | Notes |
| :--- | :--- | :--- |
| **Streaming Protocols** | HLS (`.m3u8`), MPEG-DASH (`.mpd`), Progressive HTTP / MPEG-TS (`.ts`) | Selected via `#KODIPROP` `manifest_type`, URL extension, or Media3 content-type sniffing. |
| **Video Codecs** | H.264 (AVC), H.265 (HEVC), VP9 | Hardware-decoded via `MediaCodec`; 4K/60fps depends on STB SoC capability. |
| **Audio Codecs** | AAC, MP3, Opus, Vorbis, **AC3, E-AC3, DTS, MP2** | AC3/E-AC3/DTS/MP2 decoded in software via Media3 FFmpeg extension when STB lacks hardware/passthrough support. |
| **Subtitles** | WebVTT, TTML, SubRip (SRT), CEA-608/708 | Rendered via Media3 `SubtitleView` with configurable TV-readable font scaling. |
| **DRM** | ClearKey (`LocalMediaDrmCallback` / HTTP), Widevine (`HttpMediaDrmCallback`) | Automatic L1/L3 capability detection handled by `MediaDrm`. |

---

## 3. Buffer Profiles (`DefaultLoadControl`)

Users can switch buffer profiles in **Settings -> Playback** or quickly from the Player OSD:

| Profile | Min Buffer | Max Buffer | Buffer for Playback | Rebuffer Target | Best For |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Low-Latency Zap** `[TBD]` | `2,500 ms` | `10,000 ms` | `500 ms` | `1,000 ms` | Fast channel switching on stable fiber/LAN. |
| **Balanced (Default)** `[TBD]` | `5,000 ms` | `20,000 ms` | `1,500 ms` | `2,500 ms` | General daily IPTV viewing. |
| **Unstable Network** `[TBD]` | `15,000 ms` | `45,000 ms` | `3,000 ms` | `5,000 ms` | Wi-Fi edge or congested upstream servers. |

---

## 4. Auto-Reconnect State Machine

Live IPTV streams frequently experience transient HTTP 5xx errors, segment 404s, or brief Wi-Fi drops. AEXTube automatically recovers without forcing the user to re-select the channel.

```mermaid
stateDiagram-v2
    [*] --> Idle
    Idle --> Buffering : "Play Channel"
    Buffering --> Playing : "STATE_READY"
    Playing --> Buffering : "Network Stall"
    Playing --> Reconnecting : "PlaybackException (IO / HTTP / BehindLiveWindow)"
    Buffering --> Reconnecting : "PlaybackException (IO / Timeout)"

    Reconnecting --> Buffering : "Retry (Backoff 1s -> 2s -> 4s -> 8s -> 15s)"
    Reconnecting --> ErrorOverlay : "Max Retries Exceeded (e.g. 5 attempts)"
    ErrorOverlay --> Buffering : "User Presses OK (Manual Retry)"
    ErrorOverlay --> Idle : "User Zaps to Another Channel"
```

- **BehindLiveWindowException**: Immediately calls `player.seekToDefaultPosition()` and `player.prepare()` once without counting against the retry budget.
- **Fatal Errors** (e.g., DRM license denied, unsupported video codec): Skip auto-reconnect and display a clear diagnostic message in `ErrorOverlay`.

---

## 5. Track Selection & Aspect Ratio Modes

- **Track Selection**: Query `player.currentTracks` (`TrackSelectionParameters`) to list available Audio languages/channels and Subtitle tracks in the OSD, with an option to disable subtitles (`TRACK_TYPE_TEXT` disabled).
- **Aspect Ratio / Resize Modes**: Cycle via OSD button (`AspectRatioFrameLayout` / Compose scaling):
  - `FIT` (Preserve aspect ratio, letterbox/pillarbox)
  - `FILL` (Stretch to fill 16:9 screen)
  - `ZOOM` (Center-crop to fill screen without distortion)
  - `RATIO_16_9` / `RATIO_4_3` (Force override for misflagged broadcast streams)
