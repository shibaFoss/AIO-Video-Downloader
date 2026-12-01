package coreUtils.library.process;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import java.lang.ref.WeakReference;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public final class ThreadTask<TaskResult, ProgressType> {
	
	private static final Handler UI_HANDLER = new Handler(Looper.getMainLooper());
	private static final ExecutorService SHARED_EXECUTOR;
	
	static {
		int threadPoolSize = Math.max(2, Runtime.getRuntime().availableProcessors());
		SHARED_EXECUTOR = Executors.newFixedThreadPool(threadPoolSize);
	}
	
	private final LoggerUtils logger = LoggerUtils.from(getClass());
	private final AtomicBoolean cancelled = new AtomicBoolean(false);
	private BackgroundTask<TaskResult, ProgressType> backgroundTask;
	private ResultTask<TaskResult> resultTask;
	private ProgressUpdateTask<ProgressType> progressTask;
	private ErrorTask errorTask;
	private boolean callbacksReleased = false;
	private ExecutorService executorService;
	private FutureTask<?> backgroundFutureTask;
	private TaskResult result;
	private long maxExecutionTimeMs = 0;
	private Runnable timeoutRunnable;
	private DefaultLifecycleObserver lifecycleObserver;
	private WeakReference<LifecycleOwner> lifecycleOwnerRef;
	
	public static void executeOnMainThread(@NonNull UITask task) {
		if (Looper.getMainLooper().isCurrentThread()) {
			task.runOnUIThread();
		} else {
			UI_HANDLER.post(task::runOnUIThread);
		}
	}
	
	public static void executeInBackground(@NonNull BackgroundTaskNoResult task) {
		SHARED_EXECUTOR.execute(task::runInBackground);
	}
	
	public static <T> T executeOnMainThreadAndWait(
		@NonNull Callable<T> task, long timeoutMs) throws Exception {
		if (Looper.getMainLooper().isCurrentThread()) {
			throw new IllegalStateException(
				"executeOnMainThreadAndWait must not be called from the main thread. "
					+ "Use executeInBackgroundAndWait or executeOnMainThread "
					+ "(fire-and-forget) instead.");
		}
		FutureTask<T> future = new FutureTask<>(task);
		UI_HANDLER.post(future);
		return timeoutMs > 0
			? future.get(timeoutMs, TimeUnit.MILLISECONDS)
			: future.get();
	}
	
	public static <T> T executeOnMainThreadAndWait(
		@NonNull Callable<T> task) throws Exception {
		return executeOnMainThreadAndWait(task, 0);
	}
	
	public static <T> T executeInBackgroundAndWait(
		@NonNull Callable<T> task, long timeoutMs) throws Exception {
		Future<T> future = SHARED_EXECUTOR.submit(task);
		return timeoutMs > 0
			? future.get(timeoutMs, TimeUnit.MILLISECONDS)
			: future.get();
	}
	
	public static <T> T executeInBackgroundAndWait(
		@NonNull Callable<T> task) throws Exception {
		return executeInBackgroundAndWait(task, 0);
	}
	
	public void observeLifecycle(@NonNull LifecycleOwner owner) {
		LifecycleOwner previousOwner =
			lifecycleOwnerRef != null ? lifecycleOwnerRef.get() : null;
		
		if (previousOwner != null && lifecycleObserver != null) {
			previousOwner.getLifecycle().removeObserver(lifecycleObserver);
		}
		
		lifecycleOwnerRef = new WeakReference<>(owner);
		lifecycleObserver = new DefaultLifecycleObserver() {
			@Override
			public void onDestroy(@NonNull LifecycleOwner owner) {
				cancel();
				owner.getLifecycle().removeObserver(this);
				lifecycleObserver = null;
				lifecycleOwnerRef = null;
				logger.debug("ThreadTask auto-cancelled by lifecycle.");
			}
		};
		
		owner.getLifecycle().addObserver(lifecycleObserver);
	}
	
	public void start() {
		if (backgroundFutureTask != null && !backgroundFutureTask.isDone()) {
			logger.warning("Task already running");
			return;
		}
		
		final BackgroundTask<TaskResult, ProgressType> taskInstance = backgroundTask;
		if (taskInstance == null) {
			logger.error("Cannot start: BackgroundTask is null.");
			return;
		}
		
		cancelInternal(false);
		cancelled.set(false);
		result = null;
		
		if (maxExecutionTimeMs > 0) {
			timeoutRunnable = () -> {
				if (!cancelled.get()) {
					logger.warning("Task timed out. Cancelling...");
					String message = "Task timeout after " + maxExecutionTimeMs + " ms";
					RuntimeException timeoutException = new RuntimeException(message);
					deliverError(timeoutException);
					UI_HANDLER.post(this::cancel);
				}
			};
			
			UI_HANDLER.postDelayed(timeoutRunnable, maxExecutionTimeMs);
		}
		
		Runnable taskRunnable = () -> {
			try {
				if (cancelled.get()) return;
				result = taskInstance.runInBackground(progress -> {
					if (!cancelled.get()) {
						deliverProgress(progress);
					}
				});
				
				if (!cancelled.get()) {
					deliverResult();
				}
				
			} catch (Exception error) {
				logger.error("ThreadTask execution failed.", error);
				if (!cancelled.get()) {
					deliverError(error);
				}
			} finally {
				cleanupTimeout();
			}
		};
		
		ExecutorService executor = executorService != null
			? executorService : SHARED_EXECUTOR;
		
		backgroundFutureTask = new FutureTask<>(taskRunnable, null);
		executor.submit(backgroundFutureTask);
	}
	
	private void deliverResult() {
		UI_HANDLER.post(() -> {
			if (cancelled.get()) return;
			ResultTask<TaskResult> task = resultTask;
			if (task != null) {
				task.onResult(result);
			} else if (callbacksReleased) {
				logger.warning("Result callback was released before it could run.");
			}
			releaseCallbacks();
		});
	}
	
	private void deliverProgress(ProgressType progress) {
		UI_HANDLER.post(() -> {
			if (cancelled.get()) return;
			ProgressUpdateTask<ProgressType> task = progressTask;
			if (task != null) {
				task.onProgressUpdate(progress);
			} else if (callbacksReleased) {
				logger.warning("Progress callback was released before it could run.");
			}
		});
	}
	
	private void deliverError(@NonNull Throwable error) {
		UI_HANDLER.post(() -> {
			ErrorTask task = errorTask;
			if (task != null) {
				task.onError(error);
			} else if (callbacksReleased) {
				logger.warning("Error callback was released before it could run.");
			}
			releaseCallbacks();
		});
	}
	
	public void cancel() {
		cancelInternal(true);
	}
	
	private void cancelInternal(boolean clearCallbacks) {
		cancelled.set(true);
		
		if (backgroundFutureTask != null) {
			backgroundFutureTask.cancel(true);
			backgroundFutureTask = null;
		}
		
		cleanupTimeout();
		result = null;
		
		if (clearCallbacks) {
			backgroundTask = null;
			releaseCallbacks();
		}
	}
	
	private void releaseCallbacks() {
		resultTask = null;
		progressTask = null;
		errorTask = null;
		callbacksReleased = true;
	}
	
	private void cleanupTimeout() {
		if (timeoutRunnable != null) {
			UI_HANDLER.removeCallbacks(timeoutRunnable);
			timeoutRunnable = null;
		}
	}
	
	public boolean isCancelled() {
		return cancelled.get();
	}
	
	public void setBackgroundTask(@Nullable BackgroundTask<TaskResult, ProgressType> task) {
		this.backgroundTask = task;
	}
	
	public void setResultTask(@Nullable ResultTask<TaskResult> task) {
		this.resultTask = task;
		this.callbacksReleased = false;
	}
	
	public void setProgressUpdateTask(@Nullable ProgressUpdateTask<ProgressType> task) {
		this.progressTask = task;
		this.callbacksReleased = false;
	}
	
	public void setErrorTask(@Nullable ErrorTask task) {
		this.errorTask = task;
		this.callbacksReleased = false;
	}
	
	public void setMaxExecutionTimeMs(long ms) {
		this.maxExecutionTimeMs = ms;
	}
	
	public void setExecutorService(@NonNull ExecutorService executorService) {
		this.executorService = executorService;
	}
	
	public interface BackgroundTask<Result, Progress> {
		Result runInBackground(@NonNull ProgressCallback<Progress> callback);
	}
	
	public interface ResultTask<Result> {
		void onResult(Result result);
	}
	
	public interface ProgressUpdateTask<Progress> {
		void onProgressUpdate(Progress progress);
	}
	
	public interface ProgressCallback<Progress> {
		void onProgress(Progress progress);
	}
	
	public interface ErrorTask {
		void onError(@NonNull Throwable error);
	}
	
	public interface UITask {
		void runOnUIThread();
	}
	
	public interface BackgroundTaskNoResult {
		void runInBackground();
	}
	
	public static class Builder<JobResult, ProgressType> {
		
		private BackgroundTask<JobResult, ProgressType> backgroundTask;
		private ResultTask<JobResult> resultTask;
		private ProgressUpdateTask<ProgressType> progressTask;
		private ErrorTask errorTask;
		private ExecutorService executorService;
		private LifecycleOwner lifecycleOwner;
		private long timeoutMs;
		
		public Builder<JobResult, ProgressType> withBackgroundTask(
			BackgroundTask<JobResult, ProgressType> task) {
			this.backgroundTask = task;
			return this;
		}
		
		public Builder<JobResult, ProgressType> withResultTask(ResultTask<JobResult> task) {
			this.resultTask = task;
			return this;
		}
		
		public Builder<JobResult, ProgressType> withProgressTask(
			ProgressUpdateTask<ProgressType> task) {
			this.progressTask = task;
			return this;
		}
		
		public Builder<JobResult, ProgressType> withErrorTask(ErrorTask task) {
			this.errorTask = task;
			return this;
		}
		
		public Builder<JobResult, ProgressType> withExecutor(ExecutorService executor) {
			this.executorService = executor;
			return this;
		}
		
		public Builder<JobResult, ProgressType> withLifecycle(LifecycleOwner owner) {
			this.lifecycleOwner = owner;
			return this;
		}
		
		public Builder<JobResult, ProgressType> withTimeout(long timeoutMs) {
			this.timeoutMs = timeoutMs;
			return this;
		}
		
		public ThreadTask<JobResult, ProgressType> build() {
			ThreadTask<JobResult, ProgressType> task = new ThreadTask<>();
			task.setBackgroundTask(backgroundTask);
			task.setResultTask(resultTask);
			task.setProgressUpdateTask(progressTask);
			task.setErrorTask(errorTask);
			task.setMaxExecutionTimeMs(timeoutMs);
			
			if (executorService != null) {
				task.setExecutorService(executorService);
			}
			
			if (lifecycleOwner != null) {
				task.observeLifecycle(lifecycleOwner);
			}
			
			return task;
		}
	}
}