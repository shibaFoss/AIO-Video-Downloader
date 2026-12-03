package sysModules.sysPlayer.source;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;
import java.util.Set;

import sysModules.sysPlayer.director.PlayMode;

/**
 * One kind of playable item.
 *
 * <p>Every source says what it can do and how to turn a description of an item into
 * something playable. Nothing outside a factory needs to know what kind of item it is
 * dealing with.
 */
public interface SourceFactory {

  /**
   * What this source is.
   */
  @NonNull
  MediaSourceType type();

  /**
   * The choices this source offers while it is being resolved.
   */
  @NonNull
  Set<Capability> capabilities();

  /**
   * The choices on offer for a particular item. This never blocks and never reaches
   * the network.
   */
  @NonNull
  Options options(@NonNull Descriptor descriptor, @NonNull Overrides overrides);

  /**
   * The audio languages a particular item is offered in.
   *
   * <p>They are the second axis of choice, the one beside the quality. Like the
   * quality they are only known once the item has been looked up, so this never
   * blocks and never reaches the network: it says what was found last time.
   */
  @NonNull
  List<String> audioLanguages(@NonNull Descriptor descriptor);

  /**
   * Turns a description of an item into something playable.
   */
  void materialize(@NonNull Context context,
                   @NonNull Descriptor descriptor,
                   @NonNull Overrides overrides,
                   @NonNull PlayMode playMode,
                   @NonNull QualityContext quality,
                   @NonNull Callback callback);

  /**
   * Throws away anything cached for an item.
   */
  void invalidate(@NonNull Descriptor descriptor);

  /**
   * Makes the artwork for an item, if it has any.
   *
   * <p>A local file has no poster, and the only picture of it is a frame of it.
   * That takes a moment to make, and the media must not wait for it: the picture
   * is made here, away from the player, and it arrives when it is ready.
   *
   * <p>A source with a poster of its own has nothing to make.
   */
  default void artwork(@NonNull Context context,
                       @NonNull Descriptor descriptor,
                       @NonNull ArtworkCallback callback) {
    callback.onArtwork(null);
  }

  /**
   * Where the artwork ended up.
   */
  interface ArtworkCallback {

    /**
     * @param artwork where the picture is, or nothing when there is none.
     */
    void onArtwork(@Nullable String artwork);
  }

  interface Callback {
    void onReady(@NonNull MaterializedSource source);

    void onFailed(@NonNull SourceError error);
  }
}
