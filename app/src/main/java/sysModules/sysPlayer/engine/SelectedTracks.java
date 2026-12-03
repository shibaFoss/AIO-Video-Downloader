package sysModules.sysPlayer.engine;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public final class SelectedTracks {

  @NonNull private static final SelectedTracks NONE =
      new SelectedTracks("", 0, "", "", "", 0, false);

  @NonNull private final String audioLanguage;
  private final int audioChannelCount;
  @NonNull private final String subtitleLanguage;
  @NonNull private final String subtitleLabel;
  @NonNull private final String subtitleMimeType;
  private final int subtitleTrackCount;
  private final boolean subtitleSelected;

  private SelectedTracks(@NonNull String audioLanguage,
                         int audioChannelCount,
                         @NonNull String subtitleLanguage,
                         @NonNull String subtitleLabel,
                         @NonNull String subtitleMimeType,
                         int subtitleTrackCount,
                         boolean subtitleSelected) {
    this.audioLanguage = audioLanguage;
    this.audioChannelCount = Math.max(audioChannelCount, 0);
    this.subtitleLanguage = subtitleLanguage;
    this.subtitleLabel = subtitleLabel;
    this.subtitleMimeType = subtitleMimeType;
    this.subtitleTrackCount = Math.max(subtitleTrackCount, 0);
    this.subtitleSelected = subtitleSelected;
  }

  @NonNull
  public static SelectedTracks none() {
    return NONE;
  }

  @NonNull
  public static SelectedTracks of(@Nullable String audioLanguage,
                                  int audioChannelCount,
                                  @Nullable String subtitleLanguage,
                                  @Nullable String subtitleLabel,
                                  @Nullable String subtitleMimeType,
                                  int subtitleTrackCount,
                                  boolean subtitleSelected) {
    if (isEmpty(audioLanguage)
        && audioChannelCount <= 0
        && isEmpty(subtitleLanguage)
        && isEmpty(subtitleLabel)
        && isEmpty(subtitleMimeType)
        && subtitleTrackCount <= 0
        && !subtitleSelected) {
      return NONE;
    }
    return new SelectedTracks(clean(audioLanguage), audioChannelCount,
        clean(subtitleLanguage), clean(subtitleLabel), clean(subtitleMimeType),
        subtitleTrackCount, subtitleSelected);
  }

  @NonNull
  public String audioLanguage() {
    return audioLanguage;
  }

  public int audioChannelCount() {
    return audioChannelCount;
  }

  @NonNull
  public String subtitleLanguage() {
    return subtitleLanguage;
  }

  @NonNull
  public String subtitleLabel() {
    return subtitleLabel;
  }

  @NonNull
  public String subtitleMimeType() {
    return subtitleMimeType;
  }

  public int subtitleTrackCount() {
    return subtitleTrackCount;
  }

  public boolean subtitleSelected() {
    return subtitleSelected;
  }

  private static boolean isEmpty(@Nullable String value) {
    return value == null || value.trim().isEmpty();
  }

  @NonNull
  private static String clean(@Nullable String value) {
    return value == null ? "" : value.trim();
  }
}
