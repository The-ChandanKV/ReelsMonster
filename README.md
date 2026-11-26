# ReelMonster — Your Scroll Companion

ReelMonster is a native Android wellbeing app for manually counting Instagram Reels and YouTube Shorts. Tap the floating monster or the Home button once for each reel or short you watch. The monster changes appearance at 11, 26, 51 and 101 counts.

The dashboard shows today's activity, progress toward a daily goal, estimated viewing time, daily best and all-time total. The default daily limit is 40 reels. Statistics cover a rolling seven-day window including today. Average daily activity includes days with zero counts, and ties for most active day go to the most recent date. Time estimates use the current average seconds-per-reel setting (30 seconds by default).

The app uses Kotlin, Jetpack Compose, Material 3, WindowManager, a foreground service and SharedPreferences. It runs on Android 8.0 or newer, works offline and stores records, settings and bubble position on the device.

## Windows command-line setup

Run the following from PowerShell at the project root. If you already have JDK 17 and Android SDK installed, set `JAVA_HOME` and `ANDROID_HOME` to their directories and skip to `$sdkManager`.

```powershell
$dev = Join-Path $env:LOCALAPPDATA 'ReelMonsterDev'
New-Item -ItemType Directory -Force "$dev/jdk", "$dev/sdk/cmdline-tools" | Out-Null
curl.exe -fL https://aka.ms/download-jdk/microsoft-jdk-17-windows-x64.zip -o "$dev/jdk.zip"
tar.exe -xf "$dev/jdk.zip" -C "$dev/jdk"
$env:JAVA_HOME = (Get-ChildItem "$dev/jdk" -Directory | Select-Object -First 1).FullName
$env:ANDROID_HOME = "$dev/sdk"
curl.exe -fL https://dl.google.com/android/repository/commandlinetools-win-13114758_latest.zip -o "$dev/sdk-tools.zip"
tar.exe -xf "$dev/sdk-tools.zip" -C "$dev/sdk/cmdline-tools"
Move-Item -LiteralPath "$dev/sdk/cmdline-tools/cmdline-tools" -Destination "$dev/sdk/cmdline-tools/latest"
$sdkManager = "$env:ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager.bat"
& $sdkManager --licenses
& $sdkManager 'platform-tools' 'platforms;android-35' 'build-tools;35.0.0'
```

Review and accept the applicable SDK licenses when prompted. The Gradle wrapper downloads its pinned Gradle distribution. Initial dependency setup requires internet access.

## Build and install

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
& "$env:ANDROID_HOME/platform-tools/adb.exe" devices -l
& "$env:ANDROID_HOME/platform-tools/adb.exe" install -r .\app\build\outputs\apk\debug\app-debug.apk
& "$env:ANDROID_HOME/platform-tools/adb.exe" shell am start -n app.reelmonster/.MainActivity
```

For ADB, enable Developer options and USB debugging on the phone, plug it in and accept its USB debugging prompt. For manual installation, copy the APK to the phone, open it from Files and allow **Install unknown apps** for that file manager if prompted.

## Enable and use the floating monster

1. Open ReelMonster and tap **Grant overlay permission** on the setup screen. You can also reopen setup from Home or use the permission controls in Settings.
2. In Android's **Display over other apps** settings, select ReelMonster if prompted and allow it. If the shortcut is unavailable, search for **Display over other apps** in Android Settings. Some devices label the setting **Appear on top**.
3. Return to ReelMonster and tap **Enable monster**. On Android 13 and later, allow notifications to use the floating monster's notification controls.
4. Open Instagram or YouTube. Tap the monster to count, drag it to move it, or hold it for **Hide** and **Stop**. Resume a hidden monster from the notification or app Settings. You can also disable it from either location.

On an ADB-connected test device, you can grant overlay permission from PowerShell and then enable the monster in the app.

```powershell
& "$env:ANDROID_HOME/platform-tools/adb.exe" shell appops set app.reelmonster SYSTEM_ALERT_WINDOW allow
```

After a reboot, open ReelMonster to start a new overlay session. Counts and preferences persist across reboots. Android and individual apps can hide overlays on protected screens. See [TESTING.md](TESTING.md) for verification status and the device checklist.

Android platform references for this project are the [AGP 8.9 toolchain requirements](https://developer.android.com/build/releases/agp-8-9-0-release-notes), [overlay window contexts](https://developer.android.com/reference/android/content/Context#createWindowContext(int,%20android.os.Bundle)), and [foreground service restrictions](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start).

## Source layout

- `MainActivity.kt` and `ReelApp.kt` provide permission handling, navigation, and the Home, Statistics and Settings screens.
- `MonsterService.kt` owns the overlay window, touch gestures and foreground notification.
- `ReelData.kt` holds date-keyed counts, preferences, evolution and statistics.
- `MonsterArt.kt` draws the five monster stages with local Android Canvas primitives.
