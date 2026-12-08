# Volume presets, mute, and the volume keys

Owning ADR: [0004 — Volume presets, mute, and the volume keys in the dialog](../../adr/0004-volume-presets.md)

## Scope

- Quiet, Normal and Loud presets in the dialog; long-press saves; alarm untouched.
- Mute toggle on the stream icon; volume keys follow the selected stream.
- Unit tests for the preset math, storage and Do Not Disturb handling.

## Outcome

- Criteria 1–8 covered by unit tests and checked on the API 37 emulator.
- Volume per output device is left to Android (recorded in the ADR).

Shipped in pull request #3 (https://github.com/MicheledG/OpenVolume/pull/3).
ADR 0004 stays Proposed until the owner accepts it.
