# AGENTS.md

This file provides guidance to coding agents working in this repository.

## What this repository is

OpenVolume is an open-source volume control for Android that lives in
Quick Settings. Tapping its tile closes the shade and opens a slider panel, in
the style of the Pixel flashlight-strength dialog: media volume by default,
chips for ring, notification and alarm, and a button that opens the
system's audio output switcher. It is made for a Pixel on Android 16 and
later, where the hardware volume keys are inconvenient. The repository is
**public**: the ADR catalogue records the decisions, the plan queue holds
the work, and `docs/HANDOFF.md` is a self-contained briefing for picking
the project up in a new session.

## Picking up this repo

Read these, in order, before any tool calls:

1. `AGENTS.md` (this file) — the hard rules. Read in full.
2. `.docflow/CONVENTIONS.md` — authoring rules, ADR status semantics, the
   public-repository rule, the git contract.
3. `.docflow/plan/README.md` — how the work queue is used.
4. The newest `.docflow/plan/done/` entries and
   `git log --first-parent --oneline -n 20` — the shipped-work record.
5. `.docflow/INDEX.md` — the ADR catalogue.
6. **What is in flight** — no file records it, so derive it:
   `git worktree list`, `git fetch`, and open pull requests
   (`gh pr list --state open`).
7. The queue item you are about to work, `.docflow/plan/todo/NNNN-<slug>.md`,
   and the ADR(s) it names — both in full.

## Repository structure

- `app/` — the Android app (Kotlin, Jetpack Compose, Material 3
  Expressive). Build with `./gradlew :app:assembleDebug` (JDK 21).
- `docs/install.md` — installing, permissions, release keys.
- `.docflow/adr/NNNN-<kebab-slug>.md` — one ADR per decision, contiguous
  numbering, no gaps; `.docflow/adr/0000-template.md` is the template.
- `.docflow/INDEX.md` — table regenerated from every ADR's metadata block.
- `.docflow/CONVENTIONS.md` — authoring rules (read before editing anything).
- `.docflow/plan/todo/NNNN-<slug>.md` — pending work, lower numbers run first.
- `.docflow/plan/done/<YYYY-MM-DD>-<slug>.md` — shipped work, chronological.

## Hard rules for this public repository

- **Never commit personal or device data.** No serial numbers, Bluetooth
  addresses, custom device names, account ids, signing keys or tokens — in
  code, fixtures, docs, screenshots or commit messages. Before every
  commit, read the staged diff (`git diff --cached`) with this rule in
  mind. See `.docflow/CONVENTIONS.md` §Public Repository Rule.
- **GPL-3.0-or-later.** Code taken from another project keeps its
  copyright notice in `NOTICE`, and its licence must be GPL-compatible.
- **Public APIs only.** No hidden or SystemUI-private intents and no
  reflection into system classes: the output switcher is opened through
  `MediaRouter2` (via androidx `SystemOutputSwitcherDialogController`).
- **No background work.** No services that outlive the Quick Settings
  panel or the dialog, no polling, no wakelocks, no alarms. One exception,
  accepted by the owner: for at most ten seconds after a tap the tile service
  stays started and repeats a tile update (ADR 0014, criterion 10).

## Hard rules when editing ADRs

These come from `.docflow/CONVENTIONS.md` and override default behaviour:

- **One decision per ADR.** Splits become new ADRs that supersede;
  never expand scope inside an existing one.
- **Status lifecycle:** `Proposed → Accepted → Implemented → (Superseded | Deprecated)`.
- **Section order:** metadata → Context → Capability statement → User
  stories / scenarios → Acceptance criteria → Out of scope → Open
  questions → References → Revision History → Approvals.
- **Acceptance criteria are testable and numbered.**
- **ADRs are internal artefacts — never user-visible.** ADR numbers,
  ADR titles, and the existence of the ADR catalogue must NEVER appear
  in any string the product emits to users: UI copy, error messages,
  log lines, public documentation, release notes or store listings.
  References ARE allowed in: code comments (`// see adr/0042-foo.md`),
  commit messages, PR descriptions, `AGENTS.md`, `.docflow/CONVENTIONS.md`,
  `.docflow/INDEX.md`, `docs/HANDOFF.md`, and the `plan/` queue.

## Implementation work

- Start from the ADRs. Identify which ADRs a code change implements or
  affects before changing behaviour.
- If implementation reveals a capability gap or changed decision, update
  the relevant ADR rather than silently diverging.
- Add or update tests for implemented behaviour. Map tests back to ADR
  acceptance criteria where practical.

## Audit trail and revision discipline

- Substantive ADR changes append a row to the Revision History table.
  Editorial changes are excluded but flagged `editorial` in the commit
  message.
- Approvals table populates when an ADR is Accepted.
- Regenerate `.docflow/INDEX.md` from ADR metadata after any ADR status
  change or new ADR.

## Plan folder

- A pending item gets a `.docflow/plan/todo/NNNN-<slug>.md` file BEFORE
  work starts, naming the owning ADR(s), scope, and exit criteria.
- The completion event is: PR merged to `main` with CI green. The last
  commit on the PR branch moves the file to
  `.docflow/plan/done/<YYYY-MM-DD>-<slug>.md` with a footer naming the
  pull request.
- The owning ADR(s) advance `Accepted → Implemented` on the same
  commit; an ADR still `Proposed` waits for the owner's acceptance and
  the footer says so. Regenerate `.docflow/INDEX.md`.
- Field checks that only the owner can do on a real phone are their own
  queue items; never mark them done without the owner's report.

## Git contract

- Commit messages follow **Conventional Commits**.
- Mandatory `Rationale:` footer on any commit touching an ADR.
- Signed commits: no. ADR-revision tags: no.
- Co-Authored-By trailer on agent commits: yes.
- **Integration:** a pull request per change, merged onto `main` by
  **rebase or fast-forward only** — no merge commits. The verify gate is
  the `CI` workflow on the pull request. Agents may merge their own pull
  request once CI is green and review comments are addressed; PRs are
  assigned to the owner. Push over SSH.
- **Before merging, check for number collisions.** Rebase onto the
  current `main`; renumber a clashing ADR or plan item locally first.

## Reporting

End final results and persisted reports with **Status at a glance**:
**This run**, **Overall**, **Yet to do**, per `.docflow/CONVENTIONS.md`
§Reporting.
