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

## 3. Buffer Profiles (`DefaultLoadControl`) & Anti-Micro-Buffer Tuning

Users can switch buffer profiles in **Settings -> Playback** or quickly from the Player OSD (`prioritizeTimeOverSizeThresholds = true`, `5s` back-buffer, conservative ABR `bandwidthFraction = 0.70f`, `WAKE_MODE_NETWORK`, and `OkHttp` connection pooling `8` idle connections / `2m` keep-alive):

| Profile | Min Buffer | Max Buffer | Buffer for Playback | Rebuffer Target | Best For |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Low-Latency Zap** | `12,000 ms` | `25,000 ms` | `1,000 ms` | `2,000 ms` | Fast channel switching on stable fiber/LAN. |
| **Balanced (Default)** | `20,000 ms` | `45,000 ms` | `1,500 ms` | `2,500 ms` | General daily Live TV viewing without micro-stalls. |
| **Unstable Network** | `35,000 ms` | `60,000 ms` | `2,500 ms` | `4,000 ms` | Wi-Fi edge or congested upstream servers. |

### Smart HLS & Broadcast TS Compatibility (`SmartHlsPlaylistParserFactory` + TS Flags)
- **Wowza / Inflated `TARGETDURATION` Fix**: `SmartHlsPlaylistParserFactory` detects inflated live `targetDurationUs` (> 1.5x max actual segment duration) and normalizes it down to `ceil(maxSegmentSec)` (clamped to `3s–6s`), keeping live reloads ahead of short sliding windows.
- **No-Black-Screen Broadcast Video Fix**: Enables `DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES | FLAG_DETECT_ACCESS_UNITS` on both HLS and MPEG-TS extractors, disables chunkless preparation (`setAllowChunklessPreparation(false)`) so non-compliant IPTV master manifests always sniff the actual TS PMT, and enables `setExceedRendererCapabilitiesIfNecessary(true)` + `setAllowVideoMixedMimeTypeAdaptiveness(true)` so valid broadcast video tracks are never silently dropped to audio-only. Genuine radio/audio-only or unsupported-codec streams display a clear indicator pill.

---

## 4. Smart Auto-Reconnect & Dead-Channel Handling

Live IPTV streams frequently experience transient HTTP 5xx errors, segment 404s, or brief Wi-Fi drops. AEXTube recovers automatically while failing fast on dead streams:

```mermaid
stateDiagram-v2
    [*] --> Idle
    Idle --> Buffering : "Play Channel"
    Buffering --> Playing : "STATE_READY"
    Playing --> Buffering : "Network Stall (650ms UI debounce)"
    Playing --> Reconnecting : "PlaybackException (IO / HTTP / BehindLiveWindow)"
    Buffering --> Reconnecting : "PlaybackException (IO / Timeout)"

    Reconnecting --> Buffering : "Initial tune: 1 fast retry (1s); Mid-play: 4 retries (1s -> 2s -> 4s -> 8s)"
    Reconnecting --> ErrorOverlay : "Max Retries Exceeded or Permanent HTTP 401/403/404/410/451"
    ErrorOverlay --> Buffering : "User Presses Retry or 2s Auto-Skip to Next Channel"
    ErrorOverlay --> Idle : "User Zaps or Hides Dead Channel"
```

- **BehindLiveWindowException**: Immediately calls `player.seekToDefaultPosition()` and `player.prepare()` once without counting against the retry budget.
- **Permanent Fatal HTTP Codes** (`401`, `403`, `404`, `410`, `451`) & unsupported codecs: Skip auto-reconnect immediately, mark `isLikelyDead = true`, trigger 2-second auto-skip (up to 5 consecutive skips), and offer 1-click **Hide & Next**.
- **Non-Intrusive Buffering Pills**: Compact top-right frosted pills with a `650ms` debounce on mid-playback stalls so brief buffer dips never flash across the video.

---

## 5. Track Selection & Aspect Ratio Modes

- **Track Selection**: Query `player.currentTracks` (`TrackSelectionParameters`) to list available Audio languages/channels and Subtitle tracks in the OSD, with an option to disable subtitles (`TRACK_TYPE_TEXT` disabled). Preferred subtitle language automatically prioritizes Indonesian/Malay (`id`, `ind`, `ms`, `en`) when provided by the stream (0 KB APK overhead).
- **Aspect Ratio / Resize Modes**: Cycle via OSD button (`AspectRatioFrameLayout` / Compose scaling):
  - `FIT` (Preserve aspect ratio, letterbox/pillarbox)
  - `FILL` (Stretch to fill 16:9 screen)
  - `ZOOM` (Center-crop to fill screen without distortion)
  - `RATIO_16_9` / `RATIO_4_3` (Force override for misflagged broadcast streams)
