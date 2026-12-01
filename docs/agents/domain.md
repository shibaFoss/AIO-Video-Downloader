# Domain Docs

How the engineering skills should consume this repo's domain documentation.

## Before exploring, read these

- **`GLOSSARY.md`** at the repo root — the canonical term for each concept.
- **`docs/adr/`** — read the ADRs that touch the area you are about to work in.
- **`docs/memory/INDEX.md`** — current state and open items; it routes to the four
  `facts/` files.

If any of these don't exist, **proceed silently**. Don't flag their absence and don't
suggest creating them upfront — they get created lazily when a term or a decision actually
resolves.

## This repo also keeps records in `docs/works/`

`docs/works/` is not the glossary and not the ADRs; the three sit side by side on purpose.

| Path | What it is | When to read it |
|---|---|---|
| `docs/memory/facts/*.md` | Verified ground truth: build, source tree, conventions, traps | Always first, via `INDEX.md` |
| `docs/memory/log/*.md` | What a session did and why | When the task touches that entry's area |
| `docs/works/styleguide.md` | XML layout & theming rules | When writing or reviewing a layout XML |
| `docs/works/<feature>/` | Design and audit records | When working in that feature |
| `GLOSSARY.md` | The domain vocabulary | Always, when naming a domain concept |
| `docs/adr/` | Hard-to-reverse decisions | When the decision you are about to make is one the ADRs cover |

**The record of the work** is `docs/works/` and `docs/memory/log/`.
**The record of the language** is `GLOSSARY.md`.
**The record of the decisions** is `docs/adr/`.
**The record of what is true** is `docs/memory/facts/`.

## Use the glossary's vocabulary

When your output names a domain concept — in a ticket title, a refactor proposal, a
hypothesis, a test name — use the term as defined in `GLOSSARY.md`. Don't drift to synonyms
the glossary explicitly avoids in its `_Avoid_` lines.

If the concept you need isn't there yet, that's a signal: either you're inventing language
the project doesn't use (reconsider), or there's a real gap (note it for a later
`/domain-modeling` pass).

## Flag ADR conflicts

If your output contradicts an existing ADR, surface it explicitly rather than silently
overriding it:

> _Contradicts ADR-0001 (…), but worth reopening because…_
