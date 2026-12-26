---
adr: 0011
title: Ringer mode from the ring icon
status: Implemented
date: 2026-12-22
owner: Michele Di Girolamo
supersedes:
superseded-by:
depends-on: [0002, 0004]
tags: [android, audio]
---

# ADR 0011 — Ringer mode from the ring icon

## Context

The Pixel's own panel switches between ring, vibrate and silent from the
icon of the ring slider. OpenVolume's icon muted the stream instead, which
for ring is a different thing from the phone's ringer mode. The public API is
`AudioManager.setRingerMode`; entering or leaving silent through it switches
Do Not Disturb, so Android allows it only with notification policy access.

## Capability statement

Tapping the icon of the ring slider moves the phone from ring to vibrate to
silent and back to ring at the level it had. The icon shows the current mode.

## User stories / scenarios

- As a Pixel owner, I put the phone on vibrate from the volume panel and back, with the same ring level as before.

## Acceptance criteria

1. A tap on the ring icon goes ring, vibrate, silent, ring through
   `AudioManager`'s ringer mode; a phone without a vibrator skips vibrate.
2. The icon differs for the three modes, is never a handset, and TalkBack
   reads the mode as the button's state.
3. Coming back to ring restores the level the ring had when the panel left
   it, also after the panel was closed in between. A level set elsewhere in
   the meantime, while ringing, replaces the remembered one.
4. With Do Not Disturb on and no policy access, the icon is disabled and the
   existing access prompt shows.
5. When Android refuses silent for lack of access, the panel stays on
   vibrate and says that silent needs Do Not Disturb access, with the button
   to grant it; the next tap goes back to ring.
6. The volume mute key does the same while ring is selected.

## Out of scope

- A silent mode that leaves Do Not Disturb off: no public API offers it.
- Muting the notification volume separately from its slider.

## Open questions

- None.

## References

- https://developer.android.com/reference/android/media/AudioManager#setRingerMode(int)

## Revision History

| Date | Revision | Author | Change |
|------|----------|--------|--------|
| 2026-12-22 | r1 | Claude (agent) | Initial draft: the owner asked for continued iteration and left the design to the agent. |
| 2026-12-26 | r2 | Claude (agent) | Status Proposed → Accepted on the owner's acceptance, then → Implemented: the code had already shipped to main. |

## Approvals

| Role | Name | Date | Signature |
|------|------|------|-----------|
| Owner | Michele Di Girolamo | 2026-12-26 | Accepted |
