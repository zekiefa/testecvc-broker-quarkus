---
name: beads-task-system
description: Use when working in a repository that uses bd or Beads for durable project task tracking, issue dependencies, blocker management, multi-session handoff, or shared work memory. Trigger when the user asks to find ready work, claim or close tasks, create follow-up work, inspect blockers, recover project context, or choose between local planning and persistent project tracking. Do NOT use for creating skills, reviewing application code, or explaining a TrustScore.
---
## Purpose

Use Beads as the shared project task system. Local plans, scratch files and personal memories
are useful during a session, but they are not the durable source of truth for project work.

## Overview

Beads stores issues in a local Dolt database and syncs through `bd dolt push/pull`, separate
from the code refs. `.beads/issues.jsonl` is a passive export, not the wire protocol.

## When to use

Use when working in a repository that uses `bd` or Beads: finding ready work, creating or
closing tasks, managing dependencies/blockers, multi-session handoff, or shared work memory.

## Quick Start

```bash
bd prime
bd ready
bd show <id>
bd update <id> --claim
bd close <id>
```

## Instructions

Run:

```bash
bd prime
```

If that prints nothing, check whether the repository has an active Beads workspace:

```bash
bd where
```


Use the `bd` CLI when shell access is available. It is the most compact and direct Beads interface.


1. Find work:

```bash
bd ready
bd list --status=open
bd list --status=in_progress
```

2. Inspect before editing:

```bash
bd show <id>
```

3. Claim work atomically:

```bash
bd update <id> --claim
```

4. Create durable follow-up work when implementation reveals new tasks:

```bash
bd create "Short title" --description="Why this exists and what needs to be done" --type=task --priority=2
```

5. Close completed work:

```bash
bd close <id> --reason="Completed"
```


Use Beads for:

- shared project tasks
- blockers and dependencies
- discovered follow-up work
- work that must survive thread reset, compaction, or handoff
- status that another person or agent should be able to resume

Use agent-local planning tools only for the current turn's execution checklist. Do not treat them as shared project state.


- Do not create markdown TODO files as the source of truth when Beads is available.
- Do not use `bd edit`; it opens an interactive editor. Use `bd update` flags instead.
- Prefer `--json` when parsing `bd` output programmatically.
- If hooks are installed, `bd prime` may already be injected. Run it manually when context is missing.
- Do not auto-close or mutate tasks unless the work is actually complete.

## Examples

| Situation | Action |
|---|---|
| Find work | `bd ready` then `bd show <id>` then `bd update <id> --claim` |
| Record follow-up | `bd create "Title" -p <0-4>` |
| Finish | `bd close <id> "reason"` |
| Hand off | `bd prime` at session start; report state at close |

## Troubleshooting

- **`bd prime` prints nothing** → check the workspace with `bd where`.
- **Issue already claimed** → coordinate with the holder; do not forcibly claim.
- **Sync fails** → `bd dolt push/pull` needs the git remote; report the exact error.

## Common use cases

- Claiming ready work, closing finished tasks, creating follow-up tasks.
- Managing blockers and dependencies across sessions.
- Recovering project context with `bd prime`.

## Best practices

- Use `bd` for all task tracking — no markdown TODO lists.
- Keep persistent memory in Beads (`bd remember`).
- Do not treat JSONL as the source of truth; do not `bd import` during normal operation.

## Resources

- `.agents/skills/issue-tracker/SKILL.md` — policy (when to track, authority).
- `AGENTS.md` — project build/test conventions.
- `bd prime` — full workflow context.
