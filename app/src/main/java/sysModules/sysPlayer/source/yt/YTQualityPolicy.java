package sysModules.sysPlayer.source.yt;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.schabi.newpipe.extractor.MediaFormat;

public final class YTQualityPolicy {

  public static final int CEILING_BACKGROUND = 360;
  public static final int CEILING_MOBILE_DATA = 480;
  public static final int CEILING_METERED = 360;
  public static final int CEILING_UNMETERED = 1080;
  public static final int CEILING_DEFAULT = 1080;

  private final boolean autoQualityEnabled;
  private final boolean foreground;
  private final int networkCeiling;
  @Nullable private final String overrideResolution;

  private YTQualityPolicy(boolean autoQualityEnabled,
                          boolean foreground,
                          int networkCeiling,
                          @Nullable String overrideResolution) {
    this.autoQualityEnabled = autoQualityEnabled;
    this.foreground = foreground;
    this.networkCeiling = networkCeiling;
    this.overrideResolution =
        overrideResolution == null ||
            overrideResolution.trim().isEmpty()
            ? null : overrideResolution;
  }

  @NonNull
  public static YTQualityPolicy of(boolean autoQualityEnabled,
                                   boolean foreground,
                                   int networkCeiling,
                                   @Nullable String overrideResolution) {
    return new YTQualityPolicy(autoQualityEnabled, foreground,
        networkCeiling, overrideResolution);
  }

  @Nullable
  public String overrideResolution() {
    return overrideResolution;
  }

  public boolean autoQualityEnabled() {
    return autoQualityEnabled;
  }

  public boolean foreground() {
    return foreground;
  }

  public boolean prefersLowerBitrate() {
    if (!foreground) return true;
    final int ceiling = ceiling();
    return ceiling > 0 && ceiling <= CEILING_MOBILE_DATA;
  }

  @NonNull
  public MediaFormat preferredAudioFormat() {
    return MediaFormat.M4A;
  }

  public int ceiling() {
    if (overrideResolution != null && !overrideResolution.trim().isEmpty()) {
      return YTQualityPicker.resolutionValue(overrideResolution);
    }
    if (!foreground) return CEILING_BACKGROUND;
    if (!autoQualityEnabled) return 0;
    if (networkCeiling <= 0) return CEILING_DEFAULT;
    return networkCeiling;
  }
}
