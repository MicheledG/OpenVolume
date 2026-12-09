---
adr: 0005
title: Home-screen widget and launcher shortcuts without background updates
status: Implemented
date: 2026-12-08
owner: Michele Di Girolamo
supersedes:
superseded-by:
depends-on: [0002, 0004]
tags: [android, widget]
---

# ADR 0005 — Home-screen widget and launcher shortcuts without background updates

## Context

The owner asked for widgets. A widget that shows the current volume has to
be updated whenever the volume changes, which means a receiver or job
running while OpenVolume is closed; that breaks the no-background-work rule,
and a level updated only when OpenVolume runs would often be wrong. A
widget button cannot change the volume directly either: from Android 16,
audio hardening ignores volume changes from an app that is not in the
foreground, and a widget's broadcast does not make it one.

## Capability statement

OpenVolume offers a resizable home-screen widget with five buttons — open
the volume dialog, Quiet, Normal, Loud and the output switcher — in the
wallpaper's colours. It shows actions, not the current level, so it never
updates. Every button opens the transparent activity, which applies the
action in the foreground and closes. The same presets and the output
switcher are offered as launcher shortcuts (touch and hold the app icon).

## User stories / scenarios

- As a Pixel owner, I tap Quiet on my home screen when a meeting starts.
- As a Pixel owner, I tap the headphones button on the widget to move sound
  to my earbuds.
- As a Pixel owner, I hold the OpenVolume icon and pick Loud.

## Acceptance criteria

1. The widget (4×1, resizable horizontally) has buttons to open the dialog,
   apply Quiet, Normal and Loud, and open the output switcher, coloured from
   the system's dynamic palettes, light and dark.
2. A preset button applies the saved preset through the activity, shows a
   short confirmation, and returns to the home screen without showing the
   dialog; with Do Not Disturb blocking, the confirmation says so.
3. The widget declares `updatePeriodMillis="0"` and has no receiver, job or
   service besides the provider's `onUpdate`, which only binds the buttons.
4. Launcher shortcuts Quiet, Normal, Loud and Output are published when the
   app is opened and behave like the widget buttons.

## Out of scope

- Showing the current level or the active output on the widget.
- A lock-screen or Wear OS surface.

## Open questions

- None.

## References

- adr/0002-quick-settings-volume-dialog.md
- adr/0004-volume-presets.md

## Revision History

| Date | Revision | Author | Change |
|------|----------|--------|--------|
| 2026-12-08 | r1 | Claude (agent) | Initial draft from the owner's full-version request. |
| 2026-12-08 | r2 | Claude (agent) | Status Proposed → Accepted on the owner's acceptance. |
| 2026-12-09 | r3 | Claude (agent) | Status Accepted → Implemented: its work item shipped to main. |

## Approvals

| Role | Name | Date | Signature |
|------|------|------|-----------|
| Owner | Michele Di Girolamo | 2026-12-08 | Accepted |
