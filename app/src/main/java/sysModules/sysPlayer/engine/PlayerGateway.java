package sysModules.sysPlayer.engine;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;

import sysModules.sysPlayer.source.MaterializedSource;
import sysModules.sysPlayer.source.SourceError;

public interface PlayerGateway {

  interface Listener {
    void onStatus(@NonNull PlayerStatus status);

    void onIsPlayingChanged(boolean isPlaying);

    void onEnded();

    void onError(@NonNull SourceError error);
  }

  void setListener(@Nullable Listener listener);

  void load(@NonNull MaterializedSource source,
            long resumeMs, boolean startPlaying);

  void pause();

  void resume();

  void seekTo(long positionMs);

  void clear();

  void updateArtwork(@NonNull String artworkUri);

  void applyTrackSelection(@Nullable String audioLanguage,
                           boolean disableVideoRender);

  void setRepeatOne(boolean repeatOne);

  void setPlaybackSpeed(float speed);

  @NonNull PlayerStatus status();

  @NonNull List<String> audioLanguages();

  @NonNull SelectedTracks selectedTracks();

  @NonNull PlaybackFacts facts();
}
