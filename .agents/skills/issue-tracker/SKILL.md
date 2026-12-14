---
name: issue-tracker
description: Use when deciding whether a piece of work should be tracked, who may close or reopen it, and how a session ends in this repository. Covers the task-tracking policy (what counts as done, git/sync authority) for the broker repo. For the commands themselves, use the beads-task-system skill. Do NOT use for creating skills, reviewing application code, or explaining a TrustScore.
---

# Issue Tracker — this repository's policy

This skill covers **when** and **with what authority** to use the task tracker. The **commands**
(`bd ready`, `bd create`, `bd claim`, `bd close`) live in the **`beads-task-system`** skill —
consult it to execute.

This repository uses **Beads** (`bd`) as the durable source of truth for work. Local lists,
scratch files and personal memories are useful during a session but **do not** replace the tracker.

## When to record a task

Record it in the tracker when:

- the delivery spans more than one session or more than one agent;
- there is a dependency/order between items (B only starts when A closes);
- the work must survive a handoff;
- it is a bug or gap found while doing something else (e.g. a broker consumer that breaks on a
  contract change).

**Do not** record: a one-line fix you are already making, formatting changes, or anything
completed within the current task itself.

## State rules

- **One task, one owner.** Claim before starting; release it if you walk away.
- **Closing requires real completion**, not "I wrote the code": the delivery must be validated and
  merged (green pipeline). While any check is pending or red, the task stays open.
- **Blocked is not difficulty.** Mark it blocked only when an external condition prevents progress
  (missing credential, stalled external dependency) and it has already repeated across sessions.
- **The description is a contract.** Short, imperative title; description with the acceptance
  criterion and the decision context (link to the ADR/PRD when one exists). Whoever picks the task
  up later must not have to ask what it meant.
- **Comment instead of rewriting.** When you discover something mid-work, add a comment (e.g. a
  reference to the contract or the PR); do not rewrite the history.

## Repo-specific care: contract and inventory

Two classes of change require their own task even when they look small:

- **Public contract** (v1 catalog, v2 allocation): changing a field, status or semantic **breaks
  consumers**. Record it, describe the impact on the reservations service, and update the YAML in
  `openapi/`.
- **Inventory/allocation** (hold, confirm, expiry): a behavior change here can cause silent
  overbooking. Record it together with the test scenario that reproduces it.

## Git and sync authority

| Action | Default |
|---|---|
| Commit, push, merge | **only with an explicit request** from the user in the session |
| Tracker sync (`bd dolt push/pull`) | **only with an explicit request** |
| Close/open a task | allowed during the work, following the rules above |
| Create a task for future work | allowed, and recommended at session end |

An explicit instruction from the user in the conversation always overrides this table — including
forbidding what appears here as allowed.

## Session close

1. **Record what is left** as a task (no markdown TODO or memory file).
2. **Run the quality gates** if code changed: `mvn verify` (coverage) and, if you touched pricing
   or inventory, mutation testing (`-Pmutation`). Never call it ready with a red test.
3. **Update the states**: close what actually finished, keep in-flight work open.
4. **Report** changed files, validation performed, task state and the suggested next command —
   without running git/sync on your own.

## Out of scope for this skill

- Command syntax, `bd prime`, status/dependency workflows → **`beads-task-system`**.
- How to build, test and the code conventions → **`AGENTS.md`**.
