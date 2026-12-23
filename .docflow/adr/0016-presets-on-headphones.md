---
adr: 0016
title: Presets have their own media level on headphones
status: Proposed
date: 2026-12-23
owner: Michele Di Girolamo
supersedes:
superseded-by:
depends-on: [0004, 0014]
tags: [android, audio]
---

# ADR 0016 — Presets have their own media level on headphones

## Context

Loud sets media to 100 %. On the phone's speaker that is loud; in the ears it
hurts. Since a tap on the tile goes through the presets, reaching Quiet from
Normal passes through Loud. Android already keeps the media volume apart for
each output, but a preset wrote the same percentage to all of them.

## Capability statement

A preset has one media level for the phone's speaker and one for headphones,
and applies the one for the current output.

## User stories / scenarios

- As an owner with earbuds in, I tap from Normal to Quiet without full volume
  in between.
- As an owner, I save Normal while I wear earbuds and the speaker's Normal
  stays as it was.

## Acceptance criteria

1. Wired, Bluetooth and USB outputs count as headphones; Android does not
   tell a Bluetooth speaker apart from earbuds.
2. Until one is saved, the media level on headphones is the lower of the
   speaker's and 20 % (Quiet), 40 % (Normal) or 70 % (Loud) (tests).
3. Saving a preset on headphones stores its media level for headphones and
   leaves the speaker's; ring and notifications are shared (tests).
4. The panel, the tile, the widget and the shortcuts all use the level of the
   current output.
5. Resetting the presets, and undoing it, covers both levels (tests).

## Out of scope

- A level per device.

## Open questions

- None.

## References

- adr/0004-volume-presets.md
- adr/0014-tile-tap-cycles-presets.md

## Revision History

| Date | Revision | Author | Change |
|------|----------|--------|--------|
| 2026-12-23 | r1 | Claude (agent) | Initial draft, from a review of the tile. |

## Approvals

| Role | Name | Date | Signature |
|------|------|------|-----------|
