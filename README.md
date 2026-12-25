<div align="center">

<img src="docs/logo.svg" alt="Material Island" width="100"/>

# Material Island

**A Material 3 Expressive island around the front camera of Android phones: live activities, status events and quick controls in one capsule.**

Made primarily for Google Pixel phones, and tested with a Pixel 9a and Pixel Buds Pro.

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)
![Android](https://img.shields.io/badge/Android-12+-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white)

</div>

---

> [!NOTE]
> **AI disclaimer:** This project, including its code and documentation, is written with AI (Claude Sonnet 5.6). It can contain mistakes, so check the code before you rely on it.

Material Island turns the camera cutout into a capsule that shows what is going on: a running timer, the current song, a download, the charger. A tap opens a card with details and controls. The app finds the camera by itself, takes its colors from the system theme and works without an internet connection.

---

## Features

### Live cards

Ongoing activities stay in the capsule. Their order of importance decides which one is in front, and it can be changed by dragging.

| Card | What it shows |
|:-----|:--------------|
| **Timer and stopwatch** | Running time and the buttons of the clock app (Google Clock and AOSP Clock) |
| **Music and video** | Cover, progress and player controls, also while paused. Casts that the phone does not send itself are left out |
| **Downloads and progress** | Running tasks with a progress bar |
| **Screen recording** | Duration and stop button |
| **Charging** | Power, voltage, current, temperature and time left |

### Capsule events

Short status messages for charging, low battery, Bluetooth, wired headphones, Wi-Fi, ringer mode, Do Not Disturb, flashlight and media volume. Each one can be switched off.

### Tap menu

With no activity running, a tap on the camera opens a menu built from the elements of your choice:

- clock, date, battery level, next alarm, free memory and storage
- sliders for brightness and for media, ring and alarm volume
- 24 tiles, such as Wi-Fi, ringer mode, flashlight, lock and screenshot
- the battery of connected earbuds

Tiles toggle directly where Android allows it and otherwise open the matching system panel.

### Earbuds

Earbuds that speak [Google Fast Pair](https://developers.google.com/nearby/fast-pair/specifications/extensions/deviceinformation), such as the Pixel Buds Pro, report the battery of each earbud and of the case. A card with these levels opens when they connect. The color of the drawn earbuds is chosen in the settings.

### Gestures

| Gesture | Action |
|:--------|:-------|
| Tap on the capsule | Open the card of the current activity, or the menu |
| Long press | Open the app behind the card |
| Swipe sideways | Switch between activities and the menu |
| Swipe down | Expand the capsule |
| Swipe up, or tap on a free area of a card | Close the card |

### Settings

- Size, position, opacity, border and corner radius
- Visibility: always, on the lock screen, in landscape, in fullscreen
- Haptic feedback
- Language: English or German (selectable in the app from Android 13)
- 12 or 24 hour clock, time zone, °C or °F, GB or GiB

---

## Requirements

- A phone with Android 12 or newer and a camera cutout.
- To build: an Android SDK with platform 37.2 and a JDK to start Gradle. The Gradle daemon runs on JDK 25, which Gradle downloads if it is missing.

## Building

Point Gradle at the SDK with the `ANDROID_HOME` environment variable or with `sdk.dir` in `local.properties`, then:

```bash
./gradlew assembleDebug        # build the APK
./gradlew installDebug         # build and install it on a connected phone
./gradlew testDebugUnitTest    # run the unit tests
```

The APK is written to `app/build/outputs/apk/debug/`.

## Setup on the phone

Open the app and grant what you want to use. The main page leads to each permission.

| Permission | Needed for |
|:-----------|:-----------|
| **Accessibility service** (required) | Drawing above the status bar, locking the screen, screenshots and other menu actions |
| **Notification access** | Timer, screen recording, music and download cards, and the Do Not Disturb event |
| **Nearby devices** | Bluetooth events and the earbud battery |
| **Change system settings** | Brightness slider and rotation tile |
| **Do Not Disturb access** | Silent mode and Do Not Disturb tiles |

For an app installed from an APK, Android may grey out the accessibility switch. Choose "Allow restricted settings" in the menu of the app info page.

---

## Privacy

Everything happens on the phone. The app has no internet permission. The accessibility service has access to window content in order to notice an open notification shade, and it only evaluates the position and size of system windows.

## Limitations

- Android shows its own screen recording chip in the status bar. No app can hide it.
- Google Play services use the same Bluetooth channel to the earbuds. Reading their battery briefly disconnects Play services, which reconnects after a few seconds. The app therefore reads rarely, and not at all if both the earbud card and the menu element are switched off.

---

## Project Layout

```text
app/src/main/java/net/marios271/material_island/
├── core/       # State of the island, settings, pure logic
├── island/     # The overlay: capsule, cards, menu and gestures
├── monitor/    # Battery, radios, audio, media sessions and earbuds
├── service/    # Accessibility service and notification listener
└── ui/         # Settings screens of the app
app/src/test/   # Unit tests
```

---

This project is licensed under the **GNU General Public License v3.0** (GPL-3.0-only). See [LICENSE](LICENSE) for details.
