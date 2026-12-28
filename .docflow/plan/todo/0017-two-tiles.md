# 0017 — Two tiles, and a panel that is always complete

Owning ADRs: [0018](../../adr/0018-two-tiles.md), and revisions of
[0002](../../adr/0002-quick-settings-volume-dialog.md),
[0007](../../adr/0007-volume-panel-position.md) and
[0014](../../adr/0014-tile-tap-cycles-presets.md).

## Scope

The owner's request of 2026-12-28: a tile that opens the panel and a tile that
goes through the presets, a long press on either for the settings; the panel is
always complete and leaves by its edge with the chevron or a swipe.

## Exit criteria

- Unit and screenshot tests and a minified release build pass; the change is
  merged with CI green.
- On an Android 17 emulator: both tiles, both long presses, the swipe on both
  edges, and an update from 0.15.1 that keeps the existing tile.
