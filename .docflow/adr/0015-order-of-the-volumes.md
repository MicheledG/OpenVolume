---
adr: 0015
title: The user orders the volumes
status: Implemented
date: 2026-12-23
owner: Michele Di Girolamo
supersedes:
superseded-by:
depends-on: [0007, 0012]
tags: [android, ui, accessibility]
---

# ADR 0015 — The user orders the volumes

## Context

The panel shows media, ring, notification and alarm in that order. Which one
sits under the thumb depends on the hand and the edge the panel is on; the
owner asked to choose the order, for example media rightmost.

## Capability statement

The settings show the four volumes side by side, each with icon and name, and
let the user drag them into the order the panel then uses.

## User stories / scenarios

- As an owner with the panel on the right, I drag media to the right end.
- As a TalkBack or switch user, I move a volume left or right without
  dragging.

## Acceptance criteria

1. Dragging a volume sideways in the settings reorders the row; the order is
   stored on the phone. A vertical drag still scrolls the screen.
2. Each volume in the row offers the accessibility actions "Move left" and
   "Move right" where they apply, and says its position.
3. The panel shows the streams left to right in that order.
4. The call volume is not in the setting; during a call it is first, or last
   with the panel at the right edge.
5. A stored order with unknown, repeated or missing names still gives each
   of the four volumes once; without a stored order media is next to
   the edge the panel is at (tests).
   When the position changes from one edge to the other, a stored order is
   reversed, as the panel mirrors: what was next to the edge stays next to it.
   Choosing the current edge again changes nothing (tests).
6. The names fit on one line at any font size: they share one size, the
   largest up to the user's setting at which the longest fits. Above a font scale
   of 1.3 the volumes are a list instead, first to last from the left of the
   panel, dragged by the handle at the end of each row, with the actions
   "Move up" and "Move down" (tests).

## Out of scope

- Hiding volumes.
- Ordering the presets.

## Open questions

- None.

## References

- adr/0007-volume-panel-position.md
- adr/0012-call-volume-during-calls.md

## Revision History

| Date | Revision | Author | Change |
|------|----------|--------|--------|
| 2026-12-23 | r1 | Claude (agent) | Initial draft from the owner's request. |
| 2026-12-23 | r2 | Claude (agent) | Criteria 4 and 5: the default order and the call volume follow the panel's edge. |
| 2026-12-23 | r3 | Claude (agent) | Criteria 3 and 5: no centred card any more; a chosen order mirrors with the edge. |
| 2026-12-24 | r4 | Claude (agent) | Editorial: the tiles in the settings carry a drag handle. |
| 2026-12-25 | r5 | Claude (agent) | Criterion 6: a list in large text, where the names stayed small. |
| 2026-12-26 | r6 | Claude (agent) | Status Proposed → Accepted on the owner's acceptance, then → Implemented: the code had already shipped to main. |
| 2026-12-28 | r7 | Claude (agent) | Criterion 3: the collapsed form is gone (ADR 0018). |

## Approvals

| Role | Name | Date | Signature |
|------|------|------|-----------|
| Owner | Michele Di Girolamo | 2026-12-26 | Accepted |
