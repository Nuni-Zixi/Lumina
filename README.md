<p align="center">
  <img src="assets/lumina-banner.svg" alt="Lumina Banner" width="100%" />
</p>

<p align="center">
  <a href="LICENSE"><img alt="License: MIT" src="https://img.shields.io/badge/License-MIT-2ecc71?style=flat-square" /></a>
  <a href="https://github.com/Nuni-Zixi/Lumina/actions/workflows/android.yml"><img alt="Android CI" src="https://github.com/Nuni-Zixi/Lumina/actions/workflows/android.yml/badge.svg" /></a>
  <img alt="Platform: Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B%20(arm64--v8a)-3ddc84?style=flat-square" />
  <img alt="Kotlin + Jetpack Compose" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7f52ff?style=flat-square" />
  <a href="https://t.me/nvda_dev"><img alt="Telegram" src="https://img.shields.io/badge/Telegram-@nvda__dev-26A5E4?style=flat-square&logo=telegram&logoColor=white" /></a>
</p>

<p align="center">
  <b>English</b> ·
  <a href="README.zh-CN.md">简体中文</a> ·
  <a href="README.zh-TW.md">繁體中文</a> ·
  <a href="README.ja.md">日本語</a>
</p>

---

## Introduction

**Lumina** is an open-source multi-protocol download manager for Android written in Kotlin and Jetpack Compose. It supports multi-connection HTTP/HTTPS downloads (up to 512 threads), HLS (`.m3u8`) streaming downloads with AES-128 decryption, BitTorrent / Magnet / Private Tracker (PT) via `libtorrent4j`, built-in `sing-box` proxying, GitHub release mirrors, and a customizable Liquid Glass UI.

---

## Screenshots

<table>
  <tr>
    <td><img src="assets/screenshots/preview-01.jpg" alt="Home" width="210" /></td>
    <td><img src="assets/screenshots/preview-02.jpg" alt="Downloading" width="210" /></td>
    <td><img src="assets/screenshots/preview-03.jpg" alt="Task Details" width="210" /></td>
    <td><img src="assets/screenshots/preview-04.jpg" alt="New Task & Proxy" width="210" /></td>
  </tr>
  <tr>
    <td align="center">Home</td>
    <td align="center">Multi-Thread Download</td>
    <td align="center">Spectrum & Speed</td>
    <td align="center">New Task & Proxy</td>
  </tr>
  <tr>
    <td><img src="assets/screenshots/preview-05.jpg" alt="Wallpaper & Clipboard" width="210" /></td>
    <td><img src="assets/screenshots/preview-06.jpg" alt="Custom Top Card" width="210" /></td>
    <td><img src="assets/screenshots/preview-07.jpg" alt="sing-box Nodes" width="210" /></td>
    <td><img src="assets/screenshots/preview-08.jpg" alt="Engine Logs" width="210" /></td>
  </tr>
  <tr>
    <td align="center">Wallpaper & Clipboard</td>
    <td align="center">Custom Top Card</td>
    <td align="center">sing-box Proxy</td>
    <td align="center">Engine Logs</td>
  </tr>
  <tr>
    <td><img src="assets/screenshots/preview-09.jpg" alt="Settings" width="210" /></td>
    <td><img src="assets/screenshots/preview-10.jpg" alt="Card & Blur Settings" width="210" /></td>
    <td><img src="assets/screenshots/preview-11.jpg" alt="Tap Effects" width="210" /></td>
    <td><img src="assets/screenshots/preview-12.jpg" alt="About & Open Source" width="210" /></td>
  </tr>
  <tr>
    <td align="center">Settings</td>
    <td align="center">Card & Blur Options</td>
    <td align="center">Effects & Haptics</td>
    <td align="center">About & Open Source</td>
  </tr>
</table>

---

## Features

- **Multi-Protocol Engine**
  - **HTTP / HTTPS**: 1–512 connection slider with adaptive concurrency capping, 4 KiB-aligned dynamic work-stealing, `If-Range` resume validation, `FileChannel` direct writes, SHA-256 check, and automatic rejection of HTML web pages.
  - **HLS (`.m3u8`)**: Highest-bandwidth master playlist selection, `#EXT-X-MAP` and `#EXT-X-BYTERANGE` support, streaming AES-128 decryption, per-segment retries, and `.mp4` / `.ts` assembly.
  - **BitTorrent / Magnet / PT**: `libtorrent4j` session using Android-safe POSIX disk I/O, TCP-preferred congestion control, DHT / LSD / UPnP / NAT-PMP, HTTPS WebSeeds, and local or remote `.torrent` files.
- **Built-in Proxy & GitHub Mirrors**
  - Embedded `sing-box` supporting **VLESS, VMess, Shadowsocks, AnyTLS, Hysteria, Hysteria2**, subscription import, batch latency checks, IP/country lookup, and an IP/port privacy mask toggle.
  - Standard **HTTP / SOCKS5** proxy support and public + custom **GitHub download mirrors**.
- **URL Validation & Productivity**
  - Pre-flight protocol detection and rejection of unsupported schemes (`ftp://`, `ed2k://`, `thunder://`, `rtsp://`, etc.) and non-direct web player pages.
  - Batch & `[01-10]` range downloads, custom `Referer` / `Cookie` / `User-Agent`, clipboard link detection, Share Intent (`ACTION_SEND`), and custom save directories.
- **Customizable Interface**
  - Floating Liquid Glass bottom bar, Material You Monet and RGB accent colors, image/GIF/video wallpapers (long-press the top-left icon on Home for quick access), customizable Home top card (long-press the card to change media or resize), Aurora backdrop, 10 transition styles, global tap effects, confetti, and haptics.

---

## Build

Requires **JDK 17** and **Android SDK 36** (or Android Studio Ladybug+):

```bash
gradle testDebugUnitTest
gradle assembleRelease
```

Prebuilt `arm64-v8a` APKs (`Lumina-v<version>-Arm64-v8a.apk`) are published in [Releases](https://github.com/Nuni-Zixi/Lumina/releases) and built automatically by [GitHub Actions](.github/workflows/android.yml).

---

## Credits & References

Lumina stands on the shoulders of the open-source community. The following projects directly inspired parts of its architecture, UI, or networking strategy:

- **[Prism Download Manager](https://github.com/FortoGraphy/prism-download-manager)** (MIT) — Origin tribute; inspired the work-stealing segment engine, positioned writes, and spectrum file map.
- **[SukiSU-Nova](https://github.com/SukiSU-Nova/SukiSU-Nova)** — Reference for theme customization, color modes, and wallpaper controls.
- **[LeiFetch](https://github.com/bileizhen/LeiFetch)** — Reference for global connection budgeting, host rate-limit memory, `Accept-Encoding: identity`, 128 KiB bulk I/O, and foreground `WakeLock` handling.
- **[AndroidLiquidGlass (Backdrop)](https://github.com/Kyant0/AndroidLiquidGlass)** (Apache-2.0) — Real-time Liquid Glass blur and refraction rendering.

### Third-Party Libraries

- **[libtorrent4j](https://github.com/aldenml/libtorrent4j)** — MIT License
- **[sing-box](https://github.com/SagerNet/sing-box)** — GNU General Public License v3.0
- **[OkHttp](https://square.github.io/okhttp/)** — Apache License 2.0
- **[AndroidX (Core, Lifecycle, Compose, Material 3, Room)](https://developer.android.com/jetpack)** — Apache License 2.0
- **[Kotlin & kotlinx.coroutines](https://kotlinlang.org/)** — Apache License 2.0

---

## Disclaimer & License

> **Disclaimer**: `Lumina` is an independent open-source Android project and is not affiliated with or endorsed by any referenced upstream project. All trademarks belong to their respective owners.
>
> *Born as a tribute to [Prism Download Manager](https://github.com/FortoGraphy/prism-download-manager), conceived by **Nvda_Dev.** and built with **Google Antigravity**.*

Licensed under the **[MIT License](LICENSE)**.

Contact: [Telegram @nvda_dev](https://t.me/nvda_dev)
