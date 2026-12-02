package coreUtils.library.networks;

public enum Backoff {
	FIXED,
	LINEAR,
	EXPONENTIAL;
	
	public long delayMs(long baseDelayMs, int attempt, long maxDelayMs) {
		if (attempt < 0) attempt = 0;
		long base = Math.max(0, baseDelayMs);
		long delay = switch (this) {
			case FIXED -> base;
			case LINEAR -> base * (attempt + 1);
			default -> {
				long shifted = base * (1L << Math.min(attempt, 30));
				yield shifted < 0 ? maxDelayMs : shifted;
			}
		};
		return Math.max(0, Math.min(delay, maxDelayMs));
	}
}
