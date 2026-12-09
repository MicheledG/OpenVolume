---
adr: 0003
title: Signed releases from tags, without paid accounts
status: Implemented
date: 2026-12-08
owner: Michele Di Girolamo
supersedes:
superseded-by:
depends-on: [0001]
tags: [android, release]
---

# ADR 0003 — Signed releases from tags, without paid accounts

## Context

OpenVolume is installed by sideloading, like OpenBuds. Every update must
install over the previous one, which Android only allows when both are
signed with the same key; a debug key differs per machine and expires. The
key must never enter the public repository.

## Capability statement

Pushing a tag `android-vX.Y.Z` builds the app in CI, signs it with a
long-lived release key restored from repository secrets, checks the
signature, and publishes the APK with its SHA-256 checksum as a GitHub
Release named "OpenVolume for Android X.Y.Z".

## User stories / scenarios

- As the owner, I tag a commit and get an installable, signed APK without
  touching my laptop's keystore.
- As a user, I install each new release over the previous one.

## Acceptance criteria

1. A tag `android-vX.Y.Z` runs the release workflow; other tags do not.
2. The version name is `X.Y.Z` and the version code `X*10000 + Y*100 + Z`.
3. The workflow fails when the signing secrets are missing or the APK is not
   signed by the certificate `CN=OpenVolume`.
4. The release carries `OpenVolume-X.Y.Z.apk` and its `.sha256`.
5. No key, password or token is committed; the APK is scanned for
   secret-looking strings before publishing.

## Out of scope

- Google Play distribution and developer verification registration.
- Self-updating from inside the app.

## Open questions

- None.

## References

- adr/0001-record-architecture-decisions.md
- MicheledG/OpenBuds `docs/install.md` (same release setup).

## Revision History

| Date | Revision | Author | Change |
|------|----------|--------|--------|
| 2026-12-08 | r1 | Claude (agent) | Initial draft, mirrors OpenBuds. |
| 2026-12-08 | r2 | Claude (agent) | Status Proposed → Accepted on the owner's acceptance. |
| 2026-12-09 | r3 | Claude (agent) | Status Accepted → Implemented: first signed release android-v0.1.0 published. |

## Approvals

| Role | Name | Date | Signature |
|------|------|------|-----------|
| Owner | Michele Di Girolamo | 2026-12-08 | Accepted |
