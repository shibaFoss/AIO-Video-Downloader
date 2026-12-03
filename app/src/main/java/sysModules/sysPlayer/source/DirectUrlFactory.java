package sysModules.sysPlayer.source;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.OptIn;
import androidx.media3.common.util.UnstableApi;

import java.util.List;
import java.util.Map;
import java.util.Set;

import sysModules.sysPlayer.director.PlayMode;

/**
 * Plays a link that was given to the player directly.
 *
 * <p>Some providers need a request header to serve the file, so the headers travel
 * with the item rather than being worked out at play time.
 */
@OptIn(markerClass = UnstableApi.class)
public final class DirectUrlFactory implements SourceFactory {

  @NonNull
  @Override
  public MediaSourceType type() {
    return MediaSourceType.DIRECT_URL;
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
                          @NonNull PlayMode playMode,
                          @NonNull QualityContext quality,
                          @NonNull Callback callback) {
    final String url = descriptor.payload().get(Payload.KEY_URL);
    if (!MediaUris.isHttp(url)) {
      callback.onFailed(SourceError.of(SourceError.Kind.NOT_RESOLVABLE));
      return;
    }
    final Map<String, String> headers = descriptor.payload().headers();
    try {
      final List<MediaSubtitle> subtitles = descriptor.attachedSubtitles();
      final androidx.media3.common.MediaItem.Builder builder = BaseMaterializer
          .item(url, descriptor.title(), descriptor.uploader(), descriptor.artwork());
      BaseMaterializer.withSubtitles(builder, subtitles, overrides.subtitleUrl());
      final androidx.media3.common.MediaItem item = builder.build();
      callback.onReady(new MaterializedSource(
          BaseMaterializer.build(context, item, headers),
          item,
          item.mediaMetadata,
          subtitles,
          descriptor.durationMs(),
          playMode.isAudioOnly(),
          false));
    } catch (RuntimeException failure) {
      callback.onFailed(SourceError.of(SourceError.Kind.EMPTY, failure));
    }
  }

  @Override
  public void invalidate(@NonNull Descriptor descriptor) {
    // Nothing is cached for a direct link.
  }
}
