---
adr: 0018
title: Two tiles, one for the panel and one for the presets
status: Implemented
date: 2026-12-28
owner: Michele Di Girolamo
supersedes:
superseded-by:
depends-on: [0002, 0007, 0014]
tags: [android, quick-settings]
---

# ADR 0018 — Two tiles, one for the panel and one for the presets

## Context

One tile did two jobs: a tap went through the presets and a long press opened
the panel, and a setting could turn the tap into opening the panel. The owner
asked on 2026-12-28 for two tiles with one job each, and for a long press on
either to open the settings.

Quick Settings keeps three app tiles connected at a time and a tap on another
one can wait (adr/0014-tile-tap-cycles-presets.md, criterion 10), so a second
tile of ours could make the first slower. An active tile
(`TileService.META_DATA_ACTIVE_TILE`) is shown without a connection, and one that
carries an activity's `PendingIntent` is started by Quick Settings itself.

## Capability statement

The app has a Volume tile that opens the volume panel and a Presets tile that
goes through the presets. A long press on either opens the app's settings.

## User stories / scenarios

- As an owner, I tap Volume and the whole panel is there.
- As an owner, I tap Presets until the one I want, and stay in Quick Settings.
- As an owner, I press either tile for long to reach the settings.
- As an owner who wants only one of them, I add only that one.

## Acceptance criteria

1. A tap on Volume closes Quick Settings and opens the panel. From Android 14
   the tile carries the activity's `PendingIntent`; before that, and for the
   first tap after a restart of the phone, the tile service opens it (tests).
2. Volume is an active tile and shows a fixed icon and name, never lit, so it
   takes none of the three connections (tests).
3. A tap on Presets does what adr/0014-tile-tap-cycles-presets.md says.
4. A long press on either opens the settings (tests).
5. The Presets tile is the one that existed before: after an update it stays
   where it was, with its new name. Volume has to be added.
6. The settings offer to add each tile that is missing; opened from its icon, the
   app offers Volume (tests).

## Out of scope

- The level or the output on the Volume tile: showing them needs a connection.
- A tile for the output switcher.

## Open questions

- None.

## References

- adr/0002-quick-settings-volume-dialog.md
- adr/0007-volume-panel-position.md
- adr/0014-tile-tap-cycles-presets.md
- https://developer.android.com/develop/ui/views/quicksettings-tiles

## Revision History

| Date | Revision | Author | Change |
|------|----------|--------|--------|
| 2026-12-28 | r1 | Claude (agent) | Initial draft from the owner's request. Accepted as requested; the names, the active tile and criteria 5 and 6 are the agent's and not reviewed by the owner. |
| 2026-12-28 | r2 | Claude (agent) | Status Accepted → Implemented: plan item 0017 shipped to main. |

## Approvals

| Role | Name | Date | Signature |
|------|------|------|-----------|
| Owner | Michele Di Girolamo | 2026-12-28 | Requested in chat |
