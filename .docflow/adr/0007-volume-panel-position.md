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

The dialog was a centred card. Samsung's One UI and the Pixel's own panel sit
at the screen edge next to the hardware volume keys, a tall vertical slider
that is reached with the thumb that holds the phone. Left-handed users want
it on the other edge. The owner asked for right, left and centre, and on
2026-12-23 asked to remove the centre.

## Capability statement

The volume panel is shown at the right or the left edge of the screen; the
right edge is the default on every device. It is a compact vertical slider
for the selected stream with a mute control and an expand control, and no
number for the level anywhere; expanded it shows every stream as a vertical
slider side by side, the presets, the output and the settings. It slides in
from its edge on a spring, follows a predictive back gesture toward the edge,
and closes by itself a few seconds after the last interaction. The choice of
edge is made in a settings screen of the app.

## User stories / scenarios

- As a right-handed owner, I open the panel and the slider is under my thumb,
  next to the volume keys.
- As a left-handed owner, I pick the left edge once and every panel opens there.
- As an owner, I expand the panel to reach ring and alarm and the presets.

## Acceptance criteria

1. The position is Right or Left, stored on the phone; without a stored
   choice, or with one this version does not know (the centre of 0.8.0), it
   is Right.
2. The panel window sits at that physical edge, vertically centred, with no
   dim.
3. The collapsed panel shows the selected stream's vertical slider, a mute
   control and an expand control drawn as sliders, since the panel grows
   sideways; expanded it shows one vertical slider per stream, the presets,
   the output and the actions, with a collapse chevron pointing at the panel's
   edge. The expanded sliders are in the order chosen in
   adr/0015-order-of-the-volumes.md. Where the screen is too short for one
   above the other (landscape phones), the sliders stand beside the rest.
4. The panel closes by itself after 3 s (6 s expanded, longer when an
   accessibility service asks for more time) without interaction, except
   while it is expanded and offers to add the tile, and while a screen reader is
   on. A key press counts as interaction (tests).
5. The panel enters from its edge on a spring and a predictive back gesture
   moves it toward that edge.
6. A settings screen offers the two positions; a visible settings button in
   the expanded panel opens it. The system's sound settings are a row of the
   settings screen. No gesture is hidden behind a control.
7. Screenshots cover both edges, collapsed and expanded, in light, dark,
   Italian, font scales 1.3 and 2.0, 360 dp, landscape and a tablet.
8. Right and Left are physical edges, also with a right-to-left system
   language.
9. Opened from the launcher, the panel is expanded; while the tile can be
   added, it offers to add it.
10. A long press on the tile opens the panel expanded (see
    adr/0002-quick-settings-volume-dialog.md, criterion 2).
11. The inactive slider track, the preset buttons, the output row, the
    unselected toggles and the add-tile button are tints of the primary
    colour over their surface (24 % for the track, 12 % otherwise), never
    the secondary container, which a wallpaper can give another hue. Text on
    them has a contrast of at least 4.5:1 (tests, including an orange
    wallpaper's scheme).
12. The settings screen chooses the position with a connected toggle group,
    and its "Try" label ends where the rows' trailing labels end.
13. The panel shows no number, tick or mark for the level; TalkBack reads it
    from the slider.
14. A message over the panel does not change the panel's size, in any
    position or font size (tests). Collapsing the panel drops it.
15. While Do Not Disturb keeps a volume out of reach, or after Android
    refused silent, the expanded panel says so and offers the access setting.
    The collapsed panel expands when the stream it shows is out of reach or
    silent was refused (tests).
16. A slider is at the finger's position from the start of a drag until the
    finger lifts, however fast it moves (tests). No icon of the expanded
    panel is highlighted for being the last one touched.

## Out of scope

- A centred panel.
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
| 2026-12-23 | r8 | Claude (agent) | The centre position is removed at the owner's request of 2026-12-23: criteria 1, 2, 4 to 7, 12 and 13 reworded, 9 replaced (offering the tile, which the card did). Criterion 15: the edge panel says why a slider is off; only the card could. Design left to the agent; not reviewed by the owner. |
| 2026-12-24 | r9 | Claude (agent) | Criterion 9: the icon always opens the whole panel. A slider follows the finger exactly, and the last stream touched is no longer highlighted. From a usability round; design left to the agent; not reviewed by the owner. |
| 2026-12-26 | r10 | Claude (agent) | Criterion 4: moving through the panel with a screen reader or a keyboard did not count as interaction, and it closed. From a code review; not reviewed by the owner. |

## Approvals

| Role | Name | Date | Signature |
|------|------|------|-----------|
| Owner | Michele Di Girolamo | 2026-12-21 | Requested in the field report; accepted with the pull request |
| Owner (delegated) | Michele Di Girolamo | 2026-12-22 | Asked for a UI sweep and left the design choices to the agent; r3 itself not reviewed by the owner |
