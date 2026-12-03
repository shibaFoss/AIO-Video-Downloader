package sysModules.sysPlayer.source;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.media3.common.util.UnstableApi;

import com.nextgen.R;
import com.nextgen.movieplugin.SubtitleFile;
import com.nextgen.movieplugin.utils.ExtractorLink;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import coreUtils.library.strings.StringHelper;

import sysModules.moviesPlugin.cinestream.CineStreamBridge;
import sysModules.moviesPlugin.metadata.MovieMediaType;
import sysModules.sysPlayer.director.PlayMode;

/**
 * Plays a film or an episode by asking the providers for it.
 *
 * <p>The links the providers give out are signed and go stale, so they are never
 * stored. The item keeps the coordinates of what it is, and the links are asked for
 * again each time it is played. When the user has picked a provider before, that
 * choice is used; a provider that turns out to be broken is not swapped out halfway
 * through a track, it is simply used the next time.
 */
@OptIn(markerClass = UnstableApi.class)
public final class CineStreamFactory implements SourceFactory {

  @NonNull private final Map<String, Options> choicesByItem = new HashMap<>();

  @NonNull
  @Override
  public MediaSourceType type() {
    return MediaSourceType.CINE_STREAM;
  }

  @NonNull
  @Override
  public Set<Capability> capabilities() {
    return Set.of(Capability.LINK_CHOICE);
  }

  @NonNull
  @Override
  public Options options(@NonNull Descriptor descriptor, @NonNull Overrides overrides) {
    final Options options = choicesByItem.get(descriptor.identityKey());
    return options == null ? Options.empty() : options;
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
    final Payload payload = descriptor.payload();
    final int tmdbId = payload.getInt(Payload.KEY_TMDB_ID, -1);
    if (tmdbId <= 0) {
      callback.onFailed(SourceError.of(SourceError.Kind.NOT_RESOLVABLE));
      return;
    }
    final MovieMediaType mediaType = MovieMediaType.fromTmdb(
        payload.get(Payload.KEY_MEDIA_TYPE));
    if (mediaType == null || !mediaType.hasDetailEndpoint()) {
      callback.onFailed(SourceError.of(SourceError.Kind.NOT_RESOLVABLE));
      return;
    }
    final int season = payload.getInt(Payload.KEY_SEASON, 0);
    final int episode = payload.getInt(Payload.KEY_EPISODE, 0);

    final List<ExtractorLink> links = new ArrayList<>();
    final List<SubtitleFile> subtitles = new ArrayList<>();
    final List<String> artwork = new ArrayList<>();

    final CineStreamBridge.Request request = CineStreamBridge
        .resolveEpisodeOrMovie(tmdbId, mediaType, season, episode,
        new CineStreamBridge.Listener() {
          @Override
          public void onLink(@NonNull ExtractorLink link) {
            if (link != null) links.add(link);
          }

          @Override
          public void onSubtitle(@NonNull SubtitleFile subtitle) {
            if (subtitle != null) subtitles.add(subtitle);
          }

          @Override
          public void onArtwork(@Nullable String posterUrl) {
            if (posterUrl != null && !posterUrl.trim().isEmpty()) {
              artwork.add(posterUrl.trim());
            }
          }

          @Override
          public void onComplete(@NonNull List<? extends ExtractorLink> found,
                                  @Nullable String failure) {
            deliver(context, descriptor, overrides, playMode, links, subtitles,
                artwork, failure, callback);
          }
        });
    running = request;
  }

  /**
   * The lookup that is going on at the moment, so that it can be stopped.
   */
  @Nullable private volatile CineStreamBridge.Request running;

  @Override
  public void invalidate(@NonNull Descriptor descriptor) {
    final CineStreamBridge.Request request = running;
    if (request != null) {
      request.cancel();
      running = null;
    }
    choicesByItem.remove(descriptor.identityKey());
  }

  private void deliver(@NonNull Context context,
                       @NonNull Descriptor descriptor,
                       @NonNull Overrides overrides,
                       @NonNull PlayMode playMode,
                       @NonNull List<ExtractorLink> links,
                       @NonNull List<SubtitleFile> subtitles,
                       @NonNull List<String> artwork,
                       @Nullable String failure,
                       @NonNull Callback callback) {
    if (links.isEmpty()) {
      // The providers say why they could not find anything, and that is worth
      // passing on rather than replacing with a bare "not resolvable".
      callback.onFailed(SourceError.of(
          isNetworkComplaint(failure) ? SourceError.Kind.TRANSIENT
              : SourceError.Kind.NOT_RESOLVABLE,
          failure == null || failure.trim().isEmpty() ? null : new IllegalStateException(failure)));
      return;
    }
    rememberChoices(descriptor, links);

    final ExtractorLink link = chosenLink(links, overrides.pinnedResolution());
    final String url = link.getUrl();
    if (url == null || url.trim().isEmpty()) {
      callback.onFailed(SourceError.of(SourceError.Kind.EMPTY));
      return;
    }

    try {
      final Map<String, String> headers = link.getHeaders();
      final String poster = artwork.isEmpty()
          ? descriptor.payload().get(Payload.KEY_POSTER_URL)
          : artwork.get(0);
      final String title = descriptor.title().isEmpty()
          ? link.getName()
          : descriptor.title();

      final androidx.media3.common.MediaItem.Builder item = BaseMaterializer
          .item(url.trim(), title, link.getSource(), poster);
      final List<MediaSubtitle> tracks = BaseMaterializer.merge(
          toSubtitles(subtitles), descriptor.attachedSubtitles());
      BaseMaterializer.withSubtitles(item, tracks, overrides.subtitleUrl());
      final androidx.media3.common.MediaItem mediaItem = item.build();

      callback.onReady(new MaterializedSource(
          BaseMaterializer.build(context, mediaItem, headers),
          mediaItem,
          mediaItem.mediaMetadata,
          tracks,
          descriptor.durationMs(),
          playMode.isAudioOnly(),
          true));
    } catch (RuntimeException problem) {
      callback.onFailed(SourceError.of(SourceError.Kind.EMPTY, problem));
    }
  }

  private void rememberChoices(@NonNull Descriptor descriptor,
                                @NonNull List<ExtractorLink> links) {
    final List<Options.Choice> choices = new ArrayList<>();
    for (final ExtractorLink link : links) {
      if (link == null) continue;
      choices.add(new Options.Choice(qualityValueOf(link), qualityLabelOf(link)));
    }
    choicesByItem.put(descriptor.identityKey(), Options.of(choices));
  }

  /**
   * The link the user chose, found by the quality they picked.
   *
   * <p>The links are signed and go stale, so they cannot be stored and neither can
   * an index into them. The quality is what the user chose, and it is what is kept.
   */
  @NonNull
  private static ExtractorLink chosenLink(@NonNull List<ExtractorLink> links,
                                          @Nullable String wantedQuality) {
    if (wantedQuality != null && !wantedQuality.trim().isEmpty()) {
      for (final ExtractorLink link : links) {
        if (link == null) continue;
        if (wantedQuality.equals(qualityValueOf(link))) return link;
      }
    }
    return links.get(0);
  }

  /**
   * Whether a provider's complaint is about the network rather than the item.
   *
   * <p>The providers say why they found nothing in their own words, and there is
   * nothing else to go on. These are the words a network failure comes with, and
   * they are the difference between a track that is worth trying again and one
   * that is not there.
   */
  private static boolean isNetworkComplaint(@Nullable String failure) {
    if (failure == null) return false;
    final String lower = failure.toLowerCase(Locale.ROOT);
    return lower.contains("timeout")
        || lower.contains("timed out")
        || lower.contains("connection")
        || lower.contains("connect")
        || lower.contains("host")
        || lower.contains("network")
        || lower.contains("unreachable")
        || lower.contains("reset")
        || lower.contains("socket");
  }

  /**
   * What identifies a link between one play and the next.
   */
  @NonNull
  private static String qualityValueOf(@NonNull ExtractorLink link) {    final int quality = link.getQuality();
    if (quality > 0) return Integer.toString(quality);
    final String name = link.getName();
    return name == null || name.trim().isEmpty() ? "" : name.trim();
  }

  /**
   * What the viewer sees for a link.
   */
  @NonNull
  private static String qualityLabelOf(@NonNull ExtractorLink link) {
    final int quality = link.getQuality();
    if (quality > 0) return StringHelper.getText(R.string.player_quality_label, quality);
    final String name = link.getName();
    return name == null || name.trim().isEmpty() ? "" : name.trim();
  }

  /**
   * The subtitle tracks the providers offered. Their format is worked out from the
   * address, and a track whose format cannot be worked out is offered without one so
   * the player can look at the file itself.
   */
  @NonNull
  static List<MediaSubtitle> toSubtitles(@NonNull List<SubtitleFile> files) {
    if (files.isEmpty()) return Collections.emptyList();
    final List<MediaSubtitle> tracks = new ArrayList<>();
    for (final SubtitleFile file : files) {
      if (file == null) continue;
      final String url = file.getUrl();
      if (url == null || url.trim().isEmpty()) continue;
      tracks.add(new MediaSubtitle(url.trim(), file.getLang(), file.getLang(), null));
    }
    return Collections.unmodifiableList(tracks);
  }
}
