---
adr: 0017
title: Settings follow to a new phone, never to the cloud
status: Implemented
date: 2026-12-25
owner: Michele Di Girolamo
supersedes:
superseded-by:
depends-on: [0004, 0007, 0015]
tags: [android, privacy]
---

# ADR 0017 — Settings follow to a new phone, never to the cloud

## Context

The app opted out of every Android backup, so the saved presets and the settings
were lost with a new phone. Android copies app data in two ways: a cloud backup in
the user's Google account, and a direct transfer while a new phone is set up. An
app can allow one and not the other.

## Capability statement

The presets and the settings the user chose are copied when Android sets up a new
phone from the old one. Nothing is copied to the cloud.

## User stories / scenarios

- As an owner, I set up a new phone from the old one and my presets are there.
- As an owner, I find the offer to add the tile on the new phone, where the tile
  is not in Quick Settings yet.

## Acceptance criteria

1. The device transfer includes the presets, the edge, the order of the volumes
   and the presets the tile goes through, and nothing else.
2. The cloud backup includes nothing.
3. What only holds for one phone (whether the tile is there, the last tap, the
   levels to unmute to, the tap times, the update check) is in other files, and an
   update from 0.14 moves it there without losing it (tests).

## Out of scope

- Exporting and importing the settings as a file.

## Open questions

- None.

## References

- adr/0004-volume-presets.md
- https://developer.android.com/identity/data/autobackup

## Revision History

| Date | Revision | Author | Change |
|------|----------|--------|--------|
| 2026-12-25 | r1 | Claude (agent) | Initial draft, from the feature study. |
| 2026-12-26 | r2 | Claude (agent) | Status Proposed → Accepted on the owner's acceptance, then → Implemented: the code had already shipped to main. |

## Approvals

| Role | Name | Date | Signature |
|------|------|------|-----------|
| Owner | Michele Di Girolamo | 2026-12-26 | Accepted |
