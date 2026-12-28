# Hand-off

A self-contained briefing for maintainers and coding agents picking
OpenVolume up in a new session, with no context beyond this repository. It
is an internal document: it cites ADRs, which user-facing docs never do.
Read it after `AGENTS.md`, which holds the hard rules (public repository,
public APIs only, no background work).

## Current state

- **Released:** 0.16.0, tag `android-v0.16.0`, with `OpenVolume-0.16.0.apk` and
  its `.sha256`: https://github.com/MicheledG/OpenVolume/releases
  (signer `CN=OpenVolume`). 0.2.0 brought the edge panels, 0.3.0 the settings
  screen, 0.4.0 Italian, the ringer mode and the call volume, 0.5.0 the fast
  tap, the expanded long press and readable colours.
- **Built and shipped:** the Presets tile (subtitle with the preset or the media %
  and the active output), the Volume tile, the volume dialog (media, ring, notification and alarm,
  haptic ticks, dynamic colours, mute), the Quiet/Normal/Loud presets that
  the user can overwrite, the volume keys driving the selected stream, the
  output switcher through `MediaRouter2`, the Do Not Disturb access prompt,
  a static home-screen widget, launcher shortcuts, expressive motion with
  predictive back, and a two-column layout from 560 dp.
- **0.7.0:** a tap on the tile goes
  through the presets (`audio/TileCycle.kt`, ADR 0014), the volumes can be
  reordered (`ui/StreamOrderRow.kt`, ADR 0015) and each muted stream has its
  own crossed-out icon. Plan item 0010.
- **0.8.0:** an icon for each preset on the tile (`ui/VolumeIcons.kt`), dim away
  from them; presets keep a separate media level for headphones (ADR 0016) and
  silent; media next to the panel's edge by default. Plan item 0011.
- **0.9.0:** right and left edge only (the centred card is
  gone), a chosen order mirrors with the edge, regrouped settings, a face icon
  for Quiet. Plan item 0012.
- **0.10.0:** every tap on the tile counts, no unlock request over the lock
  screen, haptic feedback (`ui/Haptics.kt`). Plan item 0013. On an Android 17
  emulator 0.9.0 already changed preset over a PIN lock screen; the owner's
  phone asked to unlock, most likely because a change was not taken in time
  and the activity stepped in. Unconfirmed.
- **0.11.0:** a crossed-out, a plain and a ringing bell for the presets
  (`ic_preset_*`), on the tile, in the settings and in the shortcuts.
- **0.12.0:** the tile shows the preset at the tap and the volumes follow on a
  worker thread. On the owner's Pixel (Android 17) the tap from Quiet, saved as
  vibrate, to Normal took 4 to 4.6 s in two cases out of three; the same taps
  take 0.1 to 0.3 s on an Android 17 emulator. Cause unknown: ask the owner for
  the times (`tile/TapLog.kt`, touch and hold the version in the settings). If
  they are short, the wait is before the app, in Quick Settings. It was: see
  0.14.0.
- **0.13.0:** a simulated usability round. A visible "Save to" button once a
  picked preset is edited, sliders that follow the finger (`followFinger` in
  `ui/PanelParts.kt`: Material's own handling loses most of a fast flick), the
  app icon opens the whole panel, no highlight on the last touched stream,
  drag handles on the order tiles, and the Do Not Disturb row opens the app's
  own switch.
- **0.14.0:** the slow tap explained. Quick Settings connects to three app tiles
  at a time and lets go first of the one that changed last; a tap on a
  disconnected tile waits up to five seconds and several are merged into one. It
  shows only with four or more app tiles, which the emulator did not have. See
  ADR 0014 criteria 10 and 11 and `nudge` in `tile/VolumeTileService.kt`. To
  reproduce: install any app with four tiles, set the order with
  `adb shell cmd statusbar set-tiles`, tap with `click-tile`, and read
  SystemUI's side with `setprop log.tag.TileLifecycleManager DEBUG` followed by
  a restart of SystemUI. Also one shape for the choices in the settings, a list
  for the order of the volumes in large text, no mute on an alarm that still
  sounds. Ideas for later: [feature-study.md](feature-study.md).
- **0.15.0:** a media level per headset or car, told by `Output.deviceKey`, a
  number made from the name (ADR 0016), and a device transfer that carries the
  presets and the settings, never the cloud (ADR 0017). `SettingsStore` keeps two
  files: `settings` follows to a new phone, `state` belongs to this one, so a new
  key has to go in the right one. CI runs the tests and the release build side by
  side. Plan item 0015.
- **0.15.1:** fixes from a code review, listed in
  `.docflow/plan/done/2026-12-26-review-fixes.md`. The owner accepted ADRs 0010 to
  0017 on 2026-12-26.
- **0.16.0:** two tiles (ADR 0018). `tile/PanelTileService.kt` is Volume: it only
  opens the panel, and as an active tile SystemUI shows it without a connection.
  `tile/VolumeTileService.kt` is Presets: it only goes through the presets, and
  keeps its class name so that a tile already in place stays there. A long press
  on either opens the settings. The panel is always complete; its chevron and a
  sideways swipe send it off by its edge.
- **Pending:** the owner's field check on a real Pixel, plan item 0003, which now
  holds every real-phone check of the versions up to 0.16.0.
- The 0.2 sweep (pull request on branch `feat/quality-sweep-edge-panels`,
  ADRs 0007-0009): the panel appears at the right edge (default) or the left
  edge (setting in `SettingsActivity`, reached by the gear in the
  panel); `ui/EdgePanel.kt` is the panel, `ui/PanelParts.kt` its pieces,
  `ui/VolumeDialogContent.kt` binds them to `audio/VolumeModel.kt`, which
  reads every change back from AudioManager. The tile refreshes on start,
  on system volume changes and once after 400 ms; the dialog consumes the
  volume keys itself. `ui/Startup.kt` prewarms while Quick Settings is
  visible, when the Presets tile is there, and logs "tile tap to dialog: N ms" (logcat tag OpenVolume, before
  Android 14 only: later the tap does not reach the service);
  `reportFullyDrawn` gives the system's own number.

### Versions

| What | Version |
|---|---|
| Android | `minSdk` 31 (Android 12), `targetSdk` 36, `compileSdk` 37 |
| Build | JDK 21, Gradle 9.3.1, Android Gradle Plugin 9.1.1, Kotlin 2.3.20 |
| UI | Jetpack Compose (BOM 2026.11.01), Material 3 Expressive |
| Tests | JUnit 4, Robolectric 4.18.1, Roborazzi 1.80.0, MockK |

The exact versions live in `gradle/libs.versions.toml` and
`app/build.gradle.kts`.

### Code layout

Under `app/src/main/java/io/github/micheledg/openvolume/`:

- `audio/` — the `AudioManager` wrapper, presets and pure volume logic.
- `tile/` — the `TileService` and the helper that launches the dialog.
- `ui/` — the Compose dialog, its window, the transparent activity, theme
  and launcher shortcuts.
- `update/` — the update check and installer, the only code that uses the
  network.
- `widget/` — the `RemoteViews` widget.

## Build and check

```sh
./gradlew :app:recordRoborazziDebug :app:assembleDebug :app:assembleRelease
```

JDK 21 and the Android SDK (API 37). This is the command CI runs on every
pull request and on `main` (`.github/workflows/ci.yml`); screenshots land in
`app/build/outputs/roborazzi/`. The debug build's package is
`io.github.micheledg.openvolume.debug`, so it installs next to a release.

On an emulator, add and tap a tile without touching Quick Settings (Presets
here; Volume is `PanelTileService`):

```sh
adb shell cmd statusbar add-tile io.github.micheledg.openvolume.debug/io.github.micheledg.openvolume.tile.VolumeTileService
adb shell cmd statusbar click-tile io.github.micheledg.openvolume.debug/io.github.micheledg.openvolume.tile.VolumeTileService
```

## Release process

1. Merge the change to `main` through a pull request with CI green.
2. Tag the commit on `main` and push the tag:

   ```sh
   git tag android-vX.Y.Z && git push origin android-vX.Y.Z
   ```

3. The `Android release` workflow (`.github/workflows/android-release.yml`)
   runs on tags `android-v*`. It derives version name `X.Y.Z` and version
   code `X*10000 + Y*100 + Z` from the tag, runs the unit tests, builds the
   release APK signed with the release key, checks the signer is
   `CN=OpenVolume`, scans the APK for secret-looking strings, and publishes
   "OpenVolume for Android X.Y.Z" with `OpenVolume-X.Y.Z.apk` and its
   `.sha256`.

Signing uses four repository secrets, already set:
`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`
and `ANDROID_KEY_PASSWORD`. The keystore itself is kept outside the
repository by the owner and never enters the tree; losing it means users
must uninstall to update. An agent never needs the key: pushing the tag is
enough. Re-creating the secrets is described in
[install.md](install.md#release-keys-maintainer).

## Open items and next steps

1. **Field check on the owner's Pixel** — plan item
   `.docflow/plan/todo/0003-field-check-on-pixel.md`. Only the owner can do
   it; never mark it done without the owner's report. What to check is
   below. Anything that fails becomes a new plan item (and, if it changes
   a decision, an ADR revision).
2. After the field check, ship plan item 0003: move it to
   `.docflow/plan/done/` with a footer naming the pull request, per
   `.docflow/plan/README.md`.
3. Nothing else is queued. New features start as an ADR (`Proposed`, then
   the owner accepts it) and a plan item in `.docflow/plan/todo/`, as
   `AGENTS.md` describes. Ideas already ruled out are listed in each ADR's
   "Out of scope".

## Decisions (ADRs)

All are in `.docflow/adr/`, indexed with their status in `.docflow/INDEX.md`.

## Known limitations

Android platform limits found so far, and how the app deals with them:

- **Audio hardening (Android 16 and later).** `AudioService` ignores volume
  changes from an app that is not in the foreground (logcat shows
  `AS.HardeningEnforcer ... ignored`), and `MediaRouter2` refuses to show
  the output switcher for it. A dialog shown with `TileService.showDialog`
  over the shade does not make the app foreground, so the tile opens a
  transparent activity on every version (ADR 0002 criterion 1). The widget
  and the shortcuts go through the same activity (ADR 0005). A preset
  from a tap on the tile is applied by the tile service, in the foreground until
  shortly after the last tap, and read back; only if a stream did not move does
  the activity apply it, closing the shade, and never over the lock screen
  (ADR 0014). This works because the app targets
  Android 16: do not raise `targetSdk` to 37 before finding another way.
- **Do Not Disturb.** Changing the ring or notification volume while Do Not
  Disturb is on needs notification policy access; without it
  `AudioManager` throws a `SecurityException`. The dialog disables those
  sliders and offers the access setting instead.
- **The widget cannot show the level.** Keeping it current would need a
  receiver running while the app is closed, which the no-background-work
  rule forbids, and a widget broadcast cannot change the volume on Android
  16 anyway. The widget shows actions only and every button goes through
  the transparent activity (ADR 0005).
- **Volume per output device** is not reimplemented: Android already keeps
  the media level per device type and restores it when the output changes
  (ADR 0004).
- **The system volume panel** opened by the hardware keys is not
  replaced; the keys follow the dialog's stream only while the dialog's
  activity is in front (ADR 0004).

- **The tile after an upgrade.** After 0.4.0 to 0.5.0 the tap stayed slow
  until the tile was removed and added again. A reading of AOSP's SystemUI
  (not proven, and not necessarily what Android 17 does): the tile's
  `PendingIntent` is kept only in SystemUI's memory and arrives with the first
  `updateTile` of the new version, when Quick Settings opens;
  `requestListeningState` works only for active tiles, so there is no public
  refresh to add. Before Android 14's direct launch is in place the tap
  reaches the service and logs "tile tap to dialog": if that line appears
  after an upgrade, the `PendingIntent` was missing; if not, the slowness was
  elsewhere (a new APK runs uncompiled for a while).

## Testing on the Pixel

1. On the phone, open the latest "OpenVolume for Android" release on
   GitHub (https://github.com/MicheledG/OpenVolume/releases/latest) and
   download `OpenVolume-X.Y.Z.apk`.
2. Open it and allow the browser to install unknown apps the first time.
   Updates install over the previous release; with a computer,
   `adb install -r OpenVolume-X.Y.Z.apk` does the same.
3. Add the **Volume** and **Presets** tiles: swipe down twice, tap the pencil,
   drag them into the active tiles.

Then check, and report each item as working or failed:

- The Presets subtitle shows the preset, or the media %, and the active output.
- Tapping Presets applies Quiet, Normal and Loud in turn with Quick Settings
  left open; say if the shade closes instead.
- Tapping Volume closes the shade and opens the panel. Its chevron and a swipe
  towards the edge send it away.
- Long-pressing either tile opens the settings.
- The order dragged in the settings is the order in the panel.
- Dragging the slider changes the volume and a haptic tick is felt at each
  step.
- **Output** opens Android's output switcher; switching to Bluetooth
  headphones moves the sound, and the tile subtitle then names them.
- With Do Not Disturb on and OpenVolume not yet granted Do Not Disturb
  access, the panel disables the ring and notification sliders and
  offers a button to the access setting; once access is granted, they work.
- Presets, the speaker-icon mute, the volume keys while the dialog is open,
  the widget and the app-icon shortcuts behave as `README.md` describes.

Report failures without personal data: no device names, Bluetooth
addresses or serial numbers, and screenshots cropped so the output switcher
shows no personal device name (`.docflow/CONVENTIONS.md` §Public
Repository Rule).
- Field check on a Pixel (plan item 0003, owner only): tap-to-dialog time
  (logcat `OpenVolume: tile tap to dialog`), the tile subtitle after changing
  volume elsewhere, ring and notification on Android 17, the two positions,
  gesture-navigation conflicts at the screen edges.
- A recorded baseline profile (`app/src/main/baseline-prof.txt` holds
  hand-written wildcard rules) once a device or emulator is at hand.
