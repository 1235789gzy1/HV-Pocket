# HentaiverseApp

English | [简体中文](README.zh-CN.md)

An unofficial native Android client for [HentaiVerse](https://hentaiverse.org), built with Kotlin, Jetpack Compose and Material 3. Game pages are parsed into native screens; an embedded WebView handles sign-in and interactive verification.

**Current version: 0.3.0-beta4** · **Android 15+ (API 35)** · **arm64-v8a**

> **0.3.0-beta4 is a bug-fix heavy release.** It fixes a large batch of serious defects: battle rule actions could not chain, rule/brick drag reordering did not work, rule deletion had no confirmation, Armory navigation dropped you back to the home page, the "All" category bounced to another tab, price comparison disappeared outside a single category, equipment caches went stale after switching gear sets, settlement tables mixed battle-log lines into the item list, and several messages were left untranslated.

[Download releases](https://github.com/1235789gzy1/HentaiverseAPP/releases) · [Report an issue](https://github.com/1235789gzy1/HentaiverseAPP/issues)

## Features

### Character
- Overview, equipment and inventory management, abilities, training and Hath Perks.
- Equipment quality colors, affix descriptions, filtering and stat comparison; battle-item slot management.
- Training plans and completion notifications; stamina recovery and difficulty shortcuts.
- Persistent and Isekai world switching, with a distinct Isekai theme.
- Shared memory and disk caching for ability sprites to avoid repeated downloads.

### Battle
- Native battle controls, enemy status effects, skillbook and item panels, battle log and settlement statistics.
- Visual condition-rule editor: combine conditions, equipment checks, status/resource checks and target filters with skill, item, sequence and reminder actions.
- Editable quick macros, long-press step reordering and optional active-buff skipping. The default three-draught macro refreshes draughts even while their effects remain active.
- Unified item icons and names in selectors and rule actions; customizable status-effect display, fullscreen behavior and UI layout.
- Pre-battle checks, random-encounter monitoring and notifications.

### Bazaar
- Item shop, market and reference prices, currency exchange, lottery tracking, MoogleMail, Shrine and Monster Lab.
- Armory repair, upgrades, enchantments and stat fusion, including an automatic fusion planner.
- Item/equipment mail attachments, Shrine reward summaries and inventory-aware actions.

### Application
- English and Simplified Chinese interface and game terminology.
- Material 3, light/dark themes and optional dynamic colors.
- WebView login with session-cookie synchronization; configurable HTTP/SOCKS proxy for game requests.
- Background monitoring, update checking and configurable screen layouts.

## Beta 3 highlights

This release adds the condition-rule engine and quick macros, configurable battle layouts, richer settlement information, currency exchange and Hath Perks pages. It also improves home-page caching, mail and equipment interactions, introduces 28 vector item icons with shared labels, persists ability sprites, and fixes item-panel system-bar padding and draught refresh behavior.

This is a beta. Verify action rules and macro steps before use; server-side state and game-page changes can affect parsing and actions. Include reproduction steps and sanitized logs in issue reports, not account cookies or credentials.

## Install

1. Open [Releases](https://github.com/1235789gzy1/HentaiverseAPP/releases) and select the desired beta.
2. Install `app-debug.apk` on an Android 15+ ARM64 device. Debug builds use package `com.hentaiverse.app.debug`.
3. `app-release-unsigned.apk` is an **unsigned** optimized build: sign it with your own key before installation. Its package is `com.hentaiverse.app`.
4. In-place upgrades require a matching package name and signing key. Local and GitHub CI debug keys may differ; preserve important data before changing build sources.

Complete login and any interactive verification in the embedded WebView. The game client imports session cookies automatically. Proxy configuration for OkHttp game requests does not automatically configure the login WebView; that follows the device/WebView network configuration.

## Build and test

Requirements: JDK 21 (used by CI), Android SDK Platform 35, and the included Gradle wrapper. JVM bytecode targets Java 17. Configure `sdk.dir` in your local `local.properties`, or use the Android SDK environment variables.

```bash
# Linux / macOS
./gradlew testDebugUnitTest assembleDebug assembleRelease

# Windows PowerShell
.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease
```

Outputs:
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Unsigned release APK: `app/build/outputs/apk/release/app-release-unsigned.apk`
- Test report: `app/build/reports/tests/testDebugUnitTest/index.html`

The release build uses code/resource shrinking. No private release signing key is included in this repository.

## Project structure

```text
app/src/main/java/com/hentaiverse/app/
├── core/          # Networking, persistence, dictionaries, shared UI
├── di/            # Hilt dependency injection
├── feature/
│   ├── auth/      # Login and session import
│   ├── character/ # Overview, inventory, equipment, abilities, training
│   ├── battle/    # Parsing, rules, macros, battle UI and statistics
│   ├── bazaar/    # Shop, market, armory, mail and other facilities
│   ├── news/      # Background monitoring and notifications
│   └── settings/  # Preferences and layout configuration
└── navigation/    # Routes and navigation
```

The single `:app` module uses MVVM-style feature organization, Hilt, Coroutines/StateFlow, OkHttp, Jsoup, Kotlinx Serialization, Room, DataStore and Coil 3. Reference pages, captures and local tools are excluded from version control.

## CI and releases

GitHub Actions runs unit tests and builds debug and unsigned release APKs on pushes to `main`/`master` and pull requests targeting those branches. Pushing a `v*` tag also publishes those APKs to GitHub Releases. Tags containing `beta`, `alpha` or `rc` are marked as prereleases.

HentaiverseApp is a community project and is not affiliated with HentaiVerse or E-Hentai.
