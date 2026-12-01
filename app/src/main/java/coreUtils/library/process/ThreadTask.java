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

/**
 * A flexible, lifecycle-aware utility for executing asynchronous background tasks
 * with progress reporting, result handling, error handling, and timeout support.
 * This class simplifies threading operations by abstracting away thread management
 * and providing a clean callback-based API.
 *
 * <p><strong>Core features:</strong>
 * Background task execution with result and progress reporting, automatic UI thread
 * dispatching for callbacks, configurable timeout with auto-cancellation, lifecycle
 * awareness with auto-cancellation on destroy, cancellation support with callback
 * cleanup, and custom executor service support.
 *
 * <p><strong>Usage example:</strong>
 * <pre>
 * ThreadTask&lt;String, Integer&gt; task = new ThreadTask&lt;&gt;();
 * task.setBackgroundTask(callback -> {
 *     for (int i = 0; i &lt; 100; i++) {
 *         callback.onProgress(i);
 *     }
 *     return "Done";
 * });
 * task.setResultTask(result -> textView.setText(result));
 * task.setProgressTask(progress -> progressBar.setProgress(progress));
 * task.setErrorTask(error -> showError(error.getMessage()));
 * task.setMaxExecutionTimeMs(5000);
 * task.observeLifecycle(activity);
 * task.start();
 * </pre>
 *
 * @param <TaskResult>   The type of result returned by the background task.
 * @param <ProgressType> The type of progress updates published by the task.
 * @see BackgroundTask
 * @see ResultTask
 * @see ProgressUpdateTask
 * @see ErrorTask
 */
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

  /**
   * Executes a task on the main (UI) thread. If the caller is already on the
   * main thread, the task is executed directly without posting to the handler,
   * avoiding unnecessary latency. Otherwise, the task is posted to the main
   * thread's message queue.
   *
   * @param task The UITask to execute on the main thread.
   * @see Handler#post(Runnable)
   */
  public static void executeOnMainThread(@NonNull UITask task) {
    if (Looper.getMainLooper().isCurrentThread()) {
      task.runOnUIThread();
    } else {
      UI_HANDLER.post(task::runOnUIThread);
    }
  }

  /**
   * Executes a task in the background using the shared executor service.
   * This is a convenience method for running simple background operations
   * that do not return a result or require progress updates.
   *
   * @param task The BackgroundTaskNoResult to execute in the background.
   * @see ExecutorService#execute(Runnable)
   */
  public static void executeInBackground(@NonNull BackgroundTaskNoResult task) {
    SHARED_EXECUTOR.execute(task::runInBackground);
  }

  /**
   * Executes a task on the main (UI) thread and blocks the calling thread
   * until the result is available. The task is posted to the main thread's
   * message queue and the caller waits for completion.
   *
   * <p><strong>Must not be called from the main thread</strong> — this will
   * throw {@link IllegalStateException} immediately to prevent deadlock.
   * Use {@link #executeInBackgroundAndWait(Callable)} or
   * {@link #executeOnMainThread(UITask)} instead.
   *
   * @param task      The task to execute on the main thread. Must return a result.
   * @param timeoutMs Maximum time to wait in milliseconds. 0 means no limit.
   * @param <T>       The type of result returned by the task.
   * @return The result produced by the task.
   * @throws IllegalStateException If called from the main thread.
   * @throws Exception             If the task throws, times out, or is interrupted.
   * @see #executeOnMainThreadAndWait(Callable)
   * @see #executeOnMainThread(UITask)
   */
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

  /**
   * Executes a task on the main (UI) thread and blocks the calling thread
   * until the result is available, with no timeout. Convenience overload
   * of {@link #executeOnMainThreadAndWait(Callable, long)}.
   *
   * @param task The task to execute on the main thread. Must return a result.
   * @param <T>  The type of result returned by the task.
   * @return The result produced by the task.
   * @throws IllegalStateException If called from the main thread.
   * @throws Exception             If the task throws or is interrupted.
   * @see #executeOnMainThreadAndWait(Callable, long)
   */
  public static <T> T executeOnMainThreadAndWait(
      @NonNull Callable<T> task) throws Exception {
    return executeOnMainThreadAndWait(task, 0);
  }

  /**
   * Executes a task in the background using the shared executor service and
   * blocks the calling thread until the result is available. The task is
   * submitted to the thread pool and the caller waits for completion.
   *
   * @param task      The task to execute in the background. Must return a result.
   * @param timeoutMs Maximum time to wait in milliseconds. 0 means no limit.
   * @param <T>       The type of result returned by the task.
   * @return The result produced by the task.
   * @throws Exception If the task throws, times out, or is interrupted.
   * @see #executeInBackgroundAndWait(Callable)
   * @see #executeInBackground(BackgroundTaskNoResult)
   */
  public static <T> T executeInBackgroundAndWait(
      @NonNull Callable<T> task, long timeoutMs) throws Exception {
    Future<T> future = SHARED_EXECUTOR.submit(task);
    return timeoutMs > 0
        ? future.get(timeoutMs, TimeUnit.MILLISECONDS)
        : future.get();
  }

  /**
   * Executes a task in the background and blocks the calling thread
   * until the result is available, with no timeout. Convenience overload
   * of {@link #executeInBackgroundAndWait(Callable, long)}.
   *
   * @param task The task to execute in the background. Must return a result.
   * @param <T>  The type of result returned by the task.
   * @return The result produced by the task.
   * @throws Exception If the task throws or is interrupted.
   * @see #executeInBackgroundAndWait(Callable, long)
   */
  public static <T> T executeInBackgroundAndWait(
      @NonNull Callable<T> task) throws Exception {
    return executeInBackgroundAndWait(task, 0);
  }

  /**
   * Binds the task's lifecycle to the given LifecycleOwner (e.g., Activity or
   * Fragment). When the lifecycle owner is destroyed, the task is automatically
   * canceled to prevent memory leaks and avoid executing callbacks on a
   * destroyed UI component.
   *
   * <p>If a previous lifecycle owner was already set, the observer is removed
   * before attaching to the new owner.
   *
   * <p>A weak reference is used to hold the lifecycle owner, preventing memory
   * leaks if the owner is destroyed before the task completes.
   *
   * @param owner The LifecycleOwner to observe. Must not be null.
   * @see DefaultLifecycleObserver
   * @see #cancel()
   */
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

  /**
   * Starts the background task execution. This method validates that the
   * background task is set and not already running, then submits it to the
   * executor service for execution on a worker thread.
   *
   * <p><strong>Execution flow:</strong>
   * <ol>
   * <li>Checks if a task is already running; returns early if so.</li>
   * <li>Validates that a background task is set; logs error if null.</li>
   * <li>Cancels any previous task state and resets cancellation flag.</li>
   * <li>Sets a timeout handler if a maximum execution time is configured.</li>
   * <li>Submits the task to the executor service as a FutureTask.</li>
   * <li>Delivers progress updates and results via the UI handler.</li>
   * <li>Handles any exceptions and delivers errors to the error task.</li>
   * </ol>
   *
   * @see #cancel()
   * @see #setBackgroundTask(BackgroundTask)
   * @see #setMaxExecutionTimeMs(long)
   */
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

  /**
   * Delivers the background task result to the result task on the main thread.
   * This method posts the result delivery to the UI handler, ensuring the
   * result task is executed on the main thread for safe UI updates.
   *
   * <p>If the task has been canceled, the result delivery is skipped.
   *
   * @see #deliverProgress(ProgressType)
   */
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

  /**
   * Delivers a progress update to the progress task on the main thread.
   * This method posts the progress delivery to the UI handler, ensuring
   * the progress task is executed on the main thread for safe UI updates.
   *
   * <p>If the task has been canceled, the progress delivery is skipped.
   *
   * @param progress The progress data to deliver to the progress task.
   * @see #deliverResult()
   */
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

  /**
   * Delivers an error to the error task on the main thread. This method posts
   * the error delivery to the UI handler, ensuring the error task is executed
   * on the main thread for safe UI updates.
   *
   * @param error The throwable to deliver to the error task.
   */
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

  /**
   * Cancels the current task and prevents any further execution. This method
   * calls {@link #cancelInternal(boolean)} with {@code true} to also clear
   * all callback references.
   *
   * @see #cancelInternal(boolean)
   * @see #isCancelled()
   */
  public void cancel() {
    cancelInternal(true);
  }

  /**
   * Internal method for cancelling the task with optional callback cleanup.
   * This method sets the canceled flag, cancels the background future task,
   * cleans up the timeout handler, and optionally clears all callback references.
   *
   * @param clearCallbacks If true, clears all callback references to prevent memory leaks.
   */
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

  /**
   * Drops the strong references to the result, progress, and error callbacks.
   *
   * <p>These are held strongly for the lifetime of the task so an inline lambda
   * cannot be collected before it is invoked, and released as soon as the task
   * settles. It is called from the delivered callback itself - after invoking
   * it, never before - because delivery is posted to the main thread and would
   * otherwise race the worker's own finally block. Cancellation, timeout, and
   * lifecycle destroy all route through {@link #cancelInternal(boolean)} and
   * release here too.
   */
  private void releaseCallbacks() {
    resultTask = null;
    progressTask = null;
    errorTask = null;
    callbacksReleased = true;
  }

  /**
   * Removes the timeout runnable from the UI handler if it exists.
   * This prevents timeout callbacks from firing after the task has been
   * canceled or completed.
   */
  private void cleanupTimeout() {
    if (timeoutRunnable != null) {
      UI_HANDLER.removeCallbacks(timeoutRunnable);
      timeoutRunnable = null;
    }
  }

  /**
   * Checks whether the current task has been canceled. A canceled task will
   * stop executing and not invoke any result or progress callbacks.
   *
   * @return {@code true} if the task has been canceled, {@code false} otherwise.
   * @see #cancel()
   */
  public boolean isCancelled() {
    return cancelled.get();
  }

  /**
   * Sets the background task to be executed on a worker thread. This task
   * performs the main operation and can publish progress updates via the
   * provided callback. The task should return a result of type {@code TaskResult}.
   *
   * @param task The BackgroundTask to execute, or null to clear.
   */
  public void setBackgroundTask(@Nullable BackgroundTask<TaskResult, ProgressType> task) {
    this.backgroundTask = task;
  }

  /**
   * Sets the result task to be executed on the main thread when the background
   * task completes successfully. The result task receives the value returned by
   * the background task.
   * <p>Held as a strong reference until the task settles, then released, so an
   * inline lambda cannot be collected before it runs.
   *
   * @param task The ResultTask to execute on success, or null to clear.
   */
  public void setResultTask(@Nullable ResultTask<TaskResult> task) {
    this.resultTask = task;
    this.callbacksReleased = false;
  }

  /**
   * Sets the progress update task to be executed on the main thread whenever
   * the background task publishes progress updates.
   * <p>Held as a strong reference until the task settles, then released, so an
   * inline lambda cannot be collected before it runs.
   *
   * @param task The ProgressUpdateTask to execute for progress updates, or null.
   */
  public void setProgressUpdateTask(@Nullable ProgressUpdateTask<ProgressType> task) {
    this.progressTask = task;
    this.callbacksReleased = false;
  }

  /**
   * Sets the error task to be executed on the main thread if an exception
   * occurs during background task execution.
   * <p>Held as a strong reference until the task settles, then released, so an
   * inline lambda cannot be collected before it runs.
   *
   * @param task The ErrorTask to execute on failure, or null to clear.
   */
  public void setErrorTask(@Nullable ErrorTask task) {
    this.errorTask = task;
    this.callbacksReleased = false;
  }

  /**
   * Sets the maximum execution time limit for the background task. If the task
   * exceeds this time, it will be automatically canceled.
   *
   * @param ms The maximum execution time in milliseconds. A value of 0 means
   *           no timeout limit.
   */
  public void setMaxExecutionTimeMs(long ms) {
    this.maxExecutionTimeMs = ms;
  }

  /**
   * Sets a custom ExecutorService to be used for executing the background task.
   * If not set, the shared default executor is used. This allows for custom
   * thread pool configuration when specific threading behavior is required.
   *
   * @param executorService The ExecutorService to use for task execution.
   */
  public void setExecutorService(@NonNull ExecutorService executorService) {
    this.executorService = executorService;
  }

  /**
   * Functional interface for a background task that produces a result and can
   * publish progress updates. The task is executed on a worker thread and
   * receives a {@link ProgressCallback} to report progress back to the UI.
   *
   * @param <Result>   The type of result returned by the task.
   * @param <Progress> The type of progress data published by the task.
   * @see ThreadTask
   * @see ProgressCallback
   */
  public interface BackgroundTask<Result, Progress> {
    Result runInBackground(@NonNull ProgressCallback<Progress> callback);
  }

  /**
   * Functional interface for handling the result of a background task. The result
   * task is executed on the main thread after the background task completes
   * successfully, allowing safe UI updates with the result data.
   *
   * @param <Result> The type of result returned by the background task.
   * @see ThreadTask
   * @see BackgroundTask
   */
  public interface ResultTask<Result> {
    void onResult(Result result);
  }

  /**
   * Callback interface for receiving progress updates from a background task.
   * Implementations of this interface are executed on the main thread, allowing
   * safe UI updates in response to progress changes.
   *
   * @param <Progress> The type of progress data being reported.
   * @see ThreadTask
   * @see ProgressCallback
   */
  public interface ProgressUpdateTask<Progress> {
    void onProgressUpdate(Progress progress);
  }

  /**
   * Callback interface used within a background task to publish progress updates.
   * The background task calls {@link #onProgress(Object)} to report progress,
   * which is then delivered to the {@link ProgressUpdateTask} on the main thread.
   *
   * @param <Progress> The type of progress data to report.
   * @see BackgroundTask
   */
  public interface ProgressCallback<Progress> {
    void onProgress(Progress progress);
  }

  /**
   * Callback interface for handling errors that occur during background task
   * execution. Implementations are executed on the main thread, allowing safe
   * UI error handling and user feedback.
   *
   * @see ThreadTask
   * @see BackgroundTask
   */
  public interface ErrorTask {
    void onError(@NonNull Throwable error);
  }

  /**
   * Callback interface for running code on the UI (main) thread. This is a
   * simplified version of a Runnable that is executed on the main thread
   * via the ThreadTask's UI thread dispatcher.
   *
   * @see ThreadTask#executeOnMainThread(UITask)
   */
  public interface UITask {
    void runOnUIThread();
  }

  /**
   * Callback interface for background tasks that do not return a result.
   * This is used for operations that only need to run in the background
   * without producing a value, such as logging, file cleanup, or data
   * preloading.
   *
   * @see ThreadTask
   * @see BackgroundTask
   */
  public interface BackgroundTaskNoResult {
    void runInBackground();
  }

  /**
   * Fluent builder for constructing configured {@link ThreadTask} instances.
   * Each {@code with...} method stores one piece of task configuration and
   * returns the same builder, so calls can be chained and the resulting task
   * assembled in a single expression.
   *
   * <p><strong>Configurable pieces:</strong>
   * <ul>
   * <li>The background task executed on a worker thread.</li>
   * <li>The result, progress, and error handlers run on the main thread.</li>
   * <li>An optional custom {@link ExecutorService}.</li>
   * <li>An optional {@link LifecycleOwner} for automatic cancellation.</li>
   * <li>An optional execution timeout in milliseconds.</li>
   * </ul>
   *
   * <p>All handlers except the background task are optional; only the background
   * task is required for a meaningful task. The builder itself is reusable — once
   * {@link #build()} returns a task, the builder can be reconfigured to produce
   * additional instances.
   *
   * @param <JobResult>    The type of result produced by the background task.
   * @param <ProgressType> The type of progress value published during execution.
   * @see ThreadTask
   * @see BackgroundTask
   */
  public static class Builder<JobResult, ProgressType> {

    private BackgroundTask<JobResult, ProgressType> backgroundTask;
    private ResultTask<JobResult> resultTask;
    private ProgressUpdateTask<ProgressType> progressTask;
    private ErrorTask errorTask;
    private ExecutorService executorService;
    private LifecycleOwner lifecycleOwner;
    private long timeoutMs;

    /**
     * Sets the background task that will be executed on a worker thread.
     * This is the main operation to be performed asynchronously. The task
     * can publish progress updates via the provided {@link ProgressCallback}
     * and must return a result of type {@code JobResult}.
     *
     * <p>The background task is executed on a background thread and should
     * not interact with UI components directly. Any UI updates should be
     * performed in the result, progress, or error tasks.
     *
     * @param task The BackgroundTask to execute asynchronously.
     * @return This builder instance for method chaining.
     * @see BackgroundTask
     * @see ProgressCallback
     */
    public Builder<JobResult, ProgressType> withBackgroundTask(
        BackgroundTask<JobResult, ProgressType> task) {
      this.backgroundTask = task;
      return this;
    }

    /**
     * Sets the result task that will be executed on the main thread after the
     * background task completes successfully. The result task receives the
     * value returned by the background task.
     *
     * @param task The ResultTask to execute on success.
     * @return This builder instance for method chaining.
     * @see ResultTask
     */
    public Builder<JobResult, ProgressType> withResultTask(ResultTask<JobResult> task) {
      this.resultTask = task;
      return this;
    }

    /**
     * Sets the progress update task that will be executed on the main thread
     * whenever the background task publishes a progress update via
     * {@link ProgressCallback#onProgress(Object)}.
     *
     * @param task The ProgressUpdateTask to execute for progress updates.
     * @return This builder instance for method chaining.
     * @see ProgressUpdateTask
     */
    public Builder<JobResult, ProgressType> withProgressTask(
        ProgressUpdateTask<ProgressType> task) {
      this.progressTask = task;
      return this;
    }

    /**
     * Sets the error task that will be executed on the main thread if an
     * exception occurs during the background task execution. The error task
     * receives the exception that was thrown.
     *
     * @param task The ErrorTask to execute on failure.
     * @return This builder instance for method chaining.
     * @see ErrorTask
     */
    public Builder<JobResult, ProgressType> withErrorTask(ErrorTask task) {
      this.errorTask = task;
      return this;
    }

    /**
     * Sets a custom ExecutorService to be used for executing the background task.
     * If not set, the default executor will be used. This allows for custom
     * thread pool configuration when needed.
     *
     * @param executor The ExecutorService to use.
     * @return This builder instance for method chaining.
     */
    public Builder<JobResult, ProgressType> withExecutor(ExecutorService executor) {
      this.executorService = executor;
      return this;
    }

    /**
     * Associates the background task with a lifecycle owner, allowing the task
     * to be automatically canceled when the lifecycle owner is destroyed
     * (e.g., Activity or Fragment). This prevents memory leaks and ensures
     * tasks are not left running after the UI component is destroyed.
     *
     * @param owner The LifecycleOwner to observe.
     * @return This builder instance for method chaining.
     * @see ThreadTask#observeLifecycle(LifecycleOwner)
     */
    public Builder<JobResult, ProgressType> withLifecycle(LifecycleOwner owner) {
      this.lifecycleOwner = owner;
      return this;
    }

    /**
     * Sets a maximum execution time limit for the background task. If the task
     * exceeds this time, it will be automatically canceled. This is useful for
     * preventing long-running operations from blocking resources indefinitely.
     *
     * @param timeoutMs The maximum execution time in milliseconds.
     * @return This builder instance for method chaining.
     * @see ThreadTask#setMaxExecutionTimeMs(long)
     */
    public Builder<JobResult, ProgressType> withTimeout(long timeoutMs) {
      this.timeoutMs = timeoutMs;
      return this;
    }

    /**
     * Builds and returns a fully configured ThreadTask instance using the
     * builder's current state. The task is configured with the provided
     * background task, result handler, progress handler, error handler,
     * timeout, executor service, and lifecycle owner.
     *
     * <p>After building, the task is ready to be started via
     * {@link ThreadTask#start()}. The builder can be reused to create
     * multiple task instances with different configurations.
     *
     * @return A configured ThreadTask instance ready for execution.
     * @see ThreadTask#start()
     */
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