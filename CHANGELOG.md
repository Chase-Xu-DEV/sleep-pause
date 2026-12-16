# Changelog

## 1.0.0 — 2026-12-16

Initial public-release preparation.

### Added
- Reconstructed, buildable Kotlin + Jetpack Compose source from the original APK.
- README, privacy statement, contribution guide, issue templates and CI workflows.
- Custom launcher and notification icons.
- Unit tests for duration formatting.

### Fixed
- **Quick-mode mute fallback**: the alarm receiver's one-round stop path never
  muted the media stream, so "兜底静音" only worked on the thorough path. It now
  mutes after the final failed attempt as well.
- **Smart mode condition**: the decompiled condition was inverted; the service
  now waits for the screen to turn off in smart mode, up to the configured
  maximum wait, before stopping.
- **Cleared timer state** after a muted run, and always finish the broadcast
  `PendingResult`, so the UI does not show a finished timer as still running.
- **Boot restore** now stores a wall-clock deadline in addition to the monotonic
  deadline, so a timer can survive a reboot.
- **Notification-listener button**: the "去授权" action is now tappable.
- **Battery-optimization entry**: the button now opens the system battery
  optimization list instead of a one-tap request that immediately exited because
  the app does not declare the Play-restricted
  `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` permission.
- **Edge-to-edge content** now respects system-bar insets.
- **Restore volume** keeps the saved volume when restoration throws, allowing a
  retry.
- **Report success** now reflects whether any media stream is still active, so a
  muted-but-stopped run is no longer reported as a failure; the separate "muted"
  flag still drives the restore action.

### Changed
- Replaced the "Android Debug" build with a normal Gradle build; release builds
  are minified and can be signed via environment variables.
- Removed the `debuggable` flag and disabled backups.
- Replaced platform notification icons with app-owned vector icons.
- Generalised the in-app test hint from "微信小程序" to any audio/video source,
  while keeping WeChat mini-programs as an example.
- Removed the portrait-screen lock so the layout can rotate; added a monochrome
  adaptive-icon layer for themed icons and a dedicated round icon reference.
- Added an exact-alarm `<queries>` declaration and lint suppressions for the
  intentional atomic `commit()` and the guarded API-31 exact-alarm intent.
