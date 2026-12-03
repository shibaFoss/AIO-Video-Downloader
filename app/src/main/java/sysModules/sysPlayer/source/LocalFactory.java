package sysModules.sysPlayer.source;

import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.OptIn;
import androidx.media3.common.util.UnstableApi;

import java.io.File;
import java.util.List;
import java.util.Set;

import coreUtils.library.process.ThreadTask;

import sysModules.sysPlayer.director.PlayMode;

/**
 * Plays a file that is on the device.
 */
@OptIn(markerClass = UnstableApi.class)
public final class LocalFactory implements SourceFactory {

  @NonNull
  @Override
  public MediaSourceType type() {
    return MediaSourceType.LOCAL_FILE;
  }

  @NonNull
  @Override
  public Set<Capability> capabilities() {
    return Set.of();
  }

  @NonNull
  @Override
  public Options options(@NonNull Descriptor descriptor, @NonNull Overrides overrides) {
    return Options.empty();
  }

  @NonNull
  @Override
  public List<String> audioLanguages(@NonNull Descriptor descriptor) {
    // This kind of source carries one audio track, so there is no choice to offer.
    return List.of();
  }

  @Override
  public void materialize(@NonNull Context context,
                          @NonNull Descriptor descriptor,
                          @NonNull Overrides overrides,
                          @NonNull PlayMode mode,
                          @NonNull QualityContext quality,
                          @NonNull Callback callback) {
    final String uri = MediaUris.normalizeLocal(
        descriptor.payload().get(Payload.KEY_URI));
    final String reason = MediaUris.unsupportedReason(uri);
    if (reason != null) {
      callback.onFailed(SourceError.of(SourceError.Kind.NOT_RESOLVABLE));
      return;
    }
    // A content:// URI is answered by its provider and there is no file to ask
    // about, so there is nothing to wait for: the two questions below are cheap
    // and the round trip through a background thread was the whole cost. A
    // file:// URI keeps the hop, because File.exists() on a cold path can block.
    if (!MediaUris.SCHEME_FILE.equals(MediaUris.schemeOf(uri))) {
      deliver(context, descriptor, overrides, mode, uri,
          MediaArtwork.cached(context, uri), callback);
      return;
    }
    // Asking the disk whether a file is there is work, and the player is on the
    // main thread when it asks, so it is done away from it. The artwork is made
    // here too, for the same reason: a local file has no poster, and the only
    // picture of it is a frame of it.
    new ThreadTask.Builder<LocalMedia, Void>()
        .withBackgroundTask(progress -> {
          if (!exists(uri)) return LocalMedia.absent();
          return LocalMedia.of(MediaArtwork.cached(context, uri));
        })
        .withResultTask(found -> {
          if (!found.present) {
            callback.onFailed(SourceError.of(SourceError.Kind.NOT_RESOLVABLE));
            return;
          }
          deliver(context, descriptor, overrides, mode, uri, found.artwork, callback);
        })
        .withErrorTask(failure -> callback.onFailed(
            SourceError.ofLookupFailure(failure)))
        .build()
        .start();
  }

  /**
   * Hands the player the media, once what it needs to know is known.
   */
  private static void deliver(@NonNull Context context,
                              @NonNull Descriptor descriptor,
                              @NonNull Overrides overrides,
                              @NonNull PlayMode mode,
                              @NonNull String uri,
                              @NonNull String artwork,
                              @NonNull Callback callback) {
    try {
      final List<MediaSubtitle> subtitles = descriptor.attachedSubtitles();
      final androidx.media3.common.MediaItem.Builder builder = BaseMaterializer
          .item(uri, descriptor.title(), descriptor.uploader(),
              artwork.isEmpty() ? descriptor.artwork() : artwork);
      BaseMaterializer.withSubtitles(builder, subtitles, overrides.subtitleUrl());
      final androidx.media3.common.MediaItem item = builder.build();
      callback.onReady(new MaterializedSource(
          BaseMaterializer.build(context, item, null),
          item,
          item.mediaMetadata,
          subtitles,
          descriptor.durationMs(),
          mode.isAudioOnly(),
          false));
    } catch (RuntimeException failure) {
      callback.onFailed(SourceError.of(SourceError.Kind.EMPTY, failure));
    }
  }

  @Override
  public void artwork(@NonNull Context context,
                      @NonNull Descriptor descriptor,
                      @NonNull ArtworkCallback callback) {
    final String uri = MediaUris.normalizeLocal(
        descriptor.payload().get(Payload.KEY_URI));
    if (uri.isEmpty()) {
      callback.onArtwork(null);
      return;
    }
    // The picture is made away from the player, so the media does not wait for a
    // frame to be decoded. The blurred picture goes with it: the screen shows
    // that one behind the visualiser, and it is made here so that it is there
    // by the time the screen asks for it.
    new ThreadTask.Builder<String, Void>()
      .withBackgroundTask(progress -> MediaArtwork.generateWithBlur(context, uri))
        .withResultTask(artwork -> callback.onArtwork(artwork))
        .withErrorTask(failure -> callback.onArtwork(null))
        .build()
        .start();
  }

  @Override
  public void invalidate(@NonNull Descriptor descriptor) {
    // Nothing is cached for a local file.
  }

  private static boolean exists(@NonNull String uri) {
    try {
      if (!MediaUris.SCHEME_FILE.equals(MediaUris.schemeOf(uri))) return true;
      final String path = Uri.parse(uri).getPath();
      if (path == null || path.isEmpty()) return false;
      return new File(path).exists();
    } catch (RuntimeException failure) {
      return false;
    }
  }
}
