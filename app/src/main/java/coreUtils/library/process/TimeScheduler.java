package coreUtils.library.process;

import android.os.CountDownTimer;
import android.os.Looper;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import com.tubeaio.R;

public final class TimeScheduler {

	private static final LoggerUtils logger = LoggerUtils.from(TimeScheduler.class);

	private TimeScheduler() {}

	/**
	 * Schedule `listener.afterDelay()` after `timeInMillis`, auto-cancelled if `lifecycleOwner`
	 * is destroyed. Returns a {@link Cancellable} to cancel explicitly. `timeInMillis` must be > 0.
	 *
	 * Main thread only: `CountDownTimer` needs a `Looper`, and `LifecycleRegistry` requires main.
	 */
	@NonNull
	@MainThread
	public static Cancellable runDelayed(long timeInMillis,
	                                     @NonNull LifecycleOwner lifecycleOwner,
	                                     @NonNull OnTaskFinishListener listener) {
		requireMainThread();
		if (timeInMillis <= 0) {
			throw new IllegalArgumentException("timeInMillis must be > 0, was " + timeInMillis);
		}

		logger.debug("Delay started: " + timeInMillis + "ms");
		ScheduledTask task = new ScheduledTask(lifecycleOwner, listener);
		task.start(timeInMillis);
		return task;
	}

	@MainThread
	public static void cancelTimer(@Nullable CountDownTimer timer) {
		if (timer == null) return;
		try {
			timer.cancel();
			logger.debug("Timer cancelled");
		} catch (RuntimeException error) {
			logger.error("Error while cancelling timer", error);
		}
	}

	/** A handle to cancel a scheduled task. */
	public interface Cancellable {
		void cancel();
	}

	public interface OnTaskFinishListener {
		void afterDelay();
	}

	private static void requireMainThread() {
		if (Looper.myLooper() != Looper.getMainLooper()) {
			throw new IllegalStateException("TimeScheduler must be called on the main thread");
		}
	}

	private static void removeObserverQuietly(@NonNull LifecycleOwner owner,
	                                          @NonNull DefaultLifecycleObserver observer) {
		try {
			owner.getLifecycle().removeObserver(observer);
		} catch (RuntimeException error) {
			logger.error("Error removing lifecycle observer", error);
		}
	}

	private static final class ScheduledTask implements Cancellable, DefaultLifecycleObserver {

		@NonNull private final LifecycleOwner owner;
		@NonNull private final AtomicReference<OnTaskFinishListener> pending;
		@NonNull private final AtomicReference<CountDownTimer> timerRef = new AtomicReference<>();
		@NonNull private final AtomicBoolean cancelled = new AtomicBoolean(false);

		ScheduledTask(@NonNull LifecycleOwner owner, @NonNull OnTaskFinishListener listener) {
			this.owner = owner;
			this.pending = new AtomicReference<>(listener);
		}

		void start(long timeInMillis) {
			// Construct + populate + register FIRST; start() LAST (C2 ordering).
			CountDownTimer timer = new CountDownTimer(timeInMillis, timeInMillis) {
				@Override
				public void onTick(long millisUntilFinished) {
					logger.debug("Delay in progress: " + millisUntilFinished + "ms");
				}

				@Override
				public void onFinish() {
					handleFinish();
				}
			};

			timerRef.set(timer);

			Lifecycle.State state = owner.getLifecycle().getCurrentState();
			logger.debug("Lifecycle state: " + state);

			if (state == Lifecycle.State.DESTROYED) {
				cancel();          // don't addObserver, don't start
				return;
			}

			owner.getLifecycle().addObserver(this);
			timer.start();         // start last
		}

		private void handleFinish() {
			OnTaskFinishListener actualListener = pending.getAndSet(null);
			if (actualListener != null) {
				logger.debug("Delay finished, executing listener.");
				try {
					actualListener.afterDelay();
				} catch (RuntimeException error) {   // C1: don't let a listener crash the app
					logger.error("OnTaskFinishListener threw", error);
				} finally {
					onSettled();
				}
			} else {
				logger.warning("Delay finished, but listener was already released.");
				onSettled();
			}
		}

		private void onSettled() {
			timerRef.getAndSet(null);
			removeObserverQuietly(owner, this);
		}

		@Override
		public void cancel() {
			if (!cancelled.compareAndSet(false, true)) {
				// still release everything defensively
			}
			CountDownTimer running = timerRef.getAndSet(null);
			cancelTimer(running);
			pending.set(null);
			removeObserverQuietly(owner, this);
		}

		@Override
		public void onDestroy(@NonNull LifecycleOwner owner) {
			cancel();
			logger.debug("Timer observer: Lifecycle destroyed, timer cleaned up.");
		}
	}
}
