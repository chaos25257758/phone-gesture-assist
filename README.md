# Phone Gesture Assist

Control your phone without touching the screen — wave your hand over the proximity sensor to scroll and flip pages.

> **Status:** Core pipeline working. No tests yet. APK distribution only (not on Play Store).

## How It Works

Your phone's proximity sensor (the one that turns off the screen during calls) reports either **near** or **far**. This app translates hand gestures into swipe events:

| Gesture | Signal | Timing | Action |
|---------|--------|--------|--------|
| **Quick wave** | Near → Far | < 600ms (adjustable) | **Scroll down** (simulates finger swipe up) |
| **Hover & leave** | Near → Far | ≥ 2s hold (adjustable) | **Scroll up** (simulates finger swipe down) |

The app injects swipe gestures via Android's **AccessibilityService** — it works in **any app**: browsers, photo galleries, ebook readers, social media.

## Screenshots

| Main screen | With floating hand | Quick Settings tile | Notification |
|:-----------:|:------------------:|:-------------------:|:------------:|
| [![Main screen](docs/screenshot-main-english.jpg)](docs/screenshot-main-english.jpg) | [![Floating hand](docs/screenshot-main-with-floating.jpg)](docs/screenshot-main-with-floating.jpg) | [![Quick Settings](docs/screenshot-settings-tile.jpg)](docs/screenshot-settings-tile.jpg) | [![Notification](docs/screenshot-notification.jpg)](docs/screenshot-notification.jpg) |

*UI adapts to system language (Chinese / English).*

## Use Cases

- Reading recipes while cooking with messy hands
- Flipping pages while wearing gloves in winter
- Scrolling sheet music while playing an instrument
- Browsing content without touching the screen (workshop, lab, etc.)

## Requirements

- Android 7.0+ (API 24)
- A phone with a built-in proximity sensor (virtually all Android phones)
- Two permissions must be granted:
  - **Accessibility Service** — to inject swipe gestures
  - **Display over other apps** — for the floating hand indicator (optional)

## Quick Start

### Build from source

```bash
# Clone
git clone https://gitcode.com/liangfa6/phone-gesture-assist-Android.git
cd phone-gesture-assist

# If you're in China, uncomment Aliyun mirrors in settings.gradle.kts
# Build with Android Studio or command line
./gradlew assembleDebug
```

### Install

Install the APK, then:

1. Open the app → accept the disclaimer
2. Grant **Accessibility Service** permission (system will guide you)
3. Grant **Display over other apps** permission (for the floating hand indicator)
4. Toggle the switch ON
5. Wave your hand over the top of your phone (near the earpiece) — quick wave to scroll down, hold then leave to scroll up

### Quick Settings Tile

After first setup, you can toggle the service from the notification shade — add the "Phone Gesture Assist" tile.

## Configurable Options

| Setting | Range | Default |
|---------|-------|---------|
| Quick wave max duration | 200–950ms | 600ms |
| Hover hold duration | 0.8s / 1.5s / 2.5s | 1.5s |
| Vibration feedback | On / Off | Off |
| Floating hand position | 4 corners | Top-right |

## Architecture

```
MainScreen (Compose UI)
  ├── Toggle + 4 config items + dialogs
  ├── GestureForegroundService
  │     ├── ProximitySensorManager    (SENSOR_DELAY_UI)
  │     ├── GestureDetector           (Near→Far state machine)
  │     ├── GestureController         (Gesture → SwipeDirection)
  │     ├── FloatingHandWindow        (translucent 🤚 overlay)
  │     └── Vibrator                  (dead-zone haptic feedback)
  └── GestureAccessibilityService
        └── dispatchGesture()          (200ms vertical swipe)

GestureTileService (Quick Settings tile)
PreferencesManager (SharedPreferences)
```

## Limitations

- **Single sensor** — the proximity sensor only reports near/far binary states. Directional gestures (left/right/up/down) are not possible.
- **Global scope** — gestures work in ALL apps. No per-app filtering (intentional, to keep things simple).
- **Sensor placement** — the proximity sensor is at the top of your phone (near the earpiece). Wave there, not at the screen.
- **No Play Store** — distributed as APK only. No Google Play listing.
- **Foreground service** — the persistent notification is required to keep the service alive. Cannot be dismissed.

## Tech Stack

- Kotlin 2.0.21 + Compose Compiler Plugin
- Jetpack Compose + Material 3
- AGP 9.2.1 + Gradle 9.4.1 + JDK 21
- Min SDK 24, Target SDK 36

## License

MIT — see [LICENSE](LICENSE)

## Contributing

This is a small personal project. Bug reports and PRs are welcome, but please open an issue first to discuss significant changes.
