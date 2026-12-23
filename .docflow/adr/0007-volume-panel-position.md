---
adr: 0007
title: Volume panel position
status: Accepted
date: 2026-12-21
owner: Michele Di Girolamo
supersedes:
superseded-by:
depends-on: [0002, 0004, 0006]
tags: [android, ui]
---

# ADR 0007 — Volume panel position

## Context

The dialog is a centred card. Samsung's One UI and the Pixel's own panel sit
at the screen edge next to the hardware volume keys, a tall vertical slider
that is reached with the thumb that holds the phone. Left-handed users want
it on the other edge. The owner asked for right, left and centre.

## Capability statement

The volume panel can be shown at the right edge, the left edge or the centre
of the screen. The right edge is the default on phones; the centre is the
default on tablets. At an edge the panel is a compact vertical slider for
the selected stream with a mute control and an expand control, and no number
for the level anywhere; expanded it
shows every stream as a vertical slider side by side, the presets, the
output and the settings. It slides in from its edge on a spring, follows a
predictive back gesture toward the edge, and closes by itself a few seconds
after the last interaction. The centre keeps today's card and never closes
by itself. The choice is made in a settings screen of the app.

## User stories / scenarios

- As a right-handed owner, I open the panel and the slider is under my thumb,
  next to the volume keys.
- As a left-handed owner, I pick the left edge once and every panel opens there.
- As an owner who prefers the card, I pick the centre.
- As an owner, I expand the edge panel to reach ring and alarm and the presets.

## Acceptance criteria

1. The position is one of Right, Left, Center, stored on the phone; without a
   stored choice it is Right when the smallest screen width is under 600 dp
   and Center otherwise.
2. At Right and Left the panel window sits at that physical edge, vertically
   centred, with no dim; at Center it is the dimmed card.
3. The collapsed edge panel shows the selected stream's vertical slider, a
   mute control and an expand control drawn as sliders, since the panel grows
   sideways; expanded it shows one vertical slider per stream, the presets,
   the output and the actions, with a collapse chevron pointing at the panel's
   edge. The expanded sliders are in the
   order chosen in adr/0015-order-of-the-volumes.md.
4. Edge panels close by themselves after 3 s (6 s expanded, longer when
   an accessibility service asks for more time) without interaction; the
   centre dialog never does.
5. The edge panel enters from its edge on a spring and a predictive back
   gesture moves it toward that edge.
6. A settings screen offers the three positions; a visible settings button
   in the expanded panel and in the card opens it. It is the only way out
   there besides closing: the system's sound settings are a row of the
   settings screen. No gesture is hidden behind a control.
9. The card's header icon is shown only when it is a control, and looks like
   a button.
10. A long press on the tile opens the edge panel expanded (see
    adr/0002-quick-settings-volume-dialog.md, criterion 2).
11. The inactive slider track, the preset buttons, the output row, the
    unselected toggles and the add-tile button are tints of the primary
    colour over their surface (24 % for the track, 12 % otherwise), never
    the secondary container, which a wallpaper can give another hue. Text on
    them has a contrast of at least 4.5:1 (tests, including an orange
    wallpaper's scheme).
12. The settings screen chooses the position with the same connected toggle
    group as the card, and its "Try" label ends where the rows' trailing
    labels end.
13. Neither the edge panel nor the card shows a number, tick or mark for the
    level; TalkBack reads it from the slider.
14. A message over the panel does not change the panel's size, in any
    position or font size (tests). Collapsing the edge panel drops it.
7. Screenshots cover the centre card, the right panel collapsed and expanded
   and the left panel, in light, dark and font scales 1.3 and 2.0.
8. Right and Left are physical edges, also with a right-to-left system
   language.

## Out of scope

- Free dragging of the panel or per-orientation positions.
- Showing the panel from the hardware volume keys (needs an accessibility
  service, which the project does not use).

## Open questions

- None.

## References

- adr/0002-quick-settings-volume-dialog.md
- adr/0006-expressive-motion-and-adaptive-layout.md

## Revision History

| Date | Revision | Author | Change |
|------|----------|--------|--------|
| 2026-12-21 | r1 | Claude (agent) | Initial draft from the owner's field report. |
| 2026-12-21 | r2 | Claude (agent) | Status Proposed → Accepted: the owner asked for the feature in his report. |
| 2026-12-22 | r3 | Claude (agent) | UI sweep: visible settings button instead of the long press, sliders and chevron icons, physical edges in right-to-left layouts. |
| 2026-12-22 | r4 | Claude (agent) | Sound settings moved from the panel footer to the settings screen; header icon is a button or absent. The owner asked for continued iteration and left the design to the agent; not reviewed by the owner. |
| 2026-12-22 | r5 | Claude (agent) | Criteria 10 to 12. Long press opens expanded, as the owner asked in his field report of 2026-12-22; colours, toggle group and alignment fix what the report's recording showed. Design left to the agent; not reviewed by the owner. |
| 2026-12-23 | r6 | Claude (agent) | Criteria 3, 13 and 14: the owner asked on 2026-12-23 to remove the percentages and to keep the panel's size when a preset is saved. A slider whose step depended on the finger's speed was considered and dropped by the owner. |
| 2026-12-23 | r7 | Claude (agent) | Criterion 3: the expanded panel follows the order of ADR 0015. |

## Approvals

| Role | Name | Date | Signature |
|------|------|------|-----------|
| Owner | Michele Di Girolamo | 2026-12-21 | Requested in the field report; accepted with the pull request |
| Owner (delegated) | Michele Di Girolamo | 2026-12-22 | Asked for a UI sweep and left the design choices to the agent; r3 itself not reviewed by the owner |
