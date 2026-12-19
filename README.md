<div align="center">

<img src="docs/assets/hero-banner.jpg" alt="Swifra Browser Hero Banner" width="100%" />

# Swifra Browser

**Ultra-fast, privacy-first, open-source Android browser built with Jetpack Compose & Material 3.**  
*Kinetic Obsidian & Aurora — precision 60/120fps mobile browsing.*

[![Android](https://img.shields.io/badge/Platform-Android%208.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-100%25-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-22D3EE?style=for-the-badge&logo=jetpackcompose&logoColor=090D16)](https://developer.android.com/jetpack/compose)
[![License: MIT](https://img.shields.io/badge/License-MIT-6366F1?style=for-the-badge)](LICENSE)

</div>

---

## Feature Dashboard

| Module | Capability | Implementation | Status |
| :--- | :--- | :--- | :---: |
| **Core Browser Engine** | Fast WebView engine, omnibox, multi-tab management, gesture navigation | `AndroidWebViewEngine`, `BrowserScreen` | Active |
| **Built-in Ad Blocker** | Real-time ad & tracker request filtering for cleaner, faster page loads | `AdBlockEngine` | Active |
| **Unified Download Engine** | Multi-part background downloads with WorkManager & HLS (`.m3u8`) parser | `UnifiedDownloadEngine`, `DownloadWorker`, `HlsParser` | Active |
| **Smart Media Sniffer** | Detects playable web media streams with Play Store compliant blocklist | `VideoSnifferScript`, `SwifraJsBridge`, `DomainBlocklist` | Active |
| **Built-in Video Player** | Smooth native playback powered by AndroidX Media3 ExoPlayer | `SwifraVideoPlayerScreen` | Active |
| **Private Vault** | Dedicated private storage space for sensitive files and downloads | `PrivateVaultScreen` | Active |
| **Encrypted Cloud Sync** | End-to-end encrypted bookmark & preference sync architecture | `SyncCryptoManager`, `CloudSyncScreen` | Active |
| **Kinetic Design System** | Dark (Obsidian), True-Black AMOLED & Light themes with WCAG AA contrast | `Color.kt`, `Motion.kt`, `Theme.kt`, `DESIGN.md` | Active |

---

## UI Showcase

<div align="center">
  <img src="docs/assets/ui-showcase.jpg" alt="Swifra Browser UI Showcase" width="100%" />
</div>

---

## Design System — Kinetic Obsidian & Aurora

Swifra Browser follows a strict **Primitive → Semantic → Component** token architecture documented in [`DESIGN.md`](DESIGN.md):

| Theme Mode | Canvas (`color-bg`) | Surface (`color-surface`) | Primary Accent (`color-primary`) | Contrast |
| :--- | :--- | :--- | :--- | :---: |
| **Obsidian Dark** | `#090D16` | `#131C31` | `#22D3EE` (Aurora Cyan) | 16.9:1 (WCAG AA+) |
| **AMOLED Dark** | `#000000` | `#090D16` | `#22D3EE` (Aurora Cyan) | 19.5:1 (WCAG AA+) |
| **Light Mode** | `#F8FAFC` | `#FFFFFF` | `#0284C7` (Ocean Blue) | 17.4:1 (WCAG AA+) |

---

## Architecture Overview

```mermaid
flowchart TB
    UI["Jetpack Compose UI (Material 3)<br/>BrowserScreen · TabSwitcher · Downloads · Player · Vault · Sync"]
    VM["ViewModel & State Layer<br/>BrowserViewModel · UserPreferencesRepository"]
    CORE["Core Engines"]
    WEB["AndroidWebViewEngine<br/>+ AdBlockEngine"]
    DL["UnifiedDownloadEngine<br/>+ WorkManager + HlsParser"]
    MEDIA["VideoSnifferScript<br/>+ Media3 ExoPlayer"]
    SEC["SyncCryptoManager<br/>+ Room Database"]

    UI --> VM
    VM --> CORE
    CORE --> WEB
    CORE --> DL
    CORE --> MEDIA
    CORE --> SEC
```

---

## Tech Stack

| Category | Technologies |
| :--- | :--- |
| **Language & UI** | Kotlin, Jetpack Compose, Material 3, Navigation Compose |
| **Dependency Injection** | Hilt (`hilt-android`, `hilt-navigation-compose`, `hilt-work`) |
| **Persistence** | Room Database (`room-runtime`, `room-ktx`, KSP) |
| **Networking & Media** | OkHttp, AndroidX WebKit, Media3 ExoPlayer, WorkManager |
| **Build & CI/CD** | Gradle 8.9, JDK 17, GitHub Actions (`build-apk.yml`) |
| **Distribution Flavors** | `playStore` (default) & `sideload` (`.direct` suffix) |

---

## Build & Run

### Prerequisites
- **JDK 17** (Temurin / OpenJDK)
- **Android SDK** (`compileSdk 35`, `minSdk 26`)
- **Gradle 8.9+**

### Local Build Commands

```bash
# Build Play Store Debug APK
gradle assemblePlayStoreDebug

# Build Sideload Debug APK
gradle assembleSideloadDebug

# Build Release APK
gradle assemblePlayStoreRelease
```

### Automated GitHub Actions Build
Every push to `main` automatically builds the Debug APK via [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml) and uploads `swifra-browser-debug-apk` as a downloadable artifact. You can also trigger a manual build with flavor selection (`playStore` or `sideload`) from the **Actions** tab.

---

## Contributing

Contributions are welcome! Feel free to open an issue or submit a Pull Request.

1. Fork the repository
2. Create your feature branch (`git checkout -b feature/amazing-feature`)
3. Commit your changes (`git commit -m 'Add amazing feature'`)
4. Push to the branch (`git push origin feature/amazing-feature`)
5. Open a Pull Request

---

## License

Distributed under the **MIT License**. See [`LICENSE`](LICENSE) for more information.
