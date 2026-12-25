# A tile that tells the preset, and presets that are safe on headphones

Owning ADRs: [0014](../../adr/0014-tile-tap-cycles-presets.md),
[0015](../../adr/0015-order-of-the-volumes.md),
[0016](../../adr/0016-presets-on-headphones.md); a revision of
[0004](../../adr/0004-volume-presets.md).

## Scope

The owner could not tell Normal from Loud on the tile and asked for a review
of the whole app. An icon for each preset and a dim tile away from them; a
separate media level on headphones; silent kept in a saved preset; a tap after
a change by hand that goes back to the last preset; media next to the panel's
edge by default; shortcuts with their own icons.

## Exit criteria

- Unit and screenshot tests, lint and a minified release build pass; the
  change is merged with CI green.
- On a real phone: the presets are told apart on a small tile, and Loud with
  earbuds in sets media to 70 %.

## Shipped

Pull request #15. The real-phone checks are not done: they moved to plan item
0003. The ADRs still `Proposed` wait for the owner's acceptance.
