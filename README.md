# FoxTV Browser

[![Build FoxTV APK](https://github.com/andysavegames/Foxtv-Browser/actions/workflows/build-apk.yml/badge.svg)](https://github.com/andysavegames/Foxtv-Browser/actions/workflows/build-apk.yml)
[![Latest Release](https://img.shields.io/github/v/release/andysavegames/Foxtv-Browser?label=Download%20APK&color=2ea44f)](https://github.com/andysavegames/Foxtv-Browser/releases/latest)
[![Platform](https://img.shields.io/badge/Platform-Android%20TV%207.0%2B%20(API%2024%2B)-blue)](https://github.com/andysavegames/Foxtv-Browser)
[![Engine](https://img.shields.io/badge/Engine-Mozilla%20GeckoView%20136-orange)](https://mozilla.github.io/geckoview/)

**FoxTV Browser** is a lightweight, GeckoView-powered web browser built specifically for **Android TV** and **Google TV** (including 32-bit Android 9 TVs with 2 GB RAM). It combines a fast Mozilla Gecko engine with a global Virtual Mouse cursor, D-pad remote key remapping, auto TV resolution UI scaling, resumable downloads, add-on/extension support, and an in-app GitHub release updater.

---

## Screenshots

> **Note:** Add your TV screenshots into `docs/screenshots/` using the filenames below and they will render automatically here.

| Home & Speed Dial | Web Browsing & Virtual Mouse |
| :---: | :---: |
| ![Home Speed Dial](docs/screenshots/home.png) | ![Virtual Mouse Browsing](docs/screenshots/browser-mouse.png) |

| Download Manager | Settings & In-App Updater |
| :---: | :---: |
| ![Download Manager](docs/screenshots/downloads.png) | ![Settings & Updater](docs/screenshots/settings.png) |

---

## Key Features

- **Mozilla GeckoView 136 Engine:** Modern web rendering, tracker protection, and smooth media playback.
- **Global Virtual Mouse Cursor:** Navigate web pages, the top toolbar, and the home screen seamlessly using your TV remote's D-pad as a virtual pointer.
- **Auto TV Resolution UI Scaling:** Automatically scales toolbars, dialogs, and controls to fit different TV screen sizes and resolutions without oversized UI elements.
- **TV Remote Key Remapper:** Customize TV remote buttons for quick actions like mouse toggle, page scrolling, tab switching, and shortcuts.
- **Voice Search:** Launch voice input directly from the browser for hands-free TV searching.
- **Customizable Speed Dial Home:** Pin your favorite streaming, video, and web shortcuts right on the start screen.
- **Resumable Download Manager:** Built-in download manager with direct paste-link support and organized file destinations.
- **Browser Extensions Support:** Manage and install supported Gecko/WebExtension add-ons with permission prompts.
- **Tabs, Bookmarks, History & Storage Cleaner:** Persistent Room-backed tabs, bookmarks, and browsing history, plus one-click cache/cookie cleanup for low-RAM TVs.
- **In-App GitHub Updater (Stable & Beta):** Check for updates directly inside Settings via `version.json`, toggle Beta builds, and install signed APK updates in place (`REQUEST_INSTALL_PACKAGES`).

---

## Download & Installation

Download the latest signed APK from the [**GitHub Releases**](https://github.com/andysavegames/Foxtv-Browser/releases/latest) page:

| APK File | Target Devices |
| :--- | :--- |
| **`FoxTV-Android9-TV-32bit-armeabi-v7a.apk`** | Recommended for most 32-bit **Android 9 / 2 GB RAM** smart TVs & TV boxes |
| **`FoxTV-AndroidTV-64bit-arm64-v8a.apk`** | For 64-bit **Android TV / Google TV** devices |

1. Transfer the APK to your TV (or download via Downloader / FoxTV).
2. Allow **Install unknown apps** when prompted.
3. Install and launch **FoxTV**.
4. *(If upgrading from an older unsigned/debug build for the first time, uninstall the old build once so future signed releases update in place.)*

---

## Build & CI/CD

FoxTV is built with **Kotlin**, **Jetpack Compose (Material 3)**, **Room**, and **Mozilla GeckoView**, with **R8** code shrinking and resource shrinking enabled for release builds.

### Automated Releases (GitHub Actions)
Every push to `main` or version tag runs [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml), which:
1. Decodes the release keystore from GitHub Repository Secrets (`KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`).
2. Builds both `armeabi-v7a` and `arm64-v8a` signed Release APKs.
3. Verifies both APKs share the exact same SHA-256 signing certificate via `apksigner`.
4. Publishes both APKs to **GitHub Releases**.

### Local Release Build
```bash
gradle :app:assembleRelease -PtargetAbi=armeabi-v7a --no-daemon
```
*(Requires `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` environment variables; see [`RELEASE_SIGNING_SETUP.md`](RELEASE_SIGNING_SETUP.md) for details.)*
