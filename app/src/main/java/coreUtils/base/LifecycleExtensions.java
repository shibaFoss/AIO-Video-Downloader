package coreUtils.base;

import androidx.annotation.NonNull;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import com.tubeaio.R;

import coreUtils.library.process.ThreadTask;

public final class LifecycleExtensions {

  private LifecycleExtensions() {}

  public static boolean isActive(@NonNull LifecycleOwner owner) {
    Lifecycle.State state = owner.getLifecycle().getCurrentState();
    return state.isAtLeast(Lifecycle.State.STARTED);
  }

  public static boolean isDestroyed(@NonNull LifecycleOwner owner) {
    return owner.getLifecycle().getCurrentState() == Lifecycle.State.DESTROYED;
  }

  public static void addObserver(@NonNull LifecycleOwner owner,
                                 @NonNull LifecycleObserver observer) {
    ThreadTask.executeOnMainThread(() -> owner.getLifecycle().addObserver(observer));
  }

  public static void removeObserver(@NonNull LifecycleOwner owner,
                                    @NonNull LifecycleObserver observer) {
    ThreadTask.executeOnMainThread(() -> owner.getLifecycle().removeObserver(observer));
  }

  public static void runIfActive(@NonNull LifecycleOwner owner,
                                 @NonNull Runnable runnable) {
    if (isActive(owner)) ThreadTask.executeOnMainThread(runnable::run);
  }
}
