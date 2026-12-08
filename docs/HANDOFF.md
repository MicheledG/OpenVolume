# Hand-off

A self-contained briefing for picking OpenVolume up in a new session.

## State

- The minimum version is built: the Volume tile (subtitle with media % and
  the active output), the volume dialog (media, ring, notification, alarm,
  haptic ticks, dynamic colours), the output switcher through `MediaRouter2`,
  long-press, and the Do Not Disturb access prompt. Code under
  `app/src/main/java/io/github/micheledg/openvolume/`: `audio/` (AudioManager
  wrapper and pure logic), `tile/` (TileService and the launch helper), `ui/`
  (Compose dialog, its window, the transparent activity).
- Android 16 and later: the tile opens the dialog in a transparent activity,
  not over the shade. Audio hardening ignores volume changes from an app that
  is not in the foreground (`AS.HardeningEnforcer ... ignored` in logcat) and
  `MediaRouter2` refuses the output switcher for it; a `TileService.showDialog`
  dialog does not make the app foreground. Android 12–15 still use
  `showDialog` over the shade.
- Releases: tag `android-vX.Y.Z` once the four signing secrets exist
  (`docs/install.md`).

## How to build and check

- `./gradlew :app:recordRoborazziDebug :app:assembleDebug :app:assembleRelease`
  with JDK 21 — the same command CI runs. Screenshots land in
  `app/build/outputs/roborazzi/`.
- Emulator: `adb shell cmd statusbar add-tile <pkg>/io.github.micheledg.openvolume.tile.VolumeTileService`,
  then `cmd statusbar click-tile` with the same component. The debug build's
  package is `io.github.micheledg.openvolume.debug`.

## Next (full version)

- Stream presets (for example "quiet", "meeting", "max media") as one-tap chips.
- Home-screen widgets.
- Polish: per-device remembered volume, the volume keys' stream while the
  dialog is open, predictive back and enter/exit motion, tablet layout.
