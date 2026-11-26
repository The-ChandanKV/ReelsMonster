# ReelMonster testing

## Automated checks

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

Unit tests cover evolution boundaries and messages, the seven-day window, moving across local dates, all-time totals and daily best, estimates, and most-active-day ties.

The debug APK built successfully and its signature verified. All five unit tests passed. Android Lint reported zero errors and three dependency-update notices.

## Android 15 emulator

- Installed and launched the app. Verified the dashboard counter, statistics, and estimate with overlay permission disabled. Verified the permission shortcut opened Android settings.
- Verified the overlay stayed visible and counted taps over YouTube and on its Shorts tab. YouTube returned a server error, so playback was unavailable.
- Verified dragging without incrementing, hiding from the hold menu, resuming from the foreground notification, restoring the saved position, and counting in airplane mode.
- Changed the local date by switching the emulator time zone. Verified the new date started at zero, a tap was stored under the new date, and the prior date's count remained intact after returning to it and restarting the app process.
- Verified the count and saved bubble position survived a full emulator reboot. Verified the bubble stayed in bounds during an edge drag and in landscape.
- Revoked the overlay permission while the service was running. Verified the bubble disappeared, the app showed the permission status, and the count remained stored.

## Physical-device acceptance

| Check | Steps and expected result |
| --- | --- |
| Install and launch | Install the debug APK with ADB or Files. The setup screen opens. Tap Go to dashboard and confirm the count is zero. |
| Denied overlay permission | Leave the permission disabled. Settings shows permission required, Enable is disabled and Home counting works. |
| Instagram and YouTube | Grant permission and open Instagram Reels and YouTube Shorts separately. Confirm the bubble shows on both viewing surfaces. |
| Tap and drag | Tap the bubble three times and check Home. Drag it to each edge and rotate the device. It should remain reachable and dragging must never add a count. Disable and re-enable it to check its saved position. |
| Hide, resume and stop | Hold the bubble and choose Hide. Resume from the notification and from Settings. Stop it and verify both the bubble and notification disappear. |
| Permission revocation | Revoke Display over other apps while enabled. Confirm the bubble disappears and the app still opens. |
| Stages | Count across 10→11, 25→26, 50→51 and 100→101. Check both screens and milestone feedback. |
| Restarts | Add counts, force-stop ReelMonster and reopen it. Reboot and open it again. Counts, preferences and bubble position should persist. Re-enable the overlay after reboot. |
| Daily rollover | Count before local midnight or change the date on a test device. Today starts at zero and the previous day's bar is preserved. |
| Statistics | Enter counts across dates. Verify the rolling seven bars, sum, total divided by seven, estimate and most active day. |
| Settings and confirmations | Change goal, theme, bubble size and feedback. Cancel each destructive dialog once and then confirm both actions separately after adding records on two dates. |
| Flight mode | Enable flight mode. Use both counters over locally available screens and confirm stats update offline. |

No physical phone was connected. Instagram was unavailable on the emulator. Physical-device installation, in-feed overlay behavior, and manufacturer-specific settings remain to be checked on a phone.
