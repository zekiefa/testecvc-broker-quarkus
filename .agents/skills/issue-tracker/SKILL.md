---
name: issue-tracker
description: Use when deciding whether a piece of work should be tracked, who may close or reopen it, and how a session ends in this repository. Covers the task-tracking policy (what counts as done, git/sync authority) for the broker repo. For the commands themselves, use the beads-task-system skill. Do NOT use for creating skills, reviewing application code, or explaining a TrustScore.
---

## Purpose

Issue Tracker — this repository's policy

This skill covers **when** and **with what authority** to use the task tracker. The **commands**
(`bd ready`, `bd create`, `bd claim`, `bd close`) live in the **`beads-task-system`** skill —
consult it to execute.

This repository uses **Beads** (`bd`) as the durable source of truth for work. Local lists,
scratch files and personal memories are useful during a session but **do not** replace the tracker.

## When to use

Record it in the tracker when:

- the delivery spans more than one session or more than one agent;
- there is a dependency/order between items (B only starts when A closes);
- the work must survive a handoff;
- it is a bug or gap found while doing something else (e.g. a broker consumer that breaks on a
  contract change).

**Do not** record: a one-line fix you are already making, formatting changes, or anything
completed within the current task itself.

## Instructions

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

## Overview

| Action | Default |
|---|---|
| Commit, push, merge | **only with an explicit request** from the user in the session |
| Tracker sync (`bd dolt push/pull`) | **only with an explicit request** |
| Close/open a task | allowed during the work, following the rules above |
| Create a task for future work | allowed, and recommended at session end |

An explicit instruction from the user in the conversation always overrides this table — including
forbidding what appears here as allowed.

## Instructions — session close

1. **Record what is left** as a task (no markdown TODO or memory file).
2. **Run the quality gates** if code changed: `mvn verify` (coverage) and, if you touched pricing
   or inventory, mutation testing (`-Pmutation`). Never call it ready with a red test.
3. **Update the states**: close what actually finished, keep in-flight work open.
4. **Report** changed files, validation performed, task state and the suggested next command —
   without running git/sync on your own.

## Common use cases

- Command syntax, `bd prime`, status/dependency workflows → **`beads-task-system`**.
- How to build, test and the code conventions → **`AGENTS.md`**.

## Examples

| Situation | Action |
|---|---|
| Bug found during another task (e.g. an integration failure) | create a task with the acceptance criterion, link the ADR/PRD, keep the current task open |
| A one-line fix you are already making | do not create a task |
| Delivery spans two sessions | create the task, add the blocker if there is an external dependency |
| User asks to commit/push | only then run git; otherwise report the proposed command |
| External dependency stalled for two sessions | mark blocked with the concrete condition |

## Troubleshooting

- **`bd` not found** → this repo uses Beads; check `bd where` and `bd prime` (see `beads-task-system`).
- **`bd prime` prints nothing** → the Beads workspace is not active in this directory; run `bd where`.
- **Task already claimed by "user"** → the claim was made by the human; coordinate before proceeding.
- **A task stays open with all work done** → check the pipeline; close requires merged + green.

## Best practices

- One task, one owner; claim before starting.
- Description is a contract: acceptance criterion and decision context.
- Comment instead of rewriting history.
- Never close with a red check.
- Git/sync only with an explicit request.

## Resources

- `agents.md` — open format for AGENTS.md.
- `.agents/skills/beads-task-system/SKILL.md` — the `bd` commands.
- `AGENTS.md` — build, tests and code conventions.

## Quick start

1. Read `## Overview` (who runs git/sync) and `## When to use` (what becomes a task).
2. Check `bd ready` for claimable work (commands: `beads-task-system`).
3. Before closing: pipeline green and merged; otherwise keep it open.
4. At session end, record what is left and report changed files + validation.
