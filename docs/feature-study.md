# Feature study, December 2026

What to build next, from the reviews and issue trackers of similar apps. The
evidence is thin: about three reviews per store listing, GitHub issues with two
reactions at most, no Reddit. The order is a judgement.

Every idea has to work with public APIs only and nothing left running.

## Wait

| Idea | Why |
|---|---|
| [Open the panel as the assistant gesture](https://github.com/RajnishKMehta/DhwaniControl/issues/69) | `ACTION_ASSIST` allows it, but the user gives up their assistant. |
| Assistant volume | Android 17 [splits it from media](https://www.androidauthority.com/android-17-beta-3-assistant-volume-3652526/), with a public stream. Nobody was found asking for it, and a fifth slider crowds the panel. |
| A tile for the output switcher alone | Quick Settings keeps three app tiles ready; another one that has to be ready would compete with Presets. The Volume tile does not, because it only opens the panel; a switcher tile could work the same way if it is ever wanted. |

## Not possible within the rules

- Quiet for an hour, schedules, a volume lock: each needs an alarm or something
  left running.
- Finer steps than Android's: needs an audio effect held by a running process.
- A volume for each app: needs Shizuku or root.

## Already here

Built from this study: a media level per headset or car, and presets and
settings that follow to a new phone.

One-tap vibrate and silent (save them in Quiet), no ads, no accessibility
permission: the three things reviews of other apps praise or miss most.
