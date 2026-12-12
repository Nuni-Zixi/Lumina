<p align="center">
  <img src="assets/lumina-banner.svg" alt="Lumina 頭圖" width="100%" />
</p>

<p align="center">
  <a href="LICENSE"><img alt="License: MIT" src="https://img.shields.io/badge/License-MIT-2ecc71?style=flat-square" /></a>
  <a href="https://github.com/Nuni-Zixi/Lumina/actions/workflows/android.yml"><img alt="Android CI" src="https://github.com/Nuni-Zixi/Lumina/actions/workflows/android.yml/badge.svg" /></a>
  <img alt="Platform: Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B%20(arm64--v8a)-3ddc84?style=flat-square" />
  <img alt="Kotlin + Jetpack Compose" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7f52ff?style=flat-square" />
  <a href="https://t.me/nvda_dev"><img alt="Telegram" src="https://img.shields.io/badge/Telegram-@nvda__dev-26A5E4?style=flat-square&logo=telegram&logoColor=white" /></a>
</p>

<p align="center">
  <a href="README.md">English</a> ·
  <a href="README.zh-CN.md">简体中文</a> ·
  <b>繁體中文</b> ·
  <a href="README.ja.md">日本語</a>
</p>

---

## 簡介

**Lumina** 是一款使用 Kotlin 與 Jetpack Compose 開發的開源 Android 多協定下載器。支援 HTTP/HTTPS 多執行緒併發（最高 512 執行緒）、HLS（`.m3u8`）串流下載與解密、基於 `libtorrent4j` 的 BitTorrent / Magnet / PT 下載、內建 `sing-box` 代理核心與 GitHub 鏡像加速，並提供高度可自訂的液態玻璃介面。

---

## 介面預覽

<table>
  <tr>
    <td><img src="assets/screenshots/preview-01.jpg" alt="主頁" width="210" /></td>
    <td><img src="assets/screenshots/preview-02.jpg" alt="多執行緒下載" width="210" /></td>
    <td><img src="assets/screenshots/preview-03.jpg" alt="下載詳情" width="210" /></td>
    <td><img src="assets/screenshots/preview-04.jpg" alt="新增下載與代理" width="210" /></td>
  </tr>
  <tr>
    <td align="center">主頁</td>
    <td align="center">多執行緒下載</td>
    <td align="center">分片分布與速率</td>
    <td align="center">新增下載與代理</td>
  </tr>
  <tr>
    <td><img src="assets/screenshots/preview-05.jpg" alt="自訂桌布與剪貼簿" width="210" /></td>
    <td><img src="assets/screenshots/preview-06.jpg" alt="自訂頂部卡片" width="210" /></td>
    <td><img src="assets/screenshots/preview-07.jpg" alt="節點代理" width="210" /></td>
    <td><img src="assets/screenshots/preview-08.jpg" alt="運行日誌" width="210" /></td>
  </tr>
  <tr>
    <td align="center">桌布與剪貼簿</td>
    <td align="center">自訂頂部卡片</td>
    <td align="center">sing-box 節點代理</td>
    <td align="center">引擎運行日誌</td>
  </tr>
  <tr>
    <td><img src="assets/screenshots/preview-09.jpg" alt="設定頁" width="210" /></td>
    <td><img src="assets/screenshots/preview-10.jpg" alt="卡片與模糊設定" width="210" /></td>
    <td><img src="assets/screenshots/preview-11.jpg" alt="全域點擊特效" width="210" /></td>
    <td><img src="assets/screenshots/preview-12.jpg" alt="關於與開源倉庫" width="210" /></td>
  </tr>
  <tr>
    <td align="center">設定中心</td>
    <td align="center">卡片與桌布調整</td>
    <td align="center">點擊特效與回饋</td>
    <td align="center">關於與開源倉庫</td>
  </tr>
</table>

---

## 主要功能

- **多協定下載引擎**
  - **HTTP / HTTPS**：支援 `1–512` 執行緒調整、動態分段竊取、`If-Range` 斷點續傳、`FileChannel` 定位直寫、SHA-256 校驗與 HTML 網頁自動攔截。
  - **HLS（`.m3u8`）**：主清單最高碼率選擇、支援 `#EXT-X-MAP` 與 `#EXT-X-BYTERANGE`、串流 AES-128 解密、分片重試與 `.mp4` / `.ts` 合併。
  - **BitTorrent / Magnet / PT**：整合 `libtorrent4j`，採用 Android 穩定 POSIX 磁碟 I/O 與 TCP 優先策略，支援本機/遠端 `.torrent`、磁力連結、私有種子、DHT / LSD / UPnP / NAT-PMP 與 WebSeed。
- **代理與 GitHub 加速**
  - 內建 `sing-box`，支援 **VLESS / VMess / Shadowsocks / AnyTLS / Hysteria / Hysteria2**、訂閱匯入、批次測速、IP/地區查詢與 IP 隱私遮罩。
  - 支援 **HTTP / SOCKS5** 代理，以及內建與自訂 **GitHub 下載鏡像**。
- **外觀與互動自訂**
  - 懸浮液態玻璃底欄、Material You 莫奈取色與 RGB 調色盤、圖片/GIF/影片桌布（長按主頁左上角圖示可快速更換）、主頁頂部卡片（長按卡片可快速更換圖片/影片或調整尺寸）、極光背景、10 種頁面過渡動畫與全域點擊特效。

---

## 致敬與參考專案

- **[Prism Download Manager](https://github.com/FortoGraphy/prism-download-manager)**（MIT）— 起源致敬專案，參考分段竊取引擎、定位直寫與光譜進度設計。
- **[SukiSU-Nova](https://github.com/SukiSU-Nova/SukiSU-Nova)** — 參考主題配色與外觀自訂互動設計。
- **[LeiFetch](https://github.com/bileizhen/LeiFetch)** — 參考全域連線預算、主機限流記憶、`Accept-Encoding: identity`、128 KiB 大塊 I/O 與後台 `WakeLock` 策略。
- **[AndroidLiquidGlass (Backdrop)](https://github.com/Kyant0/AndroidLiquidGlass)**（Apache-2.0）— 液態玻璃即時模糊與折射渲染庫。

### 第三方元件

- **[libtorrent4j](https://github.com/aldenml/libtorrent4j)** — MIT License
- **[sing-box](https://github.com/SagerNet/sing-box)** — GNU General Public License v3.0
- **[OkHttp](https://square.github.io/okhttp/)** — Apache License 2.0
- **[AndroidX (Core, Lifecycle, Compose, Material 3, Room)](https://developer.android.com/jetpack)** — Apache License 2.0
- **[Kotlin & kotlinx.coroutines](https://kotlinlang.org/)** — Apache License 2.0

---

## 免責聲明與授權

> **免責聲明**：`Lumina` 為獨立開源 Android 專案，與上述參考或致敬之上游專案皆無從屬或官方背書關係。所有商標歸其各自所有者所有。
>
> *本專案源自對 [Prism Download Manager](https://github.com/FortoGraphy/prism-download-manager) 的致敬，由 **Nvda_Dev.** 提供思路，依託 **Google Antigravity** 建置而成。*

本專案以 **[MIT License](LICENSE)** 開源。聯絡方式：[Telegram @nvda_dev](https://t.me/nvda_dev)
