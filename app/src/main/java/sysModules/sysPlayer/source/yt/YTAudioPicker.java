package sysModules.sysPlayer.source.yt;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.schabi.newpipe.extractor.MediaFormat;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.AudioTrackType;
import org.schabi.newpipe.extractor.stream.DeliveryMethod;
import org.schabi.newpipe.extractor.stream.Stream;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class YTAudioPicker {

  private static final String ENGLISH = "eng";
  private static final int LANGUAGE_MATCH = 5;
  private static final List<MediaFormat> FORMAT_QUALITY;
  private static final List<MediaFormat> FORMAT_EFFICIENCY;

  static {
    FORMAT_QUALITY = new ArrayList<>();
    FORMAT_QUALITY.add(MediaFormat.M4A);
    FORMAT_QUALITY.add(MediaFormat.WEBMA);
    FORMAT_QUALITY.add(MediaFormat.MP3);

    FORMAT_EFFICIENCY = new ArrayList<>();
    FORMAT_EFFICIENCY.add(MediaFormat.MP3);
    FORMAT_EFFICIENCY.add(MediaFormat.WEBMA);
    FORMAT_EFFICIENCY.add(MediaFormat.M4A);
  }

  private YTAudioPicker() {}

  @Nullable
  public static String addressOf(@Nullable Stream stream) {
    if (stream == null) return null;
    final String content = stream.isUrl()
        ? stream.getContent() : stream.getUrl();
    return content == null ||
        content.trim().isEmpty() ? null : content;
  }

  public static boolean isPlayable(@Nullable AudioStream stream,
                                   boolean isYoutube,
                                   @Nullable Integer itagId) {
    if (stream == null) return false;
    if (stream.getDeliveryMethod() == DeliveryMethod.TORRENT) return false;
    if (stream.getDeliveryMethod() == DeliveryMethod.HLS
        && stream.getFormat() == MediaFormat.OPUS) {
      return false;
    }
    if (isYoutube && itagId != null &&
        !YTQualityPicker.isSupportedItag(itagId)) return false;
    return addressOf(stream) != null;
  }

  @Nullable
  public static Integer itagOf(@Nullable AudioStream stream) {
    if (stream == null) return null;
    return stream.getItagItem() == null
        ? null : stream.getItagItem().id;
  }

  public static boolean isOriginalTrack(@Nullable AudioStream stream) {
    if (stream == null) return false;
    AudioTrackType audioTrackType = stream.getAudioTrackType();
    return audioTrackType == AudioTrackType.ORIGINAL;
  }

  @NonNull
  public static List<AudioStream> rank(@NonNull List<AudioStream> candidates,
                                       boolean preferLowerBitrate,
                                       @Nullable MediaFormat preferredFormat) {
    final List<AudioStream> ranked = new ArrayList<>();
    for (final AudioStream stream : candidates) {
      if (stream != null) ranked.add(stream);
    }
    ranked.sort((a, b) -> {
      final boolean aOriginal = isOriginalTrack(a);
      final boolean bOriginal = isOriginalTrack(b);
      if (aOriginal != bOriginal) return aOriginal ? -1 : 1;

      int fr1 = formatRank(a, preferredFormat, preferLowerBitrate);
      int fr2 = formatRank(b, preferredFormat, preferLowerBitrate);
      final int byFormat = Integer.compare(fr1, fr2);
      if (byFormat != 0) return byFormat;
      final int byBitrate = Integer.compare(bitrateOf(a), bitrateOf(b));
      if (byBitrate != 0) return preferLowerBitrate ? byBitrate : -byBitrate;
      return 0;
    });
    return ranked;
  }

  private static int bitrateOf(@NonNull AudioStream stream) {
    final int bitrate = stream.getAverageBitrate();
    return bitrate > 0 ? bitrate : Integer.MAX_VALUE;
  }

  private static int formatRank(@Nullable AudioStream stream,
                                @Nullable MediaFormat preferredFormat,
                                boolean preferLowerBitrate) {
    if (stream == null) return FORMAT_QUALITY.size();
    final List<MediaFormat> ranking =
        preferLowerBitrate ? FORMAT_EFFICIENCY : FORMAT_QUALITY;
    final int index = ranking.indexOf(stream.getFormat());
    final int base = index < 0 ? ranking.size() : index;
    if (preferredFormat == null) return base;
    if (base != 0 && stream.getFormat() == preferredFormat) return 0;
    return base;
  }

  public static int languageScore(@Nullable AudioStream stream,
                                  @Nullable String preferredLanguage) {
    final Locale locale = stream == null ? null : stream.getAudioLocale();
    if (locale == null) return 0;
    if (preferredLanguage != null && !preferredLanguage.trim().isEmpty()) {
      final String wanted = preferredLanguage.trim();
      if (wanted.equalsIgnoreCase(locale.getISO3Language())) return 5;
      boolean isLanguageMatch = wanted.equalsIgnoreCase(locale.getLanguage());
      if (wanted.length() == 2 && isLanguageMatch) return 5;
    }
    if (ENGLISH.equals(locale.getISO3Language())) return 3;
    return 1;
  }

  @Nullable
  public static AudioStream best(@NonNull List<AudioStream> candidates,
                                 @NonNull YTQualityPolicy policy) {
    return best(candidates, policy, null);
  }

  /**
   * Picks the audio track to play.
   *
   * <p>When the user asked for a language, a track in that language wins over the one
   * that would otherwise be chosen. The original track keeps its priority only when
   * nothing matches what was asked for.
   */
  @Nullable
  public static AudioStream best(@NonNull List<AudioStream> candidates,
                                 @NonNull YTQualityPolicy policy,
                                 @Nullable String preferredLanguage) {
    if (candidates.isEmpty()) return null;
    final List<AudioStream> ranked = rank(candidates,
        policy.prefersLowerBitrate(), policy.preferredAudioFormat());
    if (ranked.isEmpty()) return null;
    if (preferredLanguage == null || preferredLanguage.trim().isEmpty()) {
      return ranked.get(0);
    }
    for (final AudioStream stream : ranked) {
      if (languageScore(stream, preferredLanguage) == LANGUAGE_MATCH) {
        return stream;
      }
    }
    return ranked.get(0);
  }
}
