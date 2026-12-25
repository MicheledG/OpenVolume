# Two edges, and settings that agree with the tile and the panel

Owning ADRs: [0007](../../adr/0007-volume-panel-position.md),
[0015](../../adr/0015-order-of-the-volumes.md),
[0014](../../adr/0014-tile-tap-cycles-presets.md); revisions of
[0002](../../adr/0002-quick-settings-volume-dialog.md) and
[0006](../../adr/0006-expressive-motion-and-adaptive-layout.md).

## Scope

Version 0.9.0. The centre position is removed, as the owner asked on
2026-12-23. A chosen order of the volumes mirrors with the edge. The settings
screen is regrouped, with the preset icons on the tile's toggles. The edge
panel takes over what only the card did: offering the tile, and the Do Not
Disturb notice. Quiet has a face icon.

## Exit criteria

- Unit and screenshot tests, lint and a minified release build pass; the
  change is merged with CI green.
- On a real phone: an update from 0.8.0 keeps the order; opened from the
  launcher without the tile, the panel offers it and waits; with Do Not
  Disturb on and no access, the expanded panel asks for it.

## Shipped

Pull request #16. The real-phone checks are not done: they moved to plan item
0003. The ADRs still `Proposed` wait for the owner's acceptance.
