package sysModules.sysPlayer.source;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.media3.common.MediaItem;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.source.MergingMediaSource;
import androidx.media3.exoplayer.source.MediaSource;

import org.schabi.newpipe.extractor.Image;
import org.schabi.newpipe.extractor.NewPipe;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.StreamInfo;
import org.schabi.newpipe.extractor.stream.SubtitlesStream;
import org.schabi.newpipe.extractor.stream.VideoStream;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import coreUtils.library.process.ThreadTask;

import sysModules.sysPlayer.director.PlayMode;
import sysModules.sysPlayer.source.yt.YTAudioPicker;
import sysModules.sysPlayer.source.yt.YTQualityPicker;
import sysModules.sysPlayer.source.yt.YTQualityPolicy;

/**
 * Plays a YouTube video.
 *
 * <p>The link that is actually played is signed and goes stale, so it is never stored.
 * What is stored is the video id, and the link is fetched again whenever it is needed.
 */
@OptIn(markerClass = UnstableApi.class)
public final class NewPipeFactory implements SourceFactory {

  /** How long a resolved set of links stays good for. */
  public static final long CACHE_TTL_MS = 300_000L;

  @NonNull private final ResolutionCache cache;
  /**
   * The qualities each video was found to offer, by the item they belong to.
   *
   * <p>They are only known once the video has been looked up, and looking it up
   * must not happen while a menu is opening. So they are remembered when the video
   * is looked up and read back without waiting for anything.
   */
  @NonNull private final Map<String, List<Options.Choice>> choicesByItem = new HashMap<>();
  /**
   * The audio languages each video was found to have, by the item they belong to.
   */
  @NonNull private final Map<String, List<String>> languagesByItem = new HashMap<>();

  public NewPipeFactory(@NonNull ResolutionCache cache) {
    this.cache = cache;
  }

  @NonNull
  @Override
  public MediaSourceType type() {
    return MediaSourceType.NEW_PIPE;
  }

  @NonNull
  @Override
  public Set<Capability> capabilities() {
    return Set.of(Capability.RESOLUTION_CHOICE, Capability.BANDWIDTH_AUDIO_ONLY);
  }

  @NonNull
  @Override
  public Options options(@NonNull Descriptor descriptor, @NonNull Overrides overrides) {
    // The list of qualities is only known once the video has been looked up, and
    // looking it up must not happen while a menu is opening. The qualities that
    // were found the last time are what can be shown without waiting, and the
    // choices that were made for this track are always in the list.
    final List<Options.Choice> choices = new ArrayList<>();
    choices.add(new Options.Choice("", "Auto"));
    final List<Options.Choice> known = choicesByItem.get(descriptor.identityKey());
    if (known != null) {
      for (final Options.Choice choice : known) {
        if (choice.value().isEmpty()) continue;
        choices.add(choice);
      }
    }
    final String pinned = overrides.pinnedResolution();
    if (pinned != null && !pinned.trim().isEmpty() && !contains(choices, pinned)) {
      // A quality the video does not offer is still offered, so the choice the
      // user made does not disappear from under them.
      choices.add(new Options.Choice(pinned, pinned));
    }
    return Options.of(choices);
  }

  private static boolean contains(@NonNull List<Options.Choice> choices, @NonNull String value) {
    for (final Options.Choice choice : choices) {
      if (choice.value().equals(value)) return true;
    }
    return false;
  }

  @NonNull
  @Override
  public List<String> audioLanguages(@NonNull Descriptor descriptor) {
    final List<String> known = languagesByItem.get(descriptor.identityKey());
    return known == null ? List.of() : known;
  }

  @Override
  public void materialize(@NonNull Context context,
                          @NonNull Descriptor descriptor,
                          @NonNull Overrides overrides,
                          @NonNull PlayMode playMode,
                          @NonNull QualityContext quality,
                          @NonNull Callback callback) {
    final String videoId = Identities.youTubeVideoId(descriptor.payload().get(Payload.KEY_VIDEO_ID));
    if (videoId.isEmpty()) {
      callback.onFailed(SourceError.of(SourceError.Kind.NOT_RESOLVABLE));
      return;
    }
    final Descriptor resolved = Descriptor
        .builder(MediaSourceType.NEW_PIPE, videoId)
        .title(descriptor.title())
        .artwork(descriptor.artwork())
        .uploader(descriptor.uploader())
        .durationMs(descriptor.durationMs())
        .payload(descriptor.payload())
        .build();

    cache.resolve(context, ResolutionCache.Key.of(resolved, overrides, playMode),
        CACHE_TTL_MS,
        loader -> extract(context, resolved, overrides, playMode, quality, loader),
        new ResolutionCache.Callback() {
          @Override
          public void onReady(@NonNull MaterializedSource source) {
            callback.onReady(source);
          }

          @Override
          public void onFailed(@NonNull SourceError error) {
            callback.onFailed(error);
          }
        });
  }

  @Override
  public void invalidate(@NonNull Descriptor descriptor) {
    cache.invalidateTrack(MediaSourceType.NEW_PIPE, descriptor.trackId());
    // The qualities the video was found to offer are thrown away with it, because
    // they are the qualities of a lookup that is no longer good.
    choicesByItem.remove(descriptor.identityKey());
    languagesByItem.remove(descriptor.identityKey());
  }

  private void extract(@NonNull Context context,
                       @NonNull Descriptor descriptor,
                       @NonNull Overrides overrides,
                       @NonNull PlayMode playMode,
                       @NonNull QualityContext quality,
                       @NonNull ResolutionCache.LoaderCallback callback) {
    final String videoId = descriptor.trackId();
    final String pageUrl = "https://www.youtube.com/watch?v=" + videoId;
    new ThreadTask.Builder<StreamInfo, Void>()
        .withBackgroundTask(progress -> {
          try {
            final StreamingService service = NewPipe.getServiceByUrl(pageUrl);
            return StreamInfo.getInfo(service, pageUrl);
          } catch (ExtractionException | IOException failure) {
            throw new IllegalStateException(failure);
          }
        })
        .withResultTask(info -> {
          try {
            callback.onLoaded(build(context, descriptor, overrides, playMode, quality, info));
          } catch (RuntimeException failure) {
            callback.onFailed(SourceError.of(SourceError.Kind.EMPTY, failure));
          }
        })        .withErrorTask(failure -> callback.onFailed(
            SourceError.ofLookupFailure(failure)))
        .build()
        .start();
  }

  @NonNull
  private MaterializedSource build(@NonNull Context context,
                                  @NonNull Descriptor descriptor,
                                  @NonNull Overrides overrides,
                                  @NonNull PlayMode playMode,
                                  @NonNull QualityContext quality,
                                  @NonNull StreamInfo info) {
    final YTQualityPolicy policy = YTQualityPolicy.of(
        quality.autoQualityEnabled(),
        quality.foreground(),
        quality.networkCeiling(),
        overrides.pinnedResolution());

    final List<AudioStream> streams = audioStreams(info);
    final AudioStream audio = YTAudioPicker.best(streams, policy,
        overrides.audioTrackPreference());
    final boolean audioOnly = playMode.isAudioOnly();
    rememberLanguages(descriptor, streams);
    final List<VideoStream> ranked = rankedVideoStreams(info, policy);
    rememberQualitiesOf(descriptor, ranked);
    final VideoStream video = audioOnly ? null : chooseVideo(ranked, policy, audio);

    if (video == null && audio == null) {
      throw new IllegalStateException("No playable streams for " + descriptor.trackId());
    }

    final List<MediaSubtitle> subtitles = BaseMaterializer.merge(
        toSubtitles(info.getSubtitles()), descriptor.attachedSubtitles());
    final boolean split = video != null && audio != null && video.isVideoOnly();

    if (video != null && video.getUrl() == null) {
      throw new IllegalStateException("The video stream has no address");
    }
    if (audio != null && audio.getUrl() == null) {
      throw new IllegalStateException("The audio stream has no address");
    }

    // The lookup is the only thing that knows what a shared link is called, and the
    // channel it came from. What the caller already knew wins, so a name that came
    // with the item is not replaced by a name the source would give it.
    final String title = firstNonEmpty(descriptor.title(), info.getName());
    final String uploader = firstNonEmpty(descriptor.uploader(), info.getUploaderName());
    final String artwork = firstNonEmpty(descriptor.artwork(),
        largestThumbnail(info.getThumbnails()));

    final MediaItem.Builder videoItem = BaseMaterializer
        .item(video != null ? video.getUrl() : audio.getUrl(),
            title, uploader, artwork);
    BaseMaterializer.withSubtitles(videoItem, subtitles, overrides.subtitleUrl());
    final MediaItem built = videoItem.build();

    final MediaSource source;
    final MediaItem audioItem;
    if (split) {
      // The video and the audio are separate streams, so they are played together.
      // The subtitles stay with the video, which is where the player expects them.
      audioItem = BaseMaterializer
          .item(audio.getUrl(), title, uploader, artwork)
          .build();
      source = BaseMaterializer.buildMerged(context, built, audioItem, null);
    } else {
      audioItem = null;
      source = BaseMaterializer.build(context, built, null);
    }

    final long durationMs = info.getDuration() > 0L
        ? info.getDuration() * 1000L
        : descriptor.durationMs();
    return new MaterializedSource(source,
        built,
        audioItem,
        metadata(title, uploader, artwork),
        subtitles,
        Map.of(),
        durationMs,
        audioOnly || video == null,
        true);
  }

  /**
   * The name, the channel and the picture the item is described by.
   *
   * <p>The player takes its metadata from here, so this is what the notification and
   * the media session show while the item plays.
   */
  @NonNull
  private androidx.media3.common.MediaMetadata metadata(@NonNull String title,
                                                        @NonNull String uploader,
                                                        @NonNull String artwork) {
    final androidx.media3.common.MediaMetadata.Builder metadata =
        new androidx.media3.common.MediaMetadata.Builder();
    if (!title.isEmpty()) metadata.setTitle(title);
    if (!uploader.isEmpty()) metadata.setArtist(uploader);
    final String picture = MediaUris.normalizeArtwork(artwork);
    if (!picture.isEmpty()) {
      metadata.setArtworkUri(android.net.Uri.parse(picture));
    }
    return metadata.build();
  }

  /**
   * The first of the two that says something, trimmed, or nothing.
   */
  @NonNull
  static String firstNonEmpty(@Nullable String preferred, @Nullable String fallback) {
    if (preferred != null && !preferred.trim().isEmpty()) return preferred.trim();
    if (fallback != null && !fallback.trim().isEmpty()) return fallback.trim();
    return "";
  }

  /**
   * The largest picture the lookup offered, or {@code null} when it offered none.
   *
   * <p>A service gives the same frame at several sizes, and the biggest one is the
   * one worth showing. A picture of an unknown size is still a picture, so it is
   * kept unless a measure of one was found.
   */
  @Nullable
  static String largestThumbnail(@Nullable List<Image> thumbnails) {
    if (thumbnails == null) return null;
    String largest = null;
    long largestArea = -1L;
    for (final Image image : thumbnails) {
      if (image == null) continue;
      final String url = image.getUrl();
      if (url == null || url.trim().isEmpty()) continue;
      final long area = (long) Math.max(image.getWidth(), 0)
          * Math.max(image.getHeight(), 0);
      if (area > largestArea) {
        largestArea = area;
        largest = url.trim();
      }
    }
    return largest;
  }

  @NonNull
  private List<AudioStream> audioStreams(@NonNull StreamInfo info) {
    final List<AudioStream> streams = new ArrayList<>();
    if (info.getAudioStreams() != null) streams.addAll(info.getAudioStreams());
    final boolean youtube = isYoutube(info.getServiceId());
    final List<AudioStream> playable = new ArrayList<>();
    for (final AudioStream stream : streams) {
      if (YTAudioPicker.isPlayable(stream, youtube, YTAudioPicker.itagOf(stream))) {
        playable.add(stream);
      }
    }
    return playable;
  }

  @Nullable
  private VideoStream chooseVideo(@NonNull List<VideoStream> ranked,
                                  @NonNull YTQualityPolicy policy,
                                  @Nullable AudioStream audio) {
    if (ranked.isEmpty()) return null;
    final String pinned = policy.overrideResolution();
    if (pinned != null && !pinned.isEmpty()) {
      final VideoStream matched = YTQualityPicker.match(ranked, pinned);
      if (matched != null) return matched;
    }
    VideoStream chosen = YTQualityPicker.pick(ranked, policy.ceiling());
    if (chosen != null && chosen.isVideoOnly() && audio == null) {
      final VideoStream muxed = muxed(ranked);
      if (muxed != null) chosen = muxed;
    }
    return chosen;
  }

  /**
   * The video streams that can be played, best first.
   */
  @NonNull
  private List<VideoStream> rankedVideoStreams(@NonNull StreamInfo info,
                                               @NonNull YTQualityPolicy policy) {
    final List<VideoStream> candidates = new ArrayList<>();
    if (info.getVideoStreams() != null) candidates.addAll(info.getVideoStreams());
    if (info.getVideoOnlyStreams() != null) {
      candidates.addAll(info.getVideoOnlyStreams());
    }
    final boolean youtube = isYoutube(info.getServiceId());
    final List<VideoStream> playable = new ArrayList<>();
    for (final VideoStream stream : candidates) {
      final String url = stream.getUrl();
      final Integer itag = stream.getItagItem() == null ? null : stream.getItagItem().id;
      if (YTQualityPicker.isPlayable(stream, youtube, itag,
          url != null && !url.isEmpty())) {
        playable.add(stream);
      }
    }
    if (playable.isEmpty()) return List.of();
    return YTQualityPicker.rank(playable, policy.prefersLowerBitrate());
  }

  /**
   * Remembers the qualities a video was found to offer.
   *
   * <p>They are what the quality menu shows, so they have to be the ones the video
   * really has rather than a fixed list. The name of the quality is the one the
   * player matches on, so a chosen quality still finds its stream afterwards.
   */
  private void rememberQualitiesOf(@NonNull Descriptor descriptor,
                                   @NonNull List<VideoStream> ranked) {
    final List<String> resolutions = new ArrayList<>();
    for (final VideoStream stream : ranked) {
      if (stream == null) continue;
      resolutions.add(stream.getResolution());
    }
    rememberQualities(descriptor, resolutions);
  }

  void rememberQualities(@NonNull Descriptor descriptor, @NonNull List<String> resolutions) {
    choicesByItem.put(descriptor.identityKey(), qualityChoices(resolutions));
  }

  /**
   * Remembers the audio languages a video was found to have.
   *
   * <p>They are the second axis of choice, the one beside the quality. A language is
   * named the way the player names it, so a chosen language still finds its track
   * afterwards.
   */
  private void rememberLanguages(@NonNull Descriptor descriptor,
                                 @NonNull List<AudioStream> streams) {
    final Set<String> seen = new LinkedHashSet<>();
    final List<String> languages = new ArrayList<>();
    for (final AudioStream stream : streams) {
      if (stream == null) continue;
      final Locale locale = stream.getAudioLocale();
      if (locale == null) continue;
      final String tag = locale.getISO3Language();
      if (tag == null || tag.trim().isEmpty()) continue;
      if (!seen.add(tag)) continue;
      languages.add(tag);
    }
    languagesByItem.put(descriptor.identityKey(), languages);
  }

  /**
   * The choices a set of resolutions makes, best first and without repeats.
   */
  @NonNull
  static List<Options.Choice> qualityChoices(@NonNull List<String> resolutions) {
    final Set<String> seen = new LinkedHashSet<>();
    final List<Options.Choice> choices = new ArrayList<>();
    for (final String resolution : resolutions) {
      if (resolution == null || resolution.trim().isEmpty()) continue;
      if (!seen.add(resolution)) continue;
      choices.add(new Options.Choice(resolution, resolution));
    }
    return choices;
  }

  @Nullable
  private VideoStream muxed(@NonNull List<VideoStream> ranked) {
    for (final VideoStream stream : ranked) {
      if (stream != null && !stream.isVideoOnly()) return stream;
    }
    return null;
  }

  private static boolean isYoutube(int serviceId) {
    return serviceId == 0;
  }

  /**
   * The subtitle tracks a video offers. A track whose format cannot be worked out is
   * left out rather than guessed at.
   */
  @NonNull
  static List<MediaSubtitle> toSubtitles(@Nullable List<SubtitlesStream> streams) {
    if (streams == null || streams.isEmpty()) return Collections.emptyList();
    final Set<String> seen = new LinkedHashSet<>();
    final List<MediaSubtitle> result = new ArrayList<>();
    for (final SubtitlesStream stream : streams) {
      if (stream == null) continue;
      final String url = stream.getUrl();
      if (url == null || url.trim().isEmpty()) continue;
      // The extension of a subtitle stream is the bare format, such as "vtt", so
      // it has to be looked at as a format and not as a file name.
      final String mimeType = mimeTypeForExtension(stream.getExtension());
      if (mimeType.isEmpty()) continue;
      if (!seen.add(url)) continue;
      result.add(new MediaSubtitle(url, stream.getLanguageTag(),
          stream.getDisplayLanguageName(), mimeType));
    }
    return Collections.unmodifiableList(result);
  }

  /**
   * The name of a format, used to work out what a subtitle file is.
   */
  @NonNull
  static String mimeTypeForExtension(@Nullable String extension) {
    if (extension == null) return "";
    final String suffix = extension.trim().toLowerCase(Locale.ROOT);
    if (suffix.isEmpty()) return "";
    if (suffix.contains("vtt")) return MediaSubtitle.MimeTypes.TEXT_VTT;
    if (suffix.contains("ttml")) return MediaSubtitle.MimeTypes.APPLICATION_TTML;
    if (suffix.contains("srt") || suffix.contains("subrip")) {
      return MediaSubtitle.MimeTypes.APPLICATION_SUBRIP;
    }
    if (suffix.contains("ssa") || suffix.contains("ass")) {
      return MediaSubtitle.MimeTypes.TEXT_SSA;
    }
    return "";
  }
}
