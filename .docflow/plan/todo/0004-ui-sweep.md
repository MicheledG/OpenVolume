# UI sweep: visible settings, settings screen, panel icons

Owning ADR: [0007 — Volume panel position](../../adr/0007-volume-panel-position.md)

## Scope

A visible settings button in the panel and the card instead of the long
press; a settings screen with grouped rows (position and Try, Quick Settings
tile, Do Not Disturb access, preset reset with Undo, version); sliders icon to
expand and a chevron toward the edge to collapse; fixed-width tabular
percentages; 48 dp targets and state descriptions; the edge panel on the
physical edge in right-to-left layouts.

## Exit criteria

- Unit and screenshot tests pass in light, dark and font scales 1.3 and 2.0.
- Merged to `main` with CI green.

## Status

- Claimed by: Claude (agent), 2026-12-22, branch `ui-sweep`
- Blockers:
- Stopped:
