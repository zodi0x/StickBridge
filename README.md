# StickBridge

A native Android app (Kotlin + Jetpack Compose + Material 3) that transfers Telegram stickers (static `.webp`, animated `.tgs`, and video `.webm`) into WhatsApp and WhatsApp Business sticker packs.

## Features

- **My Packs (Home):** Clean card grid displaying saved sticker packs with static/animated badges, sticker count, WhatsApp status, and quick Add/Update actions.
- **Import:**
  - **Direct Link (Primary):** Paste a `t.me/addstickers/<pack_name>` URL or share directly from Telegram via Android's Share Sheet (`ACTION_SEND`).
  - **Custom Bot Inbox (Optional):** Store a personal `@BotFather` token securely using `EncryptedSharedPreferences` and fetch forwarded stickers via `getUpdates`.
  - **Built-in Demo Pack:** Try the editor, reordering, tray selection, and conversion pipeline locally with zero setup.
- **Pack Editor:**
  - Long-press and drag-to-reorder sticker grid, tap to select/deselect, and remove individual items.
  - Pick any sticker as the `96×96` tray icon (defaults to the first sticker).
  - Preserves Telegram emoji metadata per sticker for WhatsApp search.
  - Editable **Pack Name** and **Publisher** fields.
  - **Auto-Chunking:** Detects packs with `> 30` stickers and offers one-tap splitting into `Pack Name (1/3)`, `Pack Name (2/3)`, etc. (balancing the tail chunk to meet WhatsApp's minimum of 3 stickers).
  - Real-time background conversion progress via WorkManager (`Converting 12/30...`) with per-sticker error reporting.
- **Settings:** System / Light / Dark theme toggle, Material You dynamic colors (Android 12+), default publisher, secure Bot Token verification, cache clearing, and a readable **Logs / Diagnostics** viewer.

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
└── ui/                          # Compose screens (home, importer, editor, settings), theme, navigation
```

## Build

Debug APKs are compiled via **GitHub Actions** (`.github/workflows/build-debug-apk.yml`) on pushes to `main`, pull requests, and manual `workflow_dispatch` runs.

- APKs are uploaded strictly as **workflow Artifacts** (retained for 14 days) for testing — no GitHub Releases or tags are published automatically.
- To build locally, open `/home/antigravity/StickBridge` in Android Studio or run:

```bash
gradle assembleDebug
```
