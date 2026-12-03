package sysModules.sysPlayer.source;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.source.MediaSource;

import java.util.List;
import java.util.Map;

/**
 * A track that has been turned into something the player can play.
 *
 * <p>This is the boundary between describing an item and playing it. Everything that
 * needs the network has already happened by the time one of these exists, and the
 * player never looks behind it.
 *
 * <p>It also knows how to make itself again. The player takes the media source over
 * and lets go of it when it is done, so a source that is handed out twice has to be
 * built twice. What is kept is the description of the stream, not the stream.
 */
@OptIn(markerClass = UnstableApi.class)
public final class MaterializedSource {

  @NonNull private final MediaSource mediaSource;
  @Nullable private final MediaItem mediaItem;
  @Nullable private final MediaItem audioItem;
  @NonNull private final MediaMetadata metadata;
  @NonNull private final List<MediaSubtitle> subtitles;
  @NonNull private final Map<String, String> headers;
  private final long durationMs;
  private final boolean audioOnly;
  private final boolean volatilePayload;

  public MaterializedSource(@NonNull MediaSource mediaSource,
                            @Nullable MediaItem mediaItem,
                            @NonNull MediaMetadata metadata,
                            @NonNull List<MediaSubtitle> subtitles,
                            long durationMs,
                            boolean audioOnly,
                            boolean volatilePayload) {
    this(mediaSource, mediaItem, null, metadata, subtitles, Map.of(), durationMs,
        audioOnly, volatilePayload);
  }

  public MaterializedSource(@NonNull MediaSource mediaSource,
                            @Nullable MediaItem mediaItem,
                            @Nullable MediaItem audioItem,
                            @NonNull MediaMetadata metadata,
                            @NonNull List<MediaSubtitle> subtitles,
                            @NonNull Map<String, String> headers,
                            long durationMs,
                            boolean audioOnly,
                            boolean volatilePayload) {
    this.mediaSource = mediaSource;
    this.mediaItem = mediaItem;
    this.audioItem = audioItem;
    this.metadata = metadata;
    this.subtitles = subtitles == null ? List.of() : List.copyOf(subtitles);
    this.headers = headers == null ? Map.of() : Map.copyOf(headers);
    this.durationMs = Math.max(durationMs, 0L);
    this.audioOnly = audioOnly;
    this.volatilePayload = volatilePayload;
  }

  @NonNull
  public MediaSource mediaSource() {
    return mediaSource;
  }

  /**
   * The item this source was built from.
   *
   * <p>It carries the title and the artwork of the track, which is what a caller
   * needs to know about what is being played.
   */
  @Nullable
  public MediaItem mediaItem() {
    return mediaItem;
  }

  @NonNull
  public MediaMetadata metadata() {
    return metadata;
  }

  /**
   * The subtitles that came with the item.
   *
   * <p>They are the module's own kind rather than the player's, so they can be
   * written down and offered again after a restart. The player's own
   * configurations are built from them and put on the media item.
   */
  @NonNull
  public List<MediaSubtitle> subtitles() {
    return subtitles;
  }

  public long durationMs() {
    return durationMs;
  }

  public boolean isAudioOnly() {
    return audioOnly;
  }

  /**
   * Whether the links inside this source can go stale, which is the case for anything
   * signed or time limited.
   */
  public boolean isVolatilePayload() {
    return volatilePayload;
  }

  /**
   * The same source again, with a media source of its own.
   *
   * <p>The player lets go of the media source it is given when the stream is
   * replaced, so a source that is handed out a second time has to be built again.
   * A source that was not built from an item cannot be built again and is handed
   * out as it is.
   */
  @NonNull
  public MaterializedSource rebuilt(@NonNull android.content.Context context) {
    if (mediaItem == null) return this;
    final MediaSource source = audioItem == null
        ? BaseMaterializer.build(context, mediaItem, headers)
        : BaseMaterializer.buildMerged(context, mediaItem, audioItem, headers);
    return new MaterializedSource(source, mediaItem, audioItem, metadata, subtitles,
        headers, durationMs, audioOnly, volatilePayload);
  }
}
