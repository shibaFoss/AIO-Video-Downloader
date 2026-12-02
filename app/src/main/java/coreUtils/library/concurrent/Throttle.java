package coreUtils.library.concurrent;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import coreUtils.library.process.LoggerUtils;

public final class Throttle {

  private static final LoggerUtils logger = LoggerUtils.from(Throttle.class);

  private final long intervalMs;
  @NonNull private final Handler handler;
  private long lastRunMs;

  public Throttle(long intervalMs) {
    this(intervalMs, new Handler(Looper.getMainLooper()));
  }

  public Throttle(long intervalMs, @NonNull Handler handler) {
    this.intervalMs = Math.max(0, intervalMs);
    this.handler = handler;
  }

  public synchronized void trigger(@NonNull Runnable action) {
    long now = System.currentTimeMillis();
    long elapsed = now - lastRunMs;
    if (elapsed >= intervalMs) {
      lastRunMs = now;
      logger.debug("trigger",
        "Triggering throttle immediately, interval=" + intervalMs + "ms");
      handler.post(action);
    } else {
      logger.debug("trigger",
        "Throttling action, posting delayed by " + (intervalMs - elapsed) + "ms");
      handler.postDelayed(() -> {
        synchronized (this) { lastRunMs = System.currentTimeMillis(); }
        action.run();
      }, intervalMs - elapsed);
    }
  }
}
