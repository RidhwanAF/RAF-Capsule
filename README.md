# RAF Capsule OS

<p align="center">
  <strong>🌐 Language:</strong>
  <a href="README.md"><strong>English</strong></a> •
  <a href="README-in.md">Bahasa Indonesia</a> •
  <a href="README-ja.md">日本語</a> •
  <a href="README-ko.md">한국어</a> •
  <a href="README-zh.md">简体中文</a> •
  <a href="README-es.md">Español</a>
</p>

<p align="center">
  <strong>Dynamic Camera Cutout Capsule &amp; Interactive Status Overlay for Android 13–17</strong><br/>
  Built with Kotlin 2.x • Jetpack Compose • Material 3 Expressive • Navigation 3 • AGSL Shaders • Shizuku • Clean Architecture
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Version-v1.10.0-1976D2" alt="Version v1.10.0" />
  <img src="https://img.shields.io/badge/Min%20SDK-33%20(Android%2013)-3DDC84?logo=android&logoColor=white" alt="Min SDK 33" />
  <img src="https://img.shields.io/badge/Target%20SDK-37%20(Android%2017)-0078D7?logo=android&logoColor=white" alt="Target SDK 37" />
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose%20M3%20Expressive-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/Languages-14%20Locales-9C27B0" alt="14 Languages" />
</p>

<p align="center">
  <a href="#visual-showcase">Visual Showcase</a> •
  <a href="#core-features">Core Features</a> •
  <a href="#installation">Installation</a> •
  <a href="#step-3--grant-permissions">Permissions, Shizuku &amp; ADB</a> •
  <a href="https://github.com/RidhwanAF/RAF-Capsule/releases/latest">Download APK</a> •
  <a href="#architecture">Architecture</a>
</p>

**RAF Capsule OS** transforms your phone's front camera cutout into a fluid, 1:1 hardware-aligned interactive capsule in both **Portrait and Landscape** orientations, powered by VSYNC-coupled spring physics, real-time AGSL neuron glow shaders, whisper-light continuous haptics, and a pure-Kotlin state coordinator. It includes an isolated **Interactive Simulation** sandbox powered by the exact same pixel-level VSYNC spring solver (`CapsuleSpringAxis` + deferred layout pass) so every gesture, scrub-to-coast velocity handoff, glow effect, and notification layout runs identically to the live overlay without touching system settings.

---

## Visual Showcase

### Live Capsule Interactions (Recorded on Pixel 9 Pro)

<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/media/media-player.gif" alt="Media Player, Live Clock/Date & Audio Switcher" width="100%" /><br/>
      <strong>Media Player, Live Clock &amp; Audio Switcher</strong>
    </td>
    <td align="center" width="50%">
      <img src="docs/media/media-lyrics.gif" alt="Live Synced Lyrics (LRC)" width="100%" /><br/>
      <strong>Live Synced Lyrics (LRC &amp; Online Fetch)</strong>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="docs/media/separated-bubble.gif" alt="Separated Status Bubble & Liquid Morph" width="100%" /><br/>
      <strong>Separated Status Bubble &amp; Liquid Morph</strong>
    </td>
    <td align="center" width="50%">
      <img src="docs/media/now-brief.gif" alt="Now Brief Quick Hub" width="100%" /><br/>
      <strong>Now Brief Quick Hub</strong>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="docs/media/notification-swipe.gif" alt="Scrollable Notifications & Swipe-to-Dismiss" width="100%" /><br/>
      <strong>Rounded Notifications &amp; Swipe-to-Dismiss</strong>
    </td>
    <td align="center" width="50%">
      <img src="docs/media/incoming-call.gif" alt="Incoming Call Auto-Expand" width="100%" /><br/>
      <strong>Incoming Call Auto-Expand &amp; Neuron Border</strong>
    </td>
  </tr>
  <tr>
    <td align="center" colspan="2">
      <img src="docs/media/volume-mixer.gif" alt="Redesigned M3 Expressive Volume Mixer" width="50%" /><br/>
      <strong>Redesigned M3 Expressive Volume Mixer</strong>
    </td>
  </tr>
</table>

### Landscape Mode Features

| Feature | Landscape Behavior |
|---|---|
| **Side-Bezel Compact Pill** | Anchors vertically beside the rotated camera cutout with compact vertical icons &amp; badges |
| **Vertical Separated Bubble** | Follows the camera side with vertical dot indicators &amp; vertical swipe cycling |
| **Full-Height Expanded Cards** | Expands full height with symmetric padding, horizontal blur gradient &amp; Flashlight compact square exception |
| **Natural Landscape Gestures** | Swipe horizontally to expand/collapse and swipe vertically to switch active cards or media sessions |
| **Camera-Flanking Live Bar** | Displays app icon/name and live clock with seconds + clickable Calendar date with rotation-aware cutout padding |

### App Screens & Configuration

<table>
  <tr>
    <td align="center" width="25%">
      <img src="docs/media/home-dashboard.png" alt="Home Dashboard & Live Capsule" width="100%" /><br/>
      <strong>Home Dashboard</strong>
    </td>
    <td align="center" width="25%">
      <img src="docs/media/permissions-hub.png" alt="Full-Screen Permissions, Shizuku & ADB Hub" width="100%" /><br/>
      <strong>Permissions &amp; Shizuku Hub</strong>
    </td>
    <td align="center" width="25%">
      <img src="docs/media/customization-preview.png" alt="Live Customization & Cutout Preview" width="100%" /><br/>
      <strong>Live Cutout Preview</strong>
    </td>
    <td align="center" width="25%">
      <img src="docs/media/app-settings-languages.png" alt="Dynamic Theme & 14 Languages" width="100%" /><br/>
      <strong>Theme &amp; 14 Languages</strong>
    </td>
  </tr>
</table>

> **Tip:** Open [`CapsuleShowcasePreviews.kt`](presentation/src/main/kotlin/com/raf/capsuleos/presentation/preview/CapsuleShowcasePreviews.kt) in Android Studio to inspect live Jetpack Compose `@Preview` screens and capsule states directly in the editor.

---

## Core Features

### 3-State Dynamic Cutout Capsule (Portrait & Landscape)
- **State 1 — Cutout Anchor Ring**: 1:1 hardware camera cutout ring with clockwise battery-level progress arc, charging particles, and automatic cutout calibration (`Left`, `Center`, `Right` + fine `dp` offset tuning).
- **State 2 — Compact Pill (Horizontal in Portrait, Vertical in Landscape)**: Asymmetric pill for active media, notifications, volume, charging, timers, Bluetooth connections, and periodic 1-minute notification summaries.
- **State 3 — Frosted Expanded Card**: Concentric display-corner rounded card (with customizable expanded corner roundness `0–56 dp` or hardware Auto-Detect), behind-window blur gradient, VSYNC spring physics, and 1:1 finger-tracked scrub-to-expand/collapse.
- **Full Landscape Mode**: Optional toggle that anchors the capsule to the rotated camera bezel with a vertical compact pill, vertical separated status bubble with vertical page dots, full-height expanded cards (except Flashlight's compact square), horizontal expand/collapse gestures, vertical card/session swiping, and rotation-aware camera-flanking top bar.
- **Camera-Flanking Live Bar**: Uses the space beside the camera cutout in State 3 to show the active app/feature icon + name on the start flank and a live ticking clock (with seconds) + clickable full date with Calendar shortcut on the end flank.
- **AGSL Shaders**: Hardware-accelerated [`NeuralBorderShader`](presentation/src/main/kotlin/com/raf/capsuleos/presentation/shader/NeuralBorderShader.kt) and [`OuterExpansionAuraShader`](presentation/src/main/kotlin/com/raf/capsuleos/presentation/shader/OuterExpansionAuraShader.kt) adapted for both Portrait and Landscape edges.

### Separated Status Bubble (Customizable Position)
- Displays up to **9 active system indicators** in an independent circular satellite bubble next to the main capsule (customizable **Left / Right** in Portrait, mapped cleanly to **Bottom / Top** in Landscape):
  - Flashlight, Mobile Hotspot, Live Activity / Timer, Airplane Mode, Do Not Disturb, Battery Saver, VPN, Silent / Vibrate, and Data Saver.
- Swipe across the bubble (or swipe inside its expanded card) to cycle active indicators, or tap to smoothly merge and expand directly into its control card.

### Media Player, Beat-Reactive Visualizer, Live Lyrics & Redesigned Volume Mixer
- **Beat-Reactive Audio Visualizer (Zero Third-Party)**: Uses Android's first-party `Visualizer` (`audioSessionId = 0`) + 32-bit hardware `MEASUREMENT_MODE_PEAK_RMS` compensated via `AudioManager.getStreamVolumeDb` + pure Kotlin FFT 3-band analysis (`bass`, `mid`, `high`, `beatPulse`) with true equalizer-style proportionality — relaxing music stays gentle while punchy beats surge across the **State 3 Expanded Card** (AGSL wave backdrop, border neuron, outer screen aura, contained studio album frame, spinning M3 cookie) and **State 2 / State 1 Compact Surfaces** (`Horizontal Pill`, `Camera Ring`, `Album Card`, and live 3-band EQ bars).
- **Multi-Session Media Carousel**: Horizontal pager in Portrait and edge-to-edge vertical pager in Landscape with album-art color extraction, animated waveform visualizer, centered landscape layout that smoothly glides upward when synced lyrics open, and Audio Output Switcher.
- **Synced Lyrics (`LRC`)**: Toggleable line-by-line lyrics synced to playback position when supported by the active media session or fetched online via LRCLIB.
- **Redesigned Volume Mixer**: Frosted M3 Expressive stream tiles (Media, Ring, Alarm, Call, Notification) with tap-to-mute icon badges, live percentage readouts, whisper-light continuous-haptic sliders, and a full-width segmented Ring / Vibrate / Silent control bar.

### Messaging, Now Brief, Gestures & OEM Stability
- **Smart Notifications**: Dynamic tall card with inline photos/GIFs/WebP stickers, directional scroll gradients, inline Quick Reply (`RemoteInput`), and elastic swipe-to-dismiss.
- **Now Brief Quick Hub**: Live weather, battery/charging wave fill, next alarm, flashlight toggle, volume/ringer controls, adaptive brightness slider, lock screen button, and tap-to-open notification shade — optimized cleanly into a single-column Bento layout in Landscape.
- **Per-Card Gestures & Whisper-Light Haptics**: Configure global and per-card Double-Tap and Long-Hold actions, paired with ultra-gentle continuous waveform haptics for sliders and scrubbing.
- **Dedicated Permissions Hub + Shizuku + Xiaomi HyperOS Support**: Full-screen Permissions screen with one-tap **Shizuku** `WRITE_SECURE_SETTINGS` granting, step-by-step **ADB** copy card, and Xiaomi/Redmi/POCO-only MIUI/HyperOS crash guards & AutoStart/Battery/Background-Popup shortcuts (zero behavioral changes on Pixel devices).
- **Material 3 Expressive & 14 Languages**: Dynamic Color or Monochrome themes (`System`, `Light`, `Dark`) and searchable per-app localization across 14 languages synced with Android System App Info.

### Pro Features, Live Market Ticker, App Shortcuts & In-App Updater (v1.6.0)
- **Smooth AGSL Shaders**: Upgraded shaders with 2D simplex noise, analytical `dp`-space dot neurons, linear-color blending (`layout(color) uniform half4`), and IGN dithering.
- **Quick Hub Utilities**: Built-in **Media Sleep Timer** (`15 / 30 / 60 min` auto-pause) on the media player.
- **Per-App Notification Rules**: Customize expansion behavior per app (`Default`, `VIP Auto-Expand`, `Compact Only`, `Muted`).
- **JSON Settings Backup & Restore**: Export or restore all capsule preferences as a portable JSON file via Android Storage Access Framework (SAF) — zero storage permissions.
- **Live Market Price Ticker (Default OFF)**: Public keyless feeds across **Metals** (`GC=F` Gold, `SI=F` Silver defaults), **Crypto** (Binance WebSocket `wss://data-stream.binance.vision`), **US Stocks**, and **Indices & FX** (Yahoo Finance 30 s polling) — never connects when disabled or empty. Filter by category tabs, verify custom symbols live before adding, select up to **10 symbols** with `4.5 s` pill auto-rotation, edge-to-edge scrollable chip switcher inside State 3, smooth animated cubic Bézier chart, **1-finger tap-and-hold scrub crosshair**, and **2-finger ruler (`Δ Price`, `Δ %`, `Δ Time`)** with haptics.
- **Swipeable App Shortcuts Card**: Slide horizontally on the camera pill (or tap the **App Shortcuts** button in Now Brief) to open up to **10 apps in at most 2 rows** configured from a dedicated customization screen.
- **Safe In-App Auto-Updater (GitHub Releases)**: Zero-server updater driven by `update-manifest.json` on GitHub Releases. Downloads continue inside the singleton/overlay service with a **Live Activity progress bar** even after closing the app. Protected by HTTPS host allowlisting, anti-downgrade `versionCode` + `minSdk` checks, streaming **SHA-256 checksum**, and **APK signing certificate SHA-256 pinning** before handing off to Android's package installer via scoped `FileProvider`.

### UX Polish, Shared Transitions, Multi-Asset Markets & Menu Help (v1.7.0)
- **Pro Feature Shared-Element Transitions**: Pro Feature screens (*Notification Rules*, *Live Market Ticker*, *App Shortcuts*) smoothly morph from their Setup Hub cards via `SharedTransitionLayout` / `sharedBounds`.
- **Media Player Seekbar & Working Sleep Timer**: Enlarged `38 dp` wavy & capsule seekbars with crisp thumb growth, plus a working **moon sleep timer** cycling **`Off → 15m → 30m → 60m → Off`** with live countdown minutes and brief `Off` confirmation in both Portrait and Landscape.
- **Streamlined Now Brief**: Removed stopwatch & sleep buttons, added a dedicated **App Shortcuts** launcher button above the volume slider, and added a direct **Volume Mixer** expand trigger (matching volume-key tap-to-expand).
- **Live Market Categories & Validation**: Added category filter tabs (`All`, `Metals`, `Crypto`, `US Stocks`, `Indices & FX`), pre-populated **Gold (`GC=F`)** and **Silver (`SI=F`)** defaults (while staying **OFF** by default), and added live symbol verification that rejects unavailable tickers with an on-screen explanation instead of blank rows.
- **Contextual `"?"` Help Guides**: Every screen menu now includes a TopAppBar `"?"` button opening a concise visual guide.

### Update Bubble, Themed App Icons, Slider Sync & Shortcut/Custom View Polish (v1.10.0)

- **Update Available Separated Status Bubble**: Surfaces `AppUpdateState.Available` in the detached status bubble (toggleable via **App Update** inside Separated Status Bubble settings, default ON). Tapping opens a compact State 3 card showing the app icon, version, APK size, release notes preview, **Later**, and **Download Update**.
- **Material You Themed App Icons (Android 13+)**: Optional toggle (`useThemedAppIcons`, default OFF) in App Settings and Capsule Visuals tints every capsule app icon (App Shortcuts, satellite bubble, pills, flank bar, Notification, Call, Live Activity, and Update Available) with Material You colors using `AdaptiveIconDrawable.monochrome` + icon mask (duotone fallback). Media album artwork stays untouched.
- **Universal System Slider Sync**: Eliminates revert-and-jump glitches across Volume, Brightness, Torch Strength, Media Seekbar, and Now Brief sliders via repository echo guards (`350–400 ms`), optimistic `CapsuleSlider` commit hold windows (`380 ms` / `900 ms` media seek), and unconditional touch tracking.
- **App Shortcuts & Custom View Fixes**: Hardened category JSON persistence (DOM serialization + R8 keep rules + unreadable-data guard + atomic screen mutations), fixed dragged card shadow shape (`RoundedCornerShape(12.dp)`), removed extra icon background boxes in State 3, top-aligned shortcut rows, added 1:1 fingertip drag snapping on the YouTube-style category chip strip, added clear (`X`) icons inside every Custom View text field, and fixed mid-typing character reordering (`"ti"` → `"itme"`) with focus-guarded debounced buffers.
- **Locale & Landscape Polish**: State 3 top-right calendar date now follows the selected in-app locale (keeping time numeric), and Pro Feature landscape left columns received extra top padding so search bars never clip.

### Tactile Controls, Multi-Category Shortcuts, Notification History, Custom View & OEM Compatibility (v1.9.0)

- **Single-Haptic Tactile Controls & Clean Rotating Play Cookie**: Deduplicated press/release interactions (`60 ms` release dedup + `35 ms` press-to-release cooldown) eliminate double haptics across buttons and switches, switched media Previous/Next controls to `CapsuleTactileFilledTonalIconButton`, and moved cookie clipping onto the inner rotating layer so play/pause lobes never clip while rotating.
- **Multi-Category Drag-and-Drop App Shortcuts**: Organize up to **8 editable categories × 10 apps** with long-press drag-and-drop reordering in settings. When `> 1` category exists, the expanded capsule renders a `HorizontalPager` paired with a transparent YouTube-style chip strip and a draw-phase frosted liquid pill wrapping text width and tracking finger drag 1:1.
- **24-Hour Searchable Notification History**: Toggleable on-device history stored privately for up to 24 hours (`5 s` dedup, max `500` records), organized by app with timestamps, search, filter chips, Copy/Open/Delete actions, and Clear All confirmation.
- **Custom View (1 Slot)**: Configure a personalized horizontal pill (16 icons + short label) and expanded card (optional `PickVisualMedia` banner image, title, body, and up to **3 action buttons**: open link, open app, copy text, share text) with live preview.
- **HyperOS / Chinese OEM & Chinese Apps Compatibility**: Added direct `WindowManager.addView` overlay host on Chinese ROMs, `android:exported="true"` on services, Chinese app `<queries>`, NLS auto-rebind & zombie-binder detection, Xiaomi AppOps checks (`10021`/`10020`/`10008`), Android 13+ Restricted Settings guide, and Recents lock tips inside the upgraded `PermissionsScreen`.
- **Battery-Saving Live Market Schedule**: Added **Horizontal Display Schedule** (`Always`, `Every 10s`, `Every 15s`, `Every 30s`, `Every 1m`; default `Always`) that disconnects the WebSocket immediately whenever a periodic ticker is not actively shown.
- **UI Polish**: Added async loading indicators (`CapsuleLoadingContent`), taller live simulation & preview capsule containers, landscape 2-column Pro Feature screens, uniform top scroll-edge shadow gradients (`ScrollShadowViewport`), and arrow-right-only homescreen **Capsule Configuration** navigation cards.

### Idle Gestures, App Shortcuts Deep-Link, Media Glow & Animation Studio (v1.8.0)

- **Tap-to-Now Brief & Horizontal Carousel**: Tapping the idle camera-hole ring now opens **Now Brief** immediately. Short-holding or swiping horizontally enters the State 2 carousel starting on **Battery** first, then **App Shortcuts** (even when empty), followed by active items — auto-dismissing cleanly after your configured horizontal auto-collapse delay.
- **App Shortcuts Empty-State Deep-Link**: Expanding an empty App Shortcuts card displays an **Add Apps** button that collapses the overlay and opens RAF Capsule directly to the App Shortcuts customization screen via `singleTop` deep-link routing.
- **Shape-Conforming Media Glow & Beat-Driven Cookie**: `AlbumGlowRingShader` now uses a padded contour SDF that hugs rounded-square and circular artwork with zero hard clipping or competing scale jitter. The radial beat ripple from album art to card is removed, and the Material 3 play/pause cookie button only morphs shape on play/pause state while beat energy drives its rotation speed.
- **Calmer Shaders & Animation Studio**: Default entering/dismissing neuron border and outer aura speeds are tuned ~55% calmer for a silky Gemini pace. A new **Animation Studio** screen (accessible from the home dashboard with shared-bounds transitions and from Indicators & Media) lets you choose between 4 styles (**Gemini Flow**, **Soft Aurora**, **Starlight Dots**, **Minimal Edge**), tune speed, dot neuron density, inner/outer intensity, outer aura spread, enter/dismiss durations, and replay **Test Enter** / **Test Dismiss** live inside the mockup.

### AGSL Beat Sync Fix, Simplification, Pure M3 Tactile Feel & Live Market Polish (v1.7.1)
- **Fixed AGSL Shaders & Beat Sync**: Removed double time-dilation, continuously advected & twinkled dot neurons and chromatic ribbons from frame 0, restored beat-reactive silk waves & radial shockwave in the expanded media player, fixed outer/inner intensity fade clamps, and tuned `FftBeatAnalyzer` + `CapsuleBeatClock` for reliable kick detection over continuous basslines.
- **Simplified Settings**: Removed Tap-Sync Beat Calibrator, Smart Driving Mode, Per-Bluetooth-Device profiles, Glow Visual Presets, and Beat Sensitivity (legacy v1.6/v1.7 JSON backups remain import-compatible).
- **Pure Material 3 Expressive Tactile Feel**: Kept press/release haptics (`VirtualKey` / `GestureEnd`), spring scale compression, and `ToggleOn` / `ToggleOff` switch haptics while removing fake 3D specular rims, raised resting shadow overrides, and vertical drop offsets.
- **Live Market Hardening & Layout**: Added `ConnectivityManager` internet gating (`15 s` offline recheck), `45 s` WebSocket ping, `30 s` Yahoo polling, `500 ms` UI flush throttling, reconnect backoff up to `120 s`, immediate disconnect in QS/lock/fullscreen, and a `30 s` idle disconnect when occluded. Balanced the State 2 horizontal pill wings, raised the limit to **10 symbols**, and made State 3 symbol chips edge-to-edge scrollable while keeping chart padding intact.

---

## Installation

### Prerequisites
- **Android 13+ (API 33–37)** device (tested on Pixel 9 Pro / Android 17).
- **JDK 21** and **Android SDK Platform-Tools (`adb`)** (if building from source).

---

### Step 1 — Get the APK (Download Pre-built or Build from Source)

- **Fastest: Download Pre-built Signed Release APK**
  Grab the latest `app-release.apk` directly from [GitHub Releases](https://github.com/RidhwanAF/RAF-Capsule/releases/latest) and jump straight to [Step 2](#step-2--install-the-apk-on-your-device).

- **Or Build from Source**:
  1. Clone the repository:
     ```bash
     git clone https://github.com/RidhwanAF/RAF-Capsule.git
     cd RAF-Capsule
     ```
  2. Build Debug (no keystore required) or signed Release:
     ```bash
     # Debug APK (auto-signed with debug.keystore)
     ./gradlew assembleDebug

     # Release APK (requires signing keys in local.properties)
     ./gradlew :domain:test lintDebug assembleRelease
     ```

---

### Step 2 — Install the APK on Your Device

#### Method A: Install via ADB (Recommended)
```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```
*(Installing via `adb install` automatically bypasses Android 13+ Restricted Settings blocks for Accessibility & Notification Access.)*

#### Method B: Install via Phone File Manager (Sideload APK)
1. Tap the `.apk` file in **Files** and allow **Install unknown apps**.
2. Open **Settings → Apps → RAF Capsule OS → ⋮ → Allow restricted settings** to unlock Accessibility and Notification Listener toggles.

---

### Step 3 — Grant Permissions

Open **RAF Capsule OS** and tap **Open Permission Setup** (or **Manage**) to open the dedicated full-screen **Permissions & Setup** hub:

| Permission / Service | Purpose | Required? | Grant Method |
|---|---|---|---|
| **Accessibility Overlay** (`CapsuleAccessibilityService`) | Renders the `TYPE_ACCESSIBILITY_OVERLAY` capsule above the status bar & lock screen | **Required** | In-app Permissions Hub or ADB |
| **Notification & Media Listener** (`CapsuleNotificationListenerService`) | Reads active `MediaSession` tracks, notifications, inline attachments & live activities | **Required** | In-app Permissions Hub or ADB |
| **`WRITE_SECURE_SETTINGS`** | Suppresses duplicate system heads-up popup banners while notifications appear in the capsule | Optional (Recommended) | **Shizuku (1-Tap, No PC)** or **ADB** |
| **`WRITE_SETTINGS`** | Enables Brightness slider & Adaptive Brightness toggle in Now Brief | Optional | In-app Permissions Hub or ADB |
| **`RECORD_AUDIO`** | Powers the real-time Beat-Reactive Audio Visualizer on global output mix (`Visualizer(0)`) | Optional | In-app Permissions Hub or ADB |
| **Do Not Disturb Policy** | Allows cycling into full Silent mode from Now Brief & Volume Mixer | Optional | In-app Permissions Hub or ADB |
| **`BLUETOOTH_CONNECT`** | Detects connected Bluetooth headphones/accessories and reported battery level | Optional | In-app Permissions Hub or ADB |
| **`ACCESS_COARSE_LOCATION`** | Uses coarse location with Open-Meteo for local weather in Now Brief | Optional | In-app Permissions Hub or ADB |
| **`REQUEST_INSTALL_PACKAGES`** | Hands verified GitHub Releases APK updates to Android's system package installer via scoped `FileProvider` | Optional | Runtime "Install unknown apps" prompt |
| **Xiaomi / HyperOS AutoStart & Battery** *(Xiaomi/Redmi/POCO only)* | Prevents MIUI/HyperOS from stopping the Accessibility overlay in the background | Xiaomi Only | One-tap shortcuts in Permissions Hub |

#### Option 1: Grant `WRITE_SECURE_SETTINGS` in One Tap via Shizuku (No PC)
1. Install and start [Shizuku](https://shizuku.rikka.app/) via Android **Wireless Debugging**.
2. In **RAF Capsule OS → Permissions & Setup**, tap **Authorize Shizuku** → **Grant via Shizuku**.

#### Option 2: Grant via ADB Command
```bash
adb shell pm grant com.raf.capsuleos android.permission.WRITE_SECURE_SETTINGS
adb shell pm grant com.raf.capsuleos android.permission.RECORD_AUDIO
adb shell appops set com.raf.capsuleos RECORD_AUDIO allow
adb shell appops set com.raf.capsuleos SYSTEM_ALERT_WINDOW allow
```

---

### Reset Android Settings to Default (Before Uninstalling)

RAF Capsule OS can suppress Android's native floating heads-up notification popups (`heads_up_notifications_enabled = 0`) while active so notifications appear cleanly inside the capsule. Before uninstalling the app (or if system notification popups do not appear after uninstalling), restore Android defaults via ADB:

```bash
# Re-enable system floating heads-up notification popups
adb shell settings put global heads_up_notifications_enabled 1

# (Optional) Restore default status bar icons if previously modified
adb shell settings delete secure icon_blacklist
```

*(Tip: Turning off **Suppress System Heads-Up** or pausing/disabling the Accessibility Service inside the app before uninstalling also restores this setting automatically.)*

---

## Architecture

RAF Capsule OS follows strict multi-module **Clean Architecture + MVVM**:

```text
CapsuleOS/
├── app/            # Application entry point, MainActivity, Hilt root, ShizukuProvider, FileProvider & manifest
├── domain/         # Pure Kotlin business logic (zero android.* dependencies)
│   ├── audio/      # Pure Kotlin FFT & onset beat analyzer
│   ├── backup/     # CapsulePreferencesJsonCodec (portable JSON export/import)
│   ├── coordinator/# IslandStateCoordinator priority stack, market/shortcut rotation, timers & gestures
│   ├── model/      # CapsuleUiState, CapsuleContent, MarketModels, UtilityModels, AppUpdateModels, LrcLyricsParser
│   └── repository/ # Pure repository interfaces
├── data/           # Android platform implementations & Hilt bindings
│   ├── hardware/   # Torch, Volume, Brightness, Bluetooth repositories
│   ├── market/     # BinanceMarketTickerRepositoryImpl (OkHttp 5 WebSocket + REST klines cache)
│   ├── media/      # CapsuleNotificationListenerService, AudioVisualizer & MediaSessionRepositoryImpl
│   ├── settings/   # DataStore Preferences persistence
│   ├── statusbar/  # StatusBarIconControllerImpl (heads-up suppression via WRITE_SECURE_SETTINGS)
│   ├── system/     # SystemEventsRepositoryImpl (Battery, Calls, Hotspot, Weather, System toggles)
│   └── update/     # AppUpdateRepositoryImpl (GitHub Releases manifest, SHA-256 & cert pinning)
└── presentation/   # Jetpack Compose UI, Navigation 3, AGSL Shaders & Accessibility Overlay host
    ├── capsule/      # CapsuleAccessibilityService, CapsuleOverlayController, Portrait & Landscape cards
    ├── profeatures/  # Notification Rules, Market Ticker, App Shortcuts, Notification History & Custom View screens
    ├── permissions/  # Full-screen PermissionsScreen with Shizuku, ADB & HyperOS/Chinese OEM validation
    ├── shader/       # Upgraded AGSL shaders (simplex noise, analytical dot neurons, dithering)
    ├── setup/        # Home Dashboard & modular M3 Expressive configuration cards
    ├── customization/# Dedicated section screens with real-time interactive mockup
    ├── simulation/   # Isolated interactive sandbox (SimulationViewModel & CapsulePhoneMockup)
    ├── appsettings/  # Theme polarity, 14-language selector, JSON SAF Backup & In-App Updater
    └── preview/      # Jetpack Compose @Preview showcase definitions
```

### Toolchain & Libraries (v1.9.0)
- **Gradle `9.9.4`** • **AGP `9.5.3`** • **Kotlin `2.4.21`** • **KSP `2.3.16`**
- **Compose BOM `2026.12.00`** • **Material 3 `1.5.0`** • **Navigation 3 `1.2.2`**
- **Dagger Hilt `2.61`** • **OkHttp `5.5.1`** • **`kotlinx-serialization-json:1.13.0`**
- **Coroutines `1.11.0`** • **DataStore `1.3.0`** • **Shizuku `13.1.5`**

### Verification Commands

```bash
./gradlew :domain:test
./gradlew lintDebug
./gradlew assembleRelease
```
