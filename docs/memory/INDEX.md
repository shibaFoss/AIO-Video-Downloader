# Memory index

Loaded with `AGENTS.md` on every session. Protocol: `docs/memory/README.md`.

**Before touching the project, read the `facts/` file your task needs — not all four.**
**If a fact here contradicts the code, the code wins — fix the `facts/` file.**

## Facts

| File | Holds | Read when |
|---|---|---|
| `facts/build.md` | Toolchain, versions, build commands, current build state | Touching Gradle, SDK, versions, or verifying a change |
| `facts/source-tree.md` | Layout, packages, resources, entry points | Creating or moving source, resources, or manifests |
| `facts/conventions.md` | Coding rules: logging, async, strings, UI, navigation | Writing or reviewing Kotlin, XML layouts, or Gradle |
| `facts/traps.md` | Hard-won lessons, sorted by cost | Before doing anything that looks like a known trap |

## Session log

Newest first. Full entries in `docs/memory/log/`.

- **2026-12-02 — storage audit + patches** (`log/2026-12-02-storage-fixes.md`)
  — `FileStorageUtility`+`MediaStoreUtils`; `.scratch/storage/issues/01..14`; `BaseApplication`
  `INSTANCE`/`isDebugBuild` corrected; `getFileSha256` `%02x`&0xFF; `writeEmptyFile` long+chunk;
  `parseHeaderFileName` RFC5987+trim+sanitize; NFE; `requestForInstallPackages`; `Locale`; UTF-8;
  no double-close; MediaStore `LIMIT`+`limit<0`. Build green.
- **2026-12-02 — `ThreadTask` residual patch** (`log/2026-12-02-threadtask-residual-fixes.md`)
  — `safeRun` + `STATIC_LOGGER` wrap `executeOnMainThread`/`onResult`/`onProgressUpdate`/`onError`
  (no main-thread crash); `executeInBackground` try/catch `Throwable`; `*AndWait` restore interrupt
  on `InterruptedException`; `submit(futureTask)`→`execute(futureTask)`. NOT: `deliverError`
  `timedOut`, `timeoutMs==0`, etc. Build green. (`ClipboardHelper` external; nothing committed.)
- **2026-12-02 — `TimeScheduler` ticket + fixes** (`log/2026-12-02-timescheduler-fixes.md`)
  — `.scratch/time-scheduler/issues/01..09` tickets; fixed listener-exception crash (catch around
  `afterDelay`, `onSettled` in finally), `timer.start()` last after `timerRef`+observer+`DESTROYED`
  ordering, `@MainThread`/`requireMainThread`, `long` + `timeInMillis>0` + interval, `Cancellable`
  return + `cancel()` clears `pending`+observer, narrowed `cancelTimer`, `private TimeScheduler(){}`,
  `import com.tubeaio.R;`, `@Nullable`. Build green. (`TimeScheduler` still zero callers.)
- **2026-12-02 — `CrashLogWriter` critical fixes** (`log/2026-12-02-crashlogwriter-fixes.md`)
  — broke the `CrashLogWriter → LoggerUtils → record` infinite-recursion feedback loop via new
  `LoggerUtils.logOnly`; null-safe `appContext` + `CrashLogWriter.init(this)` now called from
  `BaseApplication.onCreate`; robust `shutdown()` (drain + close on executor + `shutdownNow`,
  `writer=null`, no deadlock); synchronized cleanup honoring `isUnderMaintenance`, close-before-
  purge, exclude active file, `mkdirs` race; `PrintWriter.checkError`, UTF-8, `Locale.US`,
  non-hidden `crash_log_stream_` names; `record(tag,msg,throwable)` + `LoggerUtils.error`
  persists stack traces; `volatile`, `logOnly`, `private CrashLogWriter(){}`, `import
  com.tubeaio.R;`. Build green (`./gradlew :app:compileDebugJavaWithJavac --offline`).
- **2026-12-02 — `CrashLogWriter` audit + fixes** (`log/2026-12-02-crashlogwriter-and-process-audits.md`)
  — audited `CrashLogWriter`, `Vid2AudioConverter`, and `ThreadTask`. Fixed `appContext` NPE guard,
  post-shutdown `RejectedExecutionException` handling in `record()`, and synchronized `shutdown()`.
  Verified debug build passing (`6e54b67`).
- **2026-12-02 — networks audit + fixes** (`log/2026-12-02-networks-audit-and-fixes.md`)
  — audited and fixed all 4 files in `coreUtils/library/networks/` (`OkHttpClient` and
  `HttpURLConnection` leaks, timeouts, `fetchWebPageContent` loop, URL/domain parsers,
  `BaseApplication` null guards, `URLDomains` immutable `List`), adopted
  `LogSanitizer.redactUrl` (updated `conventions.md` & `traps.md`), build passing (`7354924`).
- **2026-12-02 — `ThreadTask` audit + fixes** (`log/2026-12-02-threadtask-audit-and-fix.md`)
  — audited `ThreadTask.java` and fixed per-run state isolation (`RunState` + `stateLock`),
  `Throwable` error delivery (closes open item 10), main-thread `Lifecycle` attach/detach with
  `DESTROYED` guard, cached `ThreadPoolExecutor` (`SynchronousQueue`), and cancellation/timeout
  handling in `*AndWait` helpers. Debug build verified passing.
- **2026-12-02 — media class audits + fixes** (`log/2026-12-02-media-class-audits.md`)
  — `MP4FileUtility` and `Vid2AudioConverter` audited (neither leaks memory; both have **zero
  callers**) and fixed: non-destructive MP4 swap with validation before it, moov-before-mdat
  box walk, time-based audio progress, single-flight cancellation with a per-run task
  reference. `LoggerUtils`' real overload table corrected in `conventions.md`.

## Open items

Each is an observation read from disk, not a conclusion. Resolve by running something.

1. **Kotlin toolchain works; no Kotlin source exists.** `compileDebugKotlin` runs
   `NO-SOURCE`, `KotlinBaseApiPlugin` is applied, and the KGP version (2.2.10) comes from
   AGP — there are **0 `.kt` files** in a repo named `kt_regen`. Whether Kotlin sources are
   intended is undecided. *Evidence: the build log and the file count.*
2. **`app/proguard-rules.pro` does not exist.** The release `buildType` block passes it to
   `proguardFiles(...)`. Release (`isMinifyEnabled = true`) is expected to fail; debug is
   unaffected. Keep rules belong in `src/main/keepRules/`. *Evidence: `ls` fails.*
3. **No `debug.keystore` and no `signingConfig`.** Neither exists in this repo. The debug
   build type has no signing config, so the default Android debug key is used.
   *Evidence: `ls` and `app/build.gradle.kts` `buildTypes` block.*
4. **No tests, no `app/src/test`.** Nothing pins behaviour yet.
   *Evidence: `app/src/` contains only `main/`.*
5. **No `scripts/` and no CI** (`.github/` is absent). `README.md` and `LICENSE.md` do now
   exist at the root. Verification is local and manual. *Evidence: project root listing.*
6. **`AboutUsActivity` exists but the manifest declares 0 components**, so no screen can be
   launched. *Evidence: `grep -c '<activity' AndroidManifest.xml` → 0.*
7. **`BaseApplication` `INSTANCE` assigned + `isDebugBuild` wired.** `onCreate()` does
   `INSTANCE = this` (`getInstance()` null only before `onCreate`); `isDebugBuild()` returns
   `BuildConfig.IS_DEBUG_MODE_ON`. `onCreate` calls `CrashLogWriter.init(this)`. (Corrected
   from earlier stub state.) *Evidence: the file body.*
8. **Indentation is split: 35 files tab-led, 19 space-led as of 2026-12-02**, classified by
   each file's first indented line — that rule is what the two numbers mean. `conventions.md`
   says match the file, but no canonical choice has been made, so new files will drift either
   way. *Evidence: per-file count of the first indented line.*
9. **The `views/` audit report was never written to disk** — only its conclusions in the
   session. Four findings were re-verified still present (mislabelled logger tag, slide
   style used by `enableFadeInAnimation`, unused `anchorLocation[0]`, `normalizeTallSymbols`
   never applying its result); five need a user decision. *Evidence: re-grep this session.*

Carry these forward until they are resolved; delete a number when it is closed, and add
the resolution to the `facts/` file it belongs to.
