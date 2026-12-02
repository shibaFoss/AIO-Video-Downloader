Verified: 2026-12-01, corrected 2026-12-02 — read from the 54 Java files in the tree.
If this contradicts the code, the code wins. Fix this file.

# Conventions

These are rules **observed in this repo's source**, not inherited from the sibling. Where a
sibling rule is not yet followed here it is called out as a gap, not stated as a rule.

## Indentation: mixed — follow the file

**The tree is not uniform as of 2026-12-02: 35 of 54 files are tab-indented, 19 use
2-space indentation.** Measured by classifying each file on its **first indented line** —
that rule is what these two numbers mean, and a different rule yields a different split.

`coreUtils/base/` and `userInterfaces/` are tab-led; `coreUtils/library/views/` is mostly
tab-led (2 exceptions as of 2026-12-02); `coreUtils/library/process/` is split evenly
(10 of its 20 files are space-led), while all four `library/networks/` files are space-led.

So the rule is: **match the file you are in.** For a new file, look at its siblings first.
Kotlin DSL Gradle files use tabs.

## Logging

```java
private static final LoggerUtils logger = LoggerUtils.from(MyClass.class);
```

`coreUtils.library.process.LoggerUtils`, obtained via `LoggerUtils.from(SomeClass.class)`
(18 occurrences as of 2026-12-02) or `LoggerUtils.from(getClass())` (4), plus the static
`LoggerUtils.toString(Throwable)`.

**The overloads are not uniform — that is the trap in this API:**

| Level | Overloads |
|---|---|
| `error` | `(String)`, `(Throwable)`, `(String, Throwable)` |
| `warning` | `(String)`, `(String, Throwable)` — **no `(Throwable)`** |
| `debug`, `info`, `verbose` | `(String)`, `(Throwable)`, and **`(String, String)`** — the two-String form is `(methodName, message)` and concatenates them |

So `logger.error("m", error)` compiles and **`logger.debug("m", error)` does not**: there is
no `(String, Throwable)` on `debug`/`info`/`verbose`. To log a throwable at debug level, pass
`error.toString()` as the message, or use `warning`/`error`, which do take a `Throwable`.

**Never call `System.out.print` or `android.util.Log.*` directly.** `LoggerUtils` wraps
`Log`; app code uses `LoggerUtils`, which feeds `CrashLogWriter`. For logcat-only logging
that must NOT feed `CrashLogWriter` (e.g. inside `CrashLogWriter` itself, to avoid a logging
feedback loop), use **`LoggerUtils.logOnly(...)`**. As of 2026-12-02 no `android.util.Log.*`
fully-qualified calls exist; `LoggerUtils` is the only `Log` caller.

`CrashLogWriter` `record` overloads: `record(String, String)`, `record(String, String,
Throwable)` (appends a full stack trace); `LoggerUtils.error(String, Throwable)` persists the
throwable's stack trace. `CrashLogWriter` never routes its own diagnostics back through
`record`.

### Gap: `LogSanitizer` is only partially adopted

`coreUtils.library.process.LogSanitizer` is fully written — `redactUrl`, `redactHeaders`,
`redactMessage`, `isSensitiveHeaderName` are all public. As of 2026-12-02, `redactUrl` is
called by `NetworkUtils` and `URLUtility`, while `redactHeaders`, `redactMessage`, and
`isSensitiveHeaderName` still have **zero** callers. Anything carrying a token, signature or
auth header should go through it. Not yet enforced across the rest of the tree.

## Async

`coreUtils.library.process.ThreadTask` — background → result → error, main-thread delivery.
Built via `new ThreadTask.Builder<In, Out>()…`, with `ThreadTask.ProgressCallback<Out>` for
progress. Used by 5 files as of 2026-12-01; `Vid2AudioConverter` is the worked example.

As of 2026-12-02, `ThreadTask` isolates each run with a per-run `RunState` under `stateLock`,
catches `Throwable` (delivering `onError` and releasing callbacks even on `Error`), dispatches
`Lifecycle` observer attach/detach to the main thread (and skips `start()` if the owner is
already `DESTROYED`), and uses a cached daemon `ThreadPoolExecutor` (`SynchronousQueue`) for
`SHARED_EXECUTOR`.

**Zero** occurrences of `AsyncTask` or `new Thread(` in the tree. Do not introduce either,
or a new executor abstraction, while `ThreadTask` is the house answer.

## Strings

`StringHelper.getText(R.string.x)` for anything user-visible — 6 files call it, and only
one (`library/strings/`) uses the static import. **Qualified calls are the majority here**;
a static import is allowed but is not the norm.

Static imports are used for framework constants too — there are **24 `import static` lines**
in the tree, e.g. `Intent.FLAG_ACTIVITY_NEW_TASK`, `StandardCharsets.UTF_8`,
`MimeTypeMap.getSingleton()`, `ContextCompat.getColor`. Follow the surrounding file.

## Classes: `final` by default

**46 of 54 files contain `public final class`** as of 2026-12-01 (commit "mark classes as
final"). The shape is: concrete utility/helper classes are `public final class`; the four
`public abstract class` files are the base classes (`BaseActivity`, `BaseFragment`, …) and
extension points; 12 files declare a `public interface`.

## Javadoc: none in the tree

**0 of 54 files contain a `/**` block** as of 2026-12-02. The class-level Javadoc that
existed in earlier ports (`LoggerUtils` among them) was stripped by the cleanup commits —
and the Javadoc plus explanatory comments added to `MP4FileUtility` and `Vid2AudioConverter`
during the 2026-12-02 media audit were stripped again in the commits that followed.

There is therefore **no Javadoc style to match here**: do not add header Javadoc or inline
comments unless the user asks for them. No `TODO` or `FIXME` markers exist anywhere either.

## Packages and the `R` class

Package names are **unqualified**: `coreUtils.library.process`, not `com.tubeaio.coreUtils…`.

**Every file imports `import com.tubeaio.R;`** — the old `com.nextgen.R` import is gone
(0 matches as of 2026-12-01). See `traps.md`.

## UI / resources

- Every dimension comes from `@dimen/_N` (`app_dimens.xml`, 5,001 entries). **No bare `dp`.**
  > Gap: `dialog_stylized_window.xml` writes one hairline as `0.5dp` instead of `@dimen/_1`.
  > The two other `dp` literals in `res/layout/` are `0dp` ConstraintLayout widths, which is
  > the correct value for that attribute.
- Text sizes come from `app_texts_sizes.xml`; font weights from the `*_font_weight` integers
  there (300/400/500/600/800), not from a font family.
- ViewBinding is on, DataBinding is off.
- **`BaseActivity<VB>` and `BaseFragment<VB>` exist** in `coreUtils.base`, with the sibling's
  shape: abstract `inflateBinding(...)`, `binding` field, `onLoadedLayout()`,
  `onBackButtonPress()`, `shouldLockOrientation()`. `AboutUsActivity` is the reference
  implementation. Screens still are not registered in the manifest — see `source-tree.md`.
- 3 files in `views/customs/` use `androidx.recyclerview` (`AutoFitGridLayoutManager`,
  `GridLayoutSpacing`, `GridSpacingDecoration`); that dependency is now declared.

## Gradle

- Versions live in `gradle/libs.versions.toml` only.
- Repositories are declared in `settings.gradle.kts` under `dependencyResolutionManagement`
  (`FAIL_ON_PROJECT_REPOS`) — never inside a module `build.gradle.kts`.
- Keep rules belong in `app/src/main/keepRules/` (AGP collects them automatically).
