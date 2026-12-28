---
adr: 0009
title: The dialog opens at once
status: Accepted
date: 2026-12-21
owner: Michele Di Girolamo
supersedes:
superseded-by:
depends-on: [0002]
tags: [android, performance]
---

# ADR 0009 — The dialog opens at once

## Context

The owner waited about 3 s between the tap on the tile and the dialog, and
then saw it fade in over the shade while the shade collapsed. On Android 16
and later the dialog lives in a transparent activity started by the tile.
The activity published launcher shortcuts through a binder call on the main
thread before it showed anything, the output name came from the legacy
`MediaRouter` during the first composition, and the entrance animation
started before the window had focus.

## Capability statement

Opening the panel from the Volume tile (adr/0018-two-tiles.md) shows the dialog within about 300 ms on a warm process. The
first frame carries no binder calls that can wait: shortcuts are published
after the dialog is visible, the output comes from `AudioManager` routing
after the first frame, the entrance starts when the window has focus (after
the shade has collapsed), and the Presets tile prewarms the process while Quick
Settings is visible. The activity reports `reportFullyDrawn` so the time is
measurable in logcat.

Quick Settings starts to close only once the activity's window has drawn, so
the activity draws its empty window first and builds the dialog after it.

## User stories / scenarios

- As an owner, I tap the tile and the panel is there, with no pause and no
  jump.

## Acceptance criteria

1. Opening the activity makes no shortcut call before the dialog is shown
   (test: shortcuts are published only after the first focus callback).
2. The output is `null` on the first composition and filled after it.
3. The entrance animation starts on window focus, with a short fallback.
4. `reportFullyDrawn` is called once the dialog has focus.
5. While Quick Settings is visible the Presets tile loads the preference files
   and hot classes once per process, on a one-shot thread that ends by itself. The
   classes are named by reference, because the release build renames them (test).
   The Volume tile alone cannot do it: Quick Settings shows it without connecting
   to the app.
6. The release build ships a baseline profile rule file for the app and the
   Compose and Material 3 startup path.

7. The activity creates the dialog only after its window has drawn its first
   frame, with a delayed fallback for a window that never draws (tests). A
   preset and the output switcher request keep working, and so does leaving
   or recreating the activity before the dialog exists.
8. The "tile tap to dialog" log line appears only where the tap reaches the
   tile service (before Android 14); later, `reportFullyDrawn` is the measure.

## Out of scope

- A macrobenchmark module (needs a device).

## Open questions

- The tap-to-dialog time on the Pixel is measured by the owner in the field
  check.

## References

- adr/0002-quick-settings-volume-dialog.md

## Revision History

| Date | Revision | Author | Change |
|------|----------|--------|--------|
| 2026-12-21 | r1 | Claude (agent) | Initial draft from the owner's field report. |
| 2026-12-21 | r2 | Claude (agent) | Status Proposed → Accepted: the owner reported the defect. |
| 2026-12-22 | r3 | Claude (agent) | Criteria 7 and 8. The owner asked in his field report of 2026-12-22 that the shade close at once on a tap. The cause (first frame held back by the dialog's construction) is the agent's reading, not proven on a device; not reviewed by the owner. |
| 2026-12-23 | r4 | Claude (agent) | The tap that opens the panel is now the one with no preset on the tile (ADR 0014); a long press as before. |
| 2026-12-26 | r5 | Claude (agent) | Criterion 5: the classes were looked up by name, which the release build changes, so no released version ever loaded them early. |
| 2026-12-28 | r6 | Claude (agent) | The Volume tile opens the panel and a long press no longer does (ADR 0018). Criterion 5: only the Presets tile can prewarm. |

## Approvals

| Role | Name | Date | Signature |
|------|------|------|-----------|
| Owner | Michele Di Girolamo | 2026-12-21 | Requested in the field report; accepted with the pull request |
