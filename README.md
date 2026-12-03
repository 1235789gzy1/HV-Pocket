# HentaiverseApp

A deeply customized Android client for [HentaiVerse](https://hentaiverse.org) — a free online game hosted by E-Hentai.org.

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Architecture | MVVM + Clean Architecture (feature modules) |
| DI | Hilt |
| Navigation | Navigation Compose |
| Networking | OkHttp 4 + Retrofit 2 |
| Serialization | Kotlinx Serialization |
| Storage | Room + DataStore Preferences |
| Image Loading | Coil 3 |
| Target ABI | arm64-v8a only |
| Min SDK | API 35 (Android 15) |

## Features

- **4-Tab Bottom Navigation**: World / Battle / Inventory / Settings
- **Multi-language**: English, 简体中文, 繁體中文, 日本語
- **Proxy Support**: HTTP/SOCKS proxy for all network requests
- **CF Login Flow**: Embedded WebView for Cloudflare + E-Hentai login
- **Cookie Bridge**: Automatic cookie import from WebView to OkHttp session
- **Themeable UI**: Material You dynamic colors + reserved slots for future themes

## Project Structure

```
app/src/main/java/com/hentaiverse/app/
├── HentaiverseApplication.kt   # Hilt app class
├── MainActivity.kt             # Single activity
├── core/
│   ├── network/                # OkHttp, proxy, cookie jar
│   ├── data/                   # Room DB, DataStore, repos
│   ├── domain/                 # Domain models, repo interfaces
│   └── ui/theme/               # Material3 theme, colors, type, shapes
├── di/                         # Hilt modules
├── feature/
│   ├── auth/                   # WebView login + CF handling
│   ├── world/                  # World tab (character, map, quests)
│   ├── battle/                 # Battle tab (combat, monsters, arena)
│   ├── inventory/              # Inventory tab (items, equipment, shop, forge)
│   └── settings/               # Settings tab (proxy, theme, language, account)
└── navigation/                 # NavHost, Screen routes, bottom bar
```

## Building

Requires Android Studio Ladybug (2024.2.1) or later.

```bash
./gradlew assembleDebug
```

The APK targets arm64-v8a only and requires Android 15 (API 35)+.

## Login Flow

1. App opens → checks for existing session cookies
2. If no session → opens embedded WebView at forums.e-hentai.org login page
3. User manually completes Cloudflare verification (human interaction required)
4. User fills in EH credentials and submits
5. App detects redirect to hentaiverse.org → imports cookies from WebView to OkHttp
6. All subsequent API requests carry the session cookies automatically

## Proxy Configuration

Go to **Settings → Proxy** to configure:
- Proxy type: HTTP or SOCKS5
- Host and port
- Optional username/password authentication

The proxy applies to all OkHttp requests (game API calls). The WebView login
uses the system proxy or the host device's network settings.
