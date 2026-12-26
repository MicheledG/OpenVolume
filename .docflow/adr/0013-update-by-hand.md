---
adr: 0013
title: Checking for a new version and installing it, by hand
status: Implemented
date: 2026-12-23
owner: Michele Di Girolamo
supersedes:
superseded-by:
depends-on: [0003, 0007]
tags: [android, releases, network]
---

# ADR 0013 — Checking for a new version and installing it, by hand

## Context

The app is sideloaded from GitHub Releases, so an update takes a browser, the
Downloads folder and the system installer, and nothing in the app says that a
newer version exists. The owner asked, on 2026-12-23, to check for a new
version by hand from the settings and install it. Until now the app had no
network access.

## Capability statement

The settings' version row checks the project's GitHub releases when the owner
taps "Check for updates", and when a newer version is out installs it from
inside the app after checking the download. Nothing is checked, downloaded or
installed on its own.

## User stories / scenarios

- As an owner, I tap once to know whether I am up to date.
- As an owner, I update without a browser or the Downloads folder.

## Acceptance criteria

1. The only network requests follow a tap: the releases of the project's own
   repository on `api.github.com`, then the chosen release's checksum and APK.
   They carry no data beyond the plain request, with the User-Agent
   `OpenVolume`. No automatic check, job, alarm or service exists.
2. Only tags `android-vX.Y.Z` count; drafts and prereleases are ignored and
   versions compare numerically. The release must carry
   `OpenVolume-X.Y.Z.apk` and its `.sha256`, over HTTPS.
3. The APK is installed only if its SHA-256 matches and it has this app's
   package name and signing certificate.
4. It is installed with a `PackageInstaller` session that asks for no user
   action where Android allows it. When "install unknown apps" is off, the row
   offers that setting and the install goes on when the owner is back.
5. The row shows the version and then: up to date, the newer version with
   "Update to X", download progress, or a short error with "Retry".
6. A download goes on across rotation and stops when the settings are closed.
7. The new permissions are `INTERNET`, `REQUEST_INSTALL_PACKAGES` and
   `UPDATE_PACKAGES_WITHOUT_USER_ACTION`.

## Out of scope

- Automatic checks and automatic installation.
- Reopening the app after the update: Android does not let an app in the
  background start an activity reliably.
- Update ownership (Android 14+).

## Open questions

- How many confirmations the first and the later updates take on the owner's
  phone.

## References

- adr/0003-signed-releases-from-tags.md
- OpenBuds (https://github.com/MicheledG/OpenBuds), same owner and licence:
  the check and the installer are adapted from it.

## Revision History

| Date | Revision | Author | Change |
|------|----------|--------|--------|
| 2026-12-23 | r1 | Claude (agent) | Initial draft from the owner's request of 2026-12-23. |
| 2026-12-26 | r2 | Claude (agent) | Status Proposed → Accepted on the owner's acceptance, then → Implemented: the code had already shipped to main. |

## Approvals

| Role | Name | Date | Signature |
|------|------|------|-----------|
| Owner | Michele Di Girolamo | 2026-12-26 | Accepted |
