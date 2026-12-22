# TV UX & D-Pad Keymap Specification — AEXTube

## 1. 10-Foot UI & Compose for TV Principles

- **Overscan Safe Margins**: Maintain at least `24dp–48dp` horizontal and `24dp–27dp` vertical safe padding on all fullscreen overlays and menus so legacy 720p/1080p TVs with overscan never clip focus rings.
- **AEX Ecosystem Visual Identity**: Shares AEXDeck's dark-slate glass palette (`#0D1017` SlateBg, `#151A24` SlateSurface, `#4F8CFF` AccentBlue, `#82B6FF` AccentSky), cached `aexAmbientBackdrop()` / `aexGlassSurface()` surfaces, **Ubuntu** UI typography, and **Ubuntu Mono** for channel numbers, numeric zap, timestamps, and media badges.
- **Unmistakable Focus & Dual Input**: Unified `TvFocusCard` handles both 5-way D-Pad (`OK`/Long-Press) and pointer/air-mouse clicks with crisp `AccentSky` focus rings and subtle `1.03x–1.05x` scale.
- **Icon-First Ergonomics**: Compact visual icon tiles across the Player OSD, Channel Drawer, Zap Banner, EPG toolbar, and Settings sidebar minimize reading effort at 3 meters.

---

## 2. Screen Inventory

| Screen | Purpose | Entry Trigger |
| :--- | :--- | :--- |
| **Splash / Auto-Resume** | Brief startup check; jumps straight to last channel or Onboarding. | App launch / `BOOT_COMPLETED` |
| **Onboarding / Add Playlist** | Import via **Playlist Hub**, LAN QR, USB/Local File, or Direct URL. | Empty DB or Settings -> Playlists |
| **Playlist Hub (Store)** | Hybrid `iptv-org` FTA catalog (Featured, Countries, Categories) + Custom `catalog.json` repos with 1-click Install / Watch / Remove. | Onboarding -> Playlist Hub or Settings -> Hub |
| **Fullscreen Player + OSD** | Video surface, Mini-EPG Zap Banner, Quick Settings OSD (Audio/Sub/Aspect/Buffer/Sleep Timer). | Default active state |
| **Channel Drawer** | Left-side translucent overlay showing **Favorites**, **Recent**, and playlist Groups & Channels without stopping playback. | `OK` / `DPAD_CENTER` in Player |
| **EPG Grid Guide** | Time-aligned multi-channel program guide with synopsis header. | `GUIDE` key or OSD -> EPG |
| **Search Overlay** | On-screen TV keyboard / D-Pad filter over active playlist channels. | `SEARCH` key or Drawer -> Search |
| **Settings & Managers** | Playlists, Hidden Groups/Channels, Playback & Sleep Timer, STB Boot/Resume, Parental PIN. | Drawer/OSD -> Settings |
| **Parental PIN Modal** | 4-digit D-Pad PIN entry dialog. | Selecting locked group/channel |

---

## 3. Remote Control / D-Pad Keymap

| Key / Button | Fullscreen Player (OSD Hidden) | Channel Drawer / EPG / Menus |
| :--- | :--- | :--- |
| **`DPAD_CENTER` / `ENTER`** | Open **Channel Drawer** | Select focused item; **Long-Press `OK`**: Open Channel Context Menu (Favorite / Hide / Lock) |
| **`DPAD_UP` / `DPAD_DOWN`** | Quick Zap Next / Previous Channel (`220ms` debounce for rapid surfing) | Move focus Up / Down (auto-previews group channels on focus) |
| **`DPAD_LEFT`** | **1-Press Quick Recall** (jump back to previous channel) | Move to Groups column or scroll EPG timeline left |
| **`DPAD_RIGHT`** | Open **Compact Player OSD** (EPG, Search, Audio, Sub, Aspect, Buffer, Sleep, Settings) | Move to Channels column or scroll EPG timeline right |
| **`CHANNEL_UP` / `CHANNEL_DOWN`** | Switch to Next / Previous visible channel + show Mini-EPG Zap Banner | Page Up / Page Down in channel list |
| **`KEYCODE_LAST_CHANNEL`** | **Quick Recall**: Toggle back to the previously watched channel | — |
| **`KEYCODE_0` – `KEYCODE_9`** | Append digit to **Numeric Zap Buffer** (jumps after `1500ms` or `OK`) | Type digits in PIN modal / URL fields |
| **`BACK`** | If OSD/Zap Banner visible -> hide it; else show "Press Back again to exit" toast (`2.5s` window) | Close overlay / navigate back one screen |
| **`INFO`** | Toggle **Mini-EPG Zap Banner** (Now/Next + resolution/codec badge) | Show full program synopsis (in EPG) |
| **`GUIDE`** | Open **EPG Grid Guide** | Close EPG Grid Guide |
| **`MENU`** | Open **Player OSD** / Settings shortcut | Open context options for focused item |

---

## 4. STB Power-User Behaviors

### Auto-Boot (`BOOT_COMPLETED`)
- Controlled by `auto_boot_enabled` in DataStore (default `false`).
- Uses a `BroadcastReceiver` listening for `android.intent.action.BOOT_COMPLETED` (and `QUICKBOOT_POWERON` for certain STBs).
- **Android 10+ (API 29+) Background Activity Launch Caveat**: On Android 10+, launching an Activity from `BOOT_COMPLETED` requires `SYSTEM_ALERT_WINDOW` ("Display over other apps") permission or device-owner/launcher status. The Settings toggle must check `Settings.canDrawOverlays(context)` on API 29+ and guide the user to grant it if enabled, while working out-of-the-box on Android 6–9 STBs.

### Last-Channel Auto-Resume
- On every successful channel play (`STATE_READY`), persist `last_channel_id` in DataStore.
- When `auto_resume_last_channel` is `true`, cold-starting AEXTube skips any home menu and immediately prepares Media3 with `last_channel_id`.

### Parental Control PIN
- Users set a 4-digit PIN in Settings (stored as a salted SHA-256 hash in DataStore).
- Locked groups or individual channels display a lock icon and require PIN verification before playback.
- Once unlocked, the session remains unlocked for `parental_unlock_minutes` (default `30 min`) or until app exit.

### Recent Channels & Quick Recall
- Every channel played for at least `3 seconds` (to ignore rapid channel-surfing skips) is recorded in `WATCH_HISTORY` and shifts the previous channel into `previous_channel_id`.
- Pressing `KEYCODE_LAST_CHANNEL` immediately swaps back and forth between the current and previous channel.
- A virtual **Recent** tab at the top of the Channel Drawer displays the last `30` watched channels sorted by `lastWatchedAt DESC`.

### Sleep Timer
- Accessible quickly from the **Player OSD** (`Off`, `15m`, `30m`, `45m`, `60m`, `90m`, `120m`) or **Settings -> Playback**.
- Shows a non-intrusive countdown toast `60 seconds` before expiration with a quick **Extend +15m / Cancel** action.
- On timeout, cleanly stops and releases Media3 playback and closes the player Activity so the STB/TV can enter system idle sleep.
