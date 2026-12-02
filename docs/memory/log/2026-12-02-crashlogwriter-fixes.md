# 2026-12-02 — CrashLogWriter critical fixes (on top of 6e54b67)

Continuation of `2026-12-02-crashlogwriter-and-process-audits.md`. Plan-mode audit
(`CrashLogWriter`) produced findings C1-C7/M1-M6/L1-L6; this session applied fixes on top
of the user's own edits (kept `private CrashLogWriter(){}`, `isUnderMaintenance`,
`ThreadTask.executeInBackground`, `RejectedExecutionException`, `synchronized shutdown`,
`writer=null`, `appContext==null` guard).

## What was done

**`CrashLogWriter.java`**
- **C1 (critical) — broke the `CrashLogWriter -> LoggerUtils -> CrashLogWriter.record`
  feedback loop.** Every `LoggerUtils.*` calls `record(...)`, and `record`'s failure paths +
  `getWriter` + `cleanLogsIfNeeded` + `shutdown` called `logger.error/warning/debug`, which
  re-entered `record` → infinite recursion (`StackOverflowError` post-shutdown; async infinite
  chain + unbounded `LinkedBlockingQueue` otherwise). All internal diagnostics now go through
  new **`LoggerUtils.logOnly(...)`** (logcat only, does NOT `record`); `record` never throws;
  `logger.error/warning/debug` inside the class removed. No `android.util.Log.*` calls added.
- **C2 — null-safe context.** `init`: `context.getApplicationContext()` may return `null` →
  fall back to `context`; `appContext` `volatile`. (`getWriter` already null-guards.)
- **C2 wiring — `CrashLogWriter.init(this)` now called from `BaseApplication.onCreate`.**
  It had **zero callers**; previously `appContext` was always `null`. `BaseApplication` has
  `onCreate` now (still no `INSTANCE`, `isDebugBuild()` still hardcoded `false`).
- **C3 — robust `shutdown()`.** `shuttingDown` flag; stop accepting new work; `record` drops;
  **poison-pill `closeWriterQuietly` queued last** (single-thread FIFO drains queued records
  first, closes `writer` **on the executor thread**); `EXECUTOR.shutdown()` +
  `awaitTermination(5s)` + `shutdownNow`; `InterruptedException` re-interrupt; idempotent
  `closeWriterQuietly` safety net; `writer=null`; `appContext=null`. NOT `synchronized`-while-
  awaiting (avoids deadlock vs `synchronized getWriter`). `record` re-checks under lock so
  already-queued tasks aren't dropped. EXECUTOR still can't be restarted after shutdown.
- **C4 — cleanup safe.** `cleanLogsIfNeeded` (kept on `ThreadTask.executeInBackground`)
  `synchronized(CrashLogWriter.class)`; `isUnderMaintenance` **read** (it was written, never
  read); `getWriter`/`record` honor it; **close+null `writer` before purging** (never unlink
  an open file); `activeLogFileName` snapshotted before clearing; **active file excluded**;
  `file.delete()` result checked; `writer` recreated on next `record`. (Nuclear purge over
  thresholds preserved.) `writeEntry` now `synchronized` so `println` can't race `close`.
- **C6 — I/O not swallowed.** UTF-8 `OutputStreamWriter(new FileOutputStream(..., append))`
  (not `FileWriter`); `PrintWriter(autoFlush=true)` + explicit `flush()` + **`checkError()`**;
  `IOException` + `RuntimeException` on open; `catch(Exception)` → `logOnly`, never recurses.
- **C7 — dir creation.** `if (!dir.exists() && !dir.mkdirs() && !dir.isDirectory())`.
- **M2 — `volatile`.** `writer`, `appContext`, flags.
- **M4 — filename.** `Locale.US`; `SimpleDateFormat("yyyyMMdd_HHmmss_SSS")`; **no leading
  dot** (`crash_log_stream_…`); unique suffix (`System.nanoTime()`); UTF-8. (Original
  `.crash_log_stream` hidden-dotfile + seconds + `Locale.getDefault`.)
- **M1 — stack traces persisted.** new `record(tag, message, throwable)`; `LoggerUtils.
  error(String, Throwable)` now routes `throwable` through it instead of dropping it.
- **L2 — `import com.tubeaio.R;`.** **L1** kept user's `private CrashLogWriter(){}`.

**`LoggerUtils.java`** — added `logOnly(String)` + `logOnly(String, Throwable)` (logcat
only, no `CrashLogWriter.record`, null-safe `toMessage`); `error(String, Throwable)` now
records `msg + stack trace` via 3-arg `CrashLogWriter.record`. **`BaseApplication.java`** —
`onCreate` + `CrashLogWriter.init(this)`.

## Verification

`./gradlew :app:compileDebugJavaWithJavac --offline` **BUILD SUCCESSFUL** (only the two
documented non-fatal notices). No unit tests in repo; **runtime concurrency not exercised** —
fixes are reasoned, not proven.

## Decisions (with reason)
- Route internal diagnostics via **`LoggerUtils.logOnly`**, NOT direct `android.util.Log`:
  app/AGENTS.md forbids direct `Log.*`, but `LoggerUtils.*` feeds `CrashLogWriter`, so a
  non-recording variant is needed to break C1 while staying convention-compliant.
- Keep user's `ThreadTask.executeInBackground` + `isUnderMaintenance`, but honor them with
  synchronization; did NOT re-serialize cleanup onto EXECUTOR. Nuclear-purge kept.
- `app/AGENTS.md` "no `android.util.Log.*` directly" — nothing added; `LoggerUtils` still
  the only `Log` caller. `import com.tubeaio.R;` added.

## Open items
- **C3 restart:** EXECUTOR not restartable after `shutdown()`; `init` after `shutdown` won't
  resume recording. Not addressed (no caller).
- **M3:** `newSingleThreadExecutor` **unbounded `LinkedBlockingQueue`**, no backpressure,
  non-daemon. C1 removed the runaway source; bounded queue not added (app/AGENTS: no new
  executor abstraction; `ThreadTask` house answer).
- **M5:** no `LogSanitizer` on persisted crash-log messages; `LogSanitizer` still no callers.
- **C4 nuance:** active file excluded + writer closed; `isUnderMaintenance`+`synchronized`
  mitigate; not formally proven.
- **`BaseApplication` `INSTANCE`/`isDebugBuild` untouched:** `INSTANCE` still never assigned;
  `isDebugBuild()` still hardcoded `false`.

## Commits
None (not requested). Built on user's `private CrashLogWriter(){}` + `6e54b67`.
