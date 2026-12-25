# 0014 — The tile answers at once, and settings that match

Owning ADRs: revisions of [0014](../../adr/0014-tile-tap-cycles-presets.md),
[0004](../../adr/0004-volume-presets.md),
[0012](../../adr/0012-call-volume-during-calls.md) and
[0015](../../adr/0015-order-of-the-volumes.md).

## Scope

The owner's report of 2026-12-25: changing preset from the tile is still slow, and
the Left and Right buttons of the settings have the wrong shapes. Also: an alarm
that still sounds shown as muted, small names in large text, one list for the
real-phone checks, and a study of new features.

## Exit criteria

- The wait is reproduced on an emulator, and gone within a series of taps.
- Unit and screenshot tests and a minified release build pass; the change is
  merged with CI green.

## Shipped

Pull request #21, released as 0.14.0. The real-phone check is line 1 of plan item
0003.
