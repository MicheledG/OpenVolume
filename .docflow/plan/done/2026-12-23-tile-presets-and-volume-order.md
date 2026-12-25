# Presets from the tile, volumes in the user's order, crossed-out icons

Owning ADRs: [0014](../../adr/0014-tile-tap-cycles-presets.md),
[0015](../../adr/0015-order-of-the-volumes.md); revisions of
[0002](../../adr/0002-quick-settings-volume-dialog.md),
[0004](../../adr/0004-volume-presets.md),
[0007](../../adr/0007-volume-panel-position.md),
[0008](../../adr/0008-real-volume-and-fresh-tile.md) and
[0009](../../adr/0009-dialog-opens-at-once.md).

## Scope

The owner's requests for 0.7.0: an own crossed-out icon for each muted stream,
a tap on the tile that goes through the presets, and a chosen order of the
volumes. Names under the panel's sliders were considered and dropped by the
owner.

## Exit criteria

- Unit and screenshot tests, lint and a minified release build pass; the
  change is merged with CI green.
- On a real phone: a tap changes preset (with or without closing the shade),
  the long press still opens the expanded panel, turning cycling off and on
  takes effect on the next opening of Quick Settings, and dragging reorders.

## Shipped

Pull request #14. The real-phone checks are not done: they moved to plan item
0003. The ADRs still `Proposed` wait for the owner's acceptance.
