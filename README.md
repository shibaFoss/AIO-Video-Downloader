<div align="center">

<img src="others/images/others/app_logo.png" width=160 height=160 alt="AIO Video Downloader Logo">

# TubeAIO - NextGen 
### *The Next Generation of All-in-One Video — Rewritten from the Ground Up*

<a href="https://tubeaio.com/">
  <img src="others/images/others/feature_img.webp" alt="Download AIO Video Downloader">
</a>

[![License](https://img.shields.io/badge/License-Source--Only-red?style=flat)](LICENSE.md)
[![Platform](https://img.shields.io/badge/Platform-Android%2011.0%2B-blue?style=flat)](https://tubeaio.com)
[![Website](https://img.shields.io/badge/Website-tubeaio.com-orange?style=flat&logo=google-chrome&logoColor=white)](https://tubeaio.com)
[![Downloads](https://img.shields.io/github/downloads/shibafoss/AIO-Video-Downloader/total?style=flat&color=brightgreen&label=Downloads)](https://github.com/shibafoss/AIO-Video-Downloader/releases/)
[![Stars](https://img.shields.io/github/stars/shibafoss/AIO-Video-Downloader?style=flat&color=gold&label=Stars)](https://github.com/shibaFoss/AIO-Video-Downloader/stargazers)
[![Instagram](https://img.shields.io/badge/Instagram-@shibafoss-ff69b4?style=flat&logo=instagram&logoColor=white)](https://instagram.com/shibafoss)
<br/>

<a href="https://tubeaio.com/">
  <img src="others/images/others/download_now.png" width="350" alt="Download AIO Video Downloader">
</a>
</div>

## 📌 About the Project

Welcome to **TubeAIO NextGen** — a ground-up reimagining of the beloved [AIO Video Downloader](https://github.com/shibaFoss/AIO-Video-Downloader/tree/main), one of the most popular source-available video downloaders on GitHub with thousands of downloads and a thriving user base.

### Why a rewrite?

The original AIO Video Downloader was an incredible piece of software. Built on the rock-solid **[yt-dlp](https://github.com/yt-dlp/yt-dlp)** engine, it delivered a smooth, privacy-respecting experience that people genuinely loved. But as feature requests grew — a recommendation engine, torrent support, a full-featured browser, advanced background playback, a movie section — it became clear that bolting these onto the existing architecture would eventually compromise performance, stability, and developer happiness.

So we made a bold decision: **start fresh.**

TubeAIO NextGen is a complete rebuild. Every module, every decision, every line of code has been reconsidered from the ground up — not because the old way was wrong, but because the future we want to build demands a stronger foundation. The spirit of AIO remains unchanged: private, ad-free, and user-focused. But now it's built to scale, evolve, and surprise you.

> 🔗 **Coming from the original AIO?** This project is a fresh branch of the original AIO Video Downloader. For the current stable release, visit the [legacy AIO Video Downloader Branch](https://github.com/shibaFoss/AIO-Video-Downloader/tree/main). TubeAIO NextGen is a sibling project with an expanded vision and a fully redesigned architecture.

## 🎯 Our Vision — What We're Building

This isn't just an update. It's a statement of intent. Here's what the NextGen platform is set to deliver:

| Feature                            | Description                                                                    |
|:-----------------------------------|:-------------------------------------------------------------------------------|
| 🤖 **Recommendation Engine** | Personalized recommendations based on your watch history and activity.         |
| 🎵 **Robust Background Audio**     | Keep music and podcasts playing while using other apps or locking your screen. |
| 🌐 **Built-in Ad-Free Browser**    | Browse without ads with a built-in video grabber for supported content.        |
| 🎬 **Movie Download Section**      | Search movie sources, stream, or download films from within the app.           |
| ⚡ **Torrent Support**              | Download files and media directly through torrents.                            |
| 🔒 **Private Vault**               | Secure, app-locked storage for sensitive media, hidden from the gallery.       |
| 🎬 **Powerful Video Player**       | Hardware acceleration, subtitles, 4K playback, and casting support.            |
| 🌍 **Universal Platform Support**  | Supports 1000+ websites through yt-dlp and the built-in browser.               |
| 🛡️ **Privacy Focused**            | No ads, trackers, or telemetry — your content stays private.                   |


And of course — **everything the original AIO had, and more.** We're not leaving any feature behind.

## 📱 Screenshots

> 📸 **Screenshots below are from the original AIO Video Downloader (legacy). The TubeAIO NextGen UI is being built from scratch with a fresh, modern design. Fresh screenshots coming soon!**

<div align="center">
  <img src="others/images/screenshots/1.0.jpg" width="30%" />
  <img src="others/images/screenshots/2.0.jpg" width="30%" />
  <img src="others/images/screenshots/3.0.jpg" width="30%" />
  <br>
  <img src="others/images/screenshots/4.0.jpg" width="30%" />
  <img src="others/images/screenshots/5.0.jpg" width="30%" />
  <img src="others/images/screenshots/6.0.jpg" width="30%" />
</div>

### 🛠️ Technology Stack

- **Language:** Java-first — 288 Java files to 20 Kotlin (the Kotlin is confined to
  `sysModules/moviesPlugin/`)
- **Architecture:** Single Gradle module (`:app`); screens over an ObjectBox store with hand-rolled
  repository classes
- **UI:** Custom performance-optimized themes (non-Material strict)
- **Async:** `coreUtils.library.process.ThreadTask` (background → result → main thread) in Java;
  Kotlin coroutines inside the movies plugin
- **DI:** none — wiring is manual, there is no DI framework
- **Engines:**
  - **yt-dlp** — the heart of video extraction
  - **youtubedl-android** — Android wrapper for yt-dlp
  - **NewPipe Extractor** — alternative extraction backend

### 🔽 Installation

- ⚠️ NextGen is not yet stable. For daily use, please install AIO Pro instead.
- Download the latest stable APK from tubeaio.com or from the Releases page.
- Install the APK on your Android 11.0+ device (minSdk 30).
- Grant the necessary permissions (storage, network) and you're good to go.

---

> ### 🚧 **NextGen is currently in active development**
>
> **This branch (`nextgen`) is a complete rewrite and is not yet ready for daily use.**  
> For a stable, fully-featured experience, please continue using **AIO Pro** (the original AIO Video Downloader), which is actively maintained and available for download.
>
> 👉 **[Download AIO Pro (Stable)](https://github.com/shibaFoss/AIO-Video-Downloader/releases)**  
> 👉 **[Visit the legacy repository](https://github.com/shibaFoss/AIO-Video-Downloader/tree/main)**

> ### ⚠️ **Source-Only Repository — No Contributions Accepted**
>
> This repository is provided for **source reference and private use only**.
>
> - **No pull requests, feature requests, or external contributions are accepted.**
> - **Redistribution is strictly prohibited**, whether commercial or free.
> - Commercial use requires a separate paid license from the Licensor.
>
> See [LICENSE](LICENSE.md) for full terms.

---
