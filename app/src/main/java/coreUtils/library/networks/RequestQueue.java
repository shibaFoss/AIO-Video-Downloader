package coreUtils.library.networks;

import androidx.annotation.NonNull;

import coreUtils.library.concurrent.RateLimiter;
import coreUtils.library.process.ThreadTask;

public final class RequestQueue {
	
	@NonNull
	private final RateLimiter rateLimiter;
	
	public RequestQueue(long minIntervalMs) {
		this.rateLimiter = new RateLimiter(minIntervalMs);
	}
	
	public void submit(@NonNull Runnable request) {
		ThreadTask.executeInBackground(() -> {
			while (!rateLimiter.tryAcquire()) {
				try {
					Thread.sleep(rateLimiter.millisUntilNext());
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					return;
				}
			}
			request.run();
		});
	}
}
