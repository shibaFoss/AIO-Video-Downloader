package sysModules.sysPlayer.source;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import android.content.Context;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;

import sysModules.sysPlayer.director.PlayMode;

/**
 * Keeps what was resolved so the same item does not have to be resolved twice.
 *
 * <p>Two things make this worth having. A cached answer is delivered straight away,
 * so a track that was played a moment ago starts without another request. And when
 * two callers ask for the same thing at the same time, only one request is made and
 * the second one waits for the first.
 *
 * <p>There is no mutable state in the sources themselves any more. Everything that
 * used to be a race, such as two extractions running at once or a cache being
 * cleared between resolving and delivering, is now impossible because there is only
 * one place where the answer lives.
 */
public final class ResolutionCache {

  /** How long a YouTube answer is good for. */
  @NonNull public static final LongSupplier DEFAULT_CLOCK = System::currentTimeMillis;

  public interface Loader {
    void load(@NonNull LoaderCallback callback);
  }

  public interface LoaderCallback {
    void onLoaded(@NonNull MaterializedSource source);

    void onFailed(@NonNull SourceError error);
  }

  public interface Callback {
    void onReady(@NonNull MaterializedSource source);

    void onFailed(@NonNull SourceError error);
  }

  /**
   * What an answer is identified by.
   */
  public static final class Key {

    @NonNull private final MediaSourceType type;
    @NonNull private final String trackId;
    @NonNull private final String overridesHash;
    @NonNull private final String playMode;

    public Key(@NonNull MediaSourceType type,
               @NonNull String trackId,
               @NonNull String overridesHash,
               @NonNull String playMode) {
      this.type = type;
      this.trackId = trackId;
      this.overridesHash = overridesHash;
      this.playMode = playMode;
    }

    @NonNull
    public static Key of(@NonNull Descriptor descriptor,
                         @NonNull Overrides overrides,
                         @NonNull PlayMode playMode) {
      return new Key(descriptor.type(), descriptor.trackId(),
          overrides.digest(), playMode.persistedValue());
    }

    @NonNull
    public MediaSourceType type() {
      return type;
    }

    @NonNull
    public String value() {
      return type.code() + "|" + trackId + "|" + overridesHash + "|" + playMode;
    }

    @Override
    public boolean equals(Object other) {
      if (this == other) return true;
      if (!(other instanceof Key key)) return false;
      return value().equals(key.value());
    }

    @Override
    public int hashCode() {
      return value().hashCode();
    }
  }

  private static final class Entry {
    @NonNull final MaterializedSource source;
    final long expiresAt;

    Entry(@NonNull MaterializedSource source, long expiresAt) {
      this.source = source;
      this.expiresAt = expiresAt;
    }

    boolean isFresh(long now) {
      return now < expiresAt;
    }
  }

  /**
   * A lookup that is going on.
   */
  private static final class Pending {
    @NonNull final List<Callback> waiters = new ArrayList<>();
    final long startedAt;
    boolean answered;

    Pending(long startedAt) {
      this.startedAt = startedAt;
    }
  }

  /**
   * How long a lookup may be going on before a new caller stops waiting for it.
   *
   * <p>A lookup that never reports back would otherwise leave the item unreachable
   * for the rest of the session, because every later caller would wait for it too.
   */
  public static final long MAX_PENDING_MS = 120_000L;

  @NonNull private final Map<String, Entry> entries = new HashMap<>();
  @NonNull private final Map<String, Pending> inFlight = new HashMap<>();
  @NonNull private final LongSupplier clock;

  public ResolutionCache() {
    this(DEFAULT_CLOCK);
  }

  public ResolutionCache(@NonNull LongSupplier clock) {
    this.clock = clock;
  }

  /**
   * Hands back a playable source for a key, making a request only when it has to.
   *
   * @param ttlMs how long the answer stays good for, or {@code 0} to keep it only
   *     until the next call
   */
  public void resolve(@NonNull Context context,
                      @NonNull Key key,
                      long ttlMs,
                      @NonNull Loader loader,
                      @NonNull Callback callback) {
    final String value = key.value();
    final long now = clock.getAsLong();
    final Entry entry = entries.get(value);
    if (entry != null && entry.isFresh(now)) {
      // The player lets go of the media source it is given, so the answer is built
      // again rather than handed out a second time.
      callback.onReady(entry.source.rebuilt(context));
      return;
    }
    if (entry != null) entries.remove(value);

    final Pending pending = inFlight.get(value);
    if (pending != null) {
      if (now - pending.startedAt < MAX_PENDING_MS) {
        pending.waiters.add(callback);
        return;
      }
      // The lookup has been going on for far too long. It is not going to report
      // back, so this caller starts its own rather than waiting for ever. The
      // callers that were waiting for it are told, or they would wait for ever
      // too.
      inFlight.remove(value);
      pending.answered = true;
      deliver(pending.waiters, null, SourceError.of(SourceError.Kind.TRANSIENT));
    }

    final Pending fresh = new Pending(now);
    fresh.waiters.add(callback);
    inFlight.put(value, fresh);
    try {
      loader.load(new LoaderCallback() {
        @Override
        public void onLoaded(@NonNull MaterializedSource source) {
          if (fresh.answered) return;
          fresh.answered = true;
          inFlight.remove(value, fresh);
          if (ttlMs > 0L) {
            entries.put(value, new Entry(source, clock.getAsLong() + ttlMs));
          }
          deliver(fresh.waiters, source, null);
        }

        @Override
        public void onFailed(@NonNull SourceError error) {
          if (fresh.answered) return;
          fresh.answered = true;
          inFlight.remove(value, fresh);
          deliver(fresh.waiters, null, error);
        }
      });
    } catch (RuntimeException failure) {
      // A loader that throws must not leave the key waiting for ever, or nothing
      // would ever be able to ask for it again.
      if (fresh.answered) return;
      fresh.answered = true;
      inFlight.remove(value, fresh);
      deliver(fresh.waiters, null, SourceError.of(SourceError.Kind.TRANSIENT, failure));
    }
  }

  /**
   * Hands the answer to everyone who was waiting for it.
   *
   * <p>One waiter that throws must not stop the others from being told.
   */
  private void deliver(@NonNull List<Callback> waiters,
                       @Nullable MaterializedSource source,
                       @Nullable SourceError error) {
    for (final Callback waiter : new ArrayList<>(waiters)) {
      try {
        if (source != null) {
          waiter.onReady(source);
        } else if (error != null) {
          waiter.onFailed(error);
        }
      } catch (RuntimeException ignored) {
        // A waiter that cannot cope must not stop the others.
      }
    }
  }

  /**
   * Throws away the answer for one key.
   */
  public void invalidate(@NonNull Key key) {
    final String value = key.value();
    entries.remove(value);
    failPending(value);
  }

  /**
   * Throws away every answer of one kind.
   */
  public void invalidateType(@NonNull MediaSourceType type) {
    removeWithPrefix(type.code() + "|");
  }

  /**
   * Throws away every answer for one item, whatever the choices were.
   */
  public void invalidateTrack(@NonNull MediaSourceType type, @NonNull String trackId) {
    removeWithPrefix(type.code() + "|" + trackId + "|");
  }

  /**
   * Throws away the answers of one kind, and the lookups that are going on for them.
   *
   * <p>A lookup that is thrown away will never report back, so the callers that
   * were waiting for it are told rather than left waiting for ever.
   */
  private void removeWithPrefix(@NonNull String prefix) {
    entries.keySet().removeIf(s -> s.startsWith(prefix));
    final List<String> abandoned = new ArrayList<>();
    for (final String key : inFlight.keySet()) {
      if (key.startsWith(prefix)) abandoned.add(key);
    }
    for (final String key : abandoned) failPending(key);
  }

  /**
   * Gives up on a lookup that is going on and tells whoever was waiting for it.
   */
  private void failPending(@NonNull String key) {
    final Pending pending = inFlight.remove(key);
    if (pending == null) return;
    pending.answered = true;
    deliver(pending.waiters, null, SourceError.of(SourceError.Kind.TRANSIENT));
  }

  /**
   * Throws away everything.
   */
  public void clear() {
    entries.clear();
    final List<String> abandoned = new ArrayList<>(inFlight.keySet());
    for (final String key : abandoned) failPending(key);
  }

  public int size() {
    return entries.size();
  }

  public boolean isEmpty() {
    return entries.isEmpty();
  }

  @Nullable
  MaterializedSource peek(@NonNull Key key) {
    final Entry entry = entries.get(key.value());
    return entry == null ? null : entry.source;
  }
}
