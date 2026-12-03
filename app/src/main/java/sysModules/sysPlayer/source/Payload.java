package sysModules.sysPlayer.source;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The per-type data that describes how to resolve an item.
 *
 * <p>What lives here depends on the type: a YouTube item carries a video id, a movie
 * carries the coordinates of an episode, a direct link carries a url and its headers.
 * The keys are shared with the persistence layer so the same vocabulary is used on disk
 * and in memory.
 */
public final class Payload {

  public static final String KEY_VIDEO_ID = "videoId";

  public static final String KEY_TMDB_ID = "tmdbId";
  public static final String KEY_MEDIA_TYPE = "mediaType";
  public static final String KEY_SEASON = "season";
  public static final String KEY_EPISODE = "episode";
  public static final String KEY_POSTER_URL = "posterUrl";

  public static final String KEY_URL = "url";

  public static final String KEY_URI = "uri";

  public static final String KEY_FILE_PATH = "filePath";
  public static final String KEY_CONTENT_URI = "contentUri";
  public static final String KEY_FILE_NAME = "fileName";

  @NonNull private final Map<String, String> values;
  @NonNull private final Map<String, String> headers;

  private Payload(@NonNull Map<String, String> values,
                  @NonNull Map<String, String> headers) {
    this.values = Collections.unmodifiableMap(values);
    this.headers = Collections.unmodifiableMap(headers);
  }

  @NonNull
  public static Payload empty() {
    return new Payload(new LinkedHashMap<>(), new LinkedHashMap<>());
  }

  @NonNull
  public static Payload of(@NonNull Map<String, String> values) {
    return new Payload(new LinkedHashMap<>(values), new LinkedHashMap<>());
  }

  @NonNull
  public static Payload of(@NonNull Map<String, String> values,
                           @NonNull Map<String, String> headers) {
    return new Payload(new LinkedHashMap<>(values), new LinkedHashMap<>(headers));
  }

  @NonNull
  public static Builder builder() {
    return new Builder();
  }

  @NonNull
  public String get(@Nullable String key) {
    if (key == null) return "";
    final String value = values.get(key);
    return value == null ? "" : value;
  }

  public int getInt(@Nullable String key, int fallback) {
    final String value = get(key);
    if (value.isEmpty()) return fallback;
    try {
      return Integer.parseInt(value);
    } catch (NumberFormatException notANumber) {
      return fallback;
    }
  }

  @NonNull
  public Map<String, String> headers() {
    return headers;
  }

  @NonNull
  public Map<String, String> values() {
    return values;
  }

  public boolean isEmpty() {
    return values.isEmpty() && headers.isEmpty();
  }

  @Override
  public boolean equals(Object other) {
    if (this == other) return true;
    if (!(other instanceof Payload payload)) return false;
    return values.equals(payload.values) && headers.equals(payload.headers);
  }

  @Override
  public int hashCode() {
    return 31 * values.hashCode() + headers.hashCode();
  }

  @NonNull
  @Override
  public String toString() {
    return "Payload" + values;
  }

  public static final class Builder {

    @NonNull private final Map<String, String> values = new LinkedHashMap<>();
    @NonNull private final Map<String, String> headers = new LinkedHashMap<>();

    @NonNull
    public Builder put(@NonNull String key, @Nullable String value) {
      if (value != null && !value.isEmpty()) values.put(key, value);
      return this;
    }

    @NonNull
    public Builder put(@NonNull String key, int value) {
      values.put(key, Integer.toString(value));
      return this;
    }

    @NonNull
    public Builder headers(@NonNull Map<String, String> values) {
      headers.clear();
      if (values != null) headers.putAll(values);
      return this;
    }

    @NonNull
    public Payload build() {
      return new Payload(values, headers);
    }
  }
}
