# Memory index

Loaded with `AGENTS.md` on every session. Protocol: `docs/memory/README.md`.

**Before touching the project, read the `facts/` file your task needs — not all four.**
**If a fact here contradicts the code, the code wins — fix the `facts/` file.**

## Facts

| File | Holds | Read when |
|---|---|---|
| `facts/build.md` | Toolchain, build commands, what fails | Touching Gradle, SDK, versions, or verifying a change |
| `facts/source-tree.md` | Layout, packages, resources, entry points | Creating or moving source, resources, or manifests |
| `facts/conventions.md` | Coding rules: logging, async, strings, UI, navigation | Writing or reviewing Kotlin, XML layouts, or Gradle |
| `facts/traps.md` | Hard-won lessons, sorted by cost | Before doing anything that looks like a known trap |

## Session log

Newest first. Full entries in `docs/memory/log/`.

- **2026-12-01 — scaffold** — memory, docs and skills structure created for this repo.

## Open items

Each is an observation read from disk, not a conclusion. Resolve by running something.

1. **Kotlin is not configured, in a repo named `kt_regen`.** `./gradlew :app:tasks --offline`
   lists **no `compileDebugKotlin` task**; the catalog pins no Kotlin version; neither build
   script applies `org.jetbrains.kotlin.android`; and there are **0 `.kt` files**. The
   `JvmTarget` / `KotlinCompile` imports in `app/build.gradle.kts` resolve (AGP puts them on
   the classpath) but are inert — `tasks.withType<KotlinCompile>` matches nothing. Resolved
   as *observed*, undecided as *intended*. *Evidence: the `tasks` output and the file counts.*
2. **`app/proguard-rules.pro` does not exist.** The release `buildType` block passes it to
   `proguardFiles(...)`. Release (`isMinifyEnabled = true`) is expected to fail; debug is
   unaffected. Keep rules belong in `src/main/keepRules/`. *Evidence: `ls` fails.*
3. **No `debug.keystore` and no `signingConfig`.** Neither exists in this repo. The debug
   build type has no signing config, so the default Android debug key is used.
   *Evidence: `ls` and `app/build.gradle.kts` `buildTypes` block.*
4. **No tests, no `app/src/test`.** Nothing pins behaviour yet.
   *Evidence: `app/src/` contains only `main/`.*
5. **No `README.md`, `LICENSE.md`, `scripts/` or CI.** Verification is local and manual.
   *Evidence: project root listing.*
6. **Material Components was removed on purpose while 4 ported files still import it.**
   Resolving it needs a decision: strip the usages, or restore the dependency knowingly.
   Not something to fix silently. See `facts/traps.md` trap 2. *Evidence: commit
   `13b036c` plus the import grep.*

Carry these forward until they are resolved; delete a number when it is closed, and add
the resolution to the `facts/` file it belongs to.
