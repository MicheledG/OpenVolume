# Quality sweep: real volume, fast open, edge panels

Owning ADRs:
[0007 — Volume panel position](../../adr/0007-volume-panel-position.md),
[0008 — The dialog shows the volume Android really has](../../adr/0008-real-volume-and-fresh-tile.md),
[0009 — The dialog opens at once](../../adr/0009-dialog-opens-at-once.md)

## Scope

- Read back the real stream volume after every change, observe system volume
  changes while the dialog is open and the tile is listening, and keep the
  tile subtitle current.
- Open the dialog without work on the first-frame path; measure with
  `reportFullyDrawn`.
- A position setting (right edge, left edge, centre), edge panels with a
  vertical slider and an expanded view, a minimal settings screen.
- Sweep: accessibility, mute restore, haptics, volume keys in the dialog,
  auto-dismiss on edge panels, output icon by device type, no explanatory
  hint line, save-preset snackbar with Undo.
- Roborazzi screenshots of every position; README and hand-off updated.

## Exit criteria

- ADR 0007–0009 criteria checked in tests; CI green on the pull request.
- Field check of the sweep on the owner's Pixel stays a queue item
  (`0003-field-check-on-pixel.md`).

## Status

- Claimed by: agent, branch `feat/quality-sweep-edge-panels`.
- Blockers: none for the code; timing and Android 17 behaviour need the owner's phone.
- Stopped:
