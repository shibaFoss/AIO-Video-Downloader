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
- A couple of seconds warm, about 11 seconds cold.

## Reading the result

**The build is green as of 2026-12-01 — expect `BUILD SUCCESSFUL`.** A red build is a
regression: either the change broke something, or the port slipped. What a green run looks
like, the two non-fatal notices that always appear, and the error categories that are now
**closed** are in `docs/memory/facts/build.md`.

Do **not** "fix the build" by re-adding a dependency that was removed on purpose, or by
deleting ported code. Those are decisions for the user — see `facts/traps.md`.

## Steps

1. Run the command above.
2. If it succeeds: say so plainly. Note it in the session's `docs/memory/log/` entry.
3. If it fails, group the errors by category:

   ```bash
   ./gradlew :app:compileDebugJavaWithJavac --offline 2>&1 \
     | grep -E 'error:' | sed 's/.*error: //' | sort | uniq -c | sort -rn
   ```

4. Compare against the **closed** categories in `docs/memory/facts/build.md`. A category
   that is not on that list is the finding — report it, and add it to `facts/build.md` if it
   is not a one-off.
5. If a category from that list reappeared, say so out loud: a closed trap has reopened.

## Completion criterion

Done when you can state, in one sentence, whether the build is green and, if it is not,
which error category the change introduced. "The build fails" is not a completion
criterion — a green build is the expected result.
