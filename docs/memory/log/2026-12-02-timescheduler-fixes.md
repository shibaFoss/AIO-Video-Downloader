# 2026-12-02 — TimeScheduler ticket + fixes

Audited `coreUtils.library.process.TimeScheduler` (zero callers in-tree; `final` all-static).
Created tracker tickets + implemented fixes. (Separate session from CrashLogWriter work; user
committed that session concurrently.)

## Tickets (local tracker, `.scratch/time-scheduler/issues/`, gitignored; canonical `Status:`)
- `.scratch/time-scheduler/issues/01-listener-exception-crash.md` … `09-missing-nullable-annotations.md`
  `Status: ready-for-agent`, numbered from 01, **one file per ticket**. Each `## Comments` records
  the fix. Mapping: 01=C1, 02=C2(+M1), 03=C3, 04=H1, 05=H2(+M2/M4), 06=M5, 07=L1, 08=L2, 09=L3.

## What was done (`TimeScheduler.java`, rewritten, tabs)
- **C1:** `onFinish` `try { afterDelay(); } catch (RuntimeException) { logger.error } finally {
  onSettled(); }`; `onSettled` can't throw (`removeObserverQuietly`); no listener-crash.
- **C2:** timer constructed WITHOUT `start()`; `timerRef` set; `state` read; `DESTROYED`→`cancel()`
  + no `addObserver` + no `start` + `timerRef` reset; else `addObserver`, **`timer.start()` last**.
- **C3:** `@MainThread` + `requireMainThread()` (`Looper.myLooper()==Looper.getMainLooper()`);
  `CountDownTimer` created/started/cancelled on main; `Lifecycle` calls on main.
- **H1:** `long timeInMillis`; `IllegalArgumentException` if `<=0`; `countDownInterval==timeInMillis>0`.
- **H2:** `runDelayed` returns **`Cancellable`**; `cancel()` = `timer.cancel()` + `pending.set(null)`
  + `removeObserver`, idempotent; `@Nullable cancelTimer`. New `ScheduledTask implements Cancellable,
  DefaultLifecycleObserver`; `pending.getAndSet(null)`.
- **M5:** `cancelTimer` narrowed `RuntimeException`, null-check, `@Nullable`, not `Error`;
  `removeObserver` wrapped.
- **L1:** `private TimeScheduler(){}`. **L2:** `import com.tubeaio.R;`. **L3:** `@Nullable`.
- Kept `logger`, `OnTaskFinishListener`, tab indent; `onDestroy`→`cancel()`. `cancelTimer`
  `@MainThread`.

## Verification
`./gradlew :app:compileDebugJavaWithJavac --offline` **BUILD SUCCESSFUL** (two documented non-fatal
notices). No tests; **runtime threading/AndroidX semantics reasoned, not runtime-tested**; `androidx.
lifecycle` `LifecycleRegistry` main-thread + `CountDownTimer` `Looper` behavior is platform-version
dependent and there are zero callers to verify against.

## Decisions (with reason)
- Minimal-in-spirit rewrite of the small class; no new executor; `CountDownTimer` retained.
- `cancelled` `AtomicBoolean` + `pending`/`timerRef` `AtomicReference`. `cancel()` idempotent.
  Option B applied (user): `if (!cancelled.compareAndSet(false, true)) return;`. Note `cancelled`
  means "cancel() invoked", NOT "settled": `onSettled`/`onFinish` don't set it; natural finish
  still releases + cancel-after-finish is harmless; `onFinish` relies on `timer.cancel()` +
  `pending.getAndSet(null)`, not `cancelled`. (A previous draft had a no-op empty `if`; removed.)
  Trade: `cancelled` set before releasing; `removeObserverQuietly` swallows -> repeat `cancel()`
  returns early and won't retry `removeObserver`; safe under `@MainThread` + AndroidX. 
  `onSettled` + `cancel` both `removeObserver`.
- `removeObserver` from `onDestroy`/`onSettled` kept (AndroidX tolerates; original did it).
- One ticket per bug (tracker: never a combined tickets file).

## Open items
- `TimeScheduler` still **zero callers**; can't verify callers are main-thread; `@MainThread`/
  `requireMainThread` is the guard.
- C3 runtime verification pending on target AndroidX Lifecycle version + device.
- `.scratch/` gitignored tickets not durable until promoted to `docs/works/`.

## Commits
None by me; user is committing concurrently (HEAD `5dc764b` observed; `ShareDispatcher` also
modified externally, untouched).
