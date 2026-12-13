# OSTIE — instructions for Claude

Read `docs/STATUS.md` first: current state, what is next, open questions. Then read only the files the task needs. Do not re-read the whole repo at the start of a session.

## Where things are written

- Project rules: `CONTRIBUTING.md`. Decisions: `docs/DECISIONS.md` (a decision is only changed by a new entry). Requirements: `docs/specification.md`.
- One-page brief: `docs/BRIEF.md`. Plans: `docs/PLAN-phase1.md` (done), `docs/PLAN-phase2.md` (current). Parked ideas: `docs/BACKLOG.md`, never in code.
- Interface: `docs/DESIGN.md` (rules, values, parts; read it before any task that changes a screen, on either phone). Findings of 13/12/2026: `docs/DESIGN-AUDIT-2026-12.md`.
- Maps are built in `head0/OSTIE-Maps`.
- The repository is `head0/OSTIE2` since 11/12/2026 (D-81). `head0/OSTIE` is the frozen first version: nothing is pushed or merged there. Pull request numbers up to #112 in the docs are those of `head0/OSTIE`.

## Budget (D-41)

On 08/12/2026 five parallel agents on the largest model used up Hugo's plan limit in about 25 minutes. Spend tokens as if they were his.

- One workstream at a time, in the order of the plan. No parallel agents.
- One task per session: finish it, update `docs/STATUS.md`, stop. Do not start the next task.
- Sub-agents only for read-only exploration, always with an explicitly smaller model than the session's: `haiku` to find things, `sonnet` otherwise.
- No implementer or reviewer agent per task. Implement in the session, test first, review your own diff. Hugo asks for an independent review when he wants one.
- Ask all your questions once, before starting a task. Mid-task, ask only when blocked.
- Keep answers short. Do not recap what the diff already shows.
- If the session runs on the largest model at a high effort level and the task is routine implementation, say so once at the start, so that Hugo can switch.

## Sessions and branches

Each Claude Code session works on its own branch and does not see the other sessions. Hugo's folder can be open in several sessions at once: do not switch branch in it. Work in your own worktree (`git worktree add ../OSTIE-<task> -b claude/<task> origin/main`), remove it when the pull request is merged, and check `git branch --show-current` before every commit (on 08/12/2026 a commit landed on another session's pull request). `main` and `docs/STATUS.md` on `main` are the only shared state.

- **At the start**, list the open pull requests (`gh api repos/head0/OSTIE2/pulls`). If one touches the files of your task, tell Hugo before writing anything: another session may be on it.
- **A `claude/*` branch is not open work by itself.** Pull requests are squash-merged, so a merged branch still shows commits "ahead" of `main`. Before calling a branch unfinished, compare its files with `main` (`git diff main <branch> -- <its files>`); if they match, it is done.
- **The `docs/STATUS.md` update goes in the pull request of the task**, not on a separate branch. A STATUS change that never reaches `main` is invisible to the next session.
- **After merging, delete the branch** (`gh api -X DELETE repos/head0/OSTIE2/git/refs/heads/<branch>`), so that the branch list shows only what is really open.

## Scope

- Every task ends in something Hugo can verify: a passing test, a map package that opens in a viewer, a conversion matching reference values.
- Team mode, push-to-talk and mesh: shelved by D-67. Their specs, formats and test vectors stay as they are; no code is written for them (`docs/BRIEF.md`).
- Decisions that are expensive to reverse wait for Hugo's OK before any code depends on them.

## Working with Hugo

- Talk to Hugo in casual French (tutoiement). The repo itself is English only (D-11).
- Hugo does not read Kotlin. He judges by the APK built by CI and by plain explanations.
- The app is used in landscape most of the time: design and test landscape first.

## Build and test

```bash
./gradlew ktlintCheck                      # formatting
./gradlew :core:build :transport:build     # core tests, without Android
./gradlew :app:assembleDebug               # test APK (CI builds it on every pull request)
```
