# Field check on the owner's Pixel

Owning ADRs: [0002](../../adr/0002-quick-settings-volume-dialog.md),
[0010](../../adr/0010-italian-and-per-app-language.md) to
[0018](../../adr/0018-two-tiles.md).

## Scope

One list for every real-phone check of the versions up to 0.16.0; it takes over
those of plan items 0007 to 0013. The owner installs the latest release and
says, for each line, works or what happened instead.

1. Presets tile: with it before the other app tiles, open Quick Settings and tap
   seven times at your own pace, some taps close together, some seconds apart.
   Every tap answers at once and Quick Settings stays open. If one is late, touch
   and hold "Version" in the settings and paste what was copied.
2. The same over the lock screen: no request to unlock.
3. Volume tile: a tap opens the whole panel, also right after a restart of the
   phone. The chevron and a swipe towards the edge send the panel away, and a
   swipe never changes a volume. Long press on either tile: the settings open.
4. Ring icon: ring, vibrate, silent, ring; silent's effect on Do Not Disturb is
   acceptable.
5. Headphones in: the Presets tile names them, Loud sets media to 70 %, the output row
   switches between them and the phone. Save a preset with them in: the message
   names them, and the speaker's and another headset's or car's level stay.
6. During a call the call volume comes first and moves the call, on the earpiece
   and on headphones.
7. Settings: "Check for updates" installs a newer release.

## Exit criteria

- The owner reports each line as working, or files what failed.

## Status

- Claimed by:
- Blockers: the owner's phone.
- Stopped:
