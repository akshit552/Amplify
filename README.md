<div align="center">

<img src="assets/logo-256.png" width="96" alt="Amplify logo">

# Amplify

**A fast, native Spotify client for Windows, Android & Android TV — GPU-rendered in Rust with no Electron or Chromium.**

[![Latest release](https://img.shields.io/github/v/release/akshit552/Amplify?style=flat-square&color=22d3ee&label=release)](https://github.com/akshit552/Amplify/releases/latest)
[![Windows 10 and 11](https://img.shields.io/badge/Windows-10%20%2F%2011-3787e5?style=flat-square)](#getting-started)
[![Android & TV](https://img.shields.io/badge/Android%20%26%20TV-32--bit%20%26%2064--bit-0891b2?style=flat-square)](#android--android-tv)
[![Built with Rust](https://img.shields.io/badge/built%20with-Rust-dea584?style=flat-square)](#build-from-source)
[![MIT license](https://img.shields.io/badge/license-MIT-48c6a9?style=flat-square)](LICENSE)

[**Download Releases**](https://github.com/akshit552/Amplify/releases/latest) · [**Overview**](#about-amplify) · [**Features**](#core-features) · [**What's new**](#whats-new-in-0106) · [**Android & TV**](#android--android-tv) · [**Build from source**](#build-from-source)

</div>

<p align="center">
  <img src="docs/images/home.webp" alt="Amplify Home page in Liquid Glass layout">
</p>

## About Amplify

Amplify is an independent desktop client for your Spotify library and local music collection, built on [Angelydapeely56/Mystify](https://github.com/Angelydapeely56/Mystify) in Rust. Instead of wrapping a web browser in Electron or Chromium, Amplify draws its interface directly on the GPU using a custom `wgpu` UI toolkit (`rust-glass`). That keeps startup quick, scrolling responsive, and memory and VRAM usage low — even while you leave it open all day alongside games or heavy creative apps.

On top of upstream Mystify, Amplify includes **Nova Automix**, **customizable keyboard shortcuts**, an **Amplify-locked updater** (checks `akshit552/Amplify` Releases and refuses non-`Amplify-` binaries so updates never revert to Mystify), automated upstream release syncing, and native **Android Phone** & **Android TV** apps.

---

## Getting Started

1. Download **`Amplify-0.10.6-Setup.exe`** (Windows installer), **`Amplify-0.10.6-Portable.exe`** (standalone), **`Amplify-Mobile-0.10.6.apk`** (Android phone, 32/64-bit), or **`Amplify-TV-0.10.6.apk`** (Android TV, 32/64-bit) from [GitHub Releases](https://github.com/akshit552/Amplify/releases/latest).
2. *(Optional)* Verify downloads against **`SHA256SUMS.txt`** on the release page:
   ```powershell
   Get-FileHash -Algorithm SHA256 -LiteralPath '.\Amplify-0.10.6-Setup.exe'
   ```
3. Launch Amplify, sign in with your Spotify account, and pick **This computer** in **Devices** to play audio natively. *(Features like Lossless/FLAC audio and hosting native Jams require a compatible Spotify Premium plan.)*

---

## Core Features

### Native Performance & Offline Playback

- **Built directly on the GPU:** Written in Rust with `wgpu`, zero browser processes, fast cached startup, and hardware-accelerated layout and blur shaders.
- **Light on RAM and VRAM:** Large cached tracks stream from disk instead of sitting in memory, offscreen cover textures release automatically when minimized or sent to the system tray, and background repaints throttle down while the window is unfocused.
- **Automatic offline mode & downloads:** Amplify detects connectivity drops automatically and switches to your offline playlist downloads and local music files without needing a restart.
- **Full local music integration:** Scan local folders (MP3, FLAC, OGG, WAV, M4A), play them alongside Spotify tracks, drag them onto **Liked Songs**, and manage liked local tracks right inside your library.

---

### Layouts, Liquid Glass & Themes

Switch freely between **Liquid Glass** (frosted translucent surfaces, subtle moving album backgrounds, and optional **Desktop behind the glass** translucency) and the flat **Amplify** layout. In **Settings → Appearance**, you can tune **Glass blur** and **Glass opacity** sliders natively, turn on **Dynamic accent from cover art** so controls match the album playing, schedule automatic day/night themes, or browse built-in looks in the **Theme Gallery**.

<table>
  <tr>
    <td width="50%"><img src="docs/images/spotify.webp" alt="Flat Amplify layout"><br><sub><b>Flat Amplify layout</b> — clean panels, customizable accent colors, and full CSS/JS theming</sub></td>
    <td width="50%"><img src="docs/images/themes.webp" alt="Built-in Theme Gallery"><br><sub><b>Theme Gallery</b> — ready-made presets, copy/paste sharing, and live-reloading custom themes</sub></td>
  </tr>
</table>

---

### Audio Engine, Nova Automix, Equalizer & Casting

Amplify uses its own Rust audio pipeline for gapless playback, loudness normalization, Lossless/FLAC streaming (Premium), smart crossfade, and **Nova Automix** (24 dB/oct filter sweeps, bass handoff, vocal-safe blending, and echo-out transitions).

<p align="center">
  <img src="docs/images/equalizer.webp" alt="Amplify 6 and 12-band Equalizer with live FFT spectrum">
</p>

- **6-band & 12-band Equalizer + Pitch & Key Shifter:** Switch between Basic and Pro bands, load presets, watch the live FFT frequency spectrum, and shift pitch/key in real time (`-12` to `+12` semitones) with Camelot notation.
- **Per-device audio profiles:** Remembers separate volume, normalization, and EQ settings for each output device (headphones, speakers, DACs).
- **Multi-room & device casting:** Control Amplify remotely over **Spotify Connect**, or cast straight from the **Devices** picker to **Google Cast**, **Sonos**, and **DLNA/UPnP** receivers on your local network.

---

### Synced Lyrics, Discovery & Listening Stats

Lyrics are fetched concurrently from Spotify, LyricsPlus, BiniLyrics, and LRCLIB with word-by-word highlighting and offline romanization for Japanese, Korean, Chinese, and Indian scripts (Hindi/Devanagari, Punjabi, Bengali, Gujarati, Odia, Tamil, Telugu, Kannada, Malayalam).

<table>
  <tr>
    <td width="50%"><img src="docs/images/lyrics.webp" alt="Word-by-word synced lyrics"><br><sub><b>Synced lyrics</b> — word-by-word highlighting, overlapping vocals, romanization, and per-song timing offset</sub></td>
    <td width="50%"><img src="docs/images/sections.webp" alt="Customizing Home page sections"><br><sub><b>Customizable Home</b> — reorder or hide shelves, filter Liked Songs by genre/mood chips, and browse What's New</sub></td>
  </tr>
</table>

---

### Android & Android TV

Located under [`android/`](android/) — built with Kotlin, Jetpack Compose, OkHttp, Coil, and ZXing, supporting **both 32-bit (`armeabi-v7a`) and 64-bit (`arm64-v8a`)** devices (plus `x86` / `x86_64`):

- **Amplify Mobile (`Amplify-Mobile-0.10.6.apk`):** Embedded Spotify OAuth 2.0 + PKCE login page, Home/Search/Library, Spotify Connect device switcher, Jam host/join (respecting Spotify Premium requirements), Nova Automix mode selector, and CrashGuard recovery.
- **Amplify TV (`Amplify-TV-0.10.6.apk`):** Dark ambient cyan TV interface with Amplify's custom geometric prism **"A"** logo, left vertical navigation rail, floating Now Playing pill, quick-pick cards, D-pad glowing cyan focus cards, QR + pairing-code login screen, Connect, and Jam.

---

## What's New in 0.10.6

- **Full UI & subsystem debloat in Liquid Glass and Amplify:** Expanded **Settings → General → Features & Debloat** plus 1-click **Minimal Mode**.
- **Spicetify theme importer:** Import themes straight from your Spicetify `Themes` folder or a standalone `color.ini` file.
- **Hindi & Indian lyrics romanization (#240):** Offline Latin romanization across Devanagari, Gurmukhi, Bengali, Gujarati, Odia, Tamil, Telugu, Kannada, and Malayalam.
- **Amplify updater lock & upstream sync:** Updater now checks `akshit552/Amplify/releases/latest`, enforces `Amplify-` asset prefixes, and pairs with [`.github/workflows/sync-upstream.yml`](.github/workflows/sync-upstream.yml).

---

## Build from Source

```powershell
# Windows Desktop (Rust 1.90+)
cargo build --release -p mystify
./scripts/package-windows.ps1

# Android Phone & TV (JDK 21 & Android SDK)
cd android
gradle :mobile:assembleRelease :tv:assembleRelease
```

---

## Feedback, Disclaimer & License

- **Independent project:** Amplify is an unofficial client based on [Angelydapeely56/Mystify](https://github.com/Angelydapeely56/Mystify) and is not affiliated with, endorsed by, or sponsored by Spotify AB. Spotify and its logo are trademarks of their respective owners.
- **License:** [MIT License](LICENSE). Bundled third-party resources with separate terms:
  - [PlayPlay resources](crates/mystify-core/src/playplay/data/NOTICE.md) (CC BY-NC-SA 4.0, non-commercial)
  - [Lyrics reading dictionaries](crates/mystify-core/src/readings/data/NOTICE.md)
  - [Google Cast sign-in](crates/mystify-core/src/cast/NOTICE.md) (MIT, adapted from Spotifast)
