# ADR-0002: API-Free Playlist Ingestion and Embedded LAN QR Upload

- **Status**: Accepted
- **Date**: 2026-12-14

## Context

AEXTube is strictly an **API-free, client-only IPTV player**—it does not connect to Xtream Codes, Stalker/Ministra portals, or any AEXTube backend server. However, typing long M3U/XMLTV URLs or transferring local `.m3u8` files onto an Android TV box using only a D-Pad remote is tedious and error-prone.

## Decision

Support three completely local/client-side ingestion paths:
1. **Direct URL**: User enters or pastes an HTTP/HTTPS M3U/XMLTV URL.
2. **Local / USB Storage**: Import `.m3u`/`.m3u8`/`.xml`/`.xml.gz` files directly from USB flash drives or internal storage.
3. **Companion LAN Upload (QR Code)**: When the user opens the "Upload via Phone" screen, AEXTube starts an **ephemeral local HTTP server** bound to the TV's LAN IPv4 address and renders a QR code. Scanning the QR code opens a self-contained HTML upload page on the user's phone browser to upload M3U/EPG files or push URLs directly over local Wi-Fi/Ethernet.

## Alternatives Considered

1. **Companion Cloud Relay Server**:
   - *Pros*: Works across different networks.
   - *Cons*: Violates the strict zero-backend / API-free requirement, introduces hosting costs, privacy concerns, and single points of failure.
2. **On-TV Keyboard Input Only**:
   - *Pros*: Zero HTTP server code.
   - *Cons*: Unacceptable UX for power users managing 100+ character URLs with query tokens or local `.m3u` files.

## Consequences

- **Positive**: Zero external servers, zero internet required for local file transfer, and frictionless phone-to-TV setup.
- **Negative / Trade-offs**:
  - Phone and TV must be on the same local subnet (LAN/Wi-Fi).
  - Requires strict security lifecycle rules (ephemeral session token, LAN-only interface binding, automatic server shutdown when leaving the upload screen).
