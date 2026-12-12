<p align="center">
  <img src="assets/lumina-banner.svg" alt="Lumina バナー" width="100%" />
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
  <a href="README.zh-TW.md">繁體中文</a> ·
  <b>日本語</b>
</p>

---

## 概要

**Lumina** は、Kotlin と Jetpack Compose で作られたオープンソースの Android マルチプロトコルダウンローダーです。HTTP/HTTPS 並列ダウンロード（最大 512 スレッド）、HLS（`.m3u8`）ストリーミング取得・復号、`libtorrent4j` による BitTorrent / Magnet / PT、内蔵 `sing-box` プロキシ、GitHub ミラー加速、カスタマイズ可能な Liquid Glass UI を備えています。

---

## スクリーンショット

<table>
  <tr>
    <td><img src="assets/screenshots/preview-01.jpg" alt="ホーム" width="210" /></td>
    <td><img src="assets/screenshots/preview-02.jpg" alt="並列ダウンロード" width="210" /></td>
    <td><img src="assets/screenshots/preview-03.jpg" alt="タスク詳細" width="210" /></td>
    <td><img src="assets/screenshots/preview-04.jpg" alt="新規作成とプロキシ" width="210" /></td>
  </tr>
  <tr>
    <td align="center">ホーム</td>
    <td align="center">並列ダウンロード</td>
    <td align="center">進捗と速度詳細</td>
    <td align="center">新規作成とプロキシ</td>
  </tr>
  <tr>
    <td><img src="assets/screenshots/preview-05.jpg" alt="壁紙とクリップボード" width="210" /></td>
    <td><img src="assets/screenshots/preview-06.jpg" alt="カスタムトップカード" width="210" /></td>
    <td><img src="assets/screenshots/preview-07.jpg" alt="sing-box プロキシ" width="210" /></td>
    <td><img src="assets/screenshots/preview-08.jpg" alt="エンジンログ" width="210" /></td>
  </tr>
  <tr>
    <td align="center">壁紙とクリップボード</td>
    <td align="center">カスタムトップカード</td>
    <td align="center">sing-box ノード</td>
    <td align="center">エンジンログ</td>
  </tr>
  <tr>
    <td><img src="assets/screenshots/preview-09.jpg" alt="設定" width="210" /></td>
    <td><img src="assets/screenshots/preview-10.jpg" alt="カードとぼかし設定" width="210" /></td>
    <td><img src="assets/screenshots/preview-11.jpg" alt="タップエフェクト" width="210" /></td>
    <td><img src="assets/screenshots/preview-12.jpg" alt="アプリ情報" width="210" /></td>
  </tr>
  <tr>
    <td align="center">設定</td>
    <td align="center">カードと壁紙調整</td>
    <td align="center">エフェクトと触覚</td>
    <td align="center">アプリ情報</td>
  </tr>
</table>

---

## 主な機能

- **マルチプロトコルエンジン**：HTTP/HTTPS（最大 512 スレッド・レジューム・SHA-256 検証・HTML 誤取得防止）、HLS（`.m3u8` / `#EXT-X-MAP`・`#EXT-X-BYTERANGE`・AES-128 復号）、BitTorrent / Magnet / PT（`libtorrent4j` POSIX ディスク I/O・TCP 優先・DHT/LSD/WebSeed）。
- **プロキシと GitHub ミラー**：内蔵 `sing-box`（VLESS / VMess / SS / AnyTLS / Hysteria / Hysteria2、サブスクリプション読込、一括計測、IP マスク）、HTTP / SOCKS5、パブリックおよびカスタム GitHub ミラー。
- **カスタマイズ UI**：Liquid Glass ボトムバー、Material You / RGB テーマ、画像・GIF・動画壁紙（ホーム左上のアイコン長押しで素早く変更）、トップカード（長押しでメディア変更・サイズ調整）、10 種の画面遷移アニメ、タップエフェクト。

---

## 謝辞と参考プロジェクト

- **[Prism Download Manager](https://github.com/FortoGraphy/prism-download-manager)**（MIT）— 原点となるオマージュ対象。動的ワークスティーリングとスペクトラム進捗表示の設計を参考。
- **[SukiSU-Nova](https://github.com/SukiSU-Nova/SukiSU-Nova)** — テーマ配色と外観カスタマイズ UI を参考。
- **[LeiFetch](https://github.com/bileizhen/LeiFetch)** — グローバル接続制御、ホスト別レート制限記憶、`Accept-Encoding: identity`、128 KiB I/O、バックグラウンド `WakeLock` の設計を参考。
- **[AndroidLiquidGlass (Backdrop)](https://github.com/Kyant0/AndroidLiquidGlass)**（Apache-2.0）— リアルタイム Liquid Glass 描画ライブラリ。

### サードパーティライブラリ

- **[libtorrent4j](https://github.com/aldenml/libtorrent4j)** — MIT License
- **[sing-box](https://github.com/SagerNet/sing-box)** — GNU General Public License v3.0
- **[OkHttp](https://square.github.io/okhttp/)** — Apache License 2.0
- **[AndroidX (Core, Lifecycle, Compose, Material 3, Room)](https://developer.android.com/jetpack)** — Apache License 2.0
- **[Kotlin & kotlinx.coroutines](https://kotlinlang.org/)** — Apache License 2.0

---

## 免責事項とライセンス

> **免責事項**：`Lumina` は独立したオープンソース Android プロジェクトであり、参考・オマージュ先の上流プロジェクトとは提携・公式承認関係にありません。すべての商標はそれぞれの所有者に帰属します。
>
> *本プロジェクトは [Prism Download Manager](https://github.com/FortoGraphy/prism-download-manager) へのオマージュとして誕生し、**Nvda_Dev.** の着想をもとに **Google Antigravity** によって構築されました。*

**[MIT License](LICENSE)** の下で公開されています。連絡先：[Telegram @nvda_dev](https://t.me/nvda_dev)
