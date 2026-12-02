package coreUtils.library.concurrent;

import androidx.annotation.NonNull;

import coreUtils.library.process.ThreadTask;

public final class AppScope {

  private boolean cancelled;

  public synchronized void launch(@NonNull Runnable runnable) {
    if (cancelled) return;
    ThreadTask.executeInBackground(runnable::run);
  }

  public synchronized void launchMain(@NonNull Runnable runnable) {
    if (cancelled) return;
    ThreadTask.executeOnMainThread(runnable::run);
  }

  public synchronized void cancel() {
    cancelled = true;
  }

  public synchronized boolean isCancelled() {
    return cancelled;
  }
}
