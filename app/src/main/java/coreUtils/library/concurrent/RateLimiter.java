package coreUtils.library.concurrent;

import coreUtils.library.process.LoggerUtils;

public final class RateLimiter {

  private static final LoggerUtils logger = LoggerUtils.from(RateLimiter.class);

  private final long minIntervalMs;
  private long lastRunMs;

  public RateLimiter(long minIntervalMs) {
    this.minIntervalMs = Math.max(0, minIntervalMs);
  }

  public synchronized boolean tryAcquire() {
    long now = System.currentTimeMillis();
    if (now - lastRunMs >= minIntervalMs) {
      lastRunMs = now;
      logger.debug("tryAcquire", "Acquired successfully");
      return true;
    }
    logger.debug("tryAcquire", "Acquire denied by rate limit");
    return false;
  }

  public synchronized long millisUntilNext() {
    long wait = minIntervalMs - (System.currentTimeMillis() - lastRunMs);
    return Math.max(0, wait);
  }

  public synchronized void reset() {
    logger.debug("reset", "RateLimiter reset");
    lastRunMs = 0;
  }
}
