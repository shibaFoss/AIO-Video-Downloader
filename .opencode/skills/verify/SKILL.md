---
name: verify
description: Run the project's offline compile check after changing Kotlin, Java, Gradle files, or resources. Use after editing any file under app/ or any *.gradle.kts / *.toml file, and before reporting a change as done.
---

# Verify

Check that the change compiles. This repo has no tests, no lint gate and no CI, so this
compile check is the **only** automated verification available.

## The command

```bash
./gradlew :app:compileDebugJavaWithJavac --offline
```

- Always `--offline`. It is the verified path; running without it has not been tested.
- Takes about 6 seconds once warm.

## Reading the result

**The build is expected to fail while the port from `00_tubeaio_nextgen` is in progress.**
A red build is not automatically your fault — and it is not automatically fine either.

Judge progress by **which error categories remain**, never by the error count. The count
grows as more files are ported in, so "86 errors → 172 errors" can mean the port advanced,
not that anything regressed.

Current categories, and what each one means:

| Error text | Meaning | Where it is documented |
|---|---|---|
| `package com.nextgen does not exist` | A file imports `com.nextgen.R`; the namespace is `com.tubeaio` | `facts/traps.md` trap 1 |
| `com.google.android.material.* does not exist` | Material Components was **deliberately** removed; ported files still use it | `facts/traps.md` trap 2 |
| `androidx.recyclerview.widget does not exist` | `recyclerview` is not in the version catalog | `facts/build.md` |
| `androidx.viewpager.widget does not exist` | `viewpager` is not in the version catalog | `facts/build.md` |
| `dataRepo.* does not exist` | A package not yet ported | `facts/source-tree.md` |
| `cannot find symbol` | Usually cascading from one of the above | — |

## Steps

1. Run the command above.
2. If it succeeds: say so plainly. That is a real milestone — note it in the session's
   `docs/memory/log/` entry.
3. If it fails, group the errors by category:

   ```bash
   ./gradlew :app:compileDebugJavaWithJavac --offline 2>&1 \
     | grep -E 'error:' | sed 's/.*error: //' | sort | uniq -c | sort -rn
   ```

4. Compare against the table. **A new category that is not in the table is the finding** —
   report it, and add it to `docs/memory/facts/build.md` if it is not a one-off.
5. If a category disappeared, that is progress worth saying out loud.
6. Do **not** "fix the build" by re-adding a dependency that was removed on purpose, or by
   deleting ported code. Those are decisions for the user — see `facts/traps.md`.

## Completion criterion

Done when you can state, in one sentence, which error categories remain and whether your
change added any. "The build fails" is not a completion criterion; the build is *expected*
to fail right now.
