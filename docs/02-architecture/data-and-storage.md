# Data & Storage Architecture — AEXTube

AEXTube persists all user data locally using **Room (SQLite)** for structured relational data and **Jetpack DataStore (Preferences)** for lightweight configuration flags.

---

## 1. Room Database Schema

```mermaid
erDiagram
    PLAYLIST ||--o{ CHANNEL_GROUP : "contains"
    PLAYLIST ||--o{ CHANNEL : "contains"
    CHANNEL_GROUP ||--o{ CHANNEL : "groups"
    CHANNEL ||--o| CHANNEL_OVERRIDE : "has"
    CHANNEL ||--o| WATCH_HISTORY : "tracks"
    CHANNEL ||--o{ EPG_PROGRAM : "airs"

    PLAYLIST {
        long id PK
        string name
        string sourceType
        string sourceUri
        string epgUrl
        long lastUpdatedAt
        int autoRefreshHours
        boolean isActive
    }

    CHANNEL_GROUP {
        long id PK
        long playlistId FK
        string name
        int sortOrder
        boolean isHidden
        boolean isLocked
    }

    CHANNEL {
        long id PK
        long playlistId FK
        long groupId FK
        int channelNumber
        string name
        string streamUrl
        string logoUrl
        string tvgId
        string tvgName
        int tvgShiftMinutes
        string userAgent
        string referrer
        string headersJson
        string drmType
        string drmLicenseKey
        string manifestType
    }

    CHANNEL_OVERRIDE {
        long channelId PK
        boolean isFavorite
        boolean isHidden
        boolean isLocked
    }

    WATCH_HISTORY {
        long channelId PK
        long playlistId FK
        long lastWatchedAt
    }

    EPG_PROGRAM {
        long id PK
        string tvgId
        string title
        string description
        string category
        long startEpochMs
        long endEpochMs
    }
```

---

## 2. Table Indices & Query Performance

To keep channel zapping and EPG Grid rendering responsive on slow eMMC storage (common on legacy STBs):

| Table | Indexed Columns | Purpose |
| :--- | :--- | :--- |
| `CHANNEL` | `(playlistId, groupId, channelNumber)` | Fast ordered loading for the Channel Drawer and `CH+`/`CH-` zapping. |
| `CHANNEL` | `(playlistId, tvgId)` | Fast EPG program matching during XMLTV import. |
| `CHANNEL` | `(playlistId, name)` | Fast local search across active playlist channels. |
| `CHANNEL_GROUP` | `(playlistId, sortOrder)` | Ordered group tabs in Channel Drawer (preserves M3U playlist order). |
| `EPG_PROGRAM` | `(tvgId, startEpochMs, endEpochMs)` | Instant Now/Next banner and 3-hour EPG Grid window queries. |
| `WATCH_HISTORY` | `(playlistId, lastWatchedAt DESC)` | Fast Recent Channels list and Quick Recall lookup (capped at last 30–50 items). |

### Cascade & Retention Rules
- Deleting a `PLAYLIST` cascades to its `CHANNEL_GROUP`, `CHANNEL`, `CHANNEL_OVERRIDE`, and `WATCH_HISTORY` rows.
- `EPG_PROGRAM` rows with `endEpochMs < (now - 24h)` are pruned automatically during each EPG sync or app startup maintenance pass to prevent database bloat.
- `WATCH_HISTORY` retains at most the latest `50` entries per playlist to keep storage minimal.

---

## 3. Jetpack DataStore Preferences Schema

| Key | Type | Default | Description |
| :--- | :--- | :--- | :--- |
| `active_playlist_id` | `Long` | `-1L` | Currently selected playlist ID. |
| `last_channel_id` | `Long` | `-1L` | Last played channel ID for auto-resume. |
| `previous_channel_id` | `Long` | `-1L` | Previously played channel ID for single-key Quick Recall. |
| `auto_boot_enabled` | `Boolean` | `false` | Launch AEXTube automatically on `BOOT_COMPLETED`. |
| `auto_resume_last_channel` | `Boolean` | `true` | Immediately play `last_channel_id` on app start. |
| `buffer_profile` | `String` | `"BALANCED"` | `LOW_LATENCY`, `BALANCED`, or `UNSTABLE_NET`. |
| `default_aspect_ratio` | `String` | `"FIT"` | `FIT`, `FILL`, `ZOOM`, `RATIO_16_9`, `RATIO_4_3`. |
| `sleep_timer_default_minutes` | `Int` | `0` | Last selected Sleep Timer preset (`0` = off; active timer is ephemeral per session). |
| `parental_pin_hash` | `String` | `""` | Salted SHA-256 hash of 4-digit PIN (empty = disabled). |
| `parental_unlock_minutes` | `Int` | `30` | Session unlock duration before re-prompting PIN. |
| `epg_refresh_interval_hours` | `Int` | `24` | Background URL playlist/EPG refresh cadence (`0` = manual only). |
| `zap_digit_timeout_ms` | `Int` | `1500` | Timeout before executing `0–9` numeric channel jump. |
| `custom_hub_repo_urls` | `Set<String>` | `emptySet()` | User-added custom `catalog.json` repository URLs for Playlist Hub. |
