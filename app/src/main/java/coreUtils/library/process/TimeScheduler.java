package coreUtils.library.process;

import android.os.CountDownTimer;

import androidx.annotation.NonNull;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;

import java.util.concurrent.atomic.AtomicReference;

public final class TimeScheduler {
	
	private static final LoggerUtils logger = LoggerUtils.from(TimeScheduler.class);
	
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
	
	public interface OnTaskFinishListener {
		void afterDelay();
	}
}