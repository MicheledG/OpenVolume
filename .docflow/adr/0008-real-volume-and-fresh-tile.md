---
adr: 0008
title: The dialog shows the volume Android really has
status: Accepted
date: 2026-12-21
owner: Michele Di Girolamo
supersedes:
superseded-by:
depends-on: [0002, 0004]
tags: [android, audio]
---

# ADR 0008 — The dialog shows the volume Android really has

## Context

On a Pixel with Android 17 the owner saw the tile read 56 % while media was
near 15 %, and the sliders looked as if they did not move. The dialog
re-read the stream only when a system broadcast arrived, and a slider that
was released fell back to the last value read, so a broadcast arriving late
(or never) made a change look undone. The tile refreshed only on a few
events. Ring and notification changes were sent without the flag that lets
Android leave silent or vibrate mode.

## Capability statement

Every volume change made in the panel is read back from `AudioManager` at
once and shown, so the panel always displays what Android holds, including
when Android clamps or ignores the request. The panel also follows changes
made elsewhere, through the volume broadcast and a content observer on the
system settings, registered only while it is open. The tile subtitle shows
the current media volume and output each time Quick Settings opens and while
it stays open. The slider moves in the steps of the stream, a tap on the
track sets the volume, and the volume keys move the selected stream while
the panel is open. A mute restores the level it had before, also after the
panel was closed.

## User stories / scenarios

- As an owner, I drag the slider and what I see is the volume I get.
- As an owner, I open Quick Settings and the tile shows today's volume.
- As an owner, I mute media, close the panel, open it later and unmute: the
  old level returns.

## Acceptance criteria

1. After `setVolume` the shown value is the value `AudioManager` reports, not
   the requested one (test with a backend that clamps).
2. Percent and index map both ways on any range, including a minimum above
   zero, with the step count equal to max − min (tests).
3. Ring and notification changes pass the ringer-mode flag; a stream whose
   volume is fixed shows a disabled slider.
4. The panel re-reads the volumes when a system volume broadcast or a system
   settings change arrives, and unregisters both when it closes.
5. The tile subtitle (which names a preset instead of the percentage when one
   matches, adr/0014-tile-tap-cycles-presets.md) is refreshed on tile added, on start of listening, on
   every system change while listening and once shortly after listening starts.
6. The volume keys change the selected stream by one step and the system
   panel does not appear.
7. Mute stores the pre-mute percentage on the phone and unmute restores it.

## Out of scope

- Per-output-device memory (Android does it).

## Open questions

- Root cause of the stale 56 % on the Pixel is not reproducible off the
  device; the owner's field check confirms the fix.

## References

- adr/0002-quick-settings-volume-dialog.md
- adr/0004-volume-presets.md

## Revision History

| Date | Revision | Author | Change |
|------|----------|--------|--------|
| 2026-12-21 | r1 | Claude (agent) | Initial draft from the owner's field report. |
| 2026-12-21 | r2 | Claude (agent) | Status Proposed → Accepted: the owner reported the defect. |
| 2026-12-23 | r3 | Claude (agent) | Criterion 5: the subtitle names the matching preset instead of the percentage (ADR 0014). |

## Approvals

| Role | Name | Date | Signature |
|------|------|------|-----------|
| Owner | Michele Di Girolamo | 2026-12-21 | Requested in the field report; accepted with the pull request |
