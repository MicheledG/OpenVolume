---
adr: 0016
title: Presets have their own media level on headphones
status: Implemented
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

A preset has one media level for the phone's speaker and one for each device
that plays in the ears or in the car, and applies the one for the current
output.

## User stories / scenarios

- As an owner with earbuds in, I tap from Normal to Quiet without full volume
  in between.
- As an owner, I save Loud at full volume in the car, and Loud in my earbuds
  stays where it was.
- As an owner, I save Normal while I wear earbuds and the speaker's Normal
  stays as it was.

## Acceptance criteria

1. Wired, Bluetooth and USB outputs count as headphones, also before Android 13,
   where the route does not tell them (tests); Android does not
   tell a Bluetooth speaker apart from earbuds.
2. Until one is saved on that device, the media level on headphones is the lower of the
   speaker's and 20 % (Quiet), 40 % (Normal) or 70 % (Loud) (tests).
3. Saving a preset on headphones stores its media level for that device alone;
   the speaker's and the other devices' stay, and ring and notifications are
   shared (tests). The confirmation names the device.
4. The panel, the tile, the widget and the shortcuts all use the level of the
   current output.
5. Resetting the presets, and undoing it, covers every level (tests).
6. A device is told by its kind and a number made from its name; the name is
   not stored (tests). Devices without a name share one level per kind, and two
   with the same name share theirs.
7. A level that 0.14 or earlier saved for all headphones stands for the devices
   that have none of their own (tests).
8. The level is chosen when a preset is applied. Connecting a device changes no
   volume.

## Out of scope

- A list of the devices, and changing the level of one that is not connected.
- Changing the volume when a device connects.

## Open questions

- None.

## References

- adr/0004-volume-presets.md
- adr/0014-tile-tap-cycles-presets.md

## Revision History

| Date | Revision | Author | Change |
|------|----------|--------|--------|
| 2026-12-23 | r1 | Claude (agent) | Initial draft, from a review of the tile. |
| 2026-12-25 | r2 | Claude (agent) | One media level per device instead of one for all headphones: a level right for the car is too loud in the ears. |
| 2026-12-26 | r3 | Claude (agent) | Criterion 1: on Android 12 wired and USB headphones counted as the speaker. |
| 2026-12-26 | r4 | Claude (agent) | Status Proposed → Accepted on the owner's acceptance, then → Implemented: the code had already shipped to main. |

## Approvals

| Role | Name | Date | Signature |
|------|------|------|-----------|
| Owner | Michele Di Girolamo | 2026-12-26 | Accepted |
