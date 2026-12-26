---
adr: 0010
title: Italian translation and per-app language
status: Implemented
date: 2026-12-22
owner: Michele Di Girolamo
supersedes:
superseded-by:
depends-on: [0002, 0005]
tags: [android, l10n]
---

# ADR 0010 — Italian translation and per-app language

## Context

The interface was English only. Android already words volume, sound and Do
Not Disturb in Italian, and an app that words them differently reads as
foreign. From Android 13 a user can choose the language of a single app, if
the app declares which languages it has.

## Capability statement

OpenVolume is available in English and Italian, follows the phone's
language, and can be set to either one in Android's per-app language
setting. Italian uses the words Android itself uses.

## User stories / scenarios

- As an Italian speaker, I read the panel, the settings, the widget and the shortcuts in Italian.

## Acceptance criteria

1. Every translatable string has an Italian entry with the same
   placeholders; a unit test fails otherwise.
2. The system's per-app language setting offers English and Italian.
3. No string shown to the user is written in code.
4. Launcher shortcuts are published again when their labels change language.
5. Widget button labels shrink before they are cut at large font sizes.

## Out of scope

- Other languages. Release notes and public documentation stay English.

## Open questions

- None.

## References

- https://developer.android.com/guide/topics/resources/app-languages

## Revision History

| Date | Revision | Author | Change |
|------|----------|--------|--------|
| 2026-12-22 | r1 | Claude (agent) | Initial draft: the owner asked for continued iteration and left the design to the agent. |
| 2026-12-26 | r2 | Claude (agent) | Status Proposed → Accepted on the owner's acceptance, then → Implemented: the code had already shipped to main. |

## Approvals

| Role | Name | Date | Signature |
|------|------|------|-----------|
| Owner | Michele Di Girolamo | 2026-12-26 | Accepted |
