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

## Status

- Claimed by:
- Blockers:
- Stopped:
