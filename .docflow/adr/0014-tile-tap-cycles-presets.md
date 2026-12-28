---
adr: 0014
title: A tap on the tile goes through the presets
status: Implemented
date: 2026-12-23
owner: Michele Di Girolamo
supersedes:
superseded-by:
depends-on: [0002, 0004, 0008, 0009]
tags: [android, quick-settings, audio]
---

# ADR 0014 — A tap on the tile goes through the presets

## Context

A tap on the tile closes Quick Settings and opens the panel. The owner asked
for a tap that changes preset and leaves Quick Settings open; the long press
already opens the panel expanded. From Android 16, audio hardening can ignore
volume changes from an app that is not in the foreground, without an error,
so a change made by the tile service cannot be taken for granted. Android 17
accepts it from an app with a foreground service that is not a short one; only
an app that targets Android 17 also needs while-in-use access, which a tile tap
does not give. A tile that
carries an activity's `PendingIntent` never gets `onClick`.

## Capability statement

A tap on the Presets tile (adr/0018-two-tiles.md) applies the next preset that takes part, in the order
Quiet, Normal, Loud, wrapping, and leaves Quick Settings open. The settings
choose which presets take part, one at least; all three do by default.

## User stories / scenarios

- As an owner, I swipe down and tap once to go from Normal to Loud, and stay
  in Quick Settings.
- As an owner who only wants two of them, I leave the third out.

## Acceptance criteria

1. The tile carries no activity `PendingIntent`, so a tap reaches the tile
   service. The last preset that takes part cannot be left out; none, stored by
   0.15 or earlier, reads as all three (tests).
2. The preset applied is, in order: the one after the last applied, while the
   volumes are still what it left; else the one after the preset the volumes
   match; else, away from every preset, the last applied itself; else the
   first that takes part. A preset applied from the panel, the widget or a
   shortcut, or saved in the panel, counts as the last applied, so the tile
   and the panel name the same one when two hold the same volumes. A preset
   Android cannot hold exactly never stops the cycle (tests). With one preset
   every tap applies it.
   Volumes at the same steps on another output device count as changed (tests).
   Undoing a save in the panel puts back the last applied too (tests).
3. From Android 16 the service is in the foreground (special use) while it
   applies presets, and leaves it a second and a half after the last tap; it
   stays started, for the reason in criterion 10, for ten seconds at most. No
   notification is shown. It reads the volumes back and tries again twice. When a stream that
   had to move still did not, the
   transparent activity applies the preset in the foreground, which closes
   Quick Settings. Over the lock screen, where that activity would ask to
   unlock the phone, the service tries seven times instead of two and then
   leaves the volumes as they are.
   While Do Not Disturb keeps ring and notifications out of the app's reach,
   a preset is its media level alone, here and in the panel, and the shade
   stays open.
4. The tile shows the next preset, and it is felt, as soon as the tap arrives;
   the calls that change the volumes run on another thread, because a phone can
   take seconds to answer them. Every tap counts, from the preset the tile
   shows; when taps come faster than Android changes the volumes only the last
   preset asked for is applied. A preset Android refuses leaves the tile
   (tests).
5. The tile subtitle and its spoken description name the preset the volumes
   match, with the output; otherwise they give the media percentage.
6. The icon and the colour alone, which is all a small tile shows, tell the
   preset, whatever its levels: a crossed-out bell for Quiet, a bell for
   Normal, a ringing bell for Loud, lit. Away from every
   preset the tile is dim and a speaker follows the media level set by hand:
   crossed out at zero, then none, one or two waves.
7. The settings show the three presets as independent toggles, each with its
   icon and name, once the tile is in Quick Settings or cannot be added from
   the app. No name is cut at 360 dp and font scale 2.0 in Italian (tests).
8. A change of preset from the tile is felt as a click, as touch feedback, so the
   phone's own setting applies.
9. The times of the last taps, of every call to Android over 30 ms, and of each
   connection to Quick Settings stay on the phone; a touch and hold on the
   version in the settings copies them.
10. Quick Settings (AOSP `TileServices`) stays connected to three app tiles at a
   time, for five seconds at least, prefers the ones updated longest ago, and
   keeps one tap at most for a tile it is not connected to. So the tile is sent
   only when it changes, and for up to ten seconds after a tap, while
   disconnected, the service sends it again every 200 ms, which makes Quick
   Settings look for a waiting tap. It stops at the next connection, or when
   Quick Settings tells it that it closed (tests).
11. When the first tap after a connection comes with the connection itself, it
   was waiting. After two of those the settings say to put the tile before the
   other app tiles; two prompt taps take the line away (tests).

## Out of scope

- Choosing the order of the presets, or a tap that goes backwards.
- Cycling from the widget or a shortcut.

## Open questions

- Whether the owner's phone on Android 17 takes the change. On an Android 16
  emulator the audio log moved from "level: partial" (would be ignored) to
  "level: full" (ignored only for apps that target Android 17).
- Raising the target to Android 17 needs another way in.
- Criterion 10 repeats a call for at most ten seconds, a bounded exception to the
  rule against polling, accepted by the owner on 2026-12-26.
- The first tap after Quick Settings opens can still wait up to five seconds when
  three other app tiles come before this one; no public API avoids it.

## References

- adr/0002-quick-settings-volume-dialog.md
- adr/0004-volume-presets.md
- adr/0009-dialog-opens-at-once.md
- https://developer.android.com/about/versions/17/changes/bg-audio
- https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/packages/SystemUI/src/com/android/systemui/qs/external/TileServices.java

## Revision History

| Date | Revision | Author | Change |
|------|----------|--------|--------|
| 2026-12-23 | r1 | Claude (agent) | Initial draft from the owner's request. |
| 2026-12-23 | r2 | Claude (agent) | Criterion 2: a tap after a change by hand goes back to the last preset. New criterion 6: each preset has its icon; the owner could not tell Normal from Loud. |
| 2026-12-23 | r3 | Claude (agent) | Criteria 2, 6 and 7: a preset applied anywhere counts as the last; Quiet has its own face icon; the toggles show the icons and only where a tile can use them. |
| 2026-12-23 | r4 | Claude (agent) | Criterion 3: Do Not Disturb without access no longer closes the shade. |
| 2026-12-24 | r5 | Claude (agent) | Criteria 3, 4 and new 8, from the owner's use: no unlock request over the lock screen, no lost taps, haptic feedback. |
| 2026-12-24 | r6 | Claude (agent) | Criterion 6: bells for the three presets, chosen by the owner among six sets. |
| 2026-12-24 | r7 | Claude (agent) | Criterion 4 and new 9: the tile answers before Android does; on the owner's phone leaving Quiet took 4 to 5 seconds, not reproduced on an emulator. |
| 2026-12-25 | r8 | Claude (agent) | New criteria 10 and 11; criteria 3 and 9. The wait of 4 to 5 seconds comes from Quick Settings, before the tap reaches the app: reproduced on an Android 17 emulator with four other app tiles (4.2 s and three taps merged into one before, 0.1 s within a series after). |
| 2026-12-25 | r9 | Claude (agent) | Criterion 2: with headphones connected after a tap, the same steps are another volume; a tap could go on to a louder preset. |
| 2026-12-26 | r10 | Claude (agent) | Criterion 2: undoing a save in the panel also takes back the last preset applied; a tap went on from the undone one. |
| 2026-12-26 | r11 | Claude (agent) | Status Proposed → Accepted on the owner's acceptance, then → Implemented: the code had already shipped to main. This includes the bounded exception of criterion 10. |
| 2026-12-28 | r12 | Claude (agent) | Criteria 1, 7 and 8: the tile has one job (ADR 0018), so one preset at least takes part and the long press is no longer the app's. |

## Approvals

| Role | Name | Date | Signature |
|------|------|------|-----------|
| Owner | Michele Di Girolamo | 2026-12-26 | Accepted |
