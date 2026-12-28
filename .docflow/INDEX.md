# ADR Index

Generated from each ADR's metadata block — do not edit by hand.

| ADR | Title | Status | Date | Depends on |
|-----|-------|--------|------|------------|
| [0001](adr/0001-record-architecture-decisions.md) | Record architecture decisions as ADRs | Implemented | 2026-12-08 | — |
| [0002](adr/0002-quick-settings-volume-dialog.md) | Quick Settings volume dialog with output switcher | Implemented | 2026-12-08 | 0001 |
| [0003](adr/0003-signed-releases-from-tags.md) | Signed releases from tags, without paid accounts | Implemented | 2026-12-08 | 0001 |
| [0004](adr/0004-volume-presets.md) | Volume presets, mute, and the volume keys in the dialog | Implemented | 2026-12-08 | 0002 |
| [0005](adr/0005-home-screen-widget-and-shortcuts.md) | Home-screen widget and launcher shortcuts without background updates | Implemented | 2026-12-08 | 0002, 0004 |
| [0006](adr/0006-expressive-motion-and-adaptive-layout.md) | Expressive motion and an adaptive two-column layout | Implemented | 2026-12-08 | 0002, 0004 |
| [0007](adr/0007-volume-panel-position.md) | Volume panel position | Accepted | 2026-12-21 | 0002, 0004, 0006 |
| [0008](adr/0008-real-volume-and-fresh-tile.md) | The dialog shows the volume Android really has | Accepted | 2026-12-21 | 0002, 0004 |
| [0009](adr/0009-dialog-opens-at-once.md) | The dialog opens at once | Accepted | 2026-12-21 | 0002 |
| [0010](adr/0010-italian-and-per-app-language.md) | Italian translation and per-app language | Implemented | 2026-12-22 | 0002, 0005 |
| [0011](adr/0011-ringer-mode-from-the-ring-icon.md) | Ringer mode from the ring icon | Implemented | 2026-12-22 | 0002, 0004 |
| [0012](adr/0012-call-volume-during-calls.md) | Call volume during calls | Implemented | 2026-12-22 | 0002, 0007 |
| [0013](adr/0013-update-by-hand.md) | Checking for a new version and installing it, by hand | Implemented | 2026-12-23 | 0003, 0007 |
| [0014](adr/0014-tile-tap-cycles-presets.md) | A tap on the tile goes through the presets | Implemented | 2026-12-23 | 0002, 0004, 0008, 0009 |
| [0015](adr/0015-order-of-the-volumes.md) | The user orders the volumes | Implemented | 2026-12-23 | 0007, 0012 |
| [0016](adr/0016-presets-on-headphones.md) | Presets have their own media level on headphones | Implemented | 2026-12-23 | 0004, 0014 |
| [0017](adr/0017-settings-follow-to-a-new-phone.md) | Settings follow to a new phone, never to the cloud | Implemented | 2026-12-25 | 0004, 0007, 0015 |
| [0018](adr/0018-two-tiles.md) | Two tiles, one for the panel and one for the presets | Implemented | 2026-12-28 | 0002, 0007, 0014 |
