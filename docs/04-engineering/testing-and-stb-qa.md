# Testing & STB QA Matrix — AEXTube

## 1. Automated Testing Strategy

| Test Layer | Scope & Tools | Key Assertions |
| :--- | :--- | :--- |
| **Unit Tests** (`test/`) | M3U/KODIPROP/EXTVLCOPT parser, XMLTV parser, ClearKey hex->JWK converter, Reconnect backoff logic. | Malformed line tolerance, pipe-header override precedence, gzipped XMLTV parsing, timezone `tvg-shift` math. |
| **Database Tests** (`androidTest/`) | Room DAOs, foreign-key cascades, index query speed, schema migrations. | 10,000-channel batch insert speed; EPG time-window query correctness; `WATCH_HISTORY` 50-row cap; cascade delete on playlist removal. |
| **UI & Focus Tests** (`androidTest/`) | Compose TV `createComposeRule()` + `performKeyInput` (D-Pad Left/Right/Up/Down/Center/Back). | Focus never gets trapped; Channel Drawer (incl. Favorites/Recent) & EPG Grid respond strictly to D-Pad events; PIN modal blocks locked playback; Sleep Timer cancel/extend works. |

---

## 2. Real-Device STB QA Matrix

Because emulators do not accurately represent hardware `MediaCodec` quirks, `DocumentsUI` omissions, or 1GB RAM pressure, every release candidate must be verified on physical STBs:

| Tier | Representative Hardware | Android / ABI | Key Verification Focus |
| :--- | :--- | :--- | :--- |
| **Legacy 1GB STB** | Fiberhome HG680P / ZTE B860H / Amlogic S905X | Android 6.0 / 7.1 (`armeabi-v7a`) | Cold start, 10k M3U import without OOM, USB fallback browser, FFmpeg AC3/DTS audio, Compose frame pacing. |
| **Mid-Range TV Box** | Xiaomi Mi Box S / Android TV 9–11 (2GB RAM) | Android 9–11 (`armeabi-v7a` / `arm64-v8a`) | LAN QR upload over Wi-Fi, EPG Grid smooth scrolling, Auto-Boot (`SYSTEM_ALERT_WINDOW` prompt on API 29+). |
| **Modern Google TV** | Chromecast with Google TV / Android TV 12–14 | Android 12–14 (`arm64-v8a`) | Widevine L1/L3 playback, SAF file picker, Leanback launcher icon visibility, 4K HEVC hardware decode. |

---

## 3. Stream & Edge-Case Test Vectors

- [ ] **HLS (`.m3u8`)**: Multi-variant adaptive stream + audio/subtitle track switching.
- [ ] **MPEG-DASH (`.mpd`) + ClearKey**: Both `kid:key` hex format and inline JWK JSON in `#KODIPROP`.
- [ ] **MPEG-DASH (`.mpd`) + Widevine**: License URL with custom pipe-delimited `Authorization` / `User-Agent` headers.
- [ ] **MPEG-TS (`.ts`)**: Raw broadcast TS with **AC3 / E-AC3 / DTS / MP2** audio (verifying FFmpeg extension output).
- [ ] **Custom HTTP Headers**: Stream requiring `#EXTVLCOPT:http-user-agent` + `http-referrer` or `|User-Agent=...&Referer=...`.
- [ ] **Large Playlist Stress**: `10,000+` channels M3U + `50 MB` `.xml.gz` EPG file on 1GB RAM STB.
- [ ] **Network Drop Recovery**: Disconnect Wi-Fi/Ethernet mid-playback for 5 seconds, reconnect, and verify automatic backoff recovery.
- [ ] **USB Removal**: Unplug USB drive after import and confirm cached playlist in Room continues working offline.
- [ ] **Recent Channels & Quick Recall**: Watch Channel A (>3s) -> Channel B (>3s) -> press `LAST_CHANNEL` and verify instant swap back to A; confirm Recent tab ordering.
- [ ] **Sleep Timer**: Set short test timer, verify 60s countdown warning toast, Extend +15m, and clean Media3 release on expiration.

---

## 4. Performance & Memory Sign-Off Checklist

- [ ] Release APK (`armeabi-v7a` split) size within `[TBD]` budget (e.g., `< 25 MB`).
- [ ] Peak PSS memory (`adb shell dumpsys meminfo <pkg>`) `< 220 MB` `[TBD]` during playback + EPG Grid open on 1GB RAM device.
- [ ] Zero `StrictMode` disk/network violations on Main Thread during zapping or EPG scrolling.
- [ ] Numeric `0–9` zapping, `CH+`/`CH-`, and `BOOT_COMPLETED` auto-resume verified with physical IR/Bluetooth TV remote.
