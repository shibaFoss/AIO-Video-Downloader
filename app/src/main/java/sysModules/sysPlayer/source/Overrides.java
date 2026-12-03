package sysModules.sysPlayer.source;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Objects;

/**
 * The user choices that apply to a single track.
 *
 * <p>These are stored with the track rather than globally, because they describe the
 * item: a pinned resolution belongs to one video, and a chosen provider belongs to one
 * episode.
 *
 * <p>What is stored is the choice itself — the quality, the language, the subtitle —
 * and not a pointer into a list that is not kept. A pointer would mean nothing the
 * next time the app started.
 */
public final class Overrides {

  @NonNull private static final Overrides EMPTY = new Overrides(null, null, null);

  @Nullable private final String pinnedResolution;
  @Nullable private final String audioTrackPreference;
  @Nullable private final String subtitleUrl;

  private Overrides(@Nullable String pinnedResolution,
                    @Nullable String audioTrackPreference,
                    @Nullable String subtitleUrl) {
    this.pinnedResolution = pinnedResolution;
    this.audioTrackPreference = audioTrackPreference;
    this.subtitleUrl = subtitleUrl;
  }

  @NonNull
  public static Overrides empty() {
    return EMPTY;
  }

  @NonNull
  public static Builder builder() {
    return new Builder();
  }

  /**
   * A builder that starts from choices that have already been made.
   */
  @NonNull
  public static Builder builder(@NonNull Overrides existing) {
    return new Builder()
        .pinnedResolution(existing.pinnedResolution())
        .audioLanguage(existing.audioTrackPreference())
        .subtitleUrl(existing.subtitleUrl());
  }

  /**
   * The quality the user chose for this track.
   */
  @Nullable
  public String pinnedResolution() {
    return pinnedResolution;
  }

  /**
   * The audio language the user prefers for this track.
   */
  @Nullable
  public String audioTrackPreference() {
    return audioTrackPreference;
  }

  /**
   * The subtitle the user chose for this track, by its address.
   */
  @Nullable
  public String subtitleUrl() {
    return subtitleUrl;
  }

  public boolean isEmpty() {
    return pinnedResolution == null
        && audioTrackPreference == null
        && subtitleUrl == null;
  }

  /**
   * A stable digest of the choices, used as part of a resolution cache key so that
   * changing a choice never reuses a cached answer built for the old one.
   */
  @NonNull
  public String digest() {
    return (pinnedResolution == null ? "-" : pinnedResolution)
        + "|" + (audioTrackPreference == null ? "-" : audioTrackPreference)
        + "|" + (subtitleUrl == null ? "-" : subtitleUrl);
  }

  @Override
  public boolean equals(Object other) {
    if (this == other) return true;
    if (!(other instanceof Overrides overrides)) return false;
    return Objects.equals(pinnedResolution, overrides.pinnedResolution)
        && Objects.equals(audioTrackPreference, overrides.audioTrackPreference)
        && Objects.equals(subtitleUrl, overrides.subtitleUrl);
  }

  @Override
  public int hashCode() {
    return Objects.hash(pinnedResolution, audioTrackPreference, subtitleUrl);
  }

  @NonNull
  @Override
  public String toString() {
    return "Overrides(" + digest() + ")";
  }

  /**
   * Builds the choices for one track.
   *
   * <p>A builder rather than three arguments in a row, because three addresses in a
   * row can be put in the wrong order without anything noticing.
   */
  public static final class Builder {

    @Nullable private String pinnedResolution;
    @Nullable private String audioTrackPreference;
    @Nullable private String subtitleUrl;

    @NonNull
    public Builder pinnedResolution(@Nullable String value) {
      this.pinnedResolution = trim(value);
      return this;
    }

    @NonNull
    public Builder audioLanguage(@Nullable String value) {
      this.audioTrackPreference = trim(value);
      return this;
    }

    @NonNull
    public Builder subtitleUrl(@Nullable String value) {
      this.subtitleUrl = trim(value);
      return this;
    }

    @NonNull
    public Overrides build() {
      if (pinnedResolution == null && audioTrackPreference == null
          && subtitleUrl == null) {
        return EMPTY;
      }
      return new Overrides(pinnedResolution, audioTrackPreference, subtitleUrl);
    }

    @Nullable
    private static String trim(@Nullable String value) {
      if (value == null) return null;
      final String trimmed = value.trim();
      return trimmed.isEmpty() ? null : trimmed;
    }
  }
}
