# StickBridge

[![Latest Release](https://img.shields.io/github/v/release/zodi0x/StickBridge?label=release&style=flat-square)](https://github.com/zodi0x/StickBridge/releases/latest)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue?style=flat-square)](LICENSE)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-3DDC84?style=flat-square)](https://github.com/zodi0x/StickBridge/releases/latest)

A native Android app (Kotlin + Jetpack Compose + Material 3) that transfers Telegram sticker packs (static `.webp`, animated `.tgs`, and video `.webm`) into WhatsApp and WhatsApp Business — processed locally on your device.

## Download

Grab the latest signed APK from [**GitHub Releases**](https://github.com/zodi0x/StickBridge/releases/latest).

Each release includes a `.sha256` checksum file so you can verify the APK integrity before installing.

## Features

- **My Packs (Home):** Clean card grid displaying saved sticker packs with static/animated badges, sticker count, WhatsApp status, and quick Add/Update actions.
- **Import:**
  - **Direct Link (Primary):** Paste a `t.me/addstickers/<pack_name>` URL or share directly from Telegram via Android's Share Sheet (`ACTION_SEND`).
  - **Custom Bot Inbox (Optional):** Store a personal `@BotFather` token securely with `EncryptedSharedPreferences` and fetch forwarded stickers via `getUpdates`.
  - **Built-in Demo Pack:** Try the editor, reordering, tray icon selection, and conversion pipeline locally with zero setup.
- **Pack Editor:**
  - Smooth long-press drag-to-reorder sticker grid with edge auto-scrolling, tap to select/deselect, and select/deselect all controls.
  - Pick any sticker as the `96×96` tray icon (defaults to the first sticker).
  - Preserves Telegram emoji metadata per sticker for WhatsApp search.
  - Editable **Pack Name** and **Publisher** fields.
  - **Auto-Chunking:** Detects packs with `> 30` stickers and offers one-tap splitting into `Pack Name (1/3)`, `Pack Name (2/3)`, etc. (balancing the tail chunk to meet WhatsApp's minimum of 3 stickers).
  - Real-time background conversion progress via WorkManager (`Converting 12/30...`) with per-sticker error reporting.
- **WhatsApp & WhatsApp Business:** Creates and updates sticker packs seamlessly through the official WhatsApp Sticker API (`ContentProvider`).
- **On-Device Privacy & Diagnostics:** All sticker conversion happens locally on your phone. Includes cache clearing and a readable **Logs / Diagnostics** viewer.

## Quick `@BotFather` Setup (For Telegram Links & Bot Inbox)

To fetch packs from Telegram's Bot API, StickBridge uses your own free bot token:

1. Open Telegram, search for **@BotFather**, and send `/newbot`.
2. Choose a display name and username ending in `bot`.
3. Copy the API token BotFather replies with and paste it into StickBridge under **Settings → Telegram Bot Token**.

Your token is stored locally on your device using Android's `EncryptedSharedPreferences` and is only sent directly to `api.telegram.org`.

## Sticker Conversion Pipeline

- **Static stickers:** WebP, `512×512` (transparent padding, preserves aspect ratio), `< 100 KB`.
- **Animated stickers (`.tgs` / `.webm`):** Rendered via Lottie / `MediaMetadataRetriever` and muxed into a spec-compliant animated WebP container (`RIFF` / `VP8X` / `ANIM` / `ANMF`) at `512×512`, `< 500 KB`. An auto-compression stepper progressively lowers FPS (`30 → 20 → 15`) and WebP quality until the output fits under `500 KB`.
- **Tray icons:** `96×96` PNG (with WebP fallback), `< 50 KB`.

## Project Structure

```text
app/src/main/java/com/stickbridge/app/
├── StickBridgeApp.kt            # Application + AppContainer DI
├── MainActivity.kt              # Compose host + ACTION_SEND Share Sheet receiver
├── data/
│   ├── local/                   # Room DB, DAOs, DataStore, EncryptedSharedPreferences
│   ├── remote/                  # Retrofit Telegram Bot API client & link parser
│   └── repository/              # StickerRepository & DiagnosticsLogger
├── domain/model/                # Domain models & PackChunker
├── converter/                   # StickerConverter, AnimatedWebpEncoder, TgsFrameRenderer, WebmFrameExtractor, ConversionWorker
├── whatsapp/                    # StickerContentProvider, ContentsJsonManager, WhatsAppHelper
└── ui/                          # Compose screens (splash, setup, home, importer, editor, settings, about), components, theme, navigation
```

## Build & Release

- **Debug builds (`.github/workflows/build-debug-apk.yml`):** Automatically compiled on pushes to `main` and pull requests, uploaded as workflow artifacts (14-day retention).
- **Signed releases (`.github/workflows/release.yml`):** Triggered when pushing a `v*` tag (e.g., `v1.0.0`). Requires these repository secrets:
  - `KEYSTORE_BASE64` — base64-encoded release `.jks` keystore
  - `KEYSTORE_PASSWORD` — keystore password
  - `KEY_ALIAS` — key alias inside the keystore
  - `KEY_PASSWORD` — key password
- **Build locally:** Open the project in Android Studio or run:

```bash
gradle assembleDebug
```

## License

Released under the [MIT License](LICENSE) © 2026 [Zodi0x](https://github.com/zodi0x).
