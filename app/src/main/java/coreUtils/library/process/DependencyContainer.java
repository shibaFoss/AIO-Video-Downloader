package coreUtils.library.process;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

public final class DependencyContainer {

  private static final LoggerUtils logger = LoggerUtils.from(DependencyContainer.class);

  private final Map<Class<?>, Object> instances = new HashMap<>();
  private final Map<Class<?>, Supplier<?>> factories = new HashMap<>();

  public <T> void register(@NonNull Class<T> type, @NonNull T instance) {
    synchronized (instances) {
      instances.put(type, instance);
    }
  }

  public <T> void registerFactory(@NonNull Class<T> type, @NonNull Supplier<T> factory) {
    synchronized (factories) {
      factories.put(type, factory);
    }
  }

  @Nullable
  @SuppressWarnings("unchecked")
  public <T> T get(@NonNull Class<T> type) {
    synchronized (instances) {
      Object existing = instances.get(type);
      if (existing != null) return (T) existing;
    }
    Supplier<?> factory;
    synchronized (factories) {
      factory = factories.get(type);
    }
    if (factory != null) {
      T created = (T) factory.get();
      register(type, created);
      return created;
    }
    logger.warning("No registration for " + type.getName());
    return null;
  }

  public void clear() {
    synchronized (instances) { instances.clear(); }
    synchronized (factories) { factories.clear(); }
  }
}
