Verified: 2026-12-01 — read from the 51 Java files currently in the tree.
If this contradicts the code, the code wins. Fix this file.

# Conventions

These are rules **observed in this repo's source**, not inherited from the sibling. Where a
sibling rule is not yet followed here it is called out as a gap, not stated as a rule.

## Indentation

**2 spaces.** Not tabs. Sampled across the tree: only 2 of 51 files contain a leading tab at
all, and those are continuation lines.

Kotlin DSL Gradle files also use tabs — match whichever file you are in.

## Logging

```java
private static final LoggerUtils logger = LoggerUtils.from(MyClass.class);
```

`coreUtils.library.process.LoggerUtils`. Instance classes use `LoggerUtils.from(getClass())`.
API: `error`, `warning`, `info`, `debug`, `verbose` — each with `(String)`, `(Throwable)` and
`(String, Throwable)` overloads, plus `LoggerUtils.toString(Throwable)`.

**Never call `System.out.print` or `android.util.Log.*` directly.** There are **zero**
occurrences in the tree; `LoggerUtils` wraps `Log` and feeds `CrashLogWriter`.

### Gap: `LogSanitizer` has no callers

`coreUtils.library.process.LogSanitizer` is fully written — `redactUrl`, `redactHeaders`,
`redactMessage`, `isSensitiveHeaderName` are all public — and **nothing in the tree calls it**
(only its own two declaration lines match a grep). Anything carrying a token, signature or
auth header should go through it. Not yet enforced anywhere.

## Async

`coreUtils.library.process.ThreadTask` — background → result → error, main-thread delivery.
Built via `new ThreadTask.Builder<In, Out>()…`, with `ThreadTask.ProgressCallback<Out>` for
progress. See `Vid2AudioConverter` for a worked example.

Do not introduce `AsyncTask`, raw `Thread`, or a new executor abstraction while `ThreadTask`
is the house answer.

## Strings

`StringHelper.getText(R.string.x)` for anything user-visible. **Static imports of it are the
norm**: `import static coreUtils.library.strings.StringHelper.getText;`.

Static imports are used heavily throughout for framework constants too —
`Intent.ACTION_SEND`, `Context.CLIPBOARD_SERVICE`, `StandardCharsets.UTF_8`,
`MimeTypes`/`MimeTypeMap.getSingleton()`, and so on. Follow the surrounding file.

## Packages and the `R` class

Package names are **unqualified**: `coreUtils.library.process`, not `com.tubeaio.coreUtils…`.

> **Defect, not a convention:** 15 files do `import com.nextgen.R;`. The namespace is
> `com.tubeaio`, so this must become `com.tubeaio.R`. It is the single largest source of
> current build errors. See `docs/memory/facts/traps.md`.

## Javadoc

Class-level Javadoc with `{@link}`, `<p>`, `<ul>` and `<pre>` usage examples is the house
style — `LoggerUtils` is the reference implementation. Present in **7 of 51** files as of
2026-12-01, so it is a style to match rather than a rule already universally held.
Re-count before quoting this number; it moves as files are ported.

No `TODO` or `FIXME` markers exist anywhere in the tree.

## UI / resources

- Every dimension comes from `@dimen/_N` (`app_dimens.xml`, 5,001 entries). **No bare `dp`.**
- Text sizes come from `app_texts_sizes.xml`; font weights from the `*_font_weight` integers
  there (300/400/500/600/800), not from a font family.
- ViewBinding is on, DataBinding is off. No screens exist yet, so no binding pattern is
  established here — do not assume the sibling's `BaseActivity<VB>` exists; it does not.

## Gradle

- Versions live in `gradle/libs.versions.toml` only.
- Repositories are declared in `settings.gradle.kts` under `dependencyResolutionManagement`
  (`FAIL_ON_PROJECT_REPOS`) — never inside a module `build.gradle.kts`.
- Keep rules belong in `app/src/main/keepRules/` (AGP collects them automatically).
