# Volume presets, mute, and the volume keys

Owning ADR: [0004 — Volume presets, mute, and the volume keys in the dialog](../../adr/0004-volume-presets.md)

## Scope

- Quiet, Normal and Loud presets in the dialog; long-press saves; alarm untouched.
- Mute toggle on the stream icon; volume keys follow the selected stream.
- Unit tests for the preset math, storage and Do Not Disturb handling.

## Exit criteria

- ADR 0004 criteria 1–8 pass in unit tests and on the emulator; CI green.

## Status

- Claimed by: Claude (agent), 2026-12-08, branch feat/presets
- Blockers:
- Stopped:
