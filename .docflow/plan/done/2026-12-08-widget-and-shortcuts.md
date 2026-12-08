# Home-screen widget and launcher shortcuts

Owning ADR: [0005 — Home-screen widget and launcher shortcuts without background updates](../../adr/0005-home-screen-widget-and-shortcuts.md)

## Scope

- Static RemoteViews widget: open, Quiet, Normal, Loud, output.
- Preset intents applied by the transparent activity in the foreground.
- Dynamic launcher shortcuts for the presets and the output switcher.

## Exit criteria

- ADR 0005 criteria 1–4 checked in tests and on the emulator; CI green.

## Outcome

- Criteria 1–4 checked: widget render and button intents in a Robolectric
  test, preset and output intents and the shortcuts on the API 37 emulator.

Shipped in pull request #4 (https://github.com/MicheledG/OpenVolume/pull/4).
ADR 0005 stays Proposed until the owner accepts it.
