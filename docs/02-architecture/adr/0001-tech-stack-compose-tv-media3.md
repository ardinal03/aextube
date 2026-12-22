# ADR-0001: Tech Stack — Native Kotlin, Jetpack Compose for TV, and Media3 + FFmpeg

- **Status**: Accepted
- **Date**: 2026-12-14

## Context

AEXTube targets **Android TV, Google TV, and legacy Android TV Boxes / STBs** (including 1GB–2GB RAM devices running Android 6.0/7.0+ with 32-bit `armeabi-v7a` or 64-bit `arm64-v8a` CPUs). The player must handle:
1. Smooth 10-foot D-Pad focus navigation without touch-first UI artifacts.
2. Live IPTV streams (HLS, MPEG-DASH, MPEG-TS) with custom HTTP headers, ClearKey/Widevine DRM, and broadcast audio codecs (AC3, E-AC3, DTS, MP2) that low-end STBs often lack in hardware decoders.

## Decision

1. **Language & UI**: Native **Kotlin** with **Jetpack Compose for TV** (`androidx.tv:tv-material`, `androidx.tv:tv-foundation`).
2. **Media Engine**: **AndroidX Media3 (ExoPlayer)** paired with the **Media3 FFmpeg Audio Decoder Extension** compiled for `armeabi-v7a` and `arm64-v8a`.

## Alternatives Considered

1. **XML + AndroidX Leanback**:
   - *Pros*: Mature on Android 6/7; low baseline overhead.
   - *Cons*: Deprecated/maintenance-mode trajectory from Google; verbose `Presenter`/`Adapter` boilerplate for custom EPG grids and dynamic overlays.
2. **Dual Player Engine (Media3 + libVLC Fallback)**:
   - *Pros*: libVLC handles exotic/broken TS streams well.
   - *Cons*: Significantly increases APK size (shipping two full native C/C++ media stacks), doubles playback state-machine complexity, and increases RAM footprint on 1GB STBs.
3. **Cross-Platform (Flutter / React Native)**:
   - *Pros*: Cross-platform potential.
   - *Cons*: AEXTube is Android TV-only; cross-platform wrappers add engine overhead and complicate low-level Media3 `SurfaceView`/DRM/D-Pad focus integration.

## Consequences

- **Positive**: Unified modern Kotlin codebase, declarative TV focus management, first-party Media3 DRM/HLS/DASH support, and software audio decoding via FFmpeg extension without needing a second player engine.
- **Negative / Trade-offs**:
  - Compose rendering performance on older Android 6/7 GPUs must be profiled early (avoid heavy blur/shadow modifiers in scrolling EPG grids).
  - Building and bundling the Media3 FFmpeg extension adds native `.so` build steps and increases APK size (mitigated via ABI splits).
