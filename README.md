# iPhone Keyboard for Android (iOS 18 Style)

An authentic, lightweight iPhone (iOS 17/18) keyboard clone built natively for Android in Kotlin.

## Features

- **Pixel-accurate iOS Keyboard UI**:
  - Exact iOS Light (`#D1D3D9` / `#FFFFFF` / `#ABB0BA`) and Dark (`#1C1C1E` / `#636366` / `#3A3A3C`) palettes with 1dp bottom key shadows and `5.5dp` rounded corners.
  - Dynamic blue Action/Return key (`return`, `search`, `go`, `send`, `done`, `next`) matching `EditorInfo.imeOptions`.
  - Floating iOS **Key Press Pop-up Bubble** and **Long-Press Accent Selector Pill** (`a -> á à ả ã ạ ă â`, `d -> đ`, etc.).
  - Vector-drawn iOS Shift (outline / filled / Caps Lock underline), Backspace, and Emoji icons.
- **Built-in Vietnamese Telex (`VI` / `EN` quick toggle)**:
  - Full Telex support (`aw -> ă`, `aa -> â`, `ee -> ê`, `oo -> ô`, `ow -> ơ`, `uw -> ư`, `dd -> đ`, tone marks `s f r x j`, `z` to clear tone).
- **Authentic iOS Interactions**:
  - **Spacebar Trackpad Mode**: Hold spacebar and slide left/right to move the cursor.
  - **QuickType Suggestion Strip**: 3-column predictive text bar with vertical dividers.
  - **Synthesized iOS Key Clicks**: Crisp, ultra-low-latency iPhone-style mechanical tap sounds (`AudioTrack`).
  - **iOS Emoji Keyboard**: Categorized emoji picker with `ABC` and `⌫` bar.
  - **Auto-Capitalization** & **Double-Space Period (`. `)**.
- **iOS Settings Companion App**:
  - Guided 2-step setup with live status check, built-in test text box, Auto/Light/Dark theme switcher, and toggles for every feature.

## Build from Source

```bash
./gradlew assembleDebug
```

The APK will be generated at `app/build/outputs/apk/debug/app-debug.apk`.
