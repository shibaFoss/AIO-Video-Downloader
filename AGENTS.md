# AGENTS.md — TubeAIO NextGen (KT)

A ground-up Kotlin/Java rewrite of the TubeAIO Android app. Single Gradle module `:app`,
Kotlin DSL, no CI, no remote, no tests.

**State on 2026-12-01: the build does not compile.** A port from
`00_tubeaio_nextgen` is in progress. Do not read that as a broken toolchain — see
`docs/memory/facts/build.md` for the error categories.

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
./gradlew :app:compileDebugJavaWithJavac --offline    # compile check, ~6s
```

- It **currently fails** while the port is unfinished. Judge progress by which *error
  categories* remain, not by the error count — the count grows as files land.
- There are no unit tests, no `androidTest`, no lint baseline, and no `scripts/`.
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

Local markdown under `.scratch/<feature>/`. No git remote and no `gh`/`glab`/`jira`/`linear`
binary, so GitHub Issues is not usable. See `docs/agents/issue-tracker.md`.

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

Two things to know up front:

- **Ported files import `com.nextgen.R`; this repo's namespace is `com.tubeaio`.** 15 files
  are wrong. Fix the import as files arrive. See `docs/memory/facts/traps.md`.
- **Material Components was deliberately removed** from the version catalog, but four
  ported files still import it. Do not re-add the dependency to make errors go away without
  confirming that is wanted — the removal was a decision, not an oversight.

## Toolchain

Gradle 9.6.0, AGP 9.5.3, JDK 17, compile/target SDK 37, minSdk 30,
namespace `com.tubeaio`, applicationId `com.tubeaio.premium`.
Kotlin DSL only — there is no Groovy Gradle file.

`local.properties` is gitignored and must exist: `sdk.dir` plus optional `tmdb.api.key` /
`simkl.client.id` (they become `BuildConfig` fields, defaulting to `""`).
