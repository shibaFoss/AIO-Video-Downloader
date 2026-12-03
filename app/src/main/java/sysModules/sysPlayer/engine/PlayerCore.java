package sysModules.sysPlayer.engine;

import android.content.Context;
import android.net.Uri;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.common.Player;
import androidx.media3.common.TrackSelectionParameters;
import androidx.media3.common.Tracks;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;

import java.util.ArrayList;
import java.util.List;

import coreUtils.library.process.LoggerUtils;
import sysModules.sysPlayer.source.MaterializedSource;

@OptIn(markerClass = UnstableApi.class)
public final class PlayerCore implements PlayerGateway {

  private static final LoggerUtils logger = LoggerUtils.from(PlayerCore.class);

  @NonNull private final ExoPlayer player;
  @NonNull private final Context context;
  @Nullable private Listener listener;
  @NonNull private PlayerStatus status = PlayerStatus.IDLE;
  
  /**
   * Whether the media the player holds has a picture of its own. It is held
   * across a re-buffer, because the media does not change when it re-buffers.
   */
  @NonNull
  private final SoundOnlyState soundOnly = new SoundOnlyState();

  public PlayerCore(@NonNull Context context) {
    this.context = context.getApplicationContext();
    this.player = new ExoPlayer.Builder(this.context)
        .setRenderersFactory(new PlayerRenderersFactory(this.context))
        .setAudioAttributes(new AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build(), true)
        .setHandleAudioBecomingNoisy(true)
        .setWakeMode(C.WAKE_MODE_NETWORK)
        .build();
    this.player.setRepeatMode(Player.REPEAT_MODE_OFF);
    this.player.addListener(new Events());
    logger.info("PlayerCore initialized");
  }

  @NonNull
  public Player player() {
    return player;
  }

  @Override
  public void setListener(@Nullable Listener listener) {
    this.listener = listener;
  }

  @Override
  public void load(@NonNull MaterializedSource source,
                   long resumeMs, boolean startPlaying) {
    requireMainThread();
    logger.info("Loading media source, resumeMs=" +
        resumeMs + ", startPlaying=" + startPlaying);
    status = PlayerStatus.BUFFERING;
    notifyStatus();
    player.setMediaSource(source.mediaSource());
    player.prepare();
    if (resumeMs > 0L) player.seekTo(resumeMs);
    player.setPlayWhenReady(startPlaying);
  }

  @Override
  public void updateArtwork(@NonNull String artworkUri) {
    requireMainThread();
    final String trimmed = artworkUri == null ? "" : artworkUri.trim();
    if (trimmed.isEmpty()) return;
    final int index = player.getCurrentMediaItemIndex();
    final MediaItem current = player.getCurrentMediaItem();
    if (current == null || index == C.INDEX_UNSET) return;
    final Uri picture = Uri.parse(trimmed);
    if (picture.equals(current.mediaMetadata.artworkUri)) return;
    final MediaItem updated = current.buildUpon()
        .setMediaMetadata(current.mediaMetadata.buildUpon()
            .setArtworkUri(picture)
            .build())
        .build();
    player.replaceMediaItem(index, updated);
  }

  @Override
  public void pause() {
    requireMainThread();
    logger.info("Pausing player");
    player.pause();
  }

  @Override
  public void resume() {
    requireMainThread();
    logger.info("Resuming player");
    player.play();
  }

  @Override
  public void seekTo(long positionMs) {
    requireMainThread();
    logger.info("Seeking to position: " + positionMs + "ms");
    player.seekTo(Math.max(positionMs, 0L));
  }

  @Override
  public void clear() {
    requireMainThread();
    logger.info("Clearing player and stopping playback");
    player.stop();
    player.clearMediaItems();
    status = PlayerStatus.IDLE;
    notifyStatus();
  }

  @Override
  public void applyTrackSelection(@Nullable String audioLanguage,
                                  boolean disableVideoRender) {
    requireMainThread();
    logger.info("Applying track selection: audioLanguage=" +
        audioLanguage + ", disableVideoRender=" + disableVideoRender);
    final TrackSelectionParameters.Builder parameters =
        player.getTrackSelectionParameters().buildUpon();
    if (audioLanguage != null && !audioLanguage.trim().isEmpty()) {
      parameters.setPreferredAudioLanguage(audioLanguage.trim());
    }
    parameters.setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, disableVideoRender);
    player.setTrackSelectionParameters(parameters.build());
  }

  @Override
  public void setRepeatOne(boolean repeatOne) {
    requireMainThread();
    logger.info("Setting repeat one mode: " + repeatOne);
    player.setRepeatMode(repeatOne ?
        Player.REPEAT_MODE_ONE : Player.REPEAT_MODE_OFF);
  }

  @Override
  public void setPlaybackSpeed(float speed) {
    requireMainThread();
    logger.info("Setting playback speed: " + speed);
    PlaybackParameters playbackParameters =
        new PlaybackParameters(speed > 0f ? speed : 1f);
    player.setPlaybackParameters(playbackParameters);
  }

  @NonNull
  @Override
  public PlayerStatus status() {
    return status;
  }

  @NonNull
  @Override
  public List<String> audioLanguages() {
    final List<String> languages = new ArrayList<>();
    final Tracks tracks = player.getCurrentTracks();
    for (int group = 0; group < tracks.getGroups().size(); group++) {
      final Tracks.Group trackGroup = tracks.getGroups().get(group);
      if (trackGroup.getType() != C.TRACK_TYPE_AUDIO) continue;
      for (int track = 0; track < trackGroup.length; track++) {
        final String language = trackGroup.getTrackFormat(track).language;
        if (language == null || language.trim().isEmpty()) continue;
        if (languages.contains(language)) continue;
        languages.add(language);
      }
    }
    return languages;
  }

  @NonNull
  @Override
  public SelectedTracks selectedTracks() {
    String audioLanguage = "";
    int audioChannels = 0;
    String subtitleLanguage = "";
    String subtitleLabel = "";
    String subtitleMimeType = "";
    int subtitleTracks = 0;
    boolean subtitleSelected = false;
    final Tracks tracks = player.getCurrentTracks();
    for (int group = 0; group < tracks.getGroups().size(); group++) {
      final Tracks.Group trackGroup = tracks.getGroups().get(group);
      if (trackGroup.getType() == C.TRACK_TYPE_AUDIO && trackGroup.isSelected()) {
        for (int track = 0; track < trackGroup.length; track++) {
          if (!trackGroup.isTrackSelected(track)) continue;
          final Format format = trackGroup.getTrackFormat(track);
          if (audioLanguage.isEmpty() && format.language != null) {
            audioLanguage = format.language;
          }
          if (audioChannels <= 0) audioChannels = format.channelCount;
        }
      } else if (trackGroup.getType() == C.TRACK_TYPE_TEXT) {
        subtitleTracks += trackGroup.length;
        for (int track = 0; track < trackGroup.length; track++) {
          if (!trackGroup.isTrackSelected(track)) continue;
          final Format format = trackGroup.getTrackFormat(track);
          subtitleSelected = true;
          if (subtitleLanguage.isEmpty() && format.language != null) {
            subtitleLanguage = format.language;
          }
          if (subtitleLabel.isEmpty() && format.label != null) {
            subtitleLabel = format.label;
          }
          if (subtitleMimeType.isEmpty() && format.sampleMimeType != null) {
            subtitleMimeType = format.sampleMimeType;
          }
        }
      }
    }
    return SelectedTracks.of(audioLanguage, audioChannels, subtitleLanguage,
        subtitleLabel, subtitleMimeType, subtitleTracks, subtitleSelected);
  }

  @NonNull
  @Override
  public PlaybackFacts facts() {
    final Format video = currentVideoFormat();
    return new PlaybackFacts(
        player.getCurrentPosition(),
        player.getBufferedPosition(),
        PlaybackFacts.durationOf(player.getDuration()),
        player.isPlaying(),
        player.getPlaybackParameters().speed,
        video == null ? PlaybackFacts.UNKNOWN_VIDEO_HEIGHT : video.height,
        video == null ? PlaybackFacts.UNKNOWN_VIDEO_WIDTH : video.width,
        video == null ? PlaybackFacts.UNKNOWN_BITRATE : bitrateOf(video),
      soundOnly.isSoundOnly());
  }

  private boolean hasVideoTracks() {
    final Tracks tracks = player.getCurrentTracks();
    for (int group = 0; group < tracks.getGroups().size(); group++) {
      if (tracks.getGroups().get(group).getType() == C.TRACK_TYPE_VIDEO) {
        return true;
      }
    }
    return false;
  }

  @Nullable
  private Format currentVideoFormat() {
    final Tracks tracks = player.getCurrentTracks();
    for (int group = 0; group < tracks.getGroups().size(); group++) {
      final Tracks.Group trackGroup = tracks.getGroups().get(group);
      if (trackGroup.getType() != C.TRACK_TYPE_VIDEO) continue;
      if (!trackGroup.isSelected()) continue;
      for (int track = 0; track < trackGroup.length; track++) {
        if (!trackGroup.isTrackSelected(track)) continue;
        final Format format = trackGroup.getTrackFormat(track);
        if (format != null) return format;
      }
    }
    return null;
  }

  private static int bitrateOf(@NonNull Format format) {
    if (format.averageBitrate > 0) return format.averageBitrate;
    return format.bitrate;
  }

  @NonNull
  public Context context() {
    return context;
  }

  private void notifyStatus() {
    final Listener current = listener;
    if (current == null) return;
    current.onStatus(status);
  }

  private static void requireMainThread() {
    if (Looper.myLooper() != Looper.getMainLooper()) {
      String message = "The player can only be driven from the main thread";
      throw new IllegalStateException(message);
    }
  }

  private final class Events implements Player.Listener {

    @Override
    public void onPlaybackStateChanged(int playbackState) {
      logger.info("Playback state changed to: " + playbackState);
      switch (playbackState) {
        case Player.STATE_IDLE:
          // The player was emptied: whatever it held is gone, and the next
          // media has to say for itself.
          soundOnly.onEmptied();
          status = PlayerStatus.IDLE;
          notifyStatus();
          break;
        case Player.STATE_BUFFERING:
          // The media is the same media it was: it is re-buffering, and its
          // tracks have not changed. The answer is held.
          status = PlayerStatus.BUFFERING;
          notifyStatus();
          break;
        case Player.STATE_READY:
          // The tracks are known now, so the answer can be given.
          soundOnly.onReady(hasVideoTracks());
          status = PlayerStatus.READY;
          notifyStatus();
          break;
        case Player.STATE_ENDED:
          // The media is the same media it was: it has ended, and its tracks
          // have not changed. The answer is held.
          status = PlayerStatus.COMPLETED;
          notifyStatus();
          final Listener current = listener;
          if (current != null) current.onEnded();
          break;
        default:
          break;
      }
    }

    @Override
    public void onIsPlayingChanged(boolean isPlaying) {
      logger.info("Is playing changed: " + isPlaying);
      final Listener current = listener;
      if (current != null) current.onIsPlayingChanged(isPlaying);
    }

    @Override
    public void onPlayerError(@NonNull PlaybackException error) {
      logger.error("Player error encountered: " +
          error.getMessage() + ", errorCode=" + error.errorCode);
      status = PlayerStatus.ERROR;
      notifyStatus();
      final Listener current = listener;
      if (current == null) return;
      current.onError(ErrorClassifier.toError(error));
    }
  }
}
