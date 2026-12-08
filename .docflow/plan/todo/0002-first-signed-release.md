# First signed release

Owning ADR: [0003 — Signed releases from tags, without paid accounts](../../adr/0003-signed-releases-from-tags.md)

## Scope

- The owner creates the release key and sets the four repository secrets
  (`docs/install.md` §Release keys).
- Tag `android-v0.1.0`; the release workflow publishes the signed APK.

## Exit criteria

- GitHub Release "OpenVolume for Android 0.1.0" with the APK and checksum,
  signature verified as `CN=OpenVolume`.

## Status

- Claimed by:
- Blockers: release key and secrets, owner only.
- Stopped:
