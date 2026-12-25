# 0016 — Fixes from a code review

Owning ADRs: revisions of [0007](../../adr/0007-volume-panel-position.md),
[0009](../../adr/0009-dialog-opens-at-once.md),
[0014](../../adr/0014-tile-tap-cycles-presets.md) and
[0016](../../adr/0016-presets-on-headphones.md).

## Scope

Defects found reading 0.15.0: classes warmed by a name the release build changes;
undoing a save left the tile at the undone preset; the panel closed under a screen
reader or a keyboard; on Android 12 wired and USB headphones counted as the
speaker; wired headphones could show the phone's own name.

## Exit criteria

- A test for each, and a release build whose warmed classes are the ones it holds.

## Shipped

Pull request #23, released as 0.15.1. The panel's opening time in a release build
was not measured. No Android 12 device was available: that fix has unit tests only.
