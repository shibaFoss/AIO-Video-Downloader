package coreUtils.library.concurrent;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.function.Supplier;

import coreUtils.library.process.LoggerUtils;

public final class Memoize {

  private static final LoggerUtils logger = LoggerUtils.from(Memoize.class);

  private Memoize() {}

  @NonNull
  public static <T> Supplier<T> once(@NonNull Supplier<T> delegate) {
    return new Supplier<>() {
      private boolean computed;
      @Nullable private T value;

      @Override
      public synchronized T get() {
        if (!computed) {
          logger.debug("Memoize", "Computing memoized value");
          value = delegate.get();
          computed = true;
        }
        return value;
      }
    };
  }
}
