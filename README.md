# HentaiverseAPP

English | [简体中文](README.zh-CN.md)

An unofficial native Android client for [HentaiVerse](https://hentaiverse.org), built with Kotlin, Jetpack Compose, and Material 3. Game pages are parsed directly into native screens, with an embedded WebView handling login and interactive verification.

**Android 8.0+ (API 26)** · **arm64-v8a** · **Kotlin + Jetpack Compose**

[Official Website & Guide](https://1235789gzy1.github.io/HentaiverseAPP/) · [Releases](https://github.com/1235789gzy1/HentaiverseAPP/releases) · [Telegram Channel](https://t.me/HentaiverseApp) · [Issues](https://github.com/1235789gzy1/HentaiverseAPP/issues)

> For full feature showcases, screenshots, animated demos, HV guides, and changelogs, visit the [Official Website](https://1235789gzy1.github.io/HentaiverseAPP/) or [GitHub Releases](https://github.com/1235789gzy1/HentaiverseAPP/releases).

## Core Features

- **Battle & Automation Assistance**: Native battle UI with hold-to-attack, real-time action speed & network latency (ms) telemetry, floating damage popups, visual block-based condition rule engine, customizable quick macros (with anti-misclick confirmation & haptics), and settlement analytics.
- **Character & Equipment**: Overview, persona switching, equipment sets with quality/affix coloring & excellence ratings, stat comparison, inventory & hotbar management, abilities, training plans, and Hath Perks.
- **Bazaar & Facilities**: Item Shop, Market & reference prices, Armory (organize, repair, upgrade, enchant, stat fusion planner), Snowflake's Shrine (19-slot flat picker + jackpot haptics), Monster Lab (daily gift tracking & batch upgrades), MoogleMail, Lotteries, and Currency Exchange.
- **Multi-World, Network & Sync**: Persistent & Isekai switching, background encounter/training notifications, native 2-column landscape & camera-style rotation, scoped HTTP/SOCKS5 proxy (HV / EH / Both), custom HV/EH endpoints, and full JSON / WebDAV backup & sync.

## Architecture & Project Structure

```text
app/src/main/java/com/hentaiverse/app/
├── core/          # Networking (OkHttp / scoped proxy / cookies), persistence, i18n dictionaries, shared UI & rotation
├── di/            # Hilt dependency injection modules
├── feature/
│   ├── auth/      # Embedded WebView login & session cookie synchronization
│   ├── character/ # Overview, equipment, ratings, inventory, abilities, training & Hath Perks
│   ├── battle/    # HTML/JSON battle parser, block rule engine, macros, telemetry & settlement stats
│   ├── bazaar/    # Shop, market, armory, shrine, monster lab, mail, lotteries & exchange
│   ├── news/      # Background encounter / training / news monitors & notifications
│   └── settings/  # Preferences, proxy/endpoint config, layout customization & WebDAV backup
└── navigation/    # Compose Navigation graph & adaptive portrait/landscape rails
docs/              # Official GitHub Pages website (HTML/CSS/JS + WebP screenshots & demos)
```

The Android app is structured as a single `:app` module following feature-based MVVM with Hilt, Coroutines/StateFlow, OkHttp, Jsoup, Kotlinx Serialization, Room, DataStore, and Coil 3.

## Build & Test

Requirements: **JDK 21**, **Android SDK Platform 35** (`minSdk = 26`, `targetSdk = 35`), and the included Gradle Wrapper.

```bash
# Linux / macOS
./gradlew testDebugUnitTest assembleDebug assembleRelease

# Windows PowerShell
.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease
```

Release builds enable R8 code & resource shrinking and target `arm64-v8a`. Signing credentials are never committed to the repository; GitHub Actions handles CI builds, GitHub Releases, and optional Telegram distribution on `v*` tags.

---

HentaiverseAPP is an open-source community project and is not affiliated with HentaiVerse or E-Hentai.
