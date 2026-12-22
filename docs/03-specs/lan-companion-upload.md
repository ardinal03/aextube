# LAN Companion Upload & USB Ingestion Specification — AEXTube

## 1. LAN QR Companion Upload Flow

To eliminate tedious URL typing on a TV remote, AEXTube embeds a lightweight local HTTP server (**NanoHTTPD**, ~50KB) that runs **only while the user is on the LAN Upload screen**.

```mermaid
sequenceDiagram
    actor User as "User (Phone Browser)"
    participant TV as "AEXTube (Android TV)"
    participant Server as "Embedded LAN HTTP Server"
    participant Parser as "M3U / XMLTV Parser"

    TV->>Server: "Start server on LAN IPv4 + random port + ephemeral token"
    TV->>TV: "Render QR Code: http://192.168.1.45:8472/?token=a8f3c1"
    User->>TV: "Scan QR Code with phone camera"
    User->>Server: "GET /?token=a8f3c1"
    Server-->>User: "Return self-contained HTML/JS upload page"
    User->>Server: "POST /upload/m3u (multipart file) or POST /import/url"
    Server->>Parser: "Stream uploaded bytes / fetch URL -> Room DB"
    Parser-->>Server: "Import Result (channel count / error)"
    Server-->>User: "200 OK JSON status"
    Server-->>TV: "Emit ImportSuccess event -> Navigate to Player"
    TV->>Server: "Stop server immediately on screen exit"
```

---

## 2. Embedded HTTP Server Endpoints

All mutating endpoints require the session `token` (via query parameter or `X-AEXTube-Token` header).

| Method & Path | Purpose | Request / Response |
| :--- | :--- | :--- |
| `GET /` | Serve embedded single-page HTML UI | Validates `?token=...`; returns lightweight responsive mobile web form (no external CDN assets). |
| `POST /upload/m3u` | Upload local `.m3u`/`.m3u8` file from phone | `multipart/form-data` (`name`, `file`, optional `epgUrl`); streams directly to temp file/parser. |
| `POST /upload/epg` | Upload local `.xml`/`.xml.gz` EPG file | `multipart/form-data` (`file`); streams directly to `XmlPullParser` for the active playlist. |
| `POST /import/url` | Push an M3U or EPG URL from phone clipboard | JSON `{ "type": "m3u" \| "epg", "name": "...", "url": "https://..." }`. |

---

## 3. Security & Lifecycle Boundaries

| Control | Specification |
| :--- | :--- |
| **Strict Lifecycle** | Server starts when entering `LanUploadScreen` and stops immediately in `onCleared()` / `DisposableEffect.onDispose`. |
| **Network Binding** | Enumerates active non-loopback IPv4 interfaces (`wlan0`, `eth0`). Never binds if no LAN interface is active. |
| **Ephemeral Session Token** | Generates a fresh random 6–12 character alphanumeric token per session; rejects unauthorized requests with `403 Forbidden`. |
| **Payload Size Guard** | Enforces max upload limit (e.g., `50 MB` for M3U, `150 MB` for XMLTV `[TBD]`) to protect 1GB RAM devices. |
| **Inactivity Timeout** | Auto-shuts down the server after `10 minutes` `[TBD]` of no HTTP activity with a "Restart Server" button on TV. |

---

## 4. Local Storage & USB Ingestion

Android TV and legacy AOSP STBs vary widely in how they expose external USB drives:

1. **Primary Path (Storage Access Framework)**: Launch `Intent(Intent.ACTION_OPEN_DOCUMENT)` filtered for `*/*` (since many STBs do not register `.m3u`/`.m3u8` MIME types properly, filter extensions in-app after selection).
2. **Legacy AOSP STB Fallback**: Many older Android 6/7 operator STBs strip `DocumentsUI`, causing `ActivityNotFoundException` on `ACTION_OPEN_DOCUMENT`.
   - Catch `ActivityNotFoundException` and fall back to an **in-app TV-friendly File Browser** scanning `Environment.getExternalStorageDirectory()` and mounted USB paths (`/storage/`, `/mnt/media_rw/` or `StorageManager.getStorageVolumes()`).
   - Request `READ_EXTERNAL_STORAGE` (on API <= 32) only when the fallback browser is triggered.
