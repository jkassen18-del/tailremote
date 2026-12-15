# TailRemote agent instructions

These rules apply to every coding agent and subagent working in this repository.

## Before changing code
- Read this file, `PROJECT.md`, `SKILLS.md`, and `CLAUDE.md`.
- Inspect the current branch, working tree, recent commits, and relevant GitHub issues/PRs.
- Use the TailRemote project in Notion for architecture and decisions, Linear for ownership/progress, and GitHub for implementation and evidence.
- Identify the implementing role and a different independent reviewer. Never self-approve.
- Record the plan in the relevant Linear issue before implementation.

## Engineering rules
- Preserve the existing Kotlin, Jetpack Compose, ADB-over-TCP and Windows PC hub architecture unless an approved decision says otherwise.
- Keep changes scoped and incremental. Do not remove existing device, app, install, shell, screenshot or PC functionality.
- Keep UI state lifecycle-aware. Do not block the main thread with network, ADB, file or media work.
- Avoid unbounded queues, repeated connection creation, unnecessary polling and expensive recomposition.
- Measure latency before and after performance changes; do not claim improvements without evidence.
- Casting and ADB remote control are separate capabilities. State receiver/protocol compatibility honestly.
- Never cache volatile TV state as a substitute for a live device response.

## Security
- Never print, copy into logs, commit, or disclose signing keys, passwords, access tokens or PC hub tokens.
- Do not rotate or replace the Android signing key without a documented migration plan that preserves installed-app upgrade continuity.
- Validate URLs and shell arguments. Do not introduce command injection.
- Review Android permissions and cleartext/network behaviour whenever integrations change.

## Git and delivery
- Work on a feature branch and open a PR; never push directly to `main`.
- Use only the authenticated, verified GitHub identity. Do not impersonate a person or agent.
- CI must run on pull requests. Record exact build/test results; never fabricate evidence.
- Move completed Linear work to In Review, not Done.
- A different reviewer must post exactly `AGENT SIGN-OFF: APPROVED` or `AGENT SIGN-OFF: CHANGES REQUESTED`. Without independent review, leave the work awaiting review.
- Record meaningful decisions and handovers in Notion.
