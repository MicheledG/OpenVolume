# First signed release

Owning ADR: [0003 — Signed releases from tags, without paid accounts](../../adr/0003-signed-releases-from-tags.md)

## Scope

- The owner creates the release key and sets the four repository secrets
  (`docs/install.md` §Release keys).
- Tag `android-v0.1.0`; the release workflow publishes the signed APK.

## Exit criteria

- GitHub Release "OpenVolume for Android 0.1.0" with the APK and checksum,
  signature verified as `CN=OpenVolume`.

## Outcome

- Tag `android-v0.1.0` ran the release workflow, which published
  "OpenVolume for Android 0.1.0" with `OpenVolume-0.1.0.apk` and its
  `.sha256` (https://github.com/MicheledG/OpenVolume/releases/tag/android-v0.1.0).
- The downloaded APK matches its checksum and `apksigner verify
  --print-certs` reports one v2 signer, `CN=OpenVolume`; version name
  0.1.0, version code 100.

Shipped in pull request #7 (https://github.com/MicheledG/OpenVolume/pull/7).
ADR 0003 advances to Implemented.
