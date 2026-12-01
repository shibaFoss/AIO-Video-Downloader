package coreUtils.library.process;

import android.os.CountDownTimer;

import androidx.annotation.NonNull;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Utility class for scheduling delayed work that respects Android lifecycle
 * boundaries. Uses {@link CountDownTimer} under the hood and automatically
 * cancels pending callbacks when the bound {@link LifecycleOwner} is destroyed,
 * preventing deferred actions from firing against a dead UI.
 *
 * <p>Supports both a plain listener overload and a lifecycle-aware overload
 * that ties the delay to a component's lifecycle. Timers can also be canceled
 * explicitly via {@link #cancelTimer(CountDownTimer)}.
 *
 * <p>The class is {@code final} and exposes only static members, serving as a
 * stateless utility facade over the timer plumbing.
 *
 * @see OnTaskFinishListener
 * @see LifecycleOwner
 */
public final class TimeScheduler {

  private static final LoggerUtils logger = LoggerUtils.from(TimeScheduler.class);

  /**
   * Runs the given listener after a delay, tied to the supplied
   * {@link LifecycleOwner}. The timer is tracked in a reference so it can be
   * canceled from a {@link DefaultLifecycleObserver} if the owner is
   * destroyed before the delay elapses, preventing callbacks from firing on a
   * dead UI. Once the listener runs, the observer removes itself and the timer
   * reference is cleared. If the owner is already {@code DESTROYED} when this
   * is called, the timer is canceled immediately and the listener released.
   *
   * @param timeInMillis   The delay in milliseconds before the listener runs.
   * @param lifecycleOwner The owner whose lifecycle gates the delayed callback.
   * @param listener       The listener to invoke once the delay elapses.
   */
  public static void runDelayed(int timeInMillis,
                                @NonNull LifecycleOwner lifecycleOwner,
                                @NonNull OnTaskFinishListener listener) {
    logger.debug("Delay started: " + timeInMillis + "ms");
    final AtomicReference<OnTaskFinishListener> pending = new AtomicReference<>(listener);
    final AtomicReference<CountDownTimer> timerRef = new AtomicReference<>();

    final DefaultLifecycleObserver observer = new DefaultLifecycleObserver() {
      @Override
      public void onDestroy(@NonNull LifecycleOwner owner) {
        CountDownTimer running = timerRef.getAndSet(null);
        cancelTimer(running);
        pending.set(null);
        owner.getLifecycle().removeObserver(this);
        logger.debug("Timer observer: Lifecycle destroyed, timer cleaned up.");
      }
    };

    CountDownTimer timer = getCountDownTimer(timeInMillis, pending, () -> {
      timerRef.set(null);
      lifecycleOwner.getLifecycle().removeObserver(observer);
    });

    timerRef.set(timer);
    Lifecycle.State state = lifecycleOwner.getLifecycle().getCurrentState();
    logger.debug("Lifecycle state: " + state);

    if (state == Lifecycle.State.DESTROYED) {
      cancelTimer(timer);
      pending.set(null);
    } else {
      lifecycleOwner.getLifecycle().addObserver(observer);
    }
  }

  /**
   * Builds and starts a one-shot {@link CountDownTimer} that fires the listener
   * held in {@code pending} after the given delay. The listener is pulled with
   * {@code getAndSet(null)} so it runs at most once, even if the timer somehow
   * completes twice. After the listener runs — or if it was already released —
   * {@code onSettled} is invoked to let the caller cleanup its bookkeeping.
   * Listener exceptions are not swallowed; {@code onSettled} still runs in a
   * {@code finally} block.
   *
   * @param timeInMillis The delay in milliseconds, also used as the tick interval.
   * @param pending      Holder for the listener to invoke, cleared on fire.
   * @param onSettled    Cleanup callback invoked after the listener or on release.
   * @return The started timer, so the caller can cancel it if needed.
   */
  @NonNull
  private static CountDownTimer getCountDownTimer(
      int timeInMillis,
      @NonNull AtomicReference<OnTaskFinishListener> pending,
      @NonNull Runnable onSettled) {
    final CountDownTimer timer =
        new CountDownTimer(timeInMillis, timeInMillis) {
          @Override
          public void onTick(long millisUntilFinished) {
            logger.debug("Delay in progress: " + millisUntilFinished + "ms");
          }

          @Override
          public void onFinish() {
            OnTaskFinishListener actualListener = pending.getAndSet(null);
            if (actualListener != null) {
              logger.debug("Delay finished, executing listener.");
              try {
                actualListener.afterDelay();
              } finally {
                onSettled.run();
              }
            } else {
              logger.warning("Delay finished, but listener was already released.");
              onSettled.run();
            }
          }
        };

    timer.start();
    return timer;
  }

  /**
   * Cancels the given {@link CountDownTimer} if it is non-null, logging the
   * cancellation for debugging. Any exception thrown during cancellation is
   * caught and logged instead of propagated, so a failed cancel never
   * interrupts the caller.
   *
   * @param timer The timer to cancel, or {@code null} to do nothing.
   */
  public static void cancelTimer(CountDownTimer timer) {
    try {
      if (timer != null) {
        timer.cancel();
        logger.debug("Timer cancelled");
      }
    } catch (Exception error) {
      logger.error("Error while cancelling timer", error);
    }
  }

  /**
   * Callback interface invoked once a scheduled delay has elapsed. Used by
   * {@link TimeScheduler} to run work after a set amount of time, letting callers
   * defer an action without holding a reference to the underlying runnable.
   *
   * <p>Implementations receive no arguments, so any state they need should be
   * captured by the implementation itself.
   *
   * @see TimeScheduler
   */
  public interface OnTaskFinishListener {
    /**
     * Called after the scheduled delay has elapsed. Runs on the thread chosen
     * by the scheduler, so UI updates should be dispatched to the main thread
     * if necessary.
     */
    void afterDelay();
  }
}