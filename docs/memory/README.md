# Memory protocol

How AI sessions read and write this project's memory. Read this once, then follow it.

## The three shapes

| Path | Shape | Rule |
|---|---|---|
| `facts/*.md` | Verified ground truth | **Rewritten** when the code contradicts it. Never appended. |
| `log/YYYY-MM-DD-<slug>.md` | Dated work log | **Append-only.** One file per session. |
| `INDEX.md` | Router + current state | **Capped at 100 lines.** Always-on. |

They have different lifecycles, which is why they are separate files. Do not merge them.

## Read path

1. `INDEX.md` loads automatically with `AGENTS.md` (via `opencode.jsonc` → `instructions`).
2. From `INDEX.md`, open only the `facts/` file the task needs. Each is ≤150 lines, so one
   task reads one file — never all four.
3. A `log/` entry is read only when the task touches that entry's area. The last ~10 are
   listed as one-liners in `INDEX.md`; older ones are reached through `git log -- docs/memory/log/`.

## Write path

Memory is written **during** the session, not only at its end. Compaction is lossy — it
replaces older conversation with a summary — so anything that must survive it has to be
on disk first.

- Start the `log/` entry when work begins. Append to it as decisions are made.
- Correct a `facts/` file the moment the code proves it wrong. Do not wait for session close.
- `INDEX.md` and promotion to `docs/works/`, `docs/adr/` or `GLOSSARY.md` happen at close.

## What goes where

| This happens | Goes here |
|---|---|
| A fact about the build, layout or conventions changes | `facts/*.md` — rewrite the affected file |
| A session does work | `log/YYYY-MM-DD-<slug>.md` |
| A decision that is hard to reverse | `docs/adr/NNNN-<decision>.md` |
| A term gets a canonical name | `GLOSSARY.md` |
| A feature gets a design or audit record | `docs/works/<feature>/` |
| A spec or ticket, work in progress | `.scratch/<feature>/` (gitignored) |
| Raw session output with no durable value | `.artifacts/<session-id>/` (gitignored) |

If unsure: it is a **fact** if a later session can check it against the code; it is a
**log entry** if it describes what was done and why; it is an **ADR** if reversing it
would be expensive.

## Session close checklist

Run the `session-close` skill. In order:

1. `git status --short` and `git diff` — find what *actually* changed, not what was intended.
2. Write or complete the `log/` entry for this session.
3. Correct any `facts/` file this session proved wrong. Every correction is a rewrite, not
   an edit-in-place of a stale sentence.
4. Refresh `INDEX.md`: new log entry at the top of the list, aged-out entries removed,
   open items resolved or carried forward. Keep it ≤100 lines.
5. Promote anything durable: a decision → `docs/adr/`, a term → `GLOSSARY.md`, a design
   record → `docs/works/`, a new documentation area → `docs/README.md`.
6. Check `facts/` for `file:line` references this session invalidated.
7. Report to the user which files were touched and why.

## Rules

- **The code wins.** Every `facts/` file says so in its header. When memory and code
  disagree, fix memory.
- **No speculation.** Do not record "probably", "should", or a plan as a fact. Open items
  are recorded as open items, with the evidence that raised them.
- **Reference blocks by `facts/` filename, never by line number.** Line numbers rot the
  moment anything above them changes.
- **Keep `INDEX.md` under 100 lines.** When it overflows, age log entries out of the list.
  They stay in `log/`.
