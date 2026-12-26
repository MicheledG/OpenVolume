---
adr: 0012
title: Call volume during calls
status: Implemented
date: 2026-12-22
owner: Michele Di Girolamo
supersedes:
superseded-by:
depends-on: [0002, 0007]
tags: [android, audio]
---

# ADR 0012 — Call volume during calls

## Context

During a phone or internet call the volume that matters is the call's, and
the panel did not offer it. Outside a call that slider has no use and costs
room. `STREAM_VOICE_CALL` has a minimum above zero and muting it needs a
system permission.

## Capability statement

While a call holds the audio, the panel shows the call volume first and
selected; otherwise it does not show it.

## User stories / scenarios

- As a user on a call, I open the panel and the slider under my thumb is the call volume.

## Acceptance criteria

1. With the audio mode in call or in communication, the call volume comes
   first and is selected when the panel opens.
2. A call that starts while the panel is open adds and selects it; a call
   that ends removes it and, if it was selected, selects media. The mode is
   followed with the public mode listener only while the panel is open.
3. The call volume has no mute control, and the percentage TalkBack reads
   counts from zero, so its audible minimum does not read as 0 %. The same holds for any volume
   with a minimum above zero (adr/0004-volume-presets.md, criterion 6).
4. Only the call volume uses a handset icon.

## Out of scope

- Muting the call or the microphone.
- A separate Bluetooth call stream.

## Open questions

- None.

## References

- https://developer.android.com/reference/android/media/AudioManager.OnModeChangedListener

## Revision History

| Date | Revision | Author | Change |
|------|----------|--------|--------|
| 2026-12-22 | r1 | Claude (agent) | Initial draft: the owner asked for continued iteration and left the design to the agent. |
| 2026-12-23 | r2 | Claude (agent) | Criterion 3: the panel no longer shows percentages (owner's request of 2026-12-23). |
| 2026-12-25 | r3 | Claude (agent) | Criterion 3 extends to every volume that is never silent. |
| 2026-12-26 | r4 | Claude (agent) | Status Proposed → Accepted on the owner's acceptance, then → Implemented: the code had already shipped to main. |

## Approvals

| Role | Name | Date | Signature |
|------|------|------|-----------|
| Owner | Michele Di Girolamo | 2026-12-26 | Accepted |
