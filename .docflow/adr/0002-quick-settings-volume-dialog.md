---
adr: 0002
title: Quick Settings volume dialog with output switcher
status: Implemented
date: 2026-12-08
owner: Michele Di Girolamo
supersedes:
superseded-by:
depends-on: [0001]
tags: [android, quick-settings, audio]
---

# ADR 0002 — Quick Settings volume dialog with output switcher

## Context

On a Pixel the volume keys sit where the hand does not naturally rest, and
the volume panel they open is narrow and disappears quickly. Quick Settings
is already one swipe away and has room for a proper control: Pixel's own
flashlight tile opens a strength slider in a dialog over the shade. Android
lets a third-party tile do the same with `TileService.showDialog`, and from
Android 14 it can launch an activity with
`startActivityAndCollapse(PendingIntent)`. From Android 16, audio hardening
lets only a foreground app change volumes, and `MediaRouter2` shows the
output switcher only for a foreground app; a dialog over the shade does not
make the app foreground.

Changing the ring or notification volume while Do Not Disturb is on can
change the ringer mode, which Android only allows to apps with notification
policy access; without it `AudioManager` throws a `SecurityException`.

The output switcher Pixel shows in its volume panel is a SystemUI dialog.
Apps can open it publicly with `MediaRouter2.showSystemOutputSwitcher()`
(Android 14 and later), wrapped by androidx `SystemOutputSwitcherDialogController`,
which also covers Android 12 and 13. Projects that send SystemUI's private
broadcast instead break whenever SystemUI changes.

Battery matters more than features: the app must cost nothing while it is
not on screen.

## Capability statement

OpenVolume provides a Quick Settings tile that shows the media volume and
the active audio output. A tap closes Quick Settings and opens the volume
dialog over the current screen; a long press opens it expanded. The
dialog changes the media volume by default and, expanded, the ring,
notification and alarm volumes; it ticks with haptic feedback at each step,
uses the wallpaper's dynamic colours and Material 3 Expressive components,
and has an output row that opens the system output switcher through the
public API. The dialog lives in its own transparent activity on every
Android version. When Do Not Disturb would
block a ring or notification change, the dialog asks for notification policy
access instead of failing. Nothing runs when the shade and the dialog are
closed.

## User stories / scenarios

- As a Pixel owner, I swipe down, tap the volume tile and drag a slider to
  set the media volume, without touching the volume keys.
- As a Pixel owner, I read the current volume and the output (speaker,
  headphones) on the tile before I tap it.
- As a Pixel owner, I expand the panel and set the ring, notification or
  alarm volume.
- As a Pixel owner, I tap "Output" in the dialog and pick my headphones in
  the system's switcher.
- As a Pixel owner with Do Not Disturb on, I am told why I cannot change the
  ring volume and taken to the setting that allows it.

## Acceptance criteria

1. With no preset on the tile (adr/0014-tile-tap-cycles-presets.md), tapping
   the tile closes Quick Settings and opens the volume dialog in a
   translucent activity, on every supported version. On Android 14 and later
   the tile carries the activity's `PendingIntent`
   (`Tile.setActivityLaunchForClick`), so Quick Settings starts it without
   asking the tile service; before that, and if a click still reaches the
   service, the service starts it (`startActivityAndCollapse`). A locked
   phone asks to be unlocked first.
2. Long-pressing the tile (`ACTION_QS_TILE_PREFERENCES`) opens the dialog
   with the panel already expanded, also when the dialog is already open.
   The expanded state survives recreation.
3. The dialog opens on the media stream; the expanded panel has a slider
   for ring, notification and alarm too. Each slider covers the stream's full range from
   `getStreamMinVolume` to `getStreamMaxVolume`, one step per volume index.
4. Each step change while dragging produces one haptic tick; setting the
   volume does not show the system volume panel.
5. The dialog follows the wallpaper's dynamic colours on Android 12 and
   later, light and dark, using Material 3 Expressive components.
6. The whole output row opens the system output switcher through
   `MediaRouter2` / `SystemOutputSwitcherDialogController`; no
   SystemUI-private intent or broadcast is sent by OpenVolume's code.
7. The tile's subtitle shows the preset the volumes match, else the media
   volume as a percentage, and the name of the active output, refreshed
   whenever the shade is opened and while it stays open.
8. With Do Not Disturb on and no notification policy access, the ring and
   notification sliders are disabled and the expanded panel offers a button to
   the access setting (adr/0007-volume-panel-position.md, criterion 15); no `SecurityException` reaches the user.
9. No service, receiver, job, alarm or wakelock is active while the shade
   and the dialog are closed: receivers and callbacks are registered only
   between `onStartListening`/`onStopListening` and while the dialog is
   shown.
10. While the tile is in Quick Settings the app does not offer to add it:
    the tile service records that it was added, removed or is listening, and
    so does a successful add request.

## Out of scope

- Volume presets, home-screen widgets and per-app volume (later ADRs).
- Replacing the system volume panel shown by the hardware keys.

## Open questions

- None. (Resolved in r2: on the Android 17 emulator a `showDialog` dialog
  shows, but `AudioService` ignores its volume changes
  (`AS.HardeningEnforcer ... volume control ... ignored`) and
  `MediaRouter2` refuses the output switcher ("only works when called from
  foreground"); the activity does both.)

## References

- adr/0001-record-architecture-decisions.md
- https://developer.android.com/reference/android/service/quicksettings/TileService
- https://developer.android.com/reference/android/media/MediaRouter2#showSystemOutputSwitcher()
- SimonMarquis/Android-SoundQuickSettings (dialog from a tile) and
  weslley75/AudioOutputSwitcher (activity launch from a tile), credited in `NOTICE`.

## Revision History

| Date | Revision | Author | Change |
|------|----------|--------|--------|
| 2026-12-08 | r1 | Claude (agent) | Initial draft from the owner's brief. |
| 2026-12-08 | r2 | Claude (agent) | Criterion 1: activity on Android 16+, found on the emulator (audio hardening). |
| 2026-12-08 | r3 | Claude (agent) | Status Proposed → Accepted on the owner's acceptance. |
| 2026-12-09 | r4 | Claude (agent) | Status Accepted → Implemented: its work item shipped to main. |
| 2026-12-22 | r5 | Claude (agent) | Criterion 6: the output row is the button. The owner asked for continued iteration and left the design to the agent; not reviewed by the owner. |
| 2026-12-22 | r6 | Claude (agent) | Criteria 1, 2 and 10. The owner asked in his field report of 2026-12-22 that a tap close the shade at once and open the volume control, and a long press open it expanded. The dialog over the shade on Android 12 to 15 (`showDialog`) is gone, so those versions behave like 16 and a locked phone needs unlocking. Design left to the agent; not reviewed by the owner. |
| 2026-12-23 | r7 | Claude (agent) | Criteria 1 and 7: with presets on the tile a tap changes preset and the subtitle names it (ADR 0014), as the owner asked on 2026-12-23. |
| 2026-12-23 | r8 | Claude (agent) | Criteria 2, 3 and 8: the centred card is gone, at the owner's request of 2026-12-23; the expanded panel holds what it did. |

## Approvals

| Role | Name | Date | Signature |
|------|------|------|-----------|
| Owner | Michele Di Girolamo | 2026-12-08 | Accepted |
