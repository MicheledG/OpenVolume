# Feature study, December 2026

What to build next, from the reviews and issue trackers of similar apps. The
evidence is thin: about three reviews per store listing, GitHub issues with two
reactions at most, no Reddit. The order is a judgement.

Every idea has to work with public APIs only and nothing left running.

## Worth building

| Idea | What people ask | How | Cost |
|---|---|---|---|
| Open the panel as the assistant gesture | [For phones with broken volume keys](https://github.com/RajnishKMehta/DhwaniControl/issues/69) | Handle `ACTION_ASSIST`; the user picks the app in Android's settings and gives up their assistant. | Small |

## Wait

| Idea | Why |
|---|---|
| Assistant volume | Android 17 [splits it from media](https://www.androidauthority.com/android-17-beta-3-assistant-volume-3652526/), with a public stream. Nobody was found asking for it, and a fifth slider crowds the panel. |
| A tile for the output switcher alone | Quick Settings keeps three app tiles ready; a second one of ours would compete with the first. |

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
