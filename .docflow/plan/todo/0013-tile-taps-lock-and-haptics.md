# Tile: every tap counts, lock screen, haptics

Owning ADR: [0014 — A tap on the tile goes through the presets](../../adr/0014-tile-tap-cycles-presets.md)

## Scope

Taps wait for each other instead of being dropped; the tile never opens an
activity over the lock screen; a click for a change of preset and a stronger
one for a long press.

## Exit criteria

- Unit tests pass; bursts of seven taps and taps over a PIN lock screen change
  the preset each time on an Android 17 emulator.
- The owner confirms on the phone: no unlock request, no lost tap.

## Status

- Claimed by: Claude (agent), 2026-12-24, branch `round10`
- Blockers:
- Stopped:
