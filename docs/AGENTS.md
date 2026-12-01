# Writing docs here

Loaded when anything under `docs/` is read or written. This is the **placement** side;
[`docs/README.md`](README.md) is the **map** side.

## The three shapes of memory

| Directory | Shape | Rule |
|---|---|---|
| `docs/memory/facts/` | Verified ground truth | **Rewrite** the file when the code contradicts it. Never append, never patch a stale sentence in place. |
| `docs/memory/log/` | Dated work log | **Append-only.** One file per session, `YYYY-MM-DD-<slug>.md`. |
| `docs/adr/`, `GLOSSARY.md`, `docs/works/` | Decisions, language, work records | Create on demand; never fold these into `memory/`. |

Different lifecycles is why they are separate files. Do not merge them.

## Placement

| This is… | Goes to |
|---|---|
| A fact a later session can check against the code | `docs/memory/facts/<area>.md` — rewrite |
| What a session did and why | `docs/memory/log/YYYY-MM-DD-<slug>.md` — append |
| A term with a canonical name | `GLOSSARY.md` |
| A decision that is hard to reverse | `docs/adr/NNNN-<decision>.md` |
| A design or audit record | `docs/works/<feature>/` |
| A layout or theming rule | `docs/works/styleguide.md` |
| A spec or ticket, work in progress | `.scratch/<feature>/` — **gitignored, not a record** |
| Raw session output, no durable value | `.artifacts/<session-id>/` — **gitignored** |

## Rules for writing

- **The code wins.** Every `facts/` file opens with that sentence. When memory and code
  disagree, fix memory — do not qualify the fact with "usually" or "currently".
- **No speculation.** A plan, a hope or a "probably" is not a fact. Unresolved observations
  go in the **Open items** list of `docs/memory/INDEX.md`, with the evidence that raised them.
- **Never reference a block by line number.** Refer to `facts/` by filename. Line numbers
  rot the moment anything above them changes.
- **Record counts as of a date, or not at all.** "51 files" is wrong tomorrow; "51 files as
  of 2026-12-01" is a fact.
- **Category over count when describing breakage.** The build's error count grows while the
  port runs; the *categories* of error are stable and are what `facts/build.md` records.
- **Keep `docs/memory/INDEX.md` at or under 100 lines.** Age log entries out of its list
  when it overflows; they stay in `log/`.
- **Do not duplicate.** A rule stated in `AGENTS.md` and again here will drift. `AGENTS.md`
  holds the pointer, this file holds the rule.

## When you add a new area

Add a row to the relevant table in [`docs/README.md`](README.md) in the same change. A doc
area with no row in the map is invisible to the next session.
