package coreUtils.library.concurrent;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import coreUtils.library.process.LoggerUtils;

public final class Debounce {

  private static final LoggerUtils logger = LoggerUtils.from(Debounce.class);

  private final long delayMs;
  @NonNull private final Runnable action;
  @NonNull private final Handler handler;
  @NonNull private final Runnable wrapper;

  public Debounce(long delayMs,
                  @NonNull Runnable action) {
    this(delayMs, action, new Handler(Looper.getMainLooper()));
  }

  public Debounce(long delayMs,
                  @NonNull Runnable action,
                  @NonNull Handler handler) {
    this.delayMs = Math.max(0, delayMs);
    this.action = action;
    this.handler = handler;
    this.wrapper = action;
  }

  public void trigger() {
    logger.debug("trigger", "Triggering debounce with delay: " + delayMs + "ms");
    handler.removeCallbacks(wrapper);
    handler.postDelayed(wrapper, delayMs);
  }

  public void cancel() {
    logger.debug("cancel", "Cancelling debounce");
    handler.removeCallbacks(wrapper);
  }

  @NonNull
  public Runnable action() {
    return action;
  }
}
