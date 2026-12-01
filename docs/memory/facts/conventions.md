Verified: 2026-12-01 — read from the 54 Java files currently in the tree.
If this contradicts the code, the code wins. Fix this file.

# Conventions

These are rules **observed in this repo's source**, not inherited from the sibling. Where a
sibling rule is not yet followed here it is called out as a gap, not stated as a rule.

## Indentation: mixed — follow the file

**The tree is not uniform as of 2026-12-01: 33 of 54 files are tab-indented, 21 use
2-space indentation.** `coreUtils/base/`, `coreUtils/library/views/` and
`userInterfaces/` are tab-led; much of `coreUtils/library/process/` is space-led.

So the rule is: **match the file you are in.** For a new file, look at its siblings first.
Kotlin DSL Gradle files use tabs.

## Logging

```java
private static final LoggerUtils logger = LoggerUtils.from(MyClass.class);
```

`coreUtils.library.process.LoggerUtils`. Instance classes use `LoggerUtils.from(getClass())`
(5 occurrences as of 2026-12-01). API: `error`, `warning`, `info`, `debug`, `verbose` — each
with `(String)`, `(Throwable)` and `(String, Throwable)` overloads, plus
`LoggerUtils.toString(Throwable)`.

**Never call `System.out.print` or `android.util.Log.*` directly.** There are **zero**
occurrences in the tree; `LoggerUtils` wraps `Log` and feeds `CrashLogWriter`.

### Gap: `LogSanitizer` has no callers

`coreUtils.library.process.LogSanitizer` is fully written — `redactUrl`, `redactHeaders`,
`redactMessage`, `isSensitiveHeaderName` are all public — and **nothing in the tree calls it**
(only its own declaration lines match a grep). Anything carrying a token, signature or
auth header should go through it. Not yet enforced anywhere.

## Async

`coreUtils.library.process.ThreadTask` — background → result → error, main-thread delivery.
Built via `new ThreadTask.Builder<In, Out>()…`, with `ThreadTask.ProgressCallback<Out>` for
progress. Used by 5 files as of 2026-12-01; `Vid2AudioConverter` is the worked example.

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

**0 of 54 files contain a `/**` block** as of 2026-12-01. The class-level Javadoc that
existed in earlier ports (`LoggerUtils` among them) was stripped by the cleanup commits.

There is therefore **no Javadoc style to match here** — do not add header Javadoc just
because the sibling has it. No `TODO` or `FIXME` markers exist anywhere either.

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
