package sysModules.sysPlayer.source;

import androidx.annotation.NonNull;

/**
 * The quality rules that apply while a track is being resolved.
 *
 * <p>These used to live on the player host, which meant they were only ever applied to
 * one source type and had to be pushed down by hand. They are passed in instead, so
 * every source that can offer a choice sees the same rules.
 */
public final class QualityContext {

  @NonNull private final boolean autoQualityEnabled;
  @NonNull private final boolean foreground;
  private final int networkCeiling;

  public QualityContext(boolean autoQualityEnabled, boolean foreground, int networkCeiling) {
    this.autoQualityEnabled = autoQualityEnabled;
    this.foreground = foreground;
    this.networkCeiling = Math.max(networkCeiling, 0);
  }

  public boolean autoQualityEnabled() {
    return autoQualityEnabled;
  }

  public boolean foreground() {
    return foreground;
  }

  public int networkCeiling() {
    return networkCeiling;
  }

  @NonNull
  public static QualityContext fixed() {
    return new QualityContext(false, true, 0);
  }
}
