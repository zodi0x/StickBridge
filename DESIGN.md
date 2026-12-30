# StickBridge — Design System (`DESIGN.md`)

## 1. Product Overview
**StickBridge** is a native Android utility app (Kotlin + Jetpack Compose + Material 3) that transfers Telegram sticker packs (static `.webp`, animated `.tgs`, video `.webm`) into WhatsApp and WhatsApp Business with minimal friction.

**Tone & Aesthetic:** Clean, playful-yet-precise, calm, zero-clutter Material 3 Expressive utility. Stickers are the visual heroes — chrome stays quiet and tonal.

## 2. Color System (Material 3 + Dynamic Color Ready)

### Dark Theme (Primary Showcase)
- **Primary:** `#6AD9C2` (Soft Mint Teal) — primary actions, selected checkmarks, active badges
- **On Primary:** `#00382F`
- **Primary Container:** `#005145` — `Animated` badge, `Import` FAB container, conversion progress card
- **On Primary Container:** `#BDF2E5`
- **Secondary:** `#9AC5F4` (Telegram-inspired soft blue) — auto-split banners, token setup card
- **On Secondary:** `#00315B`
- **Secondary Container:** `#17497A`
- **On Secondary Container:** `#D6E8FA`
- **Background / Surface:** `#0F1514` (Deep Charcoal Teal)
- **Surface Container Low:** `#161D1C` — pack cards, settings cards, import cards
- **Surface Container:** `#1B2322`
- **Surface Container High:** `#242E2C` — sticker grid tiles, neutral pill badges, preview frames

### Light Theme
- **Primary:** `#0E7C6B` (Bridge Teal)
- **On Primary:** `#FFFFFF`
- **Primary Container:** `#BDF2E5`
- **On Primary Container:** `#00211B`
- **Secondary:** `#2B6CB0`
- **Secondary Container:** `#D6E8FA`
- **On Secondary Container:** `#0B2545`
- **Background / Surface:** `#F8FAFA`
- **Surface Container Low:** `#F2F6F5`
- **Surface Container:** `#ECF1F0`
- **Surface Container High:** `#E5ECEA`

## 3. Typography
- **Font Family:** Android system default (`Roboto` / `Google Sans` on Pixel), monospace for Diagnostics Logs.
- **Screen Titles:** Bold, large top app bar on Home (`My Packs`), clean medium-weight top bar on sub-screens.
- **Card Titles:** `titleSmall` / `titleMedium`, SemiBold, single-line ellipsis.
- **Badges & Hints:** `labelSmall`, Medium/SemiBold.

## 4. Shape, Elevation & Spacing
- **Cards & Containers:** `20.dp` rounded corners (`surfaceContainerLow`), flat tonal elevation (no heavy drop shadows).
- **Sticker Tiles:** `16.dp` rounded corners (`aspectRatio(1f)`), `1.5.dp` primary border when selected, `2.dp` error border on conversion failure.
- **Inner Media Previews:** `14.dp` rounded corners.
- **Pills & Badges:** Fully rounded (`999.dp`).
- **Buttons:** Rounded pill / M3 standard filled & tonal buttons with `18.dp` leading icons.
- **Grid Spacing:** `16.dp` screen padding, `12.dp` gap on Home card grid, `10.dp` gap on 3-column Editor grid.
- **Motion:** Material 3 Emphasized easing (`0.2, 0.0, 0.0, 1.0`) with predictive back slide + scale + fade transitions.

## 5. Screens to Design (Mobile 9:20)

### 1. Home / My Packs Screen
- Collapsible **LargeTopAppBar** titled `My Packs` with subtle subtitle (e.g., `2 sticker packs ready to manage`) and **Settings** gear icon button on top right.
- 2-column adaptive **card grid** showing saved sticker packs:
  - Square sticker preview thumbnail (`1:1`) with subtle overflow `⋮` menu icon (Edit, Add to WhatsApp, Add to WA Business, Delete).
  - Pack Name + Publisher name.
  - Compact status pills: `Animated` (teal accent) or `Static`, sticker count pill (`24`), and verified `✓ In WhatsApp` green-teal status line when added.
- Bottom-right **Extended FAB:** `+ Import`.
- Polished empty state with circular icon container, title, short description, and centered prompt.

### 2. Import Screen
- Clean top app bar (`Import Stickers`) with back arrow and Settings gear.
- **Segmented Button toggle:** `Direct Link` | `Bot Inbox`.
- Optional compact **Connect Bot Token** banner card (shown only if no token is saved) with masked input and `Save Token` tonal button.
- **Direct Link card:** URL text field (`https://t.me/addstickers/Animals`) with trailing Paste button + full-width `Fetch Sticker Pack` button.
- **Bot Inbox card:** Short instruction text + `Fetch Forwarded Stickers` button.
- Subtle bottom card: `Want to test first?` with `Try Demo` outlined button.

### 3. Pack Editor Screen
- Top app bar with pack title, back arrow, and Save icon.
- Compact editable `Pack Name` and `Publisher` outlined text fields.
- Status pill row: `Animated`/`Static`, `24/30 selected`, `24 converted`.
- Conditional **Auto-Split Banner** (secondary container) when `> 30` stickers: explains WhatsApp's 30-sticker limit and offers one-tap `Auto-Split into N Packs`.
- Dedicated **Preview Loading Card** while thumbnails download (`Loading sticker previews...` + linear progress bar + `X / Y loaded`).
- **Conversion Progress Card** (`Converting 12/30...` + linear progress bar).
- Helper row: `Tap to toggle • Long-press to reorder` + **Select All / Deselect All** text button on the right.
- **3-column Sticker Grid:**
  - Clean square tile showing the live sticker preview (or subtle linear loading bar while fetching — **no duplicate big emoji**).
  - Top-left circular checkmark badge.
  - Top-right circular `×` remove button.
  - Bottom-left tiny emoji pill (and error icon if failed).
  - Bottom-right subtle `▶ ANIM` pill on unconverted animated stickers.
  - **No star icon** on tiles (the first selected sticker is automatically used as the `96×96` tray icon).
- **Sticky Bottom Action Bar:** Equal-width `Convert / Re-convert` (tonal button) and `Add to WA / Update WA` (primary filled button).
- **WhatsApp Target Bottom Sheet:** Clean choices for `WhatsApp` and `WhatsApp Business`.

### 4. Settings Screen
- Clean grouped cards with primary-tinted leading section icons:
  - **Appearance:** Segmented toggle (`System` | `Light` | `Dark`), Material You dynamic color switch, Default Publisher input.
  - **Telegram Bot Token:** Masked token field, connection status text, `Save & Verify` button, delete icon.
  - **Storage & Diagnostics:** Cache size + `Clear Cache` button, `Logs / Diagnostics` row opening a readable monospace bottom sheet modal.
