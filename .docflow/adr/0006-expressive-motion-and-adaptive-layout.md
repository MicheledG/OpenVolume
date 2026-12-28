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

The volume panel moves with the expressive motion scheme of the theme: it
slides in from its edge on a spring, follows a predictive back gesture toward
the edge, springs the sliders to levels set elsewhere, and expands or
collapses the Do Not Disturb card. Where the screen is too short for the
sliders above the rest (a phone held sideways), the panel lays out in
two columns: sliders on one side; presets, notice, output and actions on the
other.

## User stories / scenarios

- As a Pixel owner, I tap Loud and watch the sliders glide to the new levels.
- As a Pixel owner, I start a back swipe, see the panel move, and change my
  mind without it closing.
- As a Pixel owner with the phone sideways, I open the panel and reach every
  control.

## Acceptance criteria

1. Opening the panel slides it in with the theme's default spatial spring.
2. A predictive back gesture moves the panel toward its edge with its
   progress; a completed gesture dismisses it, a cancelled one restores it.
3. A level change that does not come from the user's finger moves the
   slider with a spring; a drag still sets every step on the way and
   reaches both ends (the drag tests keep passing).
4. The Do Not Disturb card enters and leaves with expand and fade. The
   panel has one form (ADR 0018), so nothing else changes size.
5. Below 560 dp of screen height and from 600 dp of width the panel
   shows two columns; the column without sliders scrolls when it must.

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
| 2026-12-23 | r4 | Claude (agent) | The centred card is gone, at the owner's request of 2026-12-23 (adr/0007-volume-panel-position.md): motion and the two columns now describe the edge panel. |
| 2026-12-28 | r5 | Claude (agent) | Criterion 4: the collapsed form is gone (ADR 0018). |

## Approvals

| Role | Name | Date | Signature |
|------|------|------|-----------|
| Owner | Michele Di Girolamo | 2026-12-08 | Accepted |
