package coreUtils.library.process;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public final class ServiceLocator {

  private static volatile DependencyContainer container = new DependencyContainer();

  private ServiceLocator() {}

  @NonNull
  public static DependencyContainer container() {
    return container;
  }

  public static void setContainer(@NonNull DependencyContainer dependencyContainer) {
    container = dependencyContainer;
  }

  public static <T> void register(@NonNull Class<T> type, @NonNull T instance) {
    container.register(type, instance);
  }

  @Nullable
  public static <T> T get(@NonNull Class<T> type) {
    return container.get(type);
  }

  public static void reset() {
    container = new DependencyContainer();
  }
}
