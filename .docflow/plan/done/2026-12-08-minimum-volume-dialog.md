# Minimum version: tile, volume dialog, output switcher

Owning ADR: [0002 — Quick Settings volume dialog with output switcher](../../adr/0002-quick-settings-volume-dialog.md)

## Scope

- `TileService` with subtitle (media % and active output), tap opens the
  dialog with `showDialog`, falling back to a translucent activity.
- Long-press (`ACTION_QS_TILE_PREFERENCES`) and the launcher open the dialog.
- Compose dialog: stream chips (media, ring, notification, alarm), slider with
  haptic ticks, output button via `SystemOutputSwitcherDialogController`,
  Do Not Disturb access prompt.
- Unit tests for the volume logic and the activity launch helper; Roborazzi
  screenshots of the dialog.

## Exit criteria

- ADR 0002 acceptance criteria 1–9 pass on the Android 16/17 emulator.
- CI green; emulator screenshots attached to the pull request.

## Outcome

- Criteria 1–9 checked on the API 37 emulator, debug and R8 release builds.
- Criterion 1 revised (ADR r2): Android 16+ opens the dialog in a transparent
  activity, because audio hardening ignores volume changes from a dialog shown
  over the shade.
- Real-phone checks (haptics, Bluetooth output names) remain in
  `plan/todo/0003-field-check-on-pixel.md`.

Shipped in pull request #2 (https://github.com/MicheledG/OpenVolume/pull/2).
ADR 0002 stays Proposed until the owner accepts it.
