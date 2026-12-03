package sysModules.sysPlayer.source;

import android.content.Context;

import androidx.annotation.NonNull;

import java.util.List;
import java.util.Set;

import sysModules.sysPlayer.director.PlayMode;

/**
 * Turns a description of an item into something playable.
 *
 * <p>The director asks for a track and gets either a playable source or a reason why
 * there is not one. It never asks what kind of item it is dealing with.
 */
public interface SourceResolver {

  /**
   * The result of a resolve.
   */
  interface Callback extends SourceFactory.Callback {
  }

  void resolve(@NonNull Context context,
               @NonNull Descriptor descriptor,
               @NonNull Overrides overrides,
               @NonNull PlayMode playMode,
               @NonNull QualityContext quality,
               @NonNull Callback callback);

  /**
   * The choices this item offers, and the ones already made for it.
   *
   * <p>They are read-only and must never block: they are what a menu shows, and a
   * menu cannot wait for the network.
   */
  @NonNull
  Options optionsOf(@NonNull Descriptor descriptor, @NonNull Overrides overrides);

  /**
   * The audio languages a source offers for an item.
   *
   * <p>They are read-only and never blocking, the same as the choices: they are
   * what a menu shows, and a menu cannot wait for the network.
   */
  @NonNull
  List<String> audioLanguagesOf(@NonNull Descriptor descriptor);

  /**
   * Makes the artwork for an item, if it has any, and says where it is.
   *
   * <p>It is made away from the player, so the media does not wait for a picture.
   */
  void artworkOf(@NonNull Context context,
                 @NonNull Descriptor descriptor,
                 @NonNull SourceFactory.ArtworkCallback callback);

  /**
   * The kinds of choice this kind of item can make.
   */
  @NonNull
  Set<Capability> capabilitiesOf(@NonNull MediaSourceType type);

  /**
   * Throws away anything cached for an item, so the next attempt starts from scratch.
   */
  void invalidate(@NonNull Descriptor descriptor);
}
