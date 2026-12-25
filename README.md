# OpenVolume

A Quick Settings volume control for Android, in the style of Pixel's own
dialogs. Swipe down and tap the **Volume** tile to go to the next preset
(Quiet, Normal, Loud) without leaving Quick Settings; long-press it to open the
volume panel:

- at the right edge next to the volume keys, or at the left edge for
  left-handed use; expand it for every stream as vertical sliders side by
  side. The gear opens the settings, where the edge is chosen; the panel
  closes by itself;
- media volume by default, with ring, notification and alarm one tap away
  in the expanded panel;
  the sliders move one step at a time and show the volume Android really has;
- the volume keys move the stream on screen while the panel is open;
- a haptic tick at every step, the wallpaper's colours, Material 3
  Expressive motion, and predictive back;
- two columns when the phone is held sideways;
- the output row opens Android's own output switcher, to move sound to
  your headphones or speaker;
- presets — Quiet, Normal, Loud — for media, ring and notifications in one
  tap; change the volumes and save them in it (with Undo);
- presets have a lower media level on headphones, and you can save one for each
  headset or car;
- presets and settings follow when you set up a new phone from the old one, and
  never go to the cloud;
- in the settings, choose which presets a tap on the tile goes through (with
  none, a tap opens the panel);
- drag the volumes into your own order in the settings; the order mirrors
  when the panel changes edge;
- tap a slider's icon to mute (the icon shows crossed out) and again to
  restore the same level (an alarm that Android never silences has no mute); the ring
  icon goes from ring to vibrate to silent and back (silent needs Do Not
  Disturb access);
- during a call, the call volume comes first;
- English and Italian, also as Android's per-app language;
- in the settings, check for a new version and install it, only when you ask
  (the app uses the internet for nothing else);
- the tile shows the preset or the volume and the active output (phone,
  headphones, Bluetooth) before you tap it;
- a home-screen widget and app-icon shortcuts for the presets and the
  output switcher.

The panel opens over the app you are in rather than over the shade, because
Android only lets the app in front change the volume. For the same reason, if
Android refuses a preset from the tile, Quick Settings closes and the app
applies it.

Nothing stays running: OpenVolume works while Quick Settings or its panel is on
screen, and stops seconds after your last tap.

Android keeps only three app tiles ready at a time. If you have more, put Volume
before the others, or its first tap can take up to five seconds.

Made for a Pixel on Android 16 and later; it runs on Android 12 and later.

<p>
  <img src="docs/screenshots/panel-right.png" width="120" alt="The volume panel at the right edge, collapsed">
  <img src="docs/screenshots/panel-right-expanded.png" width="240" alt="The right-edge panel expanded: every stream, presets and output">
  <img src="docs/screenshots/panel-left.png" width="120" alt="The volume panel at the left edge, in dark mode">
  <img src="docs/screenshots/output-switcher.png" width="240" alt="Android's output switcher opened from the panel">
  <img src="docs/screenshots/do-not-disturb.png" width="240" alt="Ring volume during Do Not Disturb, asking for access">
</p>

## Install

Download the APK from the latest "OpenVolume for Android" release and open
it on the phone, then add the **Volume** tile to Quick Settings. See
[docs/install.md](docs/install.md).

## Build

JDK 21 and the Android SDK (API 37):

```sh
./gradlew :app:assembleDebug
```

## Working on OpenVolume

[docs/HANDOFF.md](docs/HANDOFF.md) is the briefing for picking the project
up: current state, release process, open items, known Android limits and
how to test on a phone. [AGENTS.md](AGENTS.md) has the rules for changes.

## Credits

- [AudioOutputSwitcher](https://github.com/weslley75/AudioOutputSwitcher)
  by WA Systems (MIT): the helper that opens an activity from a Quick
  Settings tile, and its test pattern.
- [Android-SoundQuickSettings](https://github.com/SimonMarquis/Android-SoundQuickSettings)
  by Simon Marquis: the idea of showing a dialog straight from the tile.
- [Material Symbols](https://github.com/google/material-design-icons)
  (Apache-2.0): icons.

See [NOTICE](NOTICE) for the details.

## Licence

GPL-3.0-or-later. See [LICENSE](LICENSE).
