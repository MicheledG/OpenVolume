# Hand-off

A self-contained briefing for picking OpenVolume up in a new session.

## State

- The full version is built: the Volume tile (subtitle with media % and the
  active output), the volume dialog (media, ring, notification, alarm, haptic
  ticks, dynamic colours, mute), presets Quiet/Normal/Loud that the user can
  overwrite, the volume keys driving the selected stream, the output switcher
  through `MediaRouter2`, the Do Not Disturb access prompt, a static
  home-screen widget, launcher shortcuts, expressive motion with predictive
  back, and a two-column layout from 560 dp. Code under
  `app/src/main/java/io/github/micheledg/openvolume/`: `audio/` (AudioManager
  wrapper, presets, pure logic), `tile/` (TileService and the launch helper),
  `ui/` (Compose dialog, its window, the transparent activity, shortcuts),
  `widget/` (the RemoteViews widget).
- Android 16 and later: the tile, the widget and the shortcuts open the
  dialog in a transparent activity, not over the shade. Audio hardening
  ignores volume changes from an app that is not in the foreground
  (`AS.HardeningEnforcer ... ignored` in logcat) and `MediaRouter2` refuses
  the output switcher for it; a `TileService.showDialog` dialog does not make
  the app foreground. Android 12–15 still use `showDialog` over the shade.
- Volume per output device is not reimplemented: Android already keeps the
  media level per device.
- No background work anywhere: the widget never updates, receivers live only
  while the tile is listening or the dialog is open.
- Releases: tag `android-vX.Y.Z` on `main`; the release workflow signs with
  the release key from the repository secrets (`docs/install.md`). 0.1.0 is
  out: https://github.com/MicheledG/OpenVolume/releases/tag/android-v0.1.0

## How to build and check

- `./gradlew :app:recordRoborazziDebug :app:assembleDebug :app:assembleRelease`
  with JDK 21 — the same command CI runs. Screenshots land in
  `app/build/outputs/roborazzi/`.
- Emulator: `adb shell cmd statusbar add-tile <pkg>/io.github.micheledg.openvolume.tile.VolumeTileService`,
  then `cmd statusbar click-tile` with the same component. The debug build's
  package is `io.github.micheledg.openvolume.debug`.

## Next

- Field check on a Pixel with the 0.1.0 release (plan item 0003, owner only).
