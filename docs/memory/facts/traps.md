Verified: 2026-12-01 — read from disk, and reproduced by running the build.
If this contradicts the code, the code wins. Fix this file.

# Traps

Hard-won lessons, **most costly first**. Only lessons from this repo live here.
A trap whose cost has already been paid is kept, marked **CLOSED**, so the same mistake is
not made again while porting more files.

## 1. Ported files carry the sibling's namespace — `com.nextgen.R` — **CLOSED 2026-12-01**

**Cost paid: this was the entire build failure** — 15 files did `import com.nextgen.R;`
while the namespace is `com.tubeaio`, so every `R.string.*` / `R.drawable.*` / `R.id.*` in
them failed with `package com.nextgen does not exist`, and `cannot find symbol` cascaded
behind it.

**Resolution:** all files now `import com.tubeaio.R;`. The check returns 0:

```bash
grep -rl 'import com\.nextgen\.R;' app/src/main/java     # empty
```

**Still live as a rule:** when porting a new file from `00_tubeaio_nextgen`, **fix the `R`
import on arrival**, before running anything — otherwise the error count grows faster than
you can read it.

## 2. A dependency can be removed on purpose while ported files still need it — **CLOSED 2026-12-01**

**Cost paid:** misreading a deliberate decision as an oversight, and the temptation to revert
it to make errors go away.

Commit `13b036c` *"Remove Material Components dependency from version catalog"* removed
Material Components **deliberately**. Four ported files still imported it
(`MaterialButton`, `ShapeableImageView`, `TextInputLayout`, `MaterialTextView`), so the build
failed on `com.google.android.material.* does not exist`.

**Resolution:** the usages were **stripped** from the ported files — **0** files reference
`com.google.android.material` now — and the dependency was **not** re-added. That was the
choice the removal implied; do not reintroduce it.

The same shape applies to anything else: `androidx.recyclerview` was resolved the other way
(catalog entry `androidx-recyclerview = 1.4.0` + `implementation(libs.androidx.recyclerview)`,
because three files genuinely use it), `androidx.viewpager` arrives transitively with no
entry of its own. **Check the commit history before adding a dependency back.**

## 3. `proguard-rules.pro` is referenced but does not exist — **live**

**Cost: only the release build, but it will fail confusingly.**

The release `buildType` block in `app/build.gradle.kts` passes `"proguard-rules.pro"` to
`proguardFiles(...)` and the file is absent. Debug builds are unaffected.

Keep rules go in **`app/src/main/keepRules/rules.keep`** — AGP collects every file in
`src/main/keepRules` and passes them to R8 automatically. That file already exists and is
seeded with the AGP template comment.

## 4. `LogSanitizer` is only partially adopted — **live**

**Cost: silent leakage of tokens and signatures into logs.**

`LogSanitizer` exposes `redactUrl`, `redactHeaders`, `redactMessage`, `isSensitiveHeaderName`.
As of 2026-12-02, only `NetworkUtils` and `URLUtility` call `redactUrl`, while
`redactHeaders`, `redactMessage`, and `isSensitiveHeaderName` still have **zero callers**. Any
new logging of a URL, header map or message that could carry a credential must route through
it. The class existing is not the same as the rule being applied; check callers, not just
existence.

## 5. `./gradlew :app:tasks` hides tasks — **live**

**Cost: a wrong conclusion about the toolchain, written into memory as fact.**

`compileDebugKotlin` is not listed by `./gradlew :app:tasks --offline` because the plain
`tasks` report omits tasks without a group. It is there under `--all`, and it runs
`NO-SOURCE`. A session read the short report and recorded "Kotlin is not configured" —
wrong, and it took an init-script probe to disprove.

**Always pass `--all` when the question is "does this task exist?"**

## Not yet applicable — do not chase these

Recorded so a future session does not mistake an absent system for a broken one. None of
these exist in this repo yet:

- **ObjectBox entity traps** (simple-class-name identity, `Box.put(id=0)` inserting,
  `callInTx` taking a `Callable`, `Query` being `Closeable`, `findLongs()` ignoring order).
  The ObjectBox **plugin** is applied (5.4.2) but there are **no `@Entity` classes** here.
- **media3 / ExoPlayer traps.** No player, no `sysModules`, no dependencies on media3.
- **The orphaned `@NonNull` annotation-processing trap.** Nothing runs annotation processing
  yet beyond what AGP does.
- ~~`BaseActivity<VB>` / `BaseFragment<VB>` / `FragNavigator` patterns~~ — **no longer
  absent.** All three exist as of 2026-12-01 and `AboutUsActivity` uses `BaseActivity`.
  Read `source-tree.md` before assuming the sibling's screen pattern is unavailable.

When one of these becomes real, promote it into a numbered trap above with its cost.
