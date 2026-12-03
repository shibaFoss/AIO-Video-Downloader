package sysModules.sysPlayer.library;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

import sysModules.sysPlayer.data.MediaRows;
import sysModules.sysPlayer.data.OverridesCodec;
import sysModules.sysPlayer.data.PlayerQueueRow;
import sysModules.sysPlayer.data.PlayerSessionRow;
import sysModules.sysPlayer.data.PlayerTrackRow;
import sysModules.sysPlayer.data.SubtitleCodec;
import sysModules.sysPlayer.data.TrackerCodec;
import sysModules.sysPlayer.director.PlayMode;
import sysModules.sysPlayer.director.RepeatMode;
import sysModules.sysPlayer.source.Descriptor;
import sysModules.sysPlayer.source.MediaSubtitle;
import sysModules.sysPlayer.source.Descriptor;
import sysModules.sysPlayer.source.Overrides;

/**
 * Everything the player stores, and the rules that govern it.
 *
 * <p>The library never touches the player. It knows how to create queues, how to keep
 * their tracks in order, and how to remember where the user was, and nothing else.
 */
public final class Library {

  @NonNull public static final String NOW_PLAYING_NAME = "Now Playing";
  @NonNull public static final String CONTINUE_WATCHING_NAME = "Continue watching";

  @NonNull private final TrackStore store;

  public Library(@NonNull TrackStore store) {
    this.store = store;
  }

  @NonNull
  public TrackStore store() {
    return store;
  }

  // ---------------------------------------------------------------- queues

  /**
   * Creates a queue.
   *
   * @throws IllegalStateException when the name is already taken
   */
  public long createQueue(@Nullable String name) {
    final long[] id = new long[1];
    final boolean[] refused = new boolean[1];
    final String[] refusedName = new String[1];
    store.runInTx(() -> {
      final List<PlayerQueueRow> existing = store.queues();
      String wanted = name == null || name.trim().isEmpty()
          ? unusedName(existing)
          : name.trim();
      for (final PlayerQueueRow row : existing) {
        if (row.kind != PlayerQueueRow.KIND_PLAYLIST) continue;
        if (!MediaRows.isDuplicateName(wanted, row.name, true)) continue;
        refused[0] = true;
        refusedName[0] = wanted;
        return;
      }
      final long now = System.currentTimeMillis();
      id[0] = store.putQueue(
          new PlayerQueueRow(wanted, PlayerQueueRow.KIND_PLAYLIST, now));
    });
    if (refused[0]) {
      throw new IllegalStateException(
          "A queue called " + refusedName[0] + " already exists");
    }
    return id[0];
  }

  /**
   * A name for a queue that is not taken yet.
   */
  @NonNull
  private static String unusedName(@NonNull List<PlayerQueueRow> existing) {
    for (int attempt = 1; attempt < 10_000; attempt++) {
      final String candidate = MediaRows.defaultQueueName(attempt - 1);
      boolean taken = false;
      for (final PlayerQueueRow row : existing) {
        if (MediaRows.isDuplicateName(candidate, row.name, true)) {
          taken = true;
          break;
        }
      }
      if (!taken) return candidate;
    }
    return MediaRows.defaultQueueName(existing.size());
  }

  @NonNull
  public List<QueueSummary> queues() {
    final List<QueueSummary> summaries = new ArrayList<>();
    for (final PlayerQueueRow row : store.queues()) {
      summaries.add(summarize(row));
    }
    return summaries;
  }

  @Nullable
  public QueueSummary queue(long queueId) {
    final PlayerQueueRow row = store.queue(queueId);
    return row == null ? null : summarize(row);
  }

  /**
   * The queue that holds what is playing right now, created on first use.
   */
  public long nowPlayingQueueId() {
    final long[] id = new long[1];
    store.runInTx(() -> {
      for (final PlayerQueueRow row : store.queues()) {
        if (row.kind == PlayerQueueRow.KIND_NOW_PLAYING) {
          id[0] = row.id;
          return;
        }
      }
      final long now = System.currentTimeMillis();
      id[0] = store.putQueue(
          new PlayerQueueRow(NOW_PLAYING_NAME, PlayerQueueRow.KIND_NOW_PLAYING, now));
    });
    return id[0];
  }

  /**
   * Removes a queue and everything in it.
   */
  public boolean deleteQueue(long queueId) {
    final PlayerQueueRow row = store.queue(queueId);
    if (row == null) return false;
    final boolean[] removed = new boolean[1];
    store.runInTx(() -> {
      final List<PlayerTrackRow> tracks = store.tracks(queueId);
      for (final PlayerTrackRow track : tracks) store.removeTrack(track.id);
      store.removeQueue(queueId);
      // A session that points at a queue that no longer exists cannot be resumed,
      // so the binding is dropped rather than left dangling.
      final PlayerSessionRow session = store.session();
      if (session != null && session.queueId == queueId) store.clearSession();
      removed[0] = true;
    });
    return removed[0];
  }

  /**
   * Gives a queue a new name.
   *
   * @throws IllegalStateException when the name is already taken
   */
  public void renameQueue(long queueId, @Nullable String name) {
    final PlayerQueueRow row = store.queue(queueId);
    if (row == null) return;
    final String wanted = name == null || name.trim().isEmpty()
        ? unusedName(store.queues())
        : name.trim();
    final boolean[] refused = new boolean[1];
    store.runInTx(() -> {
      for (final PlayerQueueRow other : store.queues()) {
        if (other.id == queueId) continue;
        if (other.kind != PlayerQueueRow.KIND_PLAYLIST) continue;
        if (!MediaRows.isDuplicateName(wanted, other.name, true)) continue;
        refused[0] = true;
        return;
      }
      final PlayerQueueRow current = store.queue(queueId);
      if (current == null) return;
      current.name = wanted;
      current.updatedAt = System.currentTimeMillis();
      store.putQueue(current);
    });
    if (refused[0]) {
      throw new IllegalStateException(
          "A queue called " + wanted + " already exists");
    }
  }

  // ---------------------------------------------------------------- tracks

  /**
   * The tracks of a queue, in order.
   */
  @NonNull
  public List<PlayerTrackRow> tracks(long queueId) {
    return store.tracks(queueId);
  }

  /**
   * The track IDs of a queue, in order.
   */
  @NonNull
  public List<Long> trackIds(long queueId) {
    return store.trackIds(queueId);
  }

  /**
   * Adds a track to the end of a queue.
   */
  public long addTrack(long queueId, @NonNull Descriptor descriptor) {
    final long[] id = new long[1];
    store.runInTx(() -> {
      final PlayerTrackRow row = new PlayerTrackRow();
      row.queueId = queueId;
      // Ordinals are kept dense, so the count is where the queue ends. Counting is
      // a query; reading every row to ask how many there are is not.
      row.ordinal = store.trackCount(queueId);
      TrackerCodec.applyDescriptor(row, descriptor);
      id[0] = store.putTrack(row);
    });
    return id[0];
  }

  /**
   * Adds several tracks to the end of a queue, in the order given.
   *
   * <p>The queue is counted once instead of once per track. The legacy importer is
   * the caller: it moves a whole history across in one transaction, and reading the
   * growing queue for every row would make that quadratic.
   *
   * @return the id of each added track, in the same order
   */
  @NonNull
  public List<Long> addTracks(long queueId, @NonNull List<Descriptor> descriptors) {
    final List<Long> ids = new ArrayList<>(descriptors.size());
    if (descriptors.isEmpty()) return ids;
    store.runInTx(() -> {
      int ordinal = store.trackCount(queueId);
      for (final Descriptor descriptor : descriptors) {
        final PlayerTrackRow row = new PlayerTrackRow();
        row.queueId = queueId;
        row.ordinal = ordinal++;
        TrackerCodec.applyDescriptor(row, descriptor);
        ids.add(store.putTrack(row));
      }
    });
    return ids;
  }

  /**
   * Removes a track and closes the gap it leaves behind.
   */
  public boolean removeTrack(long queueId, long trackId) {
    final boolean[] removed = new boolean[1];
    store.runInTx(() -> {
      final PlayerTrackRow row = store.track(trackId);
      if (row == null || row.queueId != queueId) return;
      final List<PlayerTrackRow> remaining = store.tracks(queueId);
      remaining.removeIf(track -> track.id == trackId);
      store.removeTrack(trackId);
      MediaRows.normalizeOrdinals(remaining);
      for (final PlayerTrackRow track : remaining) store.putTrack(track);
      removed[0] = true;
    });
    return removed[0];
  }

  /**
   * Moves a track to a new position in its queue.
   */
  public void moveTrack(long queueId, long trackId, int toOrdinal) {
    store.runInTx(() -> {
      final List<PlayerTrackRow> tracks = store.tracks(queueId);
      int from = -1;
      for (int index = 0; index < tracks.size(); index++) {
        if (tracks.get(index).id == trackId) {
          from = index;
          break;
        }
      }
      if (from < 0) return;
      final int target = Math.max(0, Math.min(toOrdinal, tracks.size() - 1));
      if (from == target) return;
      final PlayerTrackRow moved = tracks.remove(from);
      tracks.add(target, moved);
      MediaRows.normalizeOrdinals(tracks);
      for (final PlayerTrackRow track : tracks) store.putTrack(track);
    });
  }

  /**
   * Removes every track from a queue.
   */
  public void clearQueue(long queueId) {
    store.runInTx(() -> {
      final List<PlayerTrackRow> tracks = store.tracks(queueId);
      for (final PlayerTrackRow track : tracks) store.removeTrack(track.id);
    });
  }

  public void markCompleted(long trackId, boolean completed) {
    store.runInTx(() -> {
      final PlayerTrackRow row = store.track(trackId);
      if (row == null || row.completed == completed) return;
      row.completed = completed;
      store.putTrack(row);
    });
  }

  public void setPlayedAt(long trackId, long epochMs) {
    store.runInTx(() -> {
      final PlayerTrackRow row = store.track(trackId);
      if (row == null) return;
      row.playedAt = epochMs;
      store.putTrack(row);
    });
  }

  /**
   * Writes down how far into a track the user got.
   *
   * <p>A position of zero is not written over a position the user had already
   * reached. A track that has not really started does not wipe out the point they
   * got to last time.
   */
  public void setPositionMs(long trackId, long positionMs) {
    final long value = Math.max(positionMs, 0L);
    if (value <= 0L) return;
    store.runInTx(() -> {
      final PlayerTrackRow row = store.track(trackId);
      if (row == null) return;
      if (row.positionMs > value) return;
      row.positionMs = value;
      store.putTrack(row);
    });
  }

  /**
   * Brings a track row's description up to date.
   *
   * <p>The title, the artwork and the uploader are what the caller knows about the
   * item, and they can change: a file opened from a file manager has a better name
   * than the one that was guessed the first time. The identity of the track does
   * not change, so the row is found again and not made again.
   */
  public void refreshDescription(long trackId, @NonNull Descriptor descriptor) {
    store.runInTx(() -> {
      final PlayerTrackRow row = store.track(trackId);
      if (row == null) return;
      if (!descriptor.title().isEmpty()) row.title = descriptor.title();
      if (!descriptor.artwork().isEmpty()) row.artwork = descriptor.artwork();
      if (!descriptor.uploader().isEmpty()) row.uploader = descriptor.uploader();
      store.putTrack(row);
    });
  }

  /**
   * Writes down the picture of a track, when it has none.
   *
   * <p>A poster that came with the item is not replaced: only a track with no
   * picture at all is given one, and that is the one the source made from the
   * media itself.
   */
  public void refreshArtwork(long trackId, @NonNull String artwork) {
    final String trimmed = artwork.trim();
    if (trimmed.isEmpty()) return;
    store.runInTx(() -> {
      final PlayerTrackRow row = store.track(trackId);
      if (row == null) return;
      if (row.artwork != null && !row.artwork.trim().isEmpty()) return;
      row.artwork = trimmed;
      store.putTrack(row);
    });
  }

  /**
   * Gives a track a name, when it has none.
   *
   * <p>A link shared from another app arrives with nothing but its address: the
   * lookup that finds the media is the only thing that knows what the item is
   * called. The name goes on the row because the row is what the screen and the
   * notification are built from, and a track that already has a name keeps it.
   *
   * @return whether the name was written
   */
  public boolean refreshTitleIfEmpty(long trackId, @NonNull String title) {
    final String trimmed = title.trim();
    if (trimmed.isEmpty()) return false;
    final boolean[] written = new boolean[1];
    store.runInTx(() -> {
      final PlayerTrackRow row = store.track(trackId);
      if (row == null) return;
      if (row.title != null && !row.title.trim().isEmpty()) return;
      row.title = trimmed;
      store.putTrack(row);
      written[0] = true;
    });
    return written[0];
  }

  /**
   * Marks a track as one that cannot be played, so that it is not offered.
   */
  public void markMissing(long trackId, boolean missing) {
    store.runInTx(() -> {
      final PlayerTrackRow row = store.track(trackId);
      if (row == null) return;
      row.missing = missing;
      store.putTrack(row);
    });
  }

  /**
   * A track by its id.
   */
  @Nullable
  public PlayerTrackRow track(long trackId) {
    return store.track(trackId);
  }

  /**
   * The track that points at the same item, in whichever queue it is in.
   *
   * <p>This is how an item that has been played before is found again, so that
   * it is picked up rather than added a second time. The position and the choices
   * the user made for it are on that track, and a new track would not have them.
   */
  @Nullable
  public PlayerTrackRow trackOf(@NonNull Descriptor descriptor) {
    final String type = descriptor.type().code();
    final String trackId = descriptor.trackId();
    return store.trackOf(type, trackId);
  }

  /**
   * How far into a track the user got.
   *
   * <p>This is the one place the position is kept. The session record names the
   * track the position belongs to, and does not keep a copy of it.
   */
  public long positionMsOf(long trackId) {
    final PlayerTrackRow row = store.track(trackId);
    return row == null ? 0L : Math.max(row.positionMs, 0L);
  }

  // ---------------------------------------------------------------- subtitles

  @NonNull
  public List<MediaSubtitle> builtInSubtitlesOf(long trackId) {
    final PlayerTrackRow row = store.track(trackId);
    return row == null ? new ArrayList<>() : SubtitleCodec.decode(row.builtInSubtitlesJson);
  }

  @NonNull
  public List<MediaSubtitle> attachedSubtitlesOf(long trackId) {
    final PlayerTrackRow row = store.track(trackId);
    return row == null ? new ArrayList<>() : SubtitleCodec.decode(row.attachedSubtitlesJson);
  }

  public void setBuiltInSubtitles(long trackId, @NonNull List<MediaSubtitle> subtitles) {
    store.runInTx(() -> {
      final PlayerTrackRow row = store.track(trackId);
      if (row == null) return;
      row.builtInSubtitlesJson = SubtitleCodec.encode(subtitles);
      store.putTrack(row);
    });
  }

  public void setAttachedSubtitles(long trackId, @NonNull List<MediaSubtitle> subtitles) {
    store.runInTx(() -> {
      final PlayerTrackRow row = store.track(trackId);
      if (row == null) return;
      row.attachedSubtitlesJson = SubtitleCodec.encode(subtitles);
      store.putTrack(row);
    });
  }

  // ---------------------------------------------------------------- overrides

  @NonNull
  public Overrides overridesOf(long trackId) {
    final PlayerTrackRow row = store.track(trackId);
    return row == null ? Overrides.empty() : OverridesCodec.decode(row.overridesJson);
  }

  public void updateOverrides(long trackId, @NonNull Overrides overrides) {
    store.runInTx(() -> {
      final PlayerTrackRow row = store.track(trackId);
      if (row == null) return;
      row.overridesJson = OverridesCodec.encode(overrides);
      store.putTrack(row);
    });
  }

  // ---------------------------------------------------------------- session

  @Nullable
  public PlayerSessionRow loadSession() {
    return store.session();
  }

  /**
   * Stores the session: which queue and which track were playing, and the modes.
   *
   * <p>The position is not stored here. It belongs to the track, and the track row
   * is where it is kept.
   */
  public void saveSession(long queueId,
                           long trackId,
                           int ordinal,
                           @NonNull RepeatMode repeat,
                           boolean shuffled,
                           @NonNull PlayMode playMode) {
    final PlayerSessionRow row = new PlayerSessionRow();
    row.id = 0L;
    row.queueId = queueId;
    row.trackId = trackId;
    row.ordinal = Math.max(ordinal, 0);
    row.repeatMode = repeat.persistedValue();
    row.shuffled = shuffled;
    row.playMode = playMode.persistedValue();
    row.updatedAt = System.currentTimeMillis();
    store.runInTx(() -> store.putSession(row));
  }

  /**
   * Forgets the stored session, so the next start does not try to resume.
   */
  public void clearSession() {
    store.runInTx(() -> store.clearSession());
  }

  // ---------------------------------------------------------------- helpers

  @NonNull
  private QueueSummary summarize(@NonNull PlayerQueueRow row) {
    final List<PlayerTrackRow> tracks = store.tracks(row.id);
    String artwork = "";
    for (final PlayerTrackRow track : tracks) {
      if (track.artwork != null && !track.artwork.trim().isEmpty()) {
        artwork = track.artwork.trim();
        break;
      }
    }
    return new QueueSummary(row.id,
        row.name == null ? "" : row.name,
        row.kind,
        tracks.size(),
        artwork);
  }

  /**
   * A queue as the interface shows it.
   */
  public static final class QueueSummary {

    private final long id;
    @NonNull private final String name;
    private final int kind;
    private final int trackCount;
    @NonNull private final String firstArtwork;

    QueueSummary(long id,
                 @NonNull String name,
                 int kind,
                 int trackCount,
                 @NonNull String firstArtwork) {
      this.id = id;
      this.name = name;
      this.kind = kind;
      this.trackCount = trackCount;
      this.firstArtwork = firstArtwork;
    }

    public long id() {
      return id;
    }

    @NonNull
    public String name() {
      return name;
    }

    public int kind() {
      return kind;
    }

    public boolean isNowPlaying() {
      return kind == PlayerQueueRow.KIND_NOW_PLAYING;
    }

    public int trackCount() {
      return trackCount;
    }

    @NonNull
    public String firstArtwork() {
      return firstArtwork;
    }
  }
}
