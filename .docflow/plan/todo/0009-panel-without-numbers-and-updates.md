# No percentages, a panel that keeps its size, updates by hand

Owning ADRs: [0013](../../adr/0013-update-by-hand.md); revisions of
[0007](../../adr/0007-volume-panel-position.md) and
[0012](../../adr/0012-call-volume-during-calls.md).

## Scope

The owner's requests of 2026-12-23: no number for the level in the panel; the
preset message must not widen the panel; check for a new version by hand and
install it. Follow-up: why the tile needed re-adding after an upgrade.

## Exit criteria

- Unit and screenshot tests, lint and a minified release build pass; the
  change is merged with CI green.
- On a real phone: an update installs from the settings, including the
  permission step, and the panel looks right without numbers.

## Status

- Claimed by: Claude (agent), 2026-12-23, branch `round6`.
- Blockers: not pushed; an in-app update can only be tried with a release
  newer than the installed one.
- Stopped:
