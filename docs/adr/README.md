# Architecture Decision Records

A numbered record of a decision that is **hard to reverse**, and the reason it was made.

## Format

`NNNN-<decision>.md`, four digits, zero-padded, sequential:

```
docs/adr/0001-one-owner-of-playback-state.md
```

The filename is the decision stated as a short declarative sentence, lowercase, hyphenated.

```markdown
# <The decision, stated as a sentence>

<Why it was made — a paragraph or two.>

## Considered options

- **<Option A>.** Rejected because …
- **<Option B>.** Not possible because …

## Consequences

<What this forces on future work.>
```

## When to write one

Only when **reversing the decision would be expensive** — it would ripple across modules,
invalidate work already done, or be quietly undone by someone who did not know.

Everything else is not an ADR:

| Instead of an ADR | Use |
|---|---|
| A fact a later session can check against the code | `docs/memory/facts/*.md` |
| What a session did and why | `docs/memory/log/*.md` |
| A term with a canonical name | `GLOSSARY.md` |
| A design or audit record | `docs/works/<feature>/` |

If you are unsure, it is probably not an ADR. Too few is fine; too many buries the ones that
matter.

## Reading

Read the ADRs covering the area before you work in it. If your output contradicts one,
surface it explicitly rather than silently overriding it:

> _Contradicts ADR-0001 (…), but worth reopening because…_

## Status

**No ADRs yet.** This directory exists so the references to it from `AGENTS.md`,
`docs/README.md`, `docs/AGENTS.md` and `docs/agents/domain.md` resolve. The first real
decision becomes `0001-`.
