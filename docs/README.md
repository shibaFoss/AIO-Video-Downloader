# Docs — the map

Every documentation area in this repo, what it is, and when to read it.
Agents start at `AGENTS.md` (repo root); this file explains what lies behind it.

## Root files

| File | What it is | When to read it |
|---|---|---|
| `AGENTS.md` | The agent entry point: build commands, pointers, conventions | First, always |
| `docs/memory/INDEX.md` | Current session state + the index of everything below | Loaded automatically with `AGENTS.md` |
| `GLOSSARY.md` | The domain vocabulary — one canonical term per concept | When naming a domain concept |
| `opencode.jsonc` | OpenCode config: `instructions`, permissions, references | When changing how sessions load context |

## `docs/memory/` — what happened and what is true

Protocol: [`memory/README.md`](memory/README.md).

| Path | What it is | When to read it |
|---|---|---|
| `memory/INDEX.md` | Router: facts table, last ~10 log entries, open items | Start of every session |
| `memory/facts/build.md` | Toolchain, commands, current build state | Touching Gradle, SDK, versions, verifying |
| `memory/facts/source-tree.md` | Layout, packages, resources, manifest | Creating or moving source or resources |
| `memory/facts/conventions.md` | Coding rules observed in this repo | Writing or reviewing Kotlin/Java/XML/Gradle |
| `memory/facts/traps.md` | Hard-won lessons, most costly first | Before anything that looks like a known trap |
| `memory/log/YYYY-MM-DD-<slug>.md` | Append-only work log, one file per session | When the task touches that entry's area |

`facts/` is **rewritten** when the code contradicts it. `log/` is **append-only**. Never
merge them.

## `docs/adr/` — decisions

`NNNN-<decision>.md`: a decision that is hard to reverse, plus the reason it was made.
Read the ADRs covering the area you are about to work in. If your output contradicts one,
surface it explicitly rather than silently overriding it.

## `docs/agents/` — how the skills read this repo

| File | What it is |
|---|---|
| `agents/issue-tracker.md` | The `.scratch/` local-markdown conventions |
| `agents/triage-labels.md` | The five canonical triage role strings |
| `agents/domain.md` | When to read the glossary, ADRs and works records |

These exist so the engineering skills speak this repo's language.

## `docs/works/` — the record of the work

Design and audit records, one directory per feature once a feature has several.
`docs/works/styleguide.md` is the XML layout & theming rules.

This is the *record of the work*. `GLOSSARY.md` is the record of the *language*;
`docs/adr/` is the record of the *decisions*.

## Working areas (gitignored — not records)

| Path | What it is |
|---|---|
| `.scratch/<feature>/` | Local markdown issue tracker: `spec.md`, `map.md`, `issues/NN-<slug>.md` |
| `.artifacts/<session-id>/` | Raw per-session output; anything durable gets promoted into `docs/` |

Both are already in `.gitignore`. Everything under `docs/` is tracked.

## Where a new document goes

| This is… | Goes to |
|---|---|
| A term with a canonical name | `GLOSSARY.md` |
| A decision that is hard to reverse | `docs/adr/NNNN-<decision>.md` |
| A design or audit record | `docs/works/<feature>/` |
| A layout or theming rule | `docs/works/styleguide.md` |
| A fact about the project that a later session can check | `docs/memory/facts/*.md` |
| What a session did and why | `docs/memory/log/YYYY-MM-DD-<slug>.md` |
| A spec or ticket, work in progress | `.scratch/<feature>/` (gitignored) |
| Raw session output with no durable value | `.artifacts/<session-id>/` (gitignored) |

If unsure: **fact** if a later session can verify it against the code; **log entry** if it
describes what was done and why; **ADR** if reversing it would be expensive.
