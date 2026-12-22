# M3U & XMLTV EPG Parser Specification — AEXTube

## 1. M3U / M3U8 Supported Grammar & Tags

AEXTube uses a tolerant, line-by-line streaming parser that accumulates per-channel metadata across directive lines until the next stream URL line is encountered, then resets the pending channel state.

| Directive / Syntax | Supported Attributes / Keys | Behavior |
| :--- | :--- | :--- |
| `#EXTM3U` | `url-tvg`, `x-tvg-url`, `tvg-shift` | Playlist header; extracts the default XMLTV EPG URL (first URL if comma-separated) and global time shift if present. |
| `#EXTINF:<dur>,<name>` | `tvg-id`, `tvg-name`, `tvg-logo`, `group-title`, `tvg-chno`, `tvg-shift` | Channel metadata; trailing comma text sets display `name` if `tvg-name` is absent. |
| `#EXTGRP:<group>` | Group name | Fallback group assignment if `group-title` is not set in `#EXTINF`. |
| `#EXTVLCOPT:<k>=<v>` | `http-user-agent`, `http-referrer` | Maps to HTTP request `User-Agent` and `Referer` headers for the upcoming channel. |
| `#KODIPROP:<k>=<v>` | `inputstream.adaptive.manifest_type`, `inputstream.adaptive.license_type`, `inputstream.adaptive.license_key`, `inputstream.adaptive.stream_headers` | Maps to Media3 stream type (`hls`/`dash`), DRM scheme, license key/URL, and HTTP headers. |
| **Pipe-Delimited URL** | `<url>\|User-Agent=...&Referer=...&Cookie=...` | Strips pipe suffix from `streamUrl` and merges URL-encoded headers (pipe headers override `#EXTVLCOPT` on conflict). |

---

## 2. DRM License Key Parsing (`#KODIPROP`)

### ClearKey (`org.w3.clearkey` / `clearkey`)
The parser supports both common M3U formats for `inputstream.adaptive.license_key`:
1. **Hex Pair (`kid:key`)**: e.g., `1234567890abcdef1234567890abcdef:fedcba0987654321fedcba0987654321` (including comma-separated multi-key pairs). Converted to base64url JWK JSON internally for Media3 `LocalMediaDrmCallback`.
2. **Inline JWK JSON**: e.g., `{"keys":[{"kty":"oct","k":"...","kid":"..."}],"type":"temporary"}`. Passed directly to `LocalMediaDrmCallback`.
3. **ClearKey License URL**: `https://...` passed to `HttpMediaDrmCallback`.

### Widevine (`com.widevine.alpha` / `widevine`)
- `license_key` containing an `http://` or `https://` URL is passed to `HttpMediaDrmCallback`.
- Pipe-delimited headers on `license_key` (e.g., `https://lic.example.com|User-Agent=...&Authorization=...`) are extracted and attached to the DRM license HTTP request.

---

## 3. XMLTV EPG Parser Specification

- **Supported Formats**: Uncompressed `.xml` and GZIP-compressed `.xml.gz` (detected via extension or `0x1F 0x8B` magic bytes and wrapped in `GZIPInputStream`).
- **Streaming Engine**: Android `XmlPullParser` reading directly from `InputStream` (never DOM-parsed).
- **Extracted Elements**:
  - `<channel id="...">`: `<display-name>` (used for fallback matching).
  - `<programme start="..." stop="..." channel="...">`: `<title>`, `<desc>`, `<category>`.
- **Timestamp Parsing**: Parses standard XMLTV timestamps (`yyyyMMddHHmmss Z`, e.g., `20261214210000 +0700`) to UTC epoch milliseconds, applying channel/playlist `tvg-shift` minutes.
- **Channel Matching Strategy**:
  1. Exact case-insensitive match on `ChannelEntity.tvgId` == `<programme channel="...">`.
  2. Fallback match on normalized `ChannelEntity.tvgName` / `name` against XMLTV `<display-name>` if `tvgId` is empty.
- **Retention**: Skip inserting programs whose `endEpochMs` is already older than `now - 24h`.

---

## 4. Performance, Memory & Error Tolerance

- **Streaming I/O**: Use `BufferedReader` (e.g., `64 KB` buffer) over `InputStream` so a `20 MB` M3U or `80 MB` XMLTV file uses constant heap memory.
- **Chunked DB Writes**: Accumulate parsed entities in batches of `500` `[TBD]` and flush inside a single `RoomDatabase.withTransaction` block.
- **Malformed Line Tolerance**:
  - Invalid `#EXTINF` attributes or unparseable `tvg-chno` values log a warning and fall back to defaults without aborting the import.
  - Blank lines and unknown `#EXT*` comments are safely ignored.
  - If a playlist yields `0` valid stream URLs, abort the transaction so existing playlists are not overwritten, and return a structured error summary to the UI.
