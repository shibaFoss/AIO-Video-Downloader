package sysModules.sysPlayer.director;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Decides the order tracks are presented in.
 *
 * <p>There are two orders. The base order is the canonical one, the order the tracks sit
 * in the queue. The presentation order is what the user sees, which is the base order
 * until shuffling is turned on.
 *
 * <p>Turning shuffle off restores the base order exactly, including any edits made
 * while shuffling was on. Keeping a separate copy of the pre-shuffle order, as an
 * earlier implementation did, loses those edits and loses the track that was playing.
 */
public final class OrderEngine {

  @NonNull private final List<Long> base = new ArrayList<>();
  @NonNull private final List<Long> order = new ArrayList<>();
  private boolean shuffled;
  private long currentId = -1L;
  @NonNull private final Random random;

  public OrderEngine() {
    this(new Random());
  }

  public OrderEngine(@NonNull Random random) {
    this.random = random;
  }

  /**
   * The canonical order of the tracks.
   */
  @NonNull
  public List<Long> baseOrder() {
    return Collections.unmodifiableList(new ArrayList<>(base));
  }

  /**
   * The order the tracks are shown in.
   */
  @NonNull
  public List<Long> presentationOrder() {
    return Collections.unmodifiableList(new ArrayList<>(order));
  }

  public boolean isShuffled() {
    return shuffled;
  }

  public long currentId() {
    return currentId;
  }

  /**
   * Replaces the whole queue. The first track becomes the current one unless a
   * different current track is named.
   */
  public void reset(@NonNull List<Long> ids, long current) {
    base.clear();
    base.addAll(ids);
    order.clear();
    order.addAll(ids);
    shuffled = false;
    currentId = ids.contains(current) ? current : (ids.isEmpty() ? -1L : ids.get(0));
  }

  public void setCurrent(long id) {
    currentId = id;
  }

  /**
   * Adds a track to the end of the queue.
   */
  public void add(long id) {
    if (base.contains(id)) return;
    base.add(id);
    order.add(id);
  }

  /**
   * Removes a track from the queue. The current track is cleared when it is the one
   * that goes.
   */
  public void remove(long id) {
    base.remove(id);
    order.remove(id);
    if (currentId == id) currentId = -1L;
  }

  /**
   * Moves a track to a new position in the base order.
   *
   * <p>While shuffled the surrounding tracks keep their shuffled arrangement and the
   * moved track lands at the position its new ordinal implies.
   */
  public void move(long id, int toIndex) {
    final int from = base.indexOf(id);
    if (from < 0) return;
    final int target = Math.max(0, Math.min(toIndex, base.size() - 1));
    if (from == target) return;
    base.remove(from);
    base.add(target, id);
    if (!shuffled) {
      order.clear();
      order.addAll(base);
      return;
    }
    order.remove(id);
    order.add(Math.min(target, order.size()), id);
  }

  /**
   * Brings the order back in line with the queue after it changed.
   *
   * <p>Tracks that are still there keep the position the user sees. Tracks that are
   * new are added at the end, and tracks that are gone are dropped. The order is never
   * rearranged, so a queue that is being edited while it plays does not jump around.
   *
   * <p>{@code ids} is the queue in its own order: it becomes the base order, which is
   * what unshuffling restores and what a move is measured against. The caller owns
   * that order; this method does not try to work it out.
   *
   * <p>Membership is a hash set, not a scan of the lists: this runs on every play,
   * next and previous, and a queue can hold thousands of tracks.
   */
  public void resync(@NonNull List<Long> ids) {
    final Set<Long> available = new HashSet<>(ids);
    final Set<Long> keptIds = new HashSet<>(order.size() * 2);
    final List<Long> kept = new ArrayList<>(order.size());
    for (final Long id : order) {
      if (available.contains(id) && keptIds.add(id)) kept.add(id);
    }
    for (final Long id : ids) {
      if (keptIds.add(id)) kept.add(id);
    }
    base.clear();
    base.addAll(ids);
    order.clear();
    order.addAll(kept);
    if (!available.contains(currentId)) {
      currentId = kept.isEmpty() ? -1L : kept.get(0);
    }
  }

  /**
   * Turns shuffling on, putting the current track first and arranging the rest.
   */
  public void shuffle() {
    if (base.size() <= 1) {
      shuffled = false;
      return;
    }
    final List<Long> arranged = new ArrayList<>();
    if (currentId >= 0 && base.contains(currentId)) {
      arranged.add(currentId);
    }
    final List<Long> rest = new ArrayList<>(base);
    rest.removeAll(arranged);
    Collections.shuffle(rest, random);
    arranged.addAll(rest);
    order.clear();
    order.addAll(arranged);
    shuffled = true;
  }

  /**
   * Turns shuffling off and restores the base order exactly.
   */
  public void unshuffle() {
    order.clear();
    order.addAll(base);
    shuffled = false;
  }

  /**
   * Turns shuffling on or off.
   *
   * @return whether shuffling is now on
   */
  public boolean toggleShuffle() {
    if (shuffled) {
      unshuffle();
    } else {
      shuffle();
    }
    return shuffled;
  }

  public int indexOf(long id) {
    return order.indexOf(id);
  }

  public int size() {
    return order.size();
  }

  public boolean isEmpty() {
    return order.isEmpty();
  }

  @Nullable
  public Long idAt(int index) {
    if (index < 0 || index >= order.size()) return null;
    return order.get(index);
  }

  /**
   * The index of the track that plays after the current one.
   *
   * <p>Repeat-one is not handled here. The player loops the track on its own, so
   * the engine is only asked for a next track when the user asks for one or when
   * the current one has failed, and in both cases the answer is a different track.
   *
   * @return the next index, or {@code -1} when the queue is finished
   */
  public int nextIndex(@NonNull RepeatMode mode) {
    return nextIndexAfter(indexOf(currentId), mode);
  }

  /**
   * The index of the track that plays after a given one.
   *
   * @return the next index, or {@code -1} when the queue is finished
   */
  public int nextIndexAfter(int index, @NonNull RepeatMode mode) {
    if (order.isEmpty()) return -1;
    if (index < 0) return 0;
    if (index + 1 < order.size()) return index + 1;
    return mode == RepeatMode.ALL ? 0 : -1;
  }

  /**
   * Whether the track after the given one is the one at the beginning again.
   *
   * <p>That is the queue going round, which only happens under repeat-all.
   */
  public boolean wrapsAfter(int index, @NonNull RepeatMode mode) {
    if (order.isEmpty()) return false;
    if (index < 0) return false;
    if (index + 1 < order.size()) return false;
    return mode == RepeatMode.ALL;
  }

  /**
   * The index of the track that plays before the current one.
   *
   * @return the previous index, or {@code -1} when there is none
   */
  public int previousIndex(@NonNull RepeatMode mode) {
    if (order.isEmpty()) return -1;
    final int current = indexOf(currentId);
    if (current < 0) return order.isEmpty() ? -1 : 0;
    if (current > 0) return current - 1;
    return mode == RepeatMode.ALL ? order.size() - 1 : -1;
  }
}
