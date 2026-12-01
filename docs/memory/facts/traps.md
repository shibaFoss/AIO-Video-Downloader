Verified: 2026-12-01 — read from disk, and reproduced by running the build.
If this contradicts the code, the code wins. Fix this file.

# Traps

Hard-won lessons, **most costly first**. Only lessons from this repo live here.

## 1. Ported files carry the sibling's namespace — `com.nextgen.R`

**Cost: this is the entire build.** 15 files do `import com.nextgen.R;`; the namespace is
`com.tubeaio`. Every `R.string.*` / `R.drawable.*` / `R.id.*` in those files fails with
`package com.nextgen does not exist`, and the `cannot find symbol` errors cascade behind it.

The fix is mechanical but touches 15 files. When porting more files from
`00_tubeaio_nextgen`, **fix the `R` import on arrival**, before running anything — otherwise
the error count grows faster than you can read it.

```bash
grep -rl 'import com\.nextgen\.R;' app/src/main/java     # the list
```

## 2. A dependency can be removed on purpose while ported files still need it

**Cost: misreading a deliberate decision as an oversight, and reverting it.**

Commit `13b036c` *"Remove Material Components dependency from version catalog"* removed
Material Components **deliberately**. Four ported files still import it
(`MaterialButton`, `ShapeableImageView`, `TextInputLayout`, `MaterialTextView`), so the build
fails on `com.google.android.material.* does not exist`.

Do **not** re-add `com.google.android.material` to fix the build without asking. The removal
was a decision; the correct resolution is either to strip those usages from the ported files
or to restore the dependency knowingly. Same shape for `androidx.recyclerview` (3 files) and
`androidx.viewpager` (1 file) — check the commit history before adding anything back.

## 3. `proguard-rules.pro` is referenced but does not exist

**Cost: only the release build, but it will fail confusingly.**

The release `buildType` block in `app/build.gradle.kts` passes `"proguard-rules.pro"` to
`proguardFiles(...)` and the file is absent. Debug builds are unaffected.

Keep rules go in **`app/src/main/keepRules/rules.keep`** — AGP collects every file in
`src/main/keepRules` and passes them to R8 automatically. That file already exists and is
seeded with the AGP template comment.

## 4. `LogSanitizer` is written and unused

**Cost: silent leakage of tokens and signatures into logs.**

`LogSanitizer` exposes `redactUrl`, `redactHeaders`, `redactMessage`, `isSensitiveHeaderName`
— and has **zero callers**. Any new logging of a URL, header map or message that could carry
a credential must route through it. The class existing is not the same as the rule being
applied; check callers, not just existence.

## Not yet applicable — do not chase these

Recorded so a future session does not mistake an absent system for a broken one. None of
these exist in this repo yet:

- **ObjectBox entity traps** (simple-class-name identity, `Box.put(id=0)` inserting,
  `callInTx` taking a `Callable`, `Query` being `Closeable`, `findLongs()` ignoring order).
  The ObjectBox **plugin** is applied (5.4.2) but there are **no `@Entity` classes** here.
- **media3 / ExoPlayer traps.** No player, no `sysModules`, no dependencies on media3.
- **`BaseActivity<VB>` / `BaseFragment<VB>` / `FragNavigator` patterns.** The sibling's
  `FragNavigator` class exists here but there are no activities or fragments to drive.
- **The orphaned `@NonNull` annotation-processing trap.** Nothing runs annotation processing
  yet beyond what AGP does.

When one of these becomes real, promote it into a numbered trap above with its cost.
