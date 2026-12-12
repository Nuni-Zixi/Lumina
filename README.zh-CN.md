<p align="center">
  <img src="assets/lumina-banner.svg" alt="Lumina 头图" width="100%" />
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
  <b>简体中文</b> ·
  <a href="README.zh-TW.md">繁體中文</a> ·
  <a href="README.ja.md">日本語</a>
</p>

---

## 简介

**Lumina** 是一款使用 Kotlin 和 Jetpack Compose 编写的开源 Android 多协议下载器。支持 HTTP/HTTPS 多线程并发（最高 512 线程）、HLS（`.m3u8`）流媒体拉取与解密、基于 `libtorrent4j` 的 BitTorrent / Magnet / PT 下载、内置 `sing-box` 代理核心与 GitHub 镜像加速，同时提供高度可调的液态玻璃界面。

---

## 界面预览

<table>
  <tr>
    <td><img src="assets/screenshots/preview-01.jpg" alt="主页" width="210" /></td>
    <td><img src="assets/screenshots/preview-02.jpg" alt="多线程下载" width="210" /></td>
    <td><img src="assets/screenshots/preview-03.jpg" alt="下载详情" width="210" /></td>
    <td><img src="assets/screenshots/preview-04.jpg" alt="新建下载与代理" width="210" /></td>
  </tr>
  <tr>
    <td align="center">主页</td>
    <td align="center">多线程下载</td>
    <td align="center">分片分布与速率</td>
    <td align="center">新建下载与代理</td>
  </tr>
  <tr>
    <td><img src="assets/screenshots/preview-05.jpg" alt="自定义壁纸与剪贴板" width="210" /></td>
    <td><img src="assets/screenshots/preview-06.jpg" alt="自定义顶部卡片" width="210" /></td>
    <td><img src="assets/screenshots/preview-07.jpg" alt="节点代理" width="210" /></td>
    <td><img src="assets/screenshots/preview-08.jpg" alt="运行日志" width="210" /></td>
  </tr>
  <tr>
    <td align="center">壁纸与剪贴板</td>
    <td align="center">自定义顶部卡片</td>
    <td align="center">sing-box 节点代理</td>
    <td align="center">引擎运行日志</td>
  </tr>
  <tr>
    <td><img src="assets/screenshots/preview-09.jpg" alt="设置页" width="210" /></td>
    <td><img src="assets/screenshots/preview-10.jpg" alt="卡片与模糊设置" width="210" /></td>
    <td><img src="assets/screenshots/preview-11.jpg" alt="全局点击特效" width="210" /></td>
    <td><img src="assets/screenshots/preview-12.jpg" alt="关于与开源仓库" width="210" /></td>
  </tr>
  <tr>
    <td align="center">设置中心</td>
    <td align="center">卡片与壁纸调整</td>
    <td align="center">点击特效与反馈</td>
    <td align="center">关于与开源仓库</td>
  </tr>
</table>

---

## 主要功能

- **多协议下载引擎**
  - **HTTP / HTTPS**：支持 `1–512` 线程调节与多任务并发自适应调度、4 KiB 对齐动态分段窃取、`If-Range` 断点续传、`FileChannel` 定位直写、SHA-256 校验，并自动拦截 HTML 网页响应。
  - **HLS（`.m3u8`）**：主播放列表自动择优、支持 `#EXT-X-MAP` 与 `#EXT-X-BYTERANGE`、流式 AES-128 解密、分片失败自动重试与 `.mp4` / `.ts` 自动合并。
  - **BitTorrent / Magnet / PT**：集成 `libtorrent4j`，启用适配 Android 存储的 POSIX 磁盘 I/O 与 TCP 优先策略，支持本地/远程 `.torrent`、磁力链接、私有种子、DHT / LSD / UPnP / NAT-PMP 与 WebSeed。
- **代理与 GitHub 加速**
  - 内置 `sing-box`，支持 **VLESS / VMess / Shadowsocks / AnyTLS / Hysteria / Hysteria2**、订阅导入、全节点测速、IP 与地区检测及 IP/端口隐私打码。
  - 支持 **HTTP / SOCKS5** 代理，以及内置公益和自定义 **GitHub 下载镜像**。
- **链接校验与实用工具**
  - 新建任务时实时识别协议，拦截不支持的协议（`ftp://`、`ed2k://`、`thunder://`、`rtsp://` 等）和非直链视频网页。
  - 支持批量与 `[01-10]` 区间下载、自定义 `Referer` / `Cookie` / `User-Agent`、剪贴板链接识别、系统分享接收（`ACTION_SEND`）与自定义保存目录。
- **外观与交互自定义**
  - 悬浮液态玻璃底栏、Material You 莫奈取色与 RGB 调色盘、图片/GIF/视频壁纸（长按主页左上角图标可快捷更改）、主页顶部卡片（长按卡片可快捷更换图片/视频或调整尺寸）、极光背景、10 种界面过渡动画、全局点击特效、下载完成彩花与震动反馈。

---

## 构建与下载

环境要求：**JDK 17** 与 **Android SDK 36**（或 Android Studio Ladybug 及以上）：

```bash
gradle testDebugUnitTest
gradle assembleRelease
```

可直接前往 [Releases](https://github.com/Nuni-Zixi/Lumina/releases) 下载已签名的 `arm64-v8a` 安装包（`Lumina-v<版本>-Arm64-v8a.apk`），每次提交也会由 [GitHub Actions](.github/workflows/android.yml) 自动构建。

---

## 致敬与参考项目

Lumina 的开发受益于以下开源项目，特此注明来源并致以感谢：

- **[Prism Download Manager](https://github.com/FortoGraphy/prism-download-manager)**（MIT）— 项目起源致敬对象，参考了其动态分段窃取引擎、定位直写与光谱分片分布设计。
- **[SukiSU-Nova](https://github.com/SukiSU-Nova/SukiSU-Nova)** — 参考了其主题配色切换、壁纸与外观自定义交互设计。
- **[LeiFetch](https://github.com/bileizhen/LeiFetch)** — 参考了其全局连接预算控制、主机限流自适应降级、`Accept-Encoding: identity`、128 KiB 大块 I/O 与后台 `WakeLock` 保活思路。
- **[AndroidLiquidGlass (Backdrop)](https://github.com/Kyant0/AndroidLiquidGlass)**（Apache-2.0）— 液态玻璃实时模糊与折射渲染库。

### 使用的第三方组件

- **[libtorrent4j](https://github.com/aldenml/libtorrent4j)** — MIT License
- **[sing-box](https://github.com/SagerNet/sing-box)** — GNU General Public License v3.0
- **[OkHttp](https://square.github.io/okhttp/)** — Apache License 2.0
- **[AndroidX (Core, Lifecycle, Compose, Material 3, Room)](https://developer.android.com/jetpack)** — Apache License 2.0
- **[Kotlin & kotlinx.coroutines](https://kotlinlang.org/)** — Apache License 2.0

---

## 免责声明与开源协议

> **免责声明**：`Lumina` 为独立开源 Android 项目，与上述参考或致敬的上游项目均无从属或官方背书关系。所有商标归其各自所有者所有。
>
> *本项目源自对 [Prism Download Manager](https://github.com/FortoGraphy/prism-download-manager) 的致敬，由 **Nvda_Dev.** 提供思路，依托 **Google Antigravity** 构建而成。*

本项目基于 **[MIT License](LICENSE)** 开源。

联系方式：[Telegram @nvda_dev](https://t.me/nvda_dev)
