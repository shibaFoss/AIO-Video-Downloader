# 2026-12-02 — ThreadTask residual patch (fresh re-pass on top of 2026-12-02-threadtask-audit-and-fix)

Fresh static re-pass of `ThreadTask.java` (576 lines; house async). No edits until reviewed;
then applied conservative patch. No comments added (conventions: 0 Javadoc + no inline).

## What was done (`ThreadTask.java`, no API breaks, no comments)
- **Main-thread callbacks no longer crash the app.** new `private static void safeRun(Runnable, String)`
  `try/catch(RuntimeException)->STATIC_LOGGER.error(...)`. Applied to `executeOnMainThread`
  (`task::runOnUIThread`), `deliverResult` (`onResult`), `deliverProgress` (`onProgressUpdate`),
  `deliverError` (`onError`). `executeOnMainThread` static -> new `private static final LoggerUtils
  STATIC_LOGGER`. `removeObserver`/`addObserver` (already main-dispatched) inside `safeRun`.
- **`executeInBackground`.** `SHARED_EXECUTOR.execute(() -> { try { task.runInBackground(); }
  catch (Throwable) { STATIC_LOGGER.error(...); } })`. `CrashLogWriter` self-contains; no recursion.
- **Restore interrupt.** `executeOnMainThreadAndWait`/`executeInBackgroundAndWait`: split
  `catch(TimeoutException|InterruptedException)`; on `InterruptedException` `future.cancel(true)` +
  `Thread.currentThread().interrupt()` + rethrow; `TimeoutException` unchanged. (`future.get` clears flag.)
- **`executor.submit(futureTask)` -> `executor.execute(futureTask)`.** `FutureTask` IS `Runnable`;
  no outer `FutureTask` wrapper; `futureTask.cancel(true)` unaffected; still `RejectedExecutionException`
  catch. 

## Deliberately NOT changed (honest)
- `deliverError` condition (`currentRun==run && !run.cancelled`) + `handleTimeout` flags
  (instance `cancelled.set(true)`, `run.timedOut`, NOT `run.cancelled`). Prior session says timeout
  error delivers unless `cancel()`. Adding `!timedOut` would BREAK timeout delivery. Reviewed; not a proven bug.
- `timeoutMs==0`=no-timeout; `ExecutionException` propagation; `observeLifecycle` strong-capture;
  bounded pool; `executeInBackground` `RejectedExecutionException`; no `shutdown()`; no `@MainThread` everywhere.

## Verified
`./gradlew :app:compileDebugJavaWithJavac --offline` BUILD SUCCESSFUL. No tests; runtime threading
not verified. `git status`: my `M ThreadTask`; `M ClipboardHelper` is external (untouched); HEAD `1afc4f0`.

## Open
Review items 5-9 from `log/2026-12-02-threadtask-audit-and-fix.md` family + my `no edits` list remain.
C1-style callback safety now addressed; not formally proven. No tests.

## Commits
None by me. Concurrent user commits observed (`1afc4f0`, `24cf8f5`, `d3af46a`).
