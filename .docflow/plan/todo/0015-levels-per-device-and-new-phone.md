# 0015 — A level per device, and settings that follow to a new phone

Owning ADRs: a revision of [0016](../../adr/0016-presets-on-headphones.md), and
[0017](../../adr/0017-settings-follow-to-a-new-phone.md).

## Scope

The first two ideas of `docs/feature-study.md`: a preset keeps a media level for
each headset or car, and the presets and settings follow to a new phone. Then a
walk through the whole app on an emulator, fixing what it shows.

## Exit criteria

- Unit and screenshot tests and a minified release build pass; the change is
  merged with CI green.
- On an emulator: an update from 0.14.0 keeps the presets and settings, and a
  device transfer carries only the two files.
