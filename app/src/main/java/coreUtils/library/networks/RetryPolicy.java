package coreUtils.library.networks;

import androidx.annotation.NonNull;

public final class RetryPolicy {
	
	private final int maxAttempts;
	private final long baseDelayMs;
	private final long maxDelayMs;
	@NonNull
	private final Backoff backoff;
	
	public RetryPolicy(int maxAttempts,
	                   long baseDelayMs,
	                   long maxDelayMs,
	                   @NonNull Backoff backoff) {
		this.maxAttempts = Math.max(1, maxAttempts);
		this.baseDelayMs = Math.max(0, baseDelayMs);
		this.maxDelayMs = Math.max(0, maxDelayMs);
		this.backoff = backoff;
	}
	
	@NonNull
	public static RetryPolicy exponential(int maxAttempts,
	                                      long baseDelayMs,
	                                      long maxDelayMs) {
		return new RetryPolicy(maxAttempts,
			baseDelayMs, maxDelayMs,
			Backoff.EXPONENTIAL);
	}
	
	@NonNull
	public static RetryPolicy fixed(int maxAttempts, long delayMs) {
		return new RetryPolicy(maxAttempts, delayMs, delayMs, Backoff.FIXED);
	}
	
	public boolean shouldRetry(int attempt) {
		return attempt < maxAttempts - 1;
	}
	
	public long delayMs(int attempt) {
		return backoff.delayMs(baseDelayMs, attempt, maxDelayMs);
	}
	
	public int maxAttempts() {return maxAttempts;}
}
