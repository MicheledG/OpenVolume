# Expressive motion and adaptive layout

Owning ADR: [0006 — Expressive motion and an adaptive two-column layout](../../adr/0006-expressive-motion-and-adaptive-layout.md)

## Scope

- Spring entrance and predictive-back scaling of the dialog.
- Slider spring for levels set elsewhere; animated Do Not Disturb card and
  cross-faded title.
- Two-column layout from 560 dp; landscape width cap of 720 dp.

## Exit criteria

- ADR 0006 criteria 1–5 checked in tests and on the emulator; CI green.

## Outcome

- Criteria 1–5 checked: the drag tests and a landscape screenshot test in
  Robolectric; entrance, predictive back dismissal, preset springs and drags
  on the API 37 emulator.

Shipped in pull request #5 (https://github.com/MicheledG/OpenVolume/pull/5).
ADR 0006 stays Proposed until the owner accepts it.
