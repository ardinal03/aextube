# Security & Privacy Policy

## Privacy & Security Model

**AEXTube** is designed as a **100% client-only, API-free, zero-telemetry** Android TV IPTV player:

- **Zero Telemetry & Zero Cloud Accounts:** AEXTube does not include analytics SDKs, ad networks, crash trackers, or external cloud accounts. All playlists, EPG schedules, favorites, and settings stay strictly inside local Room SQLite and Jetpack DataStore on your TV/STB.
- **Hardened LAN Companion Upload (`NanoHTTPD`):**
  - Only runs transiently while the LAN Upload dialog is open and auto-stops on close or inactivity.
  - Binds exclusively to local private LAN interfaces (`RFC1918`) and requires a per-session randomized bearer token embedded in the QR pairing URL.
  - Enforces strict pre-parse payload limits (`64 KB` JSON, `50 MB` M3U/EPG uploads) and cleans up scoped temporary upload files automatically.
- **Streaming Parser Safety:** `M3uParser` and `XmltvParser` stream directly off I/O buffers with `BoundedInputStream` GZIP-bomb protection (`50 MB` decoded ceiling) and zero-allocation date parsing to protect low-RAM STBs from malformed inputs.
- **Parental Control Storage:** The 4-digit Parental Control PIN is stored as a salted `SHA-256` digest rather than plaintext.
- **Cleartext Stream Playback (`usesCleartextTraffic="true"`):** Required solely because many public FTA broadcasts, local LAN tuners (HDHomeRun / TVHeadend / udpxy), and standard IPTV playlists still serve streams over `http://`. AEXTube itself never transmits user credentials or personal data over cleartext HTTP.
- **Backup Disabled (`allowBackup="false"`):** Prevents Android ADB/cloud auto-backup from extracting local playlists or parental PIN hashes.

## Supported Versions

| Version | Supported |
| :--- | :---: |
| `1.0.x` | Yes |
| `< 1.0.0` | No — please upgrade to the latest GitHub Release |

## Reporting a Vulnerability

Please **do not** open a public GitHub Issue for security or privacy vulnerabilities.

Instead, report vulnerabilities privately via **GitHub Security Advisories** (*Report a vulnerability* in the repository's **Security** tab).

Please include:
- A clear description of the issue and potential impact.
- Reproduction steps or proof-of-concept (e.g., malformed M3U/XMLTV sample or LAN server request).
- AEXTube version, Android TV / STB model (e.g., HG680P, B860H, Google TV), and Android API level.

We aim to acknowledge reports within 72 hours and coordinate a fix before public disclosure.
