package sysModules.sysPlayer.director;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import sysModules.sysPlayer.data.PlayerSessionRow;

/**
 * Whether an item should be fetched as video, as audio only, or left to the source.
 */
public enum PlayMode {

  AUTO(PlayerSessionRow.PLAY_MODE_AUTO),
  AUDIO(PlayerSessionRow.PLAY_MODE_AUDIO),
  VIDEO(PlayerSessionRow.PLAY_MODE_VIDEO);

  @NonNull private final String persisted;

  PlayMode(@NonNull String persisted) {
    this.persisted = persisted;
  }

  @NonNull
  public String persistedValue() {
    return persisted;
  }

  public boolean isAudioOnly() {
    return this == AUDIO;
  }

  @NonNull
  public static PlayMode fromPersisted(@Nullable String value) {
    if (value == null) return AUTO;
    for (final PlayMode mode : values()) {
      if (mode.persisted.equals(value)) return mode;
    }
    return AUTO;
  }
}
