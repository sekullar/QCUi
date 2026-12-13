# QCUi

**A faster, cleaner, unofficial Android companion app for QCY earbuds.**

🇹🇷 [Türkçe](README.tr.md)

QCUi replaces the official QCY app with a lightweight Kotlin + Jetpack Compose client that talks to the earbuds directly over Bluetooth LE: no account, no ads, no tracking, and it opens instantly.

> ⚠️ Not affiliated with, endorsed by, or connected to QCY. "QCY" is a trademark of its respective owner. Use at your own risk.

## Features

- **Every QCY model, not just one**: the official app renders each model's settings from a server-side "control panel" definition. QCUi implements the same engine, so it supports **176 models** out of the box. All panels are bundled for offline use and refreshed from the server based on your firmware.
- **Noise control**: ANC / transparency / normal, including per-mode scenes (adaptive, indoor, outdoor, commute, …)
- **Equalizer**: presets, plus a custom multi-band parametric EQ with a live frequency-response curve
- **Touch controls**: remap single, double, triple and long-press gestures per earbud
- **Battery**: left, right and case, with charging state (also read from BLE advertisements before connecting)
- **Everything else the model supports**: game / low-latency mode, LDAC, dual-device connection, in-ear detection, sleep mode, auto power-off, standby, prompt language and volume, channel balance, rename, factory reset, …
- **Find my earbuds**: plays a tone routed to the left or right earbud
- **Home screen widgets**: battery (left / right / case, read from BLE advertisements, no connection needed) and one-tap noise control (ANC / transparency / off)
- **Auto-reconnect** to the last used earbuds
- Light / dark theme following the system, with spring-based motion

## Status

| Area | State |
|---|---|
| Protocol, panel engine, BLE | ✅ implemented, unit-tested against all 176 panels |
| UI | ✅ |
| Live verification | 🧪 in progress on a QCY MeloBuds Pro |
| Not yet supported | ear-tip fit test, LED settings, AI ANC, head gestures, alarm, firmware update (OTA) |
| Not supported | JieLi-chip models (different protocol) |

## Building

Requirements: JDK 17+, Android SDK (platform 35, build-tools 35.0.0). Android 10+ device.

```sh
cd android
./gradlew assembleDebug          # APK in app/build/outputs/apk/debug/
./gradlew testDebugUnitTest      # protocol / panel tests
```

Start with fake data (UI only, no earbuds needed):

```sh
adb shell am start -n com.seku.qcy/.MainActivity --ez demo true
```

## How it works

The BLE protocol, the server-driven panel format and the advertisement layout are documented in **[PROTOCOL.md](PROTOCOL.md)** (in Turkish). In short:

- GATT service `0000A001-…`. Settings are written as `FF len (cmd len data)*` frames to `1001`, and state comes back as notifications on `1002`.
- Battery, EQ and key mappings have their own characteristics.
- Each model's settings UI comes from `findControlPanels`. QCUi maps every layout type to a typed `PanelItem`, and the UI renders those items generically.

```
android/app/src/main/java/com/seku/qcy/
├── core/       UI ↔ backend contract (state, panel items, actions)
├── protocol/   frame encoding, commands, advertisement parsing
├── panel/      server-driven panel engine, catalog, EQ math
├── ble/        GATT session, scanner, controller
└── ui/         Compose UI
tools/          scripts used to fetch panels and build bundled assets
```

## License

Not yet chosen. All rights reserved until a license is added.
