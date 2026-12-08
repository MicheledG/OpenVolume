# Hand-off

A self-contained briefing for picking OpenVolume up in a new session.

## State

- Repository bootstrapped: docflow layout, CI, tag-driven release workflow.
- Work queue: `.docflow/plan/todo/` — the minimum version (tile, dialog,
  output switcher), the first signed release, and the owner's field check.

## How to build and check

- `./gradlew :app:recordRoborazziDebug :app:assembleDebug :app:assembleRelease`
  with JDK 21 — the same command CI runs.
