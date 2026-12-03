package sysModules.sysPlayer.source;

import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * An immutable subtitle track.
 *
 * <p>The mime type is never guessed. An earlier version fell back to
 * {@code application/ttml+xml} whenever the extension was unknown, which quietly handed
 * media3 a TTML track for files that were not TTML at all. The mime type is now either
 * supplied by whoever produced the track or derived from the file extension, and a track
 * with no knowable mime type is simply not offered to the player.
 */
public final class MediaSubtitle {

  private final String url;
  private final String languageTag;
  private final String label;
  private final String mimeType;

  public MediaSubtitle(@NonNull String url,
                       @Nullable String languageTag,
                       @Nullable String label,
                       @Nullable String mimeType) {
    this.url = url == null ? "" : url.trim();
    this.languageTag = languageTag == null ? "" : languageTag.trim();
    this.label = label == null ? "" : label.trim();
    final String declared = mimeType == null ? "" : mimeType.trim();
    this.mimeType = declared.isEmpty()
        ? mimeTypeFromExtension(this.url)
        : declared;
  }

  @NonNull
  public static String mimeTypeFromExtension(@Nullable String url) {
    if (url == null) return "";
    final String lower = url.trim().toLowerCase(Locale.ROOT);
    if (lower.endsWith(".vtt")) return MimeTypes.TEXT_VTT;
    if (lower.endsWith(".srt")) return MimeTypes.APPLICATION_SUBRIP;
    if (lower.endsWith(".ttml") || lower.endsWith(".xml")) {
      return MimeTypes.APPLICATION_TTML;
    }
    if (lower.endsWith(".ass") || lower.endsWith(".ssa")) return MimeTypes.TEXT_SSA;
    return "";
  }

  @NonNull
  public String url() {
    return url;
  }

  @NonNull
  public String languageTag() {
    return languageTag;
  }

  @NonNull
  public String label() {
    return label;
  }

  @NonNull
  public String mimeType() {
    return mimeType;
  }

  /**
   * A track is usable when it has a location.
   *
   * <p>Its mime type may still be unknown. A track whose format cannot be worked out
   * is offered to the player without one, so the player can look at the file itself
   * rather than being told something that might be wrong.
   */
  public boolean isUsable() {
    return !url.isEmpty();
  }

  @NonNull
  public static List<MediaItem.SubtitleConfiguration> toConfigurations(
      @NonNull List<MediaSubtitle> subtitles) {
    return toConfigurations(subtitles, null);
  }

  /**
   * Builds the media3 subtitle configurations.
   *
   * <p>No track is marked as the default unless the caller asked for a specific one. An
   * earlier version always fell back to the first track, which meant the player silently
   * selected a subtitle language the user never chose and ignored the track selection
   * parameters.
   *
   * <p>A track whose format could not be worked out is left out. The player does not
   * work the format out for itself, so handing it a track with no format would put
   * something in the track list that can never be shown.
   */
  @NonNull
  public static List<MediaItem.SubtitleConfiguration> toConfigurations(
      @NonNull List<MediaSubtitle> subtitles, @Nullable String defaultUrl) {
    final List<MediaSubtitle> usable = new ArrayList<>();
    for (final MediaSubtitle subtitle : subtitles) {
      if (subtitle != null && subtitle.isUsable() && !subtitle.mimeType().isEmpty()) {
        usable.add(subtitle);
      }
    }
    final String preferred = defaultUrl == null ? "" : defaultUrl.trim();
    final List<MediaItem.SubtitleConfiguration> configurations = new ArrayList<>();
    for (final MediaSubtitle subtitle : usable) {
      final boolean selected = !preferred.isEmpty()
          && preferred.equals(subtitle.url());
      configurations.add(new MediaItem.SubtitleConfiguration.Builder(
              Uri.parse(subtitle.url()))
          .setMimeType(subtitle.mimeType())
          .setLanguage(subtitle.languageTag())
          .setLabel(subtitle.label())
          .setSelectionFlags(selected ? C.SELECTION_FLAG_DEFAULT : 0)
          .build());
    }
    return List.copyOf(configurations);
  }

  @Override
  public boolean equals(Object other) {
    if (this == other) return true;
    if (!(other instanceof MediaSubtitle subtitle)) return false;
    return url.equals(subtitle.url)
        && languageTag.equals(subtitle.languageTag)
        && mimeType.equals(subtitle.mimeType);
  }

  @Override
  public int hashCode() {
    return Objects.hash(url, languageTag, mimeType);
  }

  @NonNull
  @Override
  public String toString() {
    return "Subtitle(" + languageTag + ", " + mimeType + ")";
  }

  public static final class MimeTypes {
    public static final String APPLICATION_TTML = "application/ttml+xml";
    public static final String TEXT_VTT = "text/vtt";
    public static final String APPLICATION_SUBRIP = "application/x-subrip";
    public static final String TEXT_SSA = "text/x-ssa";

    private MimeTypes() {
    }
  }
}
