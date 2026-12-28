---
adr: 0004
title: Volume presets, mute, and the volume keys in the dialog
status: Implemented
date: 2026-12-08
owner: Michele Di Girolamo
supersedes:
superseded-by:
depends-on: [0002]
tags: [android, audio]
---

# ADR 0004 — Volume presets, mute, and the volume keys in the dialog

## Context

The dialog changes one stream at a time. Common situations — a meeting, the
evening, a noisy street — change several streams at once, so the owner asked
for presets. The owner also asked for volume remembered per output device.

Android already keeps the media volume per output device: `AudioService`
stores one index per device type (`dumpsys audio` shows, for example,
`Current: 2 (speaker): 12, 40000000 (default): 5`) and restores it when the
output changes. Doing it again in OpenVolume would need a listener running
while the dialog is closed, which the no-background-work rule forbids, and
would fight the system's own restore.

## Capability statement

The dialog offers three presets — Quiet, Normal and Loud — that set media,
ring and notification in one tap, in percent of each stream's range. Touching
and holding a preset saves the current volumes into it. Presets never change
the alarm. Tapping the stream icon mutes the stream and tapping it again
restores the previous volume. While the dialog is open the hardware volume
keys change the stream it shows. Volume per output device is left to Android.

## User stories / scenarios

- As a Pixel owner entering a meeting, I tap Quiet and media, ring and
  notifications drop together.
- As a Pixel owner, I set the volumes I like for the evening and hold Normal
  to keep them.
- As a Pixel owner, I tap the speaker icon to silence media for a moment and
  tap it again to get the same volume back.
- As a Pixel owner who switched the dialog to Ring, I press the volume keys
  and the ring volume moves, not media.

## Acceptance criteria

1. Three presets are shown: Quiet (media, ring, notification 20 %), Normal
   (media 50 %, ring 60 %, notification 60 %) and Loud (100 %).
2. Tapping a preset sets each of its streams to the nearest step of that
   percentage; the alarm is never changed by a preset. On headphones the
   media level is another one (adr/0016-presets-on-headphones.md).
3. A preset whose streams all sit at its steps is shown as selected.
4. Touching and holding a preset replaces its levels with the current media,
   ring and notification volumes, and silent when the phone is silent, saved on the phone, with a haptic and a
   short confirmation. Once the volumes have moved away from the last preset
   picked, the panel also shows a "Save to" button for it, with the
   same effect.
5. When Do Not Disturb stops a preset from changing ring or notification, the
   other streams still change and the dialog shows the access prompt.
6. Tapping the media, notification or alarm icon sets the stream to its minimum and remembers the
   previous volume; tapping it again restores that volume (50 % if none). A muted stream
   shows its own icon crossed out: speaker, bell or alarm clock. The
   ring icon changes the ringer mode instead
   (adr/0011-ringer-mode-from-the-ring-icon.md). A volume whose minimum is above
   zero still sounds there (a call, and on most phones the alarm): its icon is
   not a button and never shows as muted (tests).
7. While the dialog's activity is in front, the volume keys change the
   selected stream.
8. No listener, job or service is added: presets are read when the dialog
   opens and written on long-press.

## Out of scope

- Volume per output device (Android does it).
- Scheduled or location-based presets (they need background work).
- More than three presets, renaming presets.

## Open questions

- None.

## References

- adr/0002-quick-settings-volume-dialog.md

## Revision History

| Date | Revision | Author | Change |
|------|----------|--------|--------|
| 2026-12-08 | r1 | Claude (agent) | Initial draft from the owner's full-version request. |
| 2026-12-08 | r2 | Claude (agent) | Status Proposed → Accepted on the owner's acceptance. |
| 2026-12-09 | r3 | Claude (agent) | Status Accepted → Implemented: its work item shipped to main. |
| 2026-12-22 | r5 | Claude (agent) | Criterion 6 no longer covers ring (ADR 0011) or call. The owner asked for continued iteration and left the design to the agent; not reviewed by the owner. |
| 2026-12-23 | r6 | Claude (agent) | Criterion 6: each muted stream has its own crossed-out icon, as the owner asked on 2026-12-23. |

| 2026-12-23 | r7 | Claude (agent) | Criterion 2: media apart on headphones. Criterion 4: a preset saved in silent goes back to silent, not to vibrate. |
| 2026-12-24 | r8 | Claude (agent) | Criterion 4: a visible button to save, because a usability round found the long press undiscoverable. Design left to the agent; not reviewed by the owner. |
| 2026-12-25 | r9 | Claude (agent) | Criterion 6: an alarm that still sounds at its minimum was shown as muted. Not reviewed by the owner. |
| 2026-12-28 | r10 | Claude (agent) | Editorial: the panel has one form (ADR 0018). |

## Approvals

| Role | Name | Date | Signature |
|------|------|------|-----------|
| Owner | Michele Di Girolamo | 2026-12-08 | Accepted |
