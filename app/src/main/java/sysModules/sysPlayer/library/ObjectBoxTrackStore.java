package sysModules.sysPlayer.library;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import io.objectbox.Box;
import io.objectbox.BoxStore;

import sysModules.sysPlayer.data.PlayerQueueRow;
import sysModules.sysPlayer.data.PlayerSessionRow;
import sysModules.sysPlayer.data.PlayerTrackRow;
import sysModules.sysPlayer.data.PlayerTrackRow_;

/**
 * The ObjectBox backed store.
 *
 * <p>Every write goes through a transaction that touches only the rows it changes.
 * Rewriting a whole table on every change loses data if the process dies halfway
 * through, which is exactly what a queue does when the user is rearranging it.
 */
public final class ObjectBoxTrackStore implements TrackStore {

  @NonNull private final BoxStore store;

  public ObjectBoxTrackStore(@NonNull BoxStore store) {
    this.store = store;
  }

  @NonNull
  @Override
  public List<PlayerQueueRow> queues() {
    final List<PlayerQueueRow> rows = queueBox().getAll();
    rows.sort(Comparator
        .comparingInt((PlayerQueueRow row) -> row.kind)
        .thenComparing(row -> row.name == null ? "" : row.name,
            String.CASE_INSENSITIVE_ORDER));
    return rows;
  }

  @Nullable
  @Override
  public PlayerQueueRow queue(long id) {
    return queueBox().get(id);
  }

  @Override
  public long putQueue(@NonNull PlayerQueueRow row) {
    return queueBox().put(row);
  }

  @Override
  public void removeQueue(long id) {
    queueBox().remove(id);
  }

  @NonNull
  @Override
  public List<PlayerTrackRow> tracks(long queueId) {
    try (io.objectbox.query.Query<PlayerTrackRow> query = trackBox()
        .query(PlayerTrackRow_.queueId.equal(queueId))
        .order(PlayerTrackRow_.ordinal)
        .build()) {
      final List<PlayerTrackRow> rows = query.find();
      return rows == null ? new ArrayList<>() : rows;
    }
  }

  @NonNull
  @Override
  public List<Long> trackIds(long queueId) {
    try (io.objectbox.query.Query<PlayerTrackRow> query = trackBox()
        .query(PlayerTrackRow_.queueId.equal(queueId))
        .order(PlayerTrackRow_.ordinal)
        .build()) {
      // findIds() keeps the order the query asks for. A property query does not:
      // PropertyQuery documents that it ignores the order of the query it came
      // from, so .order() above would silently do nothing and the queue would come
      // back in whatever order the database walked it.
      final long[] ids = query.findIds();
      final List<Long> list = new ArrayList<>(ids.length);
      for (long id : ids) list.add(id);
      return list;
    }
  }

  @Override
  public int trackCount(long queueId) {
    try (io.objectbox.query.Query<PlayerTrackRow> query = trackBox()
        .query(PlayerTrackRow_.queueId.equal(queueId))
        .build()) {
      // count() asks the database, so no row is read and no JSON is decoded. It is
      // called from inside the caller's transaction, which is where the queue is
      // being appended to.
      return (int) Math.min(Integer.MAX_VALUE, query.count());
    }
  }

  @Nullable
  @Override
  public PlayerTrackRow track(long id) {
    return trackBox().get(id);
  }

  @Nullable
  @Override
  public PlayerTrackRow trackOf(@NonNull String type, @NonNull String trackId) {
    try (io.objectbox.query.Query<PlayerTrackRow> query = trackBox()
        .query(PlayerTrackRow_.type.equal(type).and(PlayerTrackRow_.trackId.equal(trackId)))
        .build()) {
      return query.findFirst();
    }
  }

  @Override
  public long putTrack(@NonNull PlayerTrackRow row) {
    return trackBox().put(row);
  }

  @Override
  public void removeTrack(long id) {
    trackBox().remove(id);
  }

  @Nullable
  @Override
  public PlayerSessionRow session() {
    final List<PlayerSessionRow> rows = sessionBox().getAll();
    return rows.isEmpty() ? null : rows.get(0);
  }

  /**
   * Stores the session.
   *
   * <p>There is only ever one session, so the row that is already there is updated
   * rather than a new one being added. Letting the id be zero would insert a new row
   * every time, and the session could then never be read back.
   */
  @Override
  public void putSession(@NonNull PlayerSessionRow row) {
    final List<PlayerSessionRow> rows = sessionBox().getAll();
    if (rows.isEmpty()) {
      row.id = 0L;
      sessionBox().put(row);
      return;
    }
    row.id = rows.get(0).id;
    sessionBox().put(row);
  }

  @Override
  public void clearSession() {
    // Only the one row is taken off. Removing the whole table would take off
    // rows that belong to a build that wrote more than one.
    final List<PlayerSessionRow> rows = sessionBox().getAll();
    for (final PlayerSessionRow row : rows) {
      sessionBox().remove(row.id);
    }
  }

  @Override
  public void runInTx(@NonNull Runnable action) {
    try {
      store.callInTx(() -> {
        action.run();
        return null;
      });
    } catch (RuntimeException failure) {
      throw failure;
    } catch (Exception failure) {
      throw new IllegalStateException("The queue change could not be saved", failure);
    }
  }

  @NonNull
  private Box<PlayerQueueRow> queueBox() {
    return store.boxFor(PlayerQueueRow.class);
  }

  @NonNull
  private Box<PlayerTrackRow> trackBox() {
    return store.boxFor(PlayerTrackRow.class);
  }

  @NonNull
  private Box<PlayerSessionRow> sessionBox() {
    return store.boxFor(PlayerSessionRow.class);
  }
}
