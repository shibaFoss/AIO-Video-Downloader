package sysModules.sysPlayer.library;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;

import sysModules.sysPlayer.data.PlayerQueueRow;
import sysModules.sysPlayer.data.PlayerSessionRow;
import sysModules.sysPlayer.data.PlayerTrackRow;

/**
 * The persistence port the player reads and writes through.
 *
 * <p>The library talks to storage through this interface rather than to ObjectBox
 * directly. That keeps the queue rules, which are where the interesting behaviour lives,
 * testable on a plain JVM: the rules can be exercised against an in-memory store
 * without a device or an emulator.
 */
public interface TrackStore {

  /**
   * Every queue, in a stable order.
   */
  @NonNull
  List<PlayerQueueRow> queues();

  @Nullable
  PlayerQueueRow queue(long id);

  /**
   * Inserts or updates a queue and returns its id.
   */
  long putQueue(@NonNull PlayerQueueRow row);

  void removeQueue(long id);

  /**
   * The tracks of one queue, ordered by their ordinal.
   */
  @NonNull
  List<PlayerTrackRow> tracks(long queueId);

  /**
   * The track IDs of one queue, ordered by their ordinal.
   */
  @NonNull
  List<Long> trackIds(long queueId);

  /**
   * How many tracks one queue holds.
   *
   * <p>It exists so that appending a track does not have to read the whole queue to
   * find out where the end is. Ordinals are kept dense — a removal closes the gap —
   * so the count is the next ordinal.
   */
  int trackCount(long queueId);

  @Nullable
  PlayerTrackRow track(long id);

  @Nullable
  PlayerTrackRow trackOf(@NonNull String type, @NonNull String trackId);

  long putTrack(@NonNull PlayerTrackRow row);

  void removeTrack(long id);

  /**
   * The single stored session, or {@code null} when there is none.
   */
  @Nullable
  PlayerSessionRow session();

  void putSession(@NonNull PlayerSessionRow row);

  /**
   * Forgets the session.
   */
  void clearSession();

  /**
   * Runs an action as one atomic change.
   */
  void runInTx(@NonNull Runnable action);
}
