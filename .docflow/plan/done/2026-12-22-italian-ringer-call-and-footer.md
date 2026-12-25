# Italian, ringer mode, call volume and a simpler panel

Owning ADRs: [0010](../../adr/0010-italian-and-per-app-language.md),
[0011](../../adr/0011-ringer-mode-from-the-ring-icon.md),
[0012](../../adr/0012-call-volume-during-calls.md); revisions of
[0002](../../adr/0002-quick-settings-volume-dialog.md),
[0004](../../adr/0004-volume-presets.md) and
[0007](../../adr/0007-volume-panel-position.md).

## Scope

The owner asked for continued iteration and left the design to the agent:
Italian with per-app language, ringer mode from the ring icon, call volume
during calls, one way out of the panel, an output row that is a button.

## Exit criteria

- Unit and screenshot tests and lint pass; the pull request is merged with
  CI green.
- On a real phone: ring, vibrate and silent behave as described and silent's
  effect on Do Not Disturb is acceptable; the call volume works on the
  earpiece, the speaker and a Bluetooth headset; the widget, tile and
  shortcuts follow the per-app language.

## Shipped

Pull request #11. The real-phone checks are not done: they moved to plan item
0003. The ADRs still `Proposed` wait for the owner's acceptance.
