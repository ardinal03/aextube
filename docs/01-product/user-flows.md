# User Flows — AEXTube

All user journeys are designed for **10-foot Android TV navigation** using a standard TV/STB remote control (D-Pad, OK/Enter, Back, `CH+`/`CH-`, and optional `0–9` numeric keys).

---

## 1. First-Run Onboarding & Playlist Import

When AEXTube launches with no stored playlists, it presents a clean 3-option import screen (no login, no account creation).

```mermaid
flowchart TD
    A["App Launch (Empty State)"] --> B["Onboarding: Choose Import Method"]
    B --> C["Option 1: Scan QR Code (LAN Upload)"]
    B --> D["Option 2: Select Local / USB File"]
    B --> E["Option 3: Enter M3U URL"]

    C --> C1["Start Ephemeral LAN HTTP Server"]
    C1 --> C2["Display QR Code + Local IP URL"]
    C2 --> C3["Phone Uploads M3U / Pushes URL"]
    C3 --> F["Streaming M3U Parser -> Room DB"]

    D --> D1["Open System File Picker / Legacy USB Browser"]
    D1 --> D2["Select .m3u / .m3u8 File"]
    D2 --> F

    E --> E1["On-Screen Keyboard / Paste URL"]
    E1 --> E2["Download M3U Stream"]
    E2 --> F

    F --> G{"Import Validated (>0 Channels)?"}
    G -- "Yes" --> H["Auto-Launch First Channel Fullscreen"]
    G -- "No" --> I["Show Parse Error Summary & Retry"]
```

---

## 2. Live TV Playback & Fast Zapping

Once a playlist is active, AEXTube boots directly into fullscreen playback (or resumes the last watched channel).

### Remote Interaction Summary
1. **`CH+` / `CH-`** (or `DPAD_UP` / `DPAD_DOWN` when OSD is hidden): Immediately switches to the next/previous visible channel and briefly shows the **Mini-EPG Zap Banner** (3–5 seconds).
2. **Numeric Keys `0–9`**: Opens a floating digit buffer in the top-right corner (e.g., `12_`). After a `1500ms` timeout (or immediate `OK`), jumps directly to matching channel number (`tvg-chno` or index).
3. **Quick Recall (`LAST_CHANNEL`)**: Instantly toggles back to the previously watched channel.
4. **`OK` / `DPAD_CENTER`**: Opens the **Channel Drawer** on the left (including **Favorites** and **Recent** virtual groups, plus playlist Groups -> Channels) without interrupting background video.
5. **`DPAD_LEFT` / `DPAD_RIGHT`** (or `MENU` / `INFO`): Opens the **Player OSD** (Audio Track, Subtitle, Aspect Ratio, Buffer Profile, Sleep Timer, EPG Guide shortcut).

---

## 3. EPG Grid Guide Browsing & Channel Switching

```mermaid
sequenceDiagram
    actor User as "TV User (Remote)"
    participant Player as "Fullscreen Player"
    participant EPG as "EPG Grid Guide"
    participant DB as "Room DB (EPG Cache)"

    User->>Player: "Press GUIDE or select EPG in OSD"
    Player->>EPG: "Open EPG Grid (Video continues or PiP-in-UI)"
    EPG->>DB: "Query channels + programs for current 3h window"
    DB-->>EPG: "Return paginated channel/program rows"
    User->>EPG: "Navigate D-Pad Up/Down/Left/Right"
    EPG->>EPG: "Update focused program synopsis & time slot"
    User->>EPG: "Press OK on a currently airing channel"
    EPG->>Player: "Switch Media3 source to selected channel & close Guide"
```

---

## 4. Multi-Playlist, Favorites, Hiding & Parental PIN

1. **Multi-Playlist Switching**: From the Channel Drawer header or Settings -> **Playlists**, the user selects another imported M3U playlist. The active playlist ID updates in DataStore, and the Channel Drawer refreshes from Room.
2. **Favorites & Hiding Groups/Channels**:
   - Long-pressing `OK` on any channel in the Channel Drawer opens a compact context menu: **Add/Remove Favorite**, **Hide Channel**, **Lock with PIN**.
   - In **Settings -> Hidden Groups & Channels**, users can quickly toggle visibility of entire groups or unhide individual channels.
3. **Parental PIN Unlock**:
   - Selecting a locked group or channel triggers a **4-digit D-Pad PIN modal**.
   - Correct PIN unlocks the item for the current session (configurable timeout) and starts playback.
