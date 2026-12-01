# Issue tracker: Local Markdown

Issues and specs for this repo live as markdown files under `.scratch/`.

This repo has **a git remote** (`github.com/shibaFoss/AIO-Video-Downloader`) but no `gh`,
`glab`, `jira` or `linear` binary installed, so nothing can be pushed to a hosted tracker
from here — the tracker that can actually be written to is the local one. Re-running
`/setup-matt-pocock-skills` is only necessary if you want to switch trackers.

`.scratch/` is gitignored — it is a working area, not a record. Anything that turns out to
be durable gets promoted into `docs/`.

## Conventions

- One feature per directory: `.scratch/<feature-slug>/`
- The spec is `.scratch/<feature-slug>/spec.md`. A spec that is also a durable design
  record lives in `docs/works/`, and the tracker copy points at it.
- Implementation issues are one file per ticket at
  `.scratch/<feature-slug>/issues/<NN>-<slug>.md`, numbered from `01`.
  **Never a single combined tickets file.**
- Triage state is a `Status:` line near the top of each issue file — see
  `triage-labels.md` for the role strings.
- Comments and conversation history append to the bottom under a `## Comments` heading.

## When a skill says "publish to the issue tracker"

Create a new file under `.scratch/<feature-slug>/`, creating the directory if needed.

## When a skill says "fetch the relevant ticket"

Read the file at the referenced path. The user will normally pass the path or the issue
number directly.

## Wayfinding operations

Used by `/wayfinder`. The **map** is one file with one **child** file per ticket.

- **Map**: `.scratch/<effort>/map.md` — the Notes / Decisions-so-far / Fog body.
- **Child ticket**: `.scratch/<effort>/issues/NN-<slug>.md`, numbered from `01`, with the
  question in the body. A `Type:` line records the ticket type
  (`research`/`prototype`/`grilling`/`task`); a `Status:` line records
  `claimed`/`resolved`.
- **Blocking**: a `Blocked by: NN, NN` line near the top. A ticket is unblocked when every
  file it lists is `resolved`.
- **Frontier**: scan `.scratch/<effort>/issues/` for files that are open, unblocked and
  unclaimed; first by number wins.
- **Claim**: set `Status: claimed` and save before any work.
- **Resolve**: append the answer under an `## Answer` heading, set `Status: resolved`, then
  append a context pointer (gist + link) to the map's Decisions-so-far in `map.md`.

## Boundary with `docs/`

`.scratch/` holds work in progress; `docs/` holds records. When a spec or finding survives
the session it came from, move it into `docs/works/` (or `docs/adr/` if it is a decision)
and leave a pointer in the `.scratch/` file rather than a copy. See `docs/AGENTS.md`.
