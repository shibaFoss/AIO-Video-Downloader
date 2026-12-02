package coreUtils.library.collections;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

import coreUtils.library.process.LoggerUtils;

public final class CollectionUtility {

  private static final LoggerUtils logger = LoggerUtils.from(CollectionUtility.class);

  private CollectionUtility() {}

  @NonNull
  public static <T> List<T> filter(@Nullable List<T> source,
                                   @NonNull Predicate<T> predicate) {
    logger.debug("filter", "Filtering collection, size=" +
      (source != null ? source.size() : 0));
    List<T> out = new ArrayList<>();
    if (source == null) return out;
    for (T item : source) {
      if (item != null && predicate.test(item)) out.add(item);
    }
    return out;
  }

  @NonNull
  public static <T, R> List<R> map(@Nullable List<T> source,
                                   @NonNull Function<T, R> mapper) {
    logger.debug("map", "Mapping collection, size=" +
      (source != null ? source.size() : 0));
    List<R> out = new ArrayList<>();
    if (source == null) return out;
    for (T item : source) out.add(mapper.apply(item));
    return out;
  }

  @Nullable
  public static <T> T firstOrNull(@Nullable List<T> source) {
    return source == null || source.isEmpty() ? null : source.get(0);
  }

  @Nullable
  public static <T> T firstMatching(@Nullable List<T> source,
                                    @NonNull Predicate<T> predicate) {
    logger.debug("firstMatching", "Finding first matching in collection");
    if (source == null) return null;
    for (T item : source) {
      if (item != null && predicate.test(item)) return item;
    }
    return null;
  }

  @NonNull
  public static <T> List<T> nullSafe(@Nullable List<T> source) {
    return source == null ? Collections.emptyList() : source;
  }

  @NonNull
  public static <T> List<T> copy(@Nullable List<T> source) {
    return source == null ? new ArrayList<>() : new ArrayList<>(source);
  }
}
