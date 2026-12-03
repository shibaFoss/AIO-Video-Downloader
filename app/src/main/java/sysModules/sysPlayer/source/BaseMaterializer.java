package sysModules.sysPlayer.source;

import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.media3.exoplayer.source.MergingMediaSource;

import com.nextgen.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import coreUtils.library.strings.StringHelper;

/**
 * The one place a media item is built.
 *
 * <p>Four sources used to build their own media item, their own metadata and their
 * own data source, and the copies drifted apart. This is the single version of that
 * work.
 */
@OptIn(markerClass = UnstableApi.class)
public final class BaseMaterializer {

  private BaseMaterializer() {
  }

  /**
   * A data source that sends the request headers along with every request.
   */
  @NonNull
  public static DataSource.Factory dataSourceFactory(@NonNull Context context,
                                                     @Nullable Map<String, String> headers) {
    final DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
        .setUserAgent(userAgentOf(headers))
        .setAllowCrossProtocolRedirects(true);
    if (headers != null && !headers.isEmpty()) {
      http.setDefaultRequestProperties(headers);
    }
    return new DefaultDataSource.Factory(context, http);
  }

  /**
   * The user agent to use.
   *
   * <p>A provider that asks for a particular user agent is obeyed. The factory's
   * agent is applied after the request headers, so a header that named one would
   * otherwise be quietly replaced.
   */
  @NonNull
  private static String userAgentOf(@Nullable Map<String, String> headers) {
    if (headers != null) {
      for (final Map.Entry<String, String> entry : headers.entrySet()) {
        if (entry.getKey() == null) continue;
        if (!"user-agent".equalsIgnoreCase(entry.getKey().trim())) continue;
        final String value = entry.getValue();
        if (value != null && !value.trim().isEmpty()) return value.trim();
      }
    }
    return userAgent();
  }

  /**
   * A media item with the title, the uploader and the artwork already on it.
   */
  @NonNull
  public static MediaItem.Builder item(@NonNull String uri,
                                       @Nullable String title,
                                       @Nullable String artist,
                                       @Nullable String artwork) {
    final MediaItem.Builder item = new MediaItem.Builder().setUri(Uri.parse(uri));
    final MediaMetadata.Builder metadata = new MediaMetadata.Builder();
    if (title != null && !title.trim().isEmpty()) {
      metadata.setTitle(title.trim());
    }
    if (artist != null && !artist.trim().isEmpty()) {
      metadata.setArtist(artist.trim());
    }
    final String artworkUri = MediaUris.normalizeArtwork(artwork);
    if (!artworkUri.isEmpty()) metadata.setArtworkUri(Uri.parse(artworkUri));
    item.setMediaMetadata(metadata.build());
    return item;
  }

  /**
   * Turns a media item into a source the player can play.
   */
  @NonNull
  public static MediaSource build(@NonNull Context context,
                                  @NonNull MediaItem item,
                                  @Nullable Map<String, String> headers) {
    return new DefaultMediaSourceFactory(dataSourceFactory(context, headers))
        .createMediaSource(item);
  }

  /**
   * Builds a source that carries a video stream and a separate audio stream.
   */
  @NonNull
  public static MediaSource buildMerged(@NonNull Context context,
                                        @NonNull MediaItem videoItem,
                                        @NonNull MediaItem audioItem,
                                        @Nullable Map<String, String> headers) {
    return new MergingMediaSource(
        build(context, videoItem, headers),
        build(context, audioItem, headers));
  }

  /**
   * Adds the subtitle tracks to a media item.
   */
  @NonNull
  public static MediaItem.Builder withSubtitles(@NonNull MediaItem.Builder item,
                                                @NonNull List<MediaSubtitle> subtitles,
                                                @Nullable String preferredUrl) {
    final List<MediaItem.SubtitleConfiguration> configurations =
        MediaSubtitle.toConfigurations(subtitles, preferredUrl);
    if (!configurations.isEmpty()) item.setSubtitleConfigurations(configurations);
    return item;
  }

  /**
   * The subtitles a track is played with: the ones that came with the source and the
   * ones the user attached to it.
   *
   * <p>The two kinds are kept apart in the database but are played together, and a
   * track that is in both lists is only offered once.
   */
  @NonNull
  public static List<MediaSubtitle> merge(@NonNull List<MediaSubtitle> own,
                                           @NonNull List<MediaSubtitle> attached) {
    if (attached.isEmpty()) return own;
    final List<MediaSubtitle> merged = new ArrayList<>(own);
    for (final MediaSubtitle subtitle : attached) {
      if (subtitle == null) continue;
      if (contains(merged, subtitle.url())) continue;
      merged.add(subtitle);
    }
    return merged;
  }

  private static boolean contains(@NonNull List<MediaSubtitle> subtitles, @NonNull String url) {
    for (final MediaSubtitle subtitle : subtitles) {
      if (subtitle != null && subtitle.url().equals(url)) return true;
    }
    return false;
  }

  @NonNull
  private static String userAgent() {
    try {
      final String value = StringHelper.getText(R.string.ua_browser_desktop);
      if (value != null && !value.trim().isEmpty()) return value.trim();
    } catch (RuntimeException ignored) {
    }
    return "Mozilla/5.0";
  }
}
