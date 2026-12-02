package coreUtils.library.concurrent;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import coreUtils.library.process.ThreadTask;

public final class AppDispatchers {

  @NonNull private static final Handler MAIN = new Handler(Looper.getMainLooper());

  private AppDispatchers() {}

  public static void runOnMain(@NonNull Runnable runnable) {
    ThreadTask.executeOnMainThread(runnable::run);
  }

  public static void postToMain(@NonNull Runnable runnable) {
    MAIN.post(runnable);
  }

  public static void runInBackground(@NonNull Runnable runnable) {
    ThreadTask.executeInBackground(runnable::run);
  }

  public static boolean isMainThread() {
    return Looper.myLooper() == Looper.getMainLooper();
  }
}
