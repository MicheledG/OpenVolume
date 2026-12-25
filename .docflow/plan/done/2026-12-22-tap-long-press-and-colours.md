# Tap closes the shade, long press expands, readable colours

Owning ADRs: revisions of
[0002](../../adr/0002-quick-settings-volume-dialog.md),
[0007](../../adr/0007-volume-panel-position.md) and
[0009](../../adr/0009-dialog-opens-at-once.md).

## Scope

The owner's field report of 2026-12-22 on 0.4.0: a tap on the tile must close
the shade at once and open the volume control, a long press must open it
expanded. Also from the report's recording: unreadable colours with an orange
wallpaper, the add-tile offer shown for an added tile, "Try" not aligned.

## Exit criteria

- Unit and screenshot tests and lint pass; the change is merged with CI green.
- On a real phone: a tap closes the shade with no visible wait; a long press
  opens the panel expanded; with the orange wallpaper the track, presets,
  output row and position toggles are readable; a locked phone behaves
  acceptably.

## Shipped

Pull request #12. The real-phone checks are not done: they moved to plan item
0003. The ADRs still `Proposed` wait for the owner's acceptance.
