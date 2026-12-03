package sysModules.sysPlayer.library;

import androidx.annotation.NonNull;

import java.util.function.LongSupplier;

import sysModules.sysPlayer.director.PlayMode;
import sysModules.sysPlayer.director.RepeatMode;

/**
 * Writes the playback position back to the database.
 *
 * <p>Writing the position on every tick would mean a database write every second for
 * the whole length of a track. Instead the position is kept in memory and written at
 * most once every few seconds, and immediately whenever something happens that would
 * otherwise lose it: a pause, a seek that settled, a change of track, or the service
 * going away.
 *
 * <p>The position belongs to the track, and the track row is where it lives. The
 * saver does not keep a second copy of it in the session record.
 */
public final class BookmarkSaver {

  @NonNull public static final long COALESCE_MS = 5_000L;

  @NonNull private final Library library;
  @NonNull private final LongSupplier clock;

  private long queueId = -1L;
  private long trackId = -1L;
  private int ordinal;
  private long pendingPositionMs;
  private long lastWriteMs = Long.MIN_VALUE;
  @NonNull private RepeatMode repeat = RepeatMode.NONE;
  private boolean shuffled;
  @NonNull private PlayMode playMode = PlayMode.AUTO;

  public BookmarkSaver(@NonNull Library library) {
    this(library, System::currentTimeMillis);
  }

  public BookmarkSaver(@NonNull Library library, @NonNull LongSupplier clock) {
    this.library = library;
    this.clock = clock;
  }

  /**
   * Points the saver at the track that is playing. The track that was playing is
   * flushed first so its position is not lost.
   */
  public void setCurrent(long queueId, long trackId, int ordinal) {
    if (this.queueId == queueId && this.trackId == trackId) {
      this.ordinal = ordinal;
      return;
    }
    flush();
    this.queueId = queueId;
    this.trackId = trackId;
    this.ordinal = ordinal;
    // The track already has a position, from a time when it was played. Starting
    // from there means a track that has not really started does not wipe it out.
    this.pendingPositionMs = library.positionMsOf(trackId);
    this.lastWriteMs = Long.MIN_VALUE;
  }

  public void setModes(@NonNull RepeatMode repeat,
                       boolean shuffled,
                       @NonNull PlayMode playMode) {
    this.repeat = repeat;
    this.shuffled = shuffled;
    this.playMode = playMode;
  }

  /**
   * Records the position and writes it when the coalescing window has passed.
   */
  public void update(long positionMs) {
    final long value = Math.max(positionMs, 0L);
    // A position of zero means the track has not really started, so it must not
    // wipe out the point the user had reached last time.
    if (value <= 0L) return;
    pendingPositionMs = value;
    if (trackId < 0L) return;
    final long now = clock.getAsLong();
    if (lastWriteMs != Long.MIN_VALUE && now - lastWriteMs < COALESCE_MS) return;
    library.setPositionMs(trackId, pendingPositionMs);
    lastWriteMs = now;
  }

  /**
   * Writes the position and the session straight away.
   *
   * <p>A position of zero is not written. A track that has not really started must
   * not wipe out the point the user had reached last time.
   */
  public void flush() {
    if (trackId < 0L) return;
    if (pendingPositionMs > 0L) {
      library.setPositionMs(trackId, pendingPositionMs);
    }
    library.saveSession(queueId, trackId, ordinal, repeat, shuffled, playMode);
    lastWriteMs = clock.getAsLong();
  }

  /**
   * Writes the position straight away, without touching the session.
   *
   * <p>Used when the position has to be safe now: the viewer paused, or seeked
   * somewhere. The session is not written because it has not changed.
   */
  public void flushPosition() {
    if (trackId < 0L) return;
    if (pendingPositionMs <= 0L) return;
    library.setPositionMs(trackId, pendingPositionMs);
    lastWriteMs = clock.getAsLong();
  }

  /**
   * Where a track was left, as this saver remembers it.
   *
   * <p>The saver's own copy can be fresher than the row, because a position is
   * written at most once every few seconds but is remembered the whole time. A
   * track the saver does not point at has only the row to go on.
   */
  public long positionOf(long trackId) {
    if (trackId == this.trackId && pendingPositionMs > 0L) return pendingPositionMs;
    return library.positionMsOf(trackId);
  }
}
