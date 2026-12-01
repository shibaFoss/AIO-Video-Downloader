---
name: session-close
description: Persist what this session learned into project memory. Use when the user says the session is done or wrapping up, or at the end of any session that changed project state.
---

# Session close

Write this session's memory to disk. Compaction is lossy — it replaces older conversation
with a summary — so anything that must survive has to be in files, and this is the step
that puts it there.

Full protocol: `docs/memory/README.md`. Placement rules: `docs/AGENTS.md`.

## Steps

### 1. Find what actually changed

```bash
git status --short
git diff --stat
git log --oneline -5
```

Judge from the diff, not from what the session intended to do. Untracked files count.

### 2. Write the log entry

Create `docs/memory/log/YYYY-MM-DD-<slug>.md` (or complete it if it was started during the
session). Append-only, one file per session. Skeleton:

```markdown
# <slug>

## Objective
## What was done
## Decisions            (each with its reason)
## Verified facts       (things discovered that belong in facts/)
## Open items
## Commits
```

If the entry was already being written during the session — the intended behaviour, since
compaction can erase conversation but not files — reconcile it against the final diff.

### 3. Correct the facts

For each change, ask: **does this make something in `docs/memory/facts/` untrue?**

A correction is a **rewrite of the affected statement**, never an edit that leaves a stale
sentence qualified with "currently" or "usually". Every `facts/` file opens with "if this
contradicts the code, the code wins" — this is where that is honoured.

### 4. Refresh `INDEX.md`

- Add the new log entry as the top one-liner.
- Age out entries beyond the last ~10. They stay in `log/`.
- Resolve closed open items; carry forward the rest; add new ones with their evidence.
- **Keep it at or under 100 lines.** If it overflows, age log entries out first.

### 5. Promote anything durable

| This session produced… | Goes to |
|---|---|
| A hard-to-reverse decision | `docs/adr/NNNN-<decision>.md` |
| A term with a canonical name | `GLOSSARY.md` |
| A design or audit record | `docs/works/<feature>/` |
| A layout or theming rule | `docs/works/styleguide.md` |
| A new documentation area | a row in `docs/README.md` |

A rule that only exists in a log entry is invisible to the next session. If it will be
true again, promote it.

### 6. Check for rot

Grep `facts/` for `file:line` references your change invalidated. Line-number references
rot the moment anything above them changes.

### 7. Report

Tell the user which files were touched and why — one line each. Do not paste file contents.

## Completion criterion

Done when `git status --short` shows the memory files you intended, `INDEX.md` is under
100 lines, and no `facts/` statement is known to be false.

**Do not commit unless the user asks.** A remote exists
(`github.com/shibaFoss/AIO-Video-Downloader`), so commits would be pushable — but commits
are made only on request.
