# threadtask-audit-and-fix

Session of 2026-12-02: reviewed external and manual audit iterations on
`coreUtils/library/process/ThreadTask.java`, then implemented and verified the fixes on top of
the clean baseline.

## Objective

Audit `ThreadTask.java` for concurrency, lifecycle, timeout, executor, and error-handling bugs,
fix them while preserving existing public APIs and repo conventions, and verify the debug build.

## What was done

- **Audited `ThreadTask.java` against all callers** (`Vid2AudioConverter`, `AppDirsValidator`,
  `ViewsUtility`, `TextViewsUtils`): confirmed that `Vid2AudioConverter` was compensating for
  missing `DESTROYED`-owner handling, `AppDirsValidator` reuses a `static final ThreadTask`
  instance, and `ThreadTask` still swallowed `Throwable` (`Error`) values (open item 10).
- **Fixed `ThreadTask.java`** (tab-indented, 0 Javadoc/inline comments per `conventions.md`):
  - Replaced shared mutable `result` and `timeoutRunnable` fields with a per-run `RunState`
    (`cancelled`, `timedOut`, `terminated`, `timeoutRunnable`) guarded by `stateLock`.
  - Passed `taskResult` directly to `deliverResult(run, taskResult)` and gated
    `deliverProgress` / `deliverResult` / `deliverError` on `currentRun == run` and `cancelled`
    (plus `timedOut` for progress/result), stopping stale queued UI runnables from cross-talking
    on task reuse or logging spurious release warnings after cancellation.
  - Changed `runBackgroundWork` to catch `Throwable` rather than `Exception` so `Error`
    failures log at `error` level, clean up resources, call `onError`, and release callbacks;
    gated error logging behind `cancelled`/`timedOut`/`terminated`/interrupted checks so
    intentional stops log at `debug` level instead.
  - Fixed `LifecycleObserver` retention and off-main-thread crashes by clearing observer fields
    under `stateLock` and dispatching `addObserver`/`removeObserver` to `UI_HANDLER` via
    `executeOnMainThread`, plus tracking `lifecycleDestroyed` when `observeLifecycle` receives
    an already-`DESTROYED` owner.
  - Replaced `Executors.newFixedThreadPool` in `SHARED_EXECUTOR` with a cached daemon
    `ThreadPoolExecutor` (`0` to `Integer.MAX_VALUE`, 60s keep-alive, `SynchronousQueue`) so
    nested `executeInBackgroundAndWait` calls cannot deadlock and rejected tasks never run on
    the UI caller thread.
  - Added `timeoutMs < 0` validation (`IllegalArgumentException`) and `future.cancel(true)`
    (plus `UI_HANDLER.removeCallbacks(future)` on the main-thread variant) on both
    `TimeoutException` and `InterruptedException` in `executeOnMainThreadAndWait` and
    `executeInBackgroundAndWait`.
- **Verified**: `./gradlew :app:compileDebugJavaWithJavac --offline` → `BUILD SUCCESSFUL in 1s`
  after the final edit; `grep -rn '/\*\*' ThreadTask.java` confirmed 0 Javadoc blocks.

## Decisions

- **Cached daemon `ThreadPoolExecutor` (`SynchronousQueue`) over `CallerRunsPolicy`:** A
  caller-runs fallback on a UI-originated `start()` / `executeInBackground()` call would run
  background work synchronously on the Android main thread; an unbounded cached pool avoids both
  main-thread execution and nested `executeInBackgroundAndWait` deadlocks.
- **Main-thread dispatch for `Lifecycle` observer add/remove:** AndroidX `LifecycleRegistry`
  throws `IllegalStateException` when `addObserver`/`removeObserver` runs off the main thread,
  so worker-thread completion or background `cancel()` must clear references under `stateLock`
  and post the `Lifecycle` mutation to `UI_HANDLER`.
- **Separate `run.timedOut` and `run.cancelled` flags inside `RunState`:** Both set
  `ThreadTask.isCancelled()` to `true` for polling callers (like `Vid2AudioConverter`), while
  allowing `deliverError` to still deliver the timeout `RuntimeException` unless `cancel()`
  was explicitly called afterward.
- **`deliverProgress` checks `cancelled`/`timedOut` rather than `terminated`:** Because
  `runBackgroundWork` sets `terminated` immediately after `runInBackground` returns, checking
  `terminated` in the queued UI progress runnable would drop a final `onProgress(100)` posted
  just before `return`.

## Verified facts

- `./gradlew :app:compileDebugJavaWithJavac --offline` passes (`BUILD SUCCESSFUL`) after the
  `ThreadTask.java` fixes.
- `ThreadTask` now catches `Throwable` in `runBackgroundWork`, isolates runs via `RunState`,
  and dispatches `Lifecycle` observer attach/detach onto the main thread (`conventions.md`
  updated; open item 10 closed).

## Open items

Closed open item 10 (`ThreadTask` `Exception` vs `Throwable`). Open items 1–9 remain in
`docs/memory/INDEX.md`.

## Commits

None by the agent. `app/src/main/java/coreUtils/library/process/ThreadTask.java` and the memory
files from this session are working-tree changes.
