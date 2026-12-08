---
adr: 0001
title: Record architecture decisions as ADRs
status: Implemented
date: 2026-12-08
owner: Michele Di Girolamo
supersedes:
superseded-by:
depends-on: []
tags: [process, conventions]
---

# ADR 0001 — Record architecture decisions as ADRs

## Context

OpenVolume needs its significant decisions to be discoverable, traceable
and durable — not held in chat logs, pull-request threads or one person's
memory. The lightweight Architecture Decision Record practice records each
decision as one small, numbered file stored beside the code. The sibling
project OpenBuds uses the same layout, so the two repositories read alike.

## Capability statement

This repository is documentation-led and ADR-driven: every significant
decision is recorded as a numbered ADR under `.docflow/adr/`; the catalogue
is the source of truth the running system is expected to match; and a
status lifecycle drives a `plan/` work queue. The authoring rules live in
`CONVENTIONS.md`. This ADR records the decision to adopt the practice, not
the rules themselves.

## User stories / scenarios

- As a contributor, I find the reasons behind this app in the catalogue,
  not by asking someone.
- As a maintainer, each decision, the work that implements it and the
  commit that ships it are linked through one stable identifier.

## Acceptance criteria

1. Significant decisions are recorded as numbered ADRs under `.docflow/adr/`,
   following `CONVENTIONS.md`.
2. The catalogue is the source of truth; code is expected to match the
   decisions it records.
3. ADR authoring, the status lifecycle and the `plan/` queue follow
   `CONVENTIONS.md`.

## Out of scope

- The detailed authoring rules — these live in `CONVENTIONS.md`.

## Open questions

- None.

## References

- Michael Nygard, "Documenting Architecture Decisions" (2011).
- `.docflow/CONVENTIONS.md`

## Revision History

| Date | Revision | Author | Change |
|------|----------|--------|--------|
| 2026-12-08 | r1 | Claude (agent) | Initial draft, adopted at bootstrap. |

## Approvals

| Role | Name | Date | Signature |
|------|------|------|-----------|
| Owner | Michele Di Girolamo | 2026-12-08 | Approved the project and its OpenBuds-style setup |
