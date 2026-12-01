# `:app` module

Loaded when anything under `app/` is read. The root `AGENTS.md` holds the commands and the
pointers; this file holds the rules for code and resources in this module.

Rules here are **observed in the 54 files currently ported**, not inherited. Where the
sibling project has a rule this repo does not yet follow, it is marked as a gap.

## Layout

```
app/src/main/java/
├── coreUtils/
│   ├── base/                 BaseActivity<VB>, BaseFragment<VB>, BaseApplication,
│   │                         OnBackPressListener, RequiredPermissions
│   └── library/
│       ├── media/            MP4FileUtility, Vid2AudioConverter
│       ├── networks/         HttpClientProvider, NetworkUtils, URLDomains, URLUtility
│       ├── process/          LoggerUtils, ThreadTask, LogSanitizer, CrashLogWriter,
│       │                     FragNavigator, helpers
│       ├── storage/          FileExtensions, FileStorageUtility, MediaStoreUtils
│       ├── strings/          ClipboardHelper, StringHelper
│       └── views/            7 top-level files + customs/ + listeners/
├── dataRepo/                 empty placeholder dirs (downloads/, userDetails/)
└── userInterfaces/           aboutUs/AboutUsActivity
```

Package names are **unqualified**: `coreUtils.library.process`, not `com.tubeaio.…`.

`dataRepo/` exists but holds **no files** — nothing references `dataRepo.` from Java.
`sysModules` is still absent.

## The `R` import

**Namespace is `com.tubeaio`.** Every file must use `import com.tubeaio.R;` — all 54 do.

```bash
grep -rl 'import com\.nextgen\.R;' app/src/main/java     # must stay empty
```

Run that after porting anything: the sibling's namespace is `com.nextgen`, and a stray copy
of that import is the single fastest way to break the build.

## Logging

```java
private static final LoggerUtils logger = LoggerUtils.from(MyClass.class);
```

`coreUtils.library.process.LoggerUtils` — `error`, `warning`, `info`, `debug`, `verbose`.
**Their overloads are not uniform**: only `error` and `warning` accept
`(String, Throwable)`, `warning` has no `(Throwable)`, and `debug`/`info`/`verbose` take a
`(String, String)` `(methodName, message)` pair instead. `logger.debug("m", error)` therefore
**does not compile** — the full table is in `docs/memory/facts/conventions.md`.

**Never** call `System.out.print` or `android.util.Log.*` directly. Zero occurrences exist
in the tree and that is the rule.

Anything carrying a token, signature or auth header must go through
`coreUtils.library.process.LogSanitizer` (`redactUrl`, `redactHeaders`, `redactMessage`).
**The class has no callers yet** — its existence is not enforcement.

## Async

`coreUtils.library.process.ThreadTask` — background → result → error, main-thread delivery,
built via `new ThreadTask.Builder<In, Out>()`. See `Vid2AudioConverter` for a worked example.

Do not introduce `AsyncTask`, raw `Thread`, or a new executor abstraction while `ThreadTask`
is the house answer.

## Strings

`StringHelper.getText(R.string.x)` for anything user-visible, usually via static import:

```java
import static coreUtils.library.strings.StringHelper.getText;
```

Static imports for framework constants (`Intent.ACTION_SEND`, `StandardCharsets.UTF_8`, …)
are the norm — match the surrounding file.

## Resources

- **Every dimension is `@dimen/_N`.** `app_dimens.xml` holds 5,001 entries (`_0`…`_5000`).
  No bare `dp`, not even for hairline dividers (`@dimen/_1`). Preview-only `tools:`
  attributes are exempt.
- **Font weights come from `@integer/*_font_weight`** (300/400/500/600/800) in
  `app_texts_sizes.xml`, never from a font family.
- **Text sizes** come from `app_texts_sizes.xml` (`smallest_text_size` …
  `extra_large_text_size`).
- **Two string files exist and are not merged**: `app_strings.xml` (12 strings) and
  `app_strings_v1.xml` (58). Check both before adding one.
- Styles live in **`app_stylesheets.xml`** (14 styles, all `style_dialog.*` /
  `style_text_button*` / `style_app_ui_textview`) and `app_themes.xml` (2 themes). There is
  no `style.card`, `style.button.*` or `style.text.*`.
- Read `docs/works/styleguide.md` before writing a layout. Sections marked *NOT APPLICABLE
  YET* describe styles this repo does not have — do not invent them to satisfy the guide.
- **Indentation is mixed** — match the file you are in. The current tab/space split, and the
  rule used to count it, live in `docs/memory/facts/conventions.md`; do not restate numbers
  here, they drift.

## Build

- Versions live in `gradle/libs.versions.toml` only, sectioned with banner comments.
- Repositories belong in `settings.gradle.kts` under `dependencyResolutionManagement`
  (`FAIL_ON_PROJECT_REPOS`) — never in this file.
- `app/proguard-rules.pro` is referenced by the release `buildType`'s `proguardFiles(...)`
  but **does not exist**. Keep rules go in `app/src/main/keepRules/rules.keep`, which AGP
  collects automatically.
- ViewBinding is on, DataBinding is off. **`BaseActivity<VB>` and `BaseFragment<VB>` do
  exist** (`coreUtils.base`) with the sibling's shape — abstract `inflateBinding(...)`,
  `binding`, `onLoadedLayout()`, `onBackButtonPress()`, `shouldLockOrientation()`.
  `AboutUsActivity` is the one implementation. The manifest still declares **0 components**,
  so no screen is launchable yet.
