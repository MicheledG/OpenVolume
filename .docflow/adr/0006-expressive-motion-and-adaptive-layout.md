---
adr: 0006
title: Expressive motion and an adaptive two-column layout
status: Implemented
date: 2026-12-08
owner: Michele Di Girolamo
supersedes:
superseded-by:
depends-on: [0002, 0004]
tags: [android, ui]
---

# ADR 0006 — Expressive motion and an adaptive two-column layout

## Context

The dialog of the minimum version appeared and changed instantly: the
slider jumped when a preset or the volume keys changed the level, the Do Not
Disturb card popped in, and the stream title swapped without transition.
Material 3 Expressive defines spring-based motion schemes for exactly these
moments. In landscape and on tablets the single 420 dp column left most of
the width empty and ran past the bottom of a phone held sideways.

## Capability statement

The volume dialog moves with the expressive motion scheme of the theme: it
grows in on a spring when it opens, follows a predictive back gesture by
shrinking with the finger, springs the slider to levels set elsewhere,
cross-fades the title when the stream changes, and expands or collapses the
Do Not Disturb card. When the dialog is at least 560 dp wide (landscape,
tablets, unfolded foldables) it lays out in two columns: level, streams and
presets on the left; notice, output and actions on the right.

## User stories / scenarios

- As a Pixel owner, I tap Loud and watch the slider glide to the new level.
- As a Pixel owner, I start a back swipe, see the dialog shrink, and change
  my mind without it closing.
- As a tablet owner, I open the dialog in landscape and every control is
  visible without scrolling.

## Acceptance criteria

1. Opening the dialog animates scale and alpha with the theme's default
   spatial spring.
2. A predictive back gesture scales the dialog down with its progress; a
   completed gesture dismisses it, a cancelled one restores it.
3. A level change that does not come from the user's finger moves the
   slider with a spring; a drag still sets every step on the way and
   reaches both ends (the drag tests keep passing).
4. The Do Not Disturb card enters and leaves with expand and fade, and the
   title cross-fades between streams.
5. At a width of 560 dp or more the dialog shows two columns; the dialog is
   at most 720 dp wide in landscape and 420 dp in portrait.

## Out of scope

- Shared-element transitions from the tile into the dialog (the system owns
  the tile).
- Haptics beyond the existing per-step tick.

## Open questions

- None.

## References

- adr/0002-quick-settings-volume-dialog.md
- adr/0004-volume-presets.md
- Material 3 Expressive motion: https://m3.material.io/styles/motion/overview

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
