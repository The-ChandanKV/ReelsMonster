# Development prompt log

1. User brief — Build ReelMonster, a native Android app that manually counts Instagram Reels and YouTube Shorts with a draggable floating monster. Use Kotlin, Compose, Material 3, a foreground service and local storage. Include five evolution stages, weekly statistics, settings, build files, testing documentation and a debug APK when supported.
2. Implementation decisions — Use local calendar dates, a rolling seven-day window including today, and a goal as a progress target. Share the same artwork between the dashboard and floating bubble. Start the overlay from a visible activity and expose pause/resume and stop controls in its notification.
3. Verification plan — Use JVM tests for evolution and statistics. Exercise the installed build with ADB where a device is available, and track physical-phone and third-party app checks separately.
4. Emulator review — Check permission setup, overlay controls, offline counting, and data persistence on Android 15. Correct singular labels on the dashboard and record any unavailable third-party checks in TESTING.md.
