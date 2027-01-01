<div align="center">

<img src="assets/logo-256.png" width="104" alt="Amplify logo">

# Amplify

**A native music client for Windows, Android & Android TV — with Nova Automix, customizable shortcuts, Connect, and Jam.**

[![Latest release](https://img.shields.io/github/v/release/akshit552/Amplify?style=flat-square&color=22d3ee&label=release)](https://github.com/akshit552/Amplify/releases/latest)
[![Platforms](https://img.shields.io/badge/platforms-Windows%20%7C%20Android%20%7C%20Android%20TV-2563eb?style=flat-square)](#downloads)
[![Architecture](https://img.shields.io/badge/Android%20ABI-32--bit%20%26%2064--bit-0891b2?style=flat-square)](#android--android-tv)
[![Built with Rust & Kotlin](https://img.shields.io/badge/built%20with-Rust%20%26%20Kotlin-38bdf8?style=flat-square)](#architecture)
[![MIT license](https://img.shields.io/badge/license-MIT-2dd4bf?style=flat-square)](LICENSE)

[**Download Latest Release**](https://github.com/akshit552/Amplify/releases/latest) · [**Features**](#features) · [**Android & TV**](#android--android-tv) · [**Auto-Sync Updates**](#staying-updated-without-reverting-to-mystify) · [**Build from Source**](#build-from-source)

</div>

<p align="center">
  <img src="docs/images/hero-banner.jpg" alt="Amplify ecosystem across Windows desktop, Android phone, and Android TV" width="100%">
</p>

## About Amplify

**Amplify** is an independent, multi-platform Spotify client built around a GPU-rendered Rust desktop app (based on and referencing [Angelydapeely56/Mystify](https://github.com/Angelydapeely56/Mystify)) paired with native **Android Mobile** and **Android TV** apps in Kotlin & Jetpack Compose.

<p align="center">
  <img src="docs/images/features-showcase.jpg" alt="Nova Automix waveforms, live synced lyrics, equalizer, and multi-device Jam listening" width="100%">
</p>

## Features

- **Windows Desktop (`v0.10.6`):**
  - GPU-rendered native Rust UI (`wgpu` / `rust-glass`) with zero Electron or Chromium overhead.
  - **Nova Automix** — 24 dB/oct filter sweeps, bass handoff, vocal-safe blending, and echo-out transitions.
  - **Customizable Keyboard Shortcuts** — click-to-rebind shortcut editor with conflict detection under *Settings -> Controls*.
  - **Upstream `0.10.6` features included** — expanded Features & Debloat controls, Hindi & Indian lyrics romanization, clickable profile stats, Spicetify theme/extension compatibility, Discord Rich Presence, and local files.
  - **Amplify-locked Updater** — checks `akshit552/Amplify` Releases only and refuses any non-`Amplify-` asset so updates never revert back to Mystify.
- **Android Mobile (`com.amplify.music`):**
  - Universal **32-bit (`armeabi-v7a`) & 64-bit (`arm64-v8a`)** support.
  - Embedded **Spotify OAuth 2.0 + PKCE login page** inside the app (plus system browser & token fallback).
  - Live Spotify Connect device switching, playback controls, search, library, and Nova Automix mode selector.
  - **Jam** support via Spotify's `social-connect` protocol (respecting Spotify Premium entitlement: Premium hosts Jams; Free accounts can join via link in control-only mode where supported).
  - CrashGuard global recovery & diagnostics logging.
- **Android TV (`com.amplify.music.tv`):**
  - Designed for the living room with full **D-pad remote focus navigation** and glowing cyan card selection rings.
  - Features Amplify's original geometric prism **"A"** logo, left vertical navigation rail, floating Now Playing pill with animated waveform bars, quick-pick cards, *Jump back in*, and *Made for you* shelves.
  - **Code + QR Login Screen** so you never have to type passwords with a TV remote.
  - Universal **32-bit & 64-bit** Android TV compatibility.

## Staying Updated (Without Reverting to Mystify)

Amplify updates check **`github.com/akshit552/Amplify/releases/latest`** and enforce an `Amplify-` asset prefix in [updater.rs](crates/mystify/src/updater.rs).

An automated GitHub Actions workflow ([`.github/workflows/sync-upstream.yml`](.github/workflows/sync-upstream.yml)) watches [Angelydapeely56/Mystify](https://github.com/Angelydapeely56/Mystify) every 6 hours. When a newer upstream release lands, it syncs the new source, reapplies Amplify's rebranding (`scripts/rebrand-amplify.ps1`), preserves custom features (`nova_automix.rs`, `keybinds.rs`, `AmplifySetup.cs`), and opens a PR ready for the **Release** workflow to build and publish `Amplify-<version>-Setup.exe` & `Amplify-<version>-Portable.exe`.

## Downloads

| Platform | File |
| --- | --- |
| Windows Installer | `Amplify-0.10.6-Setup.exe` |
| Windows Portable | `Amplify-0.10.6-Portable.exe` |
| Android Phone (32 & 64-bit) | `Amplify-Mobile-0.10.6.apk` |
| Android TV (32 & 64-bit) | `Amplify-TV-0.10.6.apk` |
| Checksums | `SHA256SUMS.txt` |

## Build from Source

```powershell
# Windows Desktop
cargo build --release -p mystify
./scripts/package-windows.ps1

# Android Phone & TV (requires JDK 21 & Android SDK)
cd android
gradle :mobile:assembleRelease :tv:assembleRelease
```

## Attribution & License

Released under the [MIT License](LICENSE). Built with reference to and code derived from [Angelydapeely56/Mystify](https://github.com/Angelydapeely56/Mystify); original notices are preserved in `LICENSE`, `THIRD_PARTY_LICENSES.md`, and `NOTICE.md` files. Amplify is an unofficial client and is not affiliated with, endorsed by, or sponsored by Spotify AB.
