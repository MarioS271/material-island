# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

Material Island is a single-module Android app (Kotlin, Jetpack Compose, Material 3 Expressive) that draws a capsule around the front camera and fills it with live activities, status events and a tap menu. [README.md](README.md) describes the features, permissions and known limits.

## Commands

```bash
./gradlew assembleDebug                                   # build the APK
./gradlew installDebug                                    # build and install on a connected phone
./gradlew testDebugUnitTest                               # all unit tests
./gradlew testDebugUnitTest --tests '*BudsTest'           # one test class
./gradlew testDebugUnitTest --tests '*BudsTest.caseKeepsItsLastKnownLevel'
./gradlew lintDebug                                       # Android lint, without a baseline
adb shell am start -n net.marios271.material_island/.MainActivity
adb logcat -b crash -d
```

The unit tests run on the JVM and cover the pure logic. Overlay, services and gestures can only be checked on a device. Reinstalling keeps the accessibility service and the notification access enabled.

## Architecture

Everything runs in one process. `MaterialIslandApp` initializes the two singletons, `SettingsRepository` and `IslandController`. The system starts two services that feed the controller:

- `IslandAccessibilityService` owns the overlay window (`IslandOverlay`), `SystemMonitor` (battery, radios, audio, torch, and through it `BudsMonitor`) and `IslandActions`, which runs whatever the user taps.
- `IslandNotificationListener` turns notifications into timer, recording and download items, and owns `MediaMonitor`.

Data flows one way: sources call `IslandController` (main thread only), which sorts the ongoing activities by the user's priority, combines them with the UI state in `resolveState`, and publishes an `IslandState` that `IslandRoot` renders.

Items are either `OngoingItem` (stays until its source ends) or `TransientItem` (status events and the earbud card, which leave by themselves). A new item type needs a branch in `CardContent`, `MiniContent` and `IslandActions.open`.

Decisions live in pure functions in `core/` (`resolveState`, `orderOngoing`, `keptSelection`, `liveKind`, `menuGap`, the formatters, the Fast Pair parser), so that they can be tested without a device.

## Pitfalls

**Stored defaults.** `SettingsRepository.update` writes every setting, so an installed app has a stored value for each of them, chosen by the user or not. Changing a default in code does not reach it. Store the setting under a new key and take over the value of the old key only where it differs from the old default, as `priority` and `menuElements` do. A new setting needs a field in `IslandSettings`, a write in `update`, a read and a key.

**The overlay is not an activity.** Nothing recreates it when the configuration, the app language or the system colors change. These reach it through `IslandEnvironment`, and services that need a string use `localized()`.

**Overlay window.** On Android 13 and later the window keeps a constant size that fits the largest card, and only its touchable region follows the capsule. `IslandRoot` computes that region.

**Timers.** Google Clock posts `Notification.MetricStyle`, with neither title nor text. Other clocks use a chronometer in `RemoteViews`. `service/Chronometers.kt` reads both.

**Earbud battery.** It comes from the Fast Pair message stream over RFCOMM, which Google Play services use as well. Only one connection can exist: the first attempt drops theirs and fails, the second one succeeds. Keep reads rare and close the socket after the answer.

**Media.** Paused media stays as long as its session exists. Sessions of Play services and Google Home are remote controls for other devices' casts and are ignored.

**API levels.** `minSdk` is 31. The in-app language choice needs 33, live update settings and `MetricStyle` need 36.

User-facing strings exist in both `res/values/strings.xml` and `res/values-de/strings.xml`.
