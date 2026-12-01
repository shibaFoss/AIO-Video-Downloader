# Triage Labels

The skills speak in terms of five canonical triage roles. This file maps those roles to the
label strings used in this repo's issue tracker.

| Label in mattpocock/skills | Label in our tracker | Meaning |
| --- | --- | --- |
| `needs-triage` | `needs-triage` | Maintainer needs to evaluate this issue |
| `needs-info` | `needs-info` | Waiting on reporter for more information |
| `ready-for-agent` | `ready-for-agent` | Fully specified, ready for an AFK agent |
| `ready-for-human` | `ready-for-human` | Requires human implementation |
| `wontfix` | `wontfix` | Will not be actioned |

This repo's tracker is local markdown, so a "label" is a `Status:` line near the top of the
issue file rather than a hosted label object. Example:

```markdown
# 01-port-namespace
Status: ready-for-agent
Blocked by:
```

When a skill mentions a role (e.g. "apply the AFK-ready triage label"), use the
corresponding label string from the table above.

Edit the "Label in our tracker" column to match whatever vocabulary you actually use — the
point of the table is that the two vocabularies never drift apart silently.
