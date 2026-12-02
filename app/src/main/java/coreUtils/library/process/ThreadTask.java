package coreUtils.library.process;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;

import java.lang.ref.WeakReference;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public final class ThreadTask<TaskResult, ProgressType> {
	
	private static final Handler UI_HANDLER = new Handler(Looper.getMainLooper());
	private static final long KEEP_ALIVE_SECONDS = 60L;
	private static final ExecutorService SHARED_EXECUTOR = createSharedExecutor();
	private static final LoggerUtils STATIC_LOGGER = LoggerUtils.from(ThreadTask.class);
	
	private static ExecutorService createSharedExecutor() {
		AtomicInteger threadCounter = new AtomicInteger(1);
		ThreadFactory threadFactory = runnable -> {
			Thread thread = new Thread(runnable, "ThreadTask-worker-" +
				threadCounter.getAndIncrement());
			thread.setDaemon(true);
			return thread;
		};
		return new ThreadPoolExecutor(
			0,
			Integer.MAX_VALUE,
			KEEP_ALIVE_SECONDS,
			TimeUnit.SECONDS,
			new SynchronousQueue<>(),
			threadFactory
		);
	}
	
	private static final class RunState {
		final AtomicBoolean cancelled = new AtomicBoolean(false);
		final AtomicBoolean timedOut = new AtomicBoolean(false);
		final AtomicBoolean terminated = new AtomicBoolean(false);
		Runnable timeoutRunnable;
	}
	
	private final Object stateLock = new Object();
	private final LoggerUtils logger = LoggerUtils.from(getClass());
	private final AtomicBoolean cancelled = new AtomicBoolean(false);
	private BackgroundTask<TaskResult, ProgressType> backgroundTask;
	private ResultTask<TaskResult> resultTask;
	private ProgressUpdateTask<ProgressType> progressTask;
	private ErrorTask errorTask;
	private boolean callbacksReleased = false;
	private boolean lifecycleDestroyed = false;
	private ExecutorService executorService;
	private FutureTask<?> backgroundFutureTask;
	private RunState currentRun;
	private long maxExecutionTimeMs = 0;
	private DefaultLifecycleObserver lifecycleObserver;
	private WeakReference<LifecycleOwner> lifecycleOwnerRef;
	
	public static void executeOnMainThread(@NonNull UITask task) {
		Runnable runnable = () -> safeRun(task::runOnUIThread, "executeOnMainThread");
		if (Looper.getMainLooper().isCurrentThread()) {
			runnable.run();
		} else {
			UI_HANDLER.post(runnable);
		}
	}
	
	private static void safeRun(@NonNull Runnable runnable, @NonNull String what) {
		try {
			runnable.run();
		} catch (RuntimeException error) {
			STATIC_LOGGER.error(what + " failed", error);
		}
	}
	
	public static void executeInBackground(@NonNull BackgroundTaskNoResult task) {
		SHARED_EXECUTOR.execute(() -> {
			try {
				task.runInBackground();
			} catch (Throwable error) {
				STATIC_LOGGER.error("executeInBackground failed", error);
			}
		});
	}
	
	public static <T> T executeOnMainThreadAndWait(
		@NonNull Callable<T> task, long timeoutMs) throws Exception {
		if (Looper.getMainLooper().isCurrentThread()) {
			throw new IllegalStateException(
				"executeOnMainThreadAndWait must not be called from the main thread. "
					+ "Use executeInBackgroundAndWait or executeOnMainThread "
					+ "(fire-and-forget) instead.");
		}
		if (timeoutMs < 0) {
			throw new IllegalArgumentException("timeoutMs must be >= 0");
		}
		FutureTask<T> future = new FutureTask<>(task);
		UI_HANDLER.post(future);
		try {
			return timeoutMs > 0
				? future.get(timeoutMs, TimeUnit.MILLISECONDS)
				: future.get();
		} catch (TimeoutException error) {
			future.cancel(true);
			UI_HANDLER.removeCallbacks(future);
			throw error;
		} catch (InterruptedException error) {
			future.cancel(true);
			UI_HANDLER.removeCallbacks(future);
			Thread.currentThread().interrupt();
			throw error;
		}
	}
	
	public static <T> T executeOnMainThreadAndWait(
		@NonNull Callable<T> task) throws Exception {
		return executeOnMainThreadAndWait(task, 0);
	}
	
	public static <T> T executeInBackgroundAndWait(
		@NonNull Callable<T> task, long timeoutMs) throws Exception {
		if (timeoutMs < 0) {
			throw new IllegalArgumentException("timeoutMs must be >= 0");
		}
		Future<T> future = SHARED_EXECUTOR.submit(task);
		try {
			return timeoutMs > 0
				? future.get(timeoutMs, TimeUnit.MILLISECONDS)
				: future.get();
		} catch (TimeoutException error) {
			future.cancel(true);
			throw error;
		} catch (InterruptedException error) {
			future.cancel(true);
			Thread.currentThread().interrupt();
			throw error;
		}
	}
	
	public static <T> T executeInBackgroundAndWait(
		@NonNull Callable<T> task) throws Exception {
		return executeInBackgroundAndWait(task, 0);
	}
	
	public void observeLifecycle(@NonNull LifecycleOwner owner) {
		LifecycleOwner previousOwner;
		DefaultLifecycleObserver previousObserver;
		DefaultLifecycleObserver newObserver = new DefaultLifecycleObserver() {
			@Override
			public void onDestroy(@NonNull LifecycleOwner destroyedOwner) {
				cancel();
				logger.debug("ThreadTask auto-cancelled by lifecycle.");
			}
		};
		
		synchronized (stateLock) {
			previousOwner = lifecycleOwnerRef != null ? lifecycleOwnerRef.get() : null;
			previousObserver = lifecycleObserver;
			lifecycleDestroyed = false;
			lifecycleOwnerRef = new WeakReference<>(owner);
			lifecycleObserver = newObserver;
		}
		
		if (previousOwner != null && previousObserver != null) {
			removeLifecycleObserver(previousOwner, previousObserver);
		}
		
		executeOnMainThread(() -> {
			synchronized (stateLock) {
				if (lifecycleObserver != newObserver) {
					return;
				}
			}
			if (owner.getLifecycle().getCurrentState() == Lifecycle.State.DESTROYED) {
				synchronized (stateLock) {
					if (lifecycleObserver == newObserver) {
						lifecycleObserver = null;
						lifecycleOwnerRef = null;
						lifecycleDestroyed = true;
					}
				}
				cancel();
				return;
			}
			owner.getLifecycle().addObserver(newObserver);
		});
	}
	
	public void start() {
		final BackgroundTask<TaskResult, ProgressType> taskInstance;
		final ExecutorService executor;
		final FutureTask<?> futureTask;
		final RunState run;
		
		synchronized (stateLock) {
			if (lifecycleDestroyed) {
				logger.debug("Cannot start: lifecycle owner is already destroyed.");
				return;
			}
			
			if (backgroundFutureTask != null && !backgroundFutureTask.isDone()) {
				logger.warning("Task already running");
				return;
			}
			
			taskInstance = this.backgroundTask;
			if (taskInstance == null) {
				logger.error("Cannot start: BackgroundTask is null.");
				return;
			}
			
			if (currentRun != null) {
				currentRun.cancelled.set(true);
				currentRun.terminated.set(true);
				cleanupTimeoutLocked(currentRun);
			}
			
			cancelled.set(false);
			run = new RunState();
			currentRun = run;
			
			long timeoutMs = this.maxExecutionTimeMs;
			if (timeoutMs > 0) {
				run.timeoutRunnable = () -> handleTimeout(run, timeoutMs);
				UI_HANDLER.postDelayed(run.timeoutRunnable, timeoutMs);
			}
			
			executor = this.executorService != null ? this.executorService : SHARED_EXECUTOR;
			futureTask = new FutureTask<>(() -> runBackgroundWork(taskInstance, run), null);
			this.backgroundFutureTask = futureTask;
		}
		
		try {
			executor.execute(futureTask);
		} catch (RuntimeException | Error submitError) {
			run.terminated.set(true);
			cleanupRunResources(run);
			throw submitError;
		}
	}
	
	private void runBackgroundWork(
		@NonNull BackgroundTask<TaskResult, ProgressType> taskInstance,
		@NonNull RunState run) {
		try {
			if (run.cancelled.get() || run.timedOut.get() || run.terminated.get() ||
				Thread.currentThread().isInterrupted()) {
				if (run.terminated.compareAndSet(false, true)) {
					cleanupRunResources(run);
					releaseCallbacksIfCurrent(run);
				}
				return;
			}
			
			TaskResult taskResult = taskInstance.runInBackground(progress -> {
				if (!run.cancelled.get() && !run.timedOut.get() && !run.terminated.get()) {
					deliverProgress(run, progress);
				}
			});
			
			if (run.cancelled.get() || run.timedOut.get() ||
				Thread.currentThread().isInterrupted()) {
				if (run.terminated.compareAndSet(false, true)) {
					cleanupRunResources(run);
					releaseCallbacksIfCurrent(run);
				}
				return;
			}
			
			if (run.terminated.compareAndSet(false, true)) {
				cleanupRunResources(run);
				deliverResult(run, taskResult);
			}
		} catch (Throwable error) {
			if (run.cancelled.get() || run.timedOut.get() || run.terminated.get() ||
				Thread.currentThread().isInterrupted()) {
				if (run.terminated.compareAndSet(false, true)) {
					cleanupRunResources(run);
					releaseCallbacksIfCurrent(run);
				}
				logger.debug("ThreadTask stopped during execution.");
				return;
			}
			logger.error("ThreadTask execution failed.", error);
			if (run.terminated.compareAndSet(false, true)) {
				cleanupRunResources(run);
				deliverError(run, error);
			}
		}
	}
	
	private void handleTimeout(@NonNull RunState run, long timeoutMs) {
		FutureTask<?> futureToCancel;
		synchronized (stateLock) {
			if (currentRun != run || run.cancelled.get() ||
				!run.terminated.compareAndSet(false, true)) {
				return;
			}
			run.timedOut.set(true);
			cancelled.set(true);
			run.timeoutRunnable = null;
			futureToCancel = backgroundFutureTask;
			backgroundFutureTask = null;
		}
		
		logger.warning("Task timed out. Cancelling...");
		if (futureToCancel != null) {
			futureToCancel.cancel(true);
		}
		detachLifecycleObserver();
		deliverError(run, new RuntimeException("Task timeout after " + timeoutMs + " ms"));
	}
	
	private void deliverResult(@NonNull RunState run, @Nullable TaskResult taskResult) {
		UI_HANDLER.post(() -> {
			ResultTask<TaskResult> task;
			boolean wasReleased;
			synchronized (stateLock) {
				if (currentRun != run || run.cancelled.get() || run.timedOut.get()) {
					return;
				}
				task = resultTask;
				wasReleased = callbacksReleased;
				releaseCallbacksLocked();
			}
			if (task != null) {
				safeRun(() -> task.onResult(taskResult), "onResult");
			} else if (wasReleased) {
				logger.warning("Result callback was released before it could run.");
			}
		});
	}
	
	private void deliverProgress(@NonNull RunState run, @Nullable ProgressType progress) {
		UI_HANDLER.post(() -> {
			ProgressUpdateTask<ProgressType> task;
			boolean wasReleased;
			synchronized (stateLock) {
				if (currentRun != run || run.cancelled.get() || run.timedOut.get()) {
					return;
				}
				task = progressTask;
				wasReleased = callbacksReleased;
			}
			if (task != null) {
				safeRun(() -> task.onProgressUpdate(progress), "onProgressUpdate");
			} else if (wasReleased) {
				logger.warning("Progress callback was released before it could run.");
			}
		});
	}
	
	private void deliverError(@NonNull RunState run, @NonNull Throwable error) {
		UI_HANDLER.post(() -> {
			ErrorTask task;
			boolean wasReleased;
			synchronized (stateLock) {
				if (currentRun != run || run.cancelled.get()) {
					return;
				}
				task = errorTask;
				wasReleased = callbacksReleased;
				releaseCallbacksLocked();
			}
			if (task != null) {
				safeRun(() -> task.onError(error), "onError");
			} else if (wasReleased) {
				logger.warning("Error callback was released before it could run.");
			}
		});
	}
	
	public void cancel() {
		FutureTask<?> futureToCancel;
		synchronized (stateLock) {
			cancelled.set(true);
			if (currentRun != null) {
				currentRun.cancelled.set(true);
				currentRun.terminated.set(true);
				cleanupTimeoutLocked(currentRun);
			}
			futureToCancel = backgroundFutureTask;
			backgroundFutureTask = null;
			backgroundTask = null;
			releaseCallbacksLocked();
		}
		
		if (futureToCancel != null) {
			futureToCancel.cancel(true);
		}
		detachLifecycleObserver();
	}
	
	private void cleanupRunResources(@NonNull RunState run) {
		synchronized (stateLock) {
			cleanupTimeoutLocked(run);
			if (currentRun == run) {
				backgroundFutureTask = null;
			}
		}
		detachLifecycleObserver();
	}
	
	private void releaseCallbacksIfCurrent(@NonNull RunState run) {
		synchronized (stateLock) {
			if (currentRun == run) {
				releaseCallbacksLocked();
			}
		}
	}
	
	private void detachLifecycleObserver() {
		LifecycleOwner owner;
		DefaultLifecycleObserver observer;
		synchronized (stateLock) {
			if (lifecycleObserver == null) {
				lifecycleOwnerRef = null;
				return;
			}
			owner = lifecycleOwnerRef != null ? lifecycleOwnerRef.get() : null;
			observer = lifecycleObserver;
			lifecycleObserver = null;
			lifecycleOwnerRef = null;
		}
		if (owner != null && observer != null) {
			removeLifecycleObserver(owner, observer);
		}
	}
	
	private static void removeLifecycleObserver(
		@NonNull LifecycleOwner owner,
		@NonNull DefaultLifecycleObserver observer) {
		executeOnMainThread(() -> owner.getLifecycle().removeObserver(observer));
	}
	
	private void releaseCallbacksLocked() {
		resultTask = null;
		progressTask = null;
		errorTask = null;
		callbacksReleased = true;
	}
	
	private void cleanupTimeoutLocked(@NonNull RunState run) {
		if (run.timeoutRunnable != null) {
			UI_HANDLER.removeCallbacks(run.timeoutRunnable);
			run.timeoutRunnable = null;
		}
	}
	
	public boolean isCancelled() {
		return cancelled.get();
	}
	
	public void setBackgroundTask(@Nullable BackgroundTask<TaskResult, ProgressType> task) {
		synchronized (stateLock) {
			this.backgroundTask = task;
		}
	}
	
	public void setResultTask(@Nullable ResultTask<TaskResult> task) {
		synchronized (stateLock) {
			this.resultTask = task;
			this.callbacksReleased = false;
		}
	}
	
	public void setProgressUpdateTask(@Nullable ProgressUpdateTask<ProgressType> task) {
		synchronized (stateLock) {
			this.progressTask = task;
			this.callbacksReleased = false;
		}
	}
	
	public void setErrorTask(@Nullable ErrorTask task) {
		synchronized (stateLock) {
			this.errorTask = task;
			this.callbacksReleased = false;
		}
	}
	
	public void setMaxExecutionTimeMs(long ms) {
		synchronized (stateLock) {
			this.maxExecutionTimeMs = ms;
		}
	}
	
	public void setExecutorService(@NonNull ExecutorService executorService) {
		synchronized (stateLock) {
			this.executorService = executorService;
		}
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