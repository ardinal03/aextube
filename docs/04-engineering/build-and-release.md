# Build & Release Engineering — AEXTube

## 1. Toolchain & SDK Targets

| Parameter | Target / Value | Notes |
| :--- | :--- | :--- |
| **Language** | Kotlin `2.3.0` (KSP `2.3.0`) | Coroutines + Flow |
| **AGP / Gradle** | AGP `8.13.2` / Gradle `8.13` | Single `:app` module |
| **Compile / Target SDK** | `compileSdk 36`, `targetSdk 35` | Modern Android TV & Media3 APIs |
| **Min SDK** | `minSdk 23` (Android 6.0) | Confirmed: covers legacy Android 6–9 STBs and modern Android TV / Google TV |
| **Compose for TV** | Compose BOM `2025.11.01`, `androidx.tv:tv-material:1.0.1` | Pinned in `gradle/libs.versions.toml` |
| **Media3 + FFmpeg** | Media3 `1.9.0` + `org.jellyfin.media3:media3-ffmpeg-decoder:1.9.0+1` | Prebuilt `libffmpegJNI.so` for `armeabi-v7a` & `arm64-v8a` |

---

## 2. ABI Splits & Media3 FFmpeg Native Build

Legacy Android STBs (e.g., Fiberhome HG680P, ZTE B860H, older Amlogic S905X boxes) frequently run **32-bit `armeabi-v7a`**, whereas newer Google TV / Android TV boxes run **64-bit `arm64-v8a`**.

- **APK Splits Configuration**:
  - Enable `splits { abi { isEnable = true; include("armeabi-v7a", "arm64-v8a"); isUniversalApk = true } }` so sideload users can download a smaller architecture-specific APK or a universal fallback APK.
- **Media3 FFmpeg Extension**:
  - Uses prebuilt `org.jellyfin.media3:media3-ffmpeg-decoder:1.9.0+1` (aligned with Media3 `1.9.0`), bundling `libffmpegJNI.so` with software audio decoders for `ac3`, `eac3`, `dts`, `mlp`, `truehd`, `mp2`, `mp3`, `aac`, `vorbis`, `opus`, and `flac`. ABI splits strip unused desktop/x86 `.so` binaries automatically from release APKs.

---

## 3. AndroidManifest TV & Legacy STB Requirements

```xml
<!-- Required for sideload visibility on Android TV / Google TV launchers -->
<intent-filter>
    <action android:name="android.intent.action.MAIN" />
    <category android:name="android.intent.category.LAUNCHER" />
    <category android:name="android.intent.category.LEANBACK_LAUNCHER" />
</intent-filter>

<!-- Explicitly mark touchscreen & leanback NOT required so generic AOSP STBs can install -->
<uses-feature android:name="android.hardware.touchscreen" android:required="false" />
<uses-feature android:name="android.software.leanback" android:required="false" />
```

### Required Permissions
- `android.permission.INTERNET` (M3U/EPG/Hub URL fetch, stream playback, DRM license requests)
- `android.permission.ACCESS_NETWORK_STATE` / `ACCESS_WIFI_STATE` (LAN IP detection for QR upload & reconnect checks)
- `android.permission.WAKE_LOCK` (`C.WAKE_MODE_NETWORK` Wi-Fi/CPU keep-awake during Live TV playback)
- `android.permission.RECEIVE_BOOT_COMPLETED` (optional Auto-Boot feature)
- `android.permission.SYSTEM_ALERT_WINDOW` (optional, Android 10+ Auto-Boot launch capability)
- `android.permission.READ_EXTERNAL_STORAGE` (`maxSdkVersion="32"`, runtime-requested before opening legacy USB fallback browser)

Also declares `<uses-feature android:name="android.hardware.wifi" android:required="false" />` so Ethernet-only STBs can install cleanly.

---

## 4. R8 / ProGuard & Shrinking

Release builds must enable `isMinifyEnabled = true` and `isShrinkResources = true` to keep APK size and cold-start DEX load times minimal on 1GB RAM STBs:
- Keep rules required for:
  - Media3 FFmpeg JNI classes (`androidx.media3.decoder.ffmpeg.*`)
  - Kotlin Serialization / Gson models used in LAN JSON endpoints
  - NanoHTTPD reflection/socket classes (if applicable)

---

## 5. Sideload Release Pipeline

- **Versioning**: Semantic Versioning (`vMAJOR.MINOR.PATCH`), `versionCode` monotonically incremented per release.
- **Signing**: Release keystore stored outside git via local `keystore.properties` (see `keystore.properties.example`) or GitHub Actions Secrets; gracefully falls back to debug signing when absent.
- **Verified v1.0.0 Artifacts** (`app/build/outputs/apk/release/`):
  - `app-armeabi-v7a-release.apk` (`~6.1 MB` — 32-bit STBs like HG680P / B860H)
  - `app-arm64-v8a-release.apk` (`~6.2 MB` — 64-bit Android TV / Google TV / modern STBs)
  - `app-universal-release.apk` (`~11 MB` — universal fallback)
  - `checksums-sha256.txt`
