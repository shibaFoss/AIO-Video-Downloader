# AGENTS.md — TubeAIO NextGen (KT)

A ground-up Kotlin/Java rewrite of the TubeAIO Android app. Single Gradle module `:app`,
Kotlin DSL, a git remote (`github.com/shibaFoss/AIO-Video-Downloader`), no CI, no tests.

**State on 2026-12-01: the debug build compiles.** The port from `00_tubeaio_nextgen`
continues, and `./gradlew :app:compileDebugJavaWithJavac --offline` is **BUILD SUCCESSFUL**
— treat it as a regression check, not a progress meter. Details and the two non-fatal
notices: `docs/memory/facts/build.md`.

## Read before touching anything

`docs/memory/INDEX.md` loads automatically alongside this file. From it, open **only** the
`facts/` file the task needs — never all four:

| Task | Read |
|---|---|
| Gradle, SDK, versions, verifying a change | `docs/memory/facts/build.md` |
| Creating or moving source, resources, manifest | `docs/memory/facts/source-tree.md` |
| Writing or reviewing Kotlin, Java, XML, Gradle | `docs/memory/facts/conventions.md` |
| Before anything that looks like a known trap | `docs/memory/facts/traps.md` |

If a fact contradicts the code, **the code wins** — fix the `facts/` file.

## Commands

Always pass `--offline`; it is the verified path.

```bash
./gradlew :app:compileDebugJavaWithJavac --offline    # compile check, ~11s
```

- It is green. Run it after any source or Gradle change; a new failure is a regression.
- There are no unit tests, no `androidTest`, no lint baseline, no `scripts/`, no CI.
- Release (`isMinifyEnabled`) is separately expected to fail: `proguard-rules.pro` is
  referenced but absent. Keep rules go in `app/src/main/keepRules/`.

## Where things go

| This is… | Goes to |
|---|---|
| A fact a later session can check | `docs/memory/facts/*.md` — rewrite |
| What a session did and why | `docs/memory/log/YYYY-MM-DD-<slug>.md` — append |
| A term with a canonical name | `GLOSSARY.md` |
| A decision that is hard to reverse | `docs/adr/NNNN-<decision>.md` |
| A design or audit record | `docs/works/<feature>/` |
| A layout or theming rule | `docs/works/styleguide.md` |
| A spec or ticket in progress | `.scratch/<feature>/` — gitignored, not a record |

Full map: `docs/README.md`. Placement rules: `docs/AGENTS.md`.

## Agent skills

### Issue tracker

Local markdown under `.scratch/<feature>/`. There is a git remote but no `gh`/`glab`/
`jira`/`linear` binary, so GitHub Issues is not reachable from here — the local tracker is
what can be written to. See `docs/agents/issue-tracker.md`.

### Triage labels

The five canonical roles, each string equal to its name: `needs-triage`, `needs-info`,
`ready-for-agent`, `ready-for-human`, `wontfix`. See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: `GLOSSARY.md` at the root, `docs/adr/` for hard-to-reverse decisions, design
records in `docs/works/`. See `docs/agents/domain.md`. The map of every documentation area
is `docs/README.md`.

### Session memory

`docs/memory/` holds ground truth (`facts/`, rewritten when wrong) and the dated work log
(`log/`, append-only). Protocol: `docs/memory/README.md`. Run the **`session-close`** skill
at the end of any session that changed project state.

## Before writing code

`app/AGENTS.md` carries the module's build and code conventions. It loads automatically
when files under `app/` are read.

Three things to know up front:

- **Every file must `import com.tubeaio.R;`** — the namespace is `com.tubeaio`, never the
  sibling's `com.nextgen`. That trap is closed, but a newly ported file will bring it back.
  See `docs/memory/facts/traps.md`.
- **Material Components was deliberately removed** from the version catalog and its usages
  were stripped from the ported files. Do not re-add the dependency to make errors go away —
  the removal was a decision, not an oversight.
- **Indentation is mixed** (33 files tab-led, 21 space-led). Match the file you are in.

## Toolchain

Gradle 9.9.3, AGP 9.5.3, JDK 17, compile/target SDK 37, minSdk 30,
namespace `com.tubeaio`, applicationId `com.tubeaio.premium`.
Kotlin DSL only — there is no Groovy Gradle file.

`local.properties` is gitignored and must exist: `sdk.dir` plus optional `tmdb.api.key` /
`simkl.client.id` (they become `BuildConfig` fields, defaulting to `""`).
