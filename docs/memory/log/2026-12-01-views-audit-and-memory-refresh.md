# views-audit-and-memory-refresh

Session of 2026-12-01: an audit of `coreUtils/library/views/`, followed by a rewrite of the
memory files after the library cleanup made the build green.

## Objective

1. Audit the **7 `.java` files directly under `app/src/main/java/coreUtils/library/views/`**
   (`customs/` and `listeners/` excluded) for logical correctness, bugs and needed
   improvements — report only, no fixes.
2. After the user's changes to the `library` package, bring `docs/memory/` back in line with
   the code.

## What was done

### Audit

- Read all 7 files: `ActivityAnimator`, `CircularLoadingDialog`, `MessageDialogBuilder`,
  `PopupMenuBuilder`, `StylizedDialogBuilder`, `TextViewsUtils`, `ViewsUtility`.
- **35 findings** delivered in the conversation, grouped Critical / High, Medium, Low, plus a
  list of what was sound and 5 items needing a decision.
- Cross-checked before reporting: every referenced layout, style and id exists (the two
  `style_dialog_window.*_animation` styles are present under dotted names, which looks like
  a missing-resource error until you look at `app_stylesheets.xml`); the `dismiss()` recursion
  is guarded; **`views/` has zero external callers**, so every finding is latent rather than
  live.
- **The full report was never written to disk** — this entry is the durable remainder.
  Four findings were re-verified as still present today (see *Verified facts*), five still
  await a decision. Recorded as open item 9 in `docs/memory/INDEX.md`.

### Memory refresh

Rewrote the four `docs/memory/facts/` files and the always-on docs, because the library
cleanup invalidated most of what they said:

| File | Why |
|---|---|
| `facts/build.md` | Build is green; Gradle 9.9.3; error-category table retired; Kotlin question answered with probe evidence |
| `facts/source-tree.md` | 54 Java files, 5 layouts, `dataRepo/` + `userInterfaces/`, `BaseActivity<VB>` exists, manifest still 0 components |
| `facts/conventions.md` | Indentation is now mixed (33 tab-led / 21 space-led), Javadoc is now 0 of 54, `final` classes are the shape, static-import claim softened |
| `facts/traps.md` | Traps 1 and 2 closed; new trap 5 (`tasks` hides tasks); `BaseActivity` removed from the "not yet applicable" list |
| `INDEX.md` | Closed open items 1 and 6, corrected 5, added 6–9 with evidence |
| `AGENTS.md`, `app/AGENTS.md` | "no remote", "build does not compile", "15 files import `com.nextgen.R`", "no `BaseActivity<VB>`", Gradle 9.6.0 — all false now |
| `docs/agents/issue-tracker.md`, `.opencode/skills/session-close/SKILL.md` | Both claimed "no git remote" |

## Decisions

- **The error-category table in `build.md` was retired rather than updated**, because every
  category is closed and a table of resolved errors reads as a list of live ones. The
  resolutions are kept as a "closed categories" table so the same failures are not
  reintroduced by a future port.
- **`conventions.md` states "match the file" for indentation** rather than declaring tabs
  or spaces canonical — the split is 33/21, so picking one would mean rewriting half the
  tree. The unresolved choice is open item 8.
- **No `facts/` line numbers**: block references only, per `docs/AGENTS.md`.
- **Nothing was committed.** Commits were made by the user during the session (the library
  cleanup series ending `19d9362`); the memory edits above are working-tree changes.

## Verified facts

Things measured this session that now live in `facts/`:

- `./gradlew :app:compileDebugJavaWithJavac --offline` → **BUILD SUCCESSFUL in ~11s**
  (two non-fatal notices: a deprecation note in `StylizedToastView`, and Gradle's
  "incompatible with Gradle 10" banner).
- Gradle **9.9.3**; AGP 9.5.3; daemon JVM 25 via `gradle/gradle-daemon-jvm.properties`.
- **Kotlin**: `KotlinBaseApiPlugin` is in `:app`'s applied-plugin list (init-script probe;
  the class comes from `kotlin-gradle-plugin-2.2.10-gradle813.jar`, a transitive of AGP),
  `compileDebugKotlin` exists and runs **NO-SOURCE**, and `:app:tasks` **without `--all`
  hides it** — that hiding is what produced the earlier false "Kotlin is not configured"
  claim. Now trap 5.
- `com.nextgen.R` imports: **0** (was 15). Material imports: **0** (was 4; dependency still
  absent). `androidx.recyclerview`: declared and used by 3 `views/customs/` files.
  `androidx.viewpager:1.0.0` resolves transitively.
- Counts as of 2026-12-01: 54 Java, 0 `.kt`, 5 layouts, 59 drawables (19 `ic_rd_*`),
  17 anim, 17 raw, 14 styles, `app_strings.xml` 12 strings, 46 files with `public final
  class`, **0** Javadoc blocks, 34 files with leading tabs (33 tab-led), 0 `System.out` /
  direct `Log`, 0 `LogSanitizer` callers, 0 `TODO`/`FIXME`.
- A git remote now exists: `github.com/shibaFoss/AIO-Video-Downloader`. `gh`/`glab` are
  still not installed; still no `.github/`, no `scripts/`, no tests.
- `BaseActivity<VB>` / `BaseFragment<VB>` / `FragNavigator` all exist; `AboutUsActivity`
  implements the first screen but the manifest declares 0 components.

### Audit findings re-verified as still present

1. `ViewsUtility`'s logger is tagged `TextViewsUtils.class` — every line from that class is
   attributed to the wrong one.
2. `CircularLoadingDialog.enableFadeInAnimation()` applies
   `style_dialog_window_slide_animation` — byte-identical to `enableSlideUpAnimation()`,
   while `style_dialog_window_fade_animation` sits unused.
3. `PopupMenuBuilder` reads only `anchorLocation[1]`; `anchorLocation[0]` is never used and
   `xOffset` is derived from `bounds.right`, so the popup is right-aligned regardless of the
   anchor's X.
4. `TextViewsUtils.normalizeTallSymbols(TextView, …)` builds the Spannable on a background
   thread but only hands it to `onDone` — it never sets it on the `TextView` itself.

## Open items

The five audit findings that need a user decision before anything is fixed:

1. Where the `BaseApplication.INSTANCE` fix belongs (outside the audit scope).
2. Whether popup right-alignment is intended, or `anchorLocation[0]` should drive `xOffset`.
3. The dialog-reuse contract (`CircularLoadingDialog` / `MessageDialogBuilder` /
   `StylizedDialogBuilder` — dedup or keep).
4. The `normalizeTallSymbols` contract: should the utility apply the result, or is the
   listener always responsible?
5. Whether `enableFadeInAnimation()` was meant to use the fade style.

Plus the nine in `docs/memory/INDEX.md`.

## Commits

None by the agent. User commits observed this session, newest first: `19d9362`,
`8753e3b`, `ee1f1b0`, `5bbc8d8`.
