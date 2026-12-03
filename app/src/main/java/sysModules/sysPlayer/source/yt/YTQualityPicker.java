package sysModules.sysPlayer.source.yt;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.schabi.newpipe.extractor.MediaFormat;
import org.schabi.newpipe.extractor.stream.DeliveryMethod;
import org.schabi.newpipe.extractor.stream.VideoStream;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public final class YTQualityPicker {

  private static final Pattern REFRESH_RATE = Pattern.compile("(?i)p\\d+(?:fps)?$");
  private static final List<MediaFormat> FORMAT_RANKING;

  static {
    FORMAT_RANKING = new ArrayList<>();
    FORMAT_RANKING.add(MediaFormat.MPEG_4);
    FORMAT_RANKING.add(MediaFormat.WEBM);
    FORMAT_RANKING.add(MediaFormat.v3GPP);
  }

  private YTQualityPicker() {}

  public static int resolutionValue(@Nullable String resolution) {
    return YTVideoQuality.parse(resolution).height();
  }

  static int heightOf(@Nullable VideoStream stream) {
    return YTVideoQuality.of(stream).height();
  }

  @NonNull
  public static String stripRefreshRate(@Nullable String resolution) {
    if (resolution == null) return "";
    String normalizedRes = resolution.trim().toLowerCase(Locale.ROOT);
    return REFRESH_RATE.matcher(normalizedRes).replaceAll("p");
  }

  public static boolean isPlayable(@Nullable VideoStream stream,
                                   boolean isYoutube,
                                   @Nullable Integer itagId,
                                   boolean urlIsUsable) {
    return isPlayable(stream, isYoutube, itagId, urlIsUsable, PlatformDecoderCapabilityProvider.getInstance());
  }

  public static boolean isPlayable(@Nullable VideoStream stream,
                                   boolean isYoutube,
                                   @Nullable Integer itagId,
                                   boolean urlIsUsable,
                                   @NonNull DecoderCapabilityProvider capabilityProvider) {
    if (stream == null) return false;
    if (stream.getDeliveryMethod() == DeliveryMethod.TORRENT) return false;
    if (isYoutube && !isSupportedItag(itagId)) return false;
    if (!urlIsUsable) return false;

    final String mimeType = mimeTypeOf(stream, itagId);
    if (!capabilityProvider.isSupported(mimeType)) {
      return false;
    }
    final int streamHeight = YTVideoQuality.of(stream).height();
    final int maxHeight = capabilityProvider.maxSupportedHeight(mimeType);
    return maxHeight <= 0 || streamHeight <= maxHeight;
  }

  @NonNull
  public static String mimeTypeOf(@Nullable VideoStream stream, @Nullable Integer itagId) {
    if (itagId != null) {
      if (itagId == 571 || itagId == 338 || itagId == 339) {
        return "video/hevc";
      }
      if ((itagId >= 394 && itagId <= 402) || itagId == 226 || itagId == 227 || itagId == 228) {
        return "video/av01";
      }
      if ((itagId >= 242 && itagId <= 248) || itagId == 271 || itagId == 272
          || (itagId >= 302 && itagId <= 315) || (itagId >= 330 && itagId <= 337)) {
        return "video/x-vnd.on2.vp9";
      }
    }
    if (stream != null && stream.getFormat() != null) {
      final String fmt = stream.getFormat().name().toLowerCase(Locale.ROOT);
      if (fmt.contains("webm")) {
        return "video/x-vnd.on2.vp9";
      }
    }
    return "video/avc";
  }

  public static boolean isSupportedItag(@Nullable Integer itagId) {
    return YTItagSupport.isSupported(itagId);
  }

  @NonNull
  public static List<VideoStream> rank(@NonNull List<VideoStream> candidates) {
    return rank(candidates, false);
  }

  @NonNull
  public static List<VideoStream> rank(@NonNull List<VideoStream> candidates,
                                       boolean preferEconomy) {
    if (candidates.isEmpty()) return List.of();
    final Map<String, Candidate> deduped = new LinkedHashMap<>();
    int order = 0;
    for (final VideoStream stream : candidates) {
      if (stream == null) continue;
      final Candidate candidate = Candidate.of(stream, order++);
      deduped.compute(candidate.key(),
          (mapKey, existing) -> existing == null
              ? candidate : betterOf(existing, candidate, preferEconomy));
    }

    final List<Candidate> ranked = new ArrayList<>(deduped.values());
    ranked.sort((left, right) ->
        compareCandidates(left, right, preferEconomy));

    final List<VideoStream> result = new ArrayList<>(ranked.size());
    for (final Candidate candidate : ranked) result.add(candidate.stream);
    return List.copyOf(result);
  }

  private static int formatRank(@Nullable MediaFormat format) {
    final int index = FORMAT_RANKING.indexOf(format);
    return index < 0 ? FORMAT_RANKING.size() : index;
  }

  @Nullable
  public static VideoStream pick(@NonNull List<VideoStream> ranked,
                                 int ceiling) {
    VideoStream highest = null;
    for (final VideoStream stream : ranked) {
      if (stream == null) continue;
      if (highest == null) highest = stream;
      if (ceiling <= 0) return highest;
      final int height = heightOf(stream);
      if (height > 0 && height <= ceiling) return stream;
    }
    return highest;
  }

  @Nullable
  public static VideoStream match(@NonNull List<VideoStream> ranked,
                                  @Nullable String wantedLabel) {
    if (wantedLabel == null || wantedLabel.trim().isEmpty()) return null;

    final String wantedKey = stripRefreshRate(wantedLabel.trim());
    for (final VideoStream stream : ranked) {
      if (stream == null) continue;
      final String resolution = stream.getResolution();
      if (resolution == null) continue;
      if (stripRefreshRate(resolution).equals(wantedKey)) return stream;
    }

    final int wantedHeight = resolutionValue(wantedLabel);
    if (wantedHeight <= 0) return null;
    for (final VideoStream stream : ranked) {
      if (stream == null) continue;
      if (heightOf(stream) == wantedHeight) return stream;
    }
    return null;
  }

  private static final class Candidate {

    final VideoStream stream;
    final int height;
    final int fps;
    final int bitrate;
    final int formatRank;
    final int order;

    private Candidate(VideoStream stream,
                      int height,
                      int fps,
                      int bitrate,
                      int formatRank,
                      int order) {
      this.stream = stream;
      this.height = height;
      this.fps = fps;
      this.bitrate = bitrate;
      this.formatRank = formatRank;
      this.order = order;
    }

    static Candidate of(VideoStream stream, int order) {
      final YTVideoQuality quality = YTVideoQuality.of(stream);
      final int bitrate = stream.getBitrate();
      return new Candidate(stream,
          quality.height(),
          quality.fps(),
          bitrate > 0 ? bitrate : -1,
          formatRank(stream.getFormat()),
          order);
    }

    String key() {
      return height > 0 ? "h:" + height : "u:" + order;
    }
  }

  private static Candidate betterOf(Candidate left,
                                    Candidate right,
                                    boolean preferEconomy) {
    final int format =
        Integer.compare(left.formatRank, right.formatRank);
    if (format != 0) return format < 0 ? left : right;

    final int fps = comparePreference(
        left.fps, right.fps, preferEconomy);
    if (fps != 0) return fps < 0 ? left : right;

    final int bitrate = comparePreference(
        left.bitrate, right.bitrate, preferEconomy);
    if (bitrate != 0) return bitrate < 0 ? left : right;

    return left;
  }

  private static int compareCandidates(Candidate left,
                                       Candidate right,
                                       boolean preferEconomy) {
    int result = Integer.compare(right.height, left.height);
    if (result != 0) return result;

    result = Integer.compare(left.formatRank, right.formatRank);
    if (result != 0) return result;

    result = comparePreference(left.fps, right.fps, preferEconomy);
    if (result != 0) return result;

    result = comparePreference(left.bitrate, right.bitrate, preferEconomy);
    if (result != 0) return result;

    return Integer.compare(left.order, right.order);
  }

  private static int comparePreference(int left,
                                       int right,
                                       boolean preferEconomy) {
    final boolean leftKnown = left > 0;
    final boolean rightKnown = right > 0;
    if (leftKnown != rightKnown) return leftKnown ? -1 : 1;
    if (!leftKnown) return 0;
    return preferEconomy
        ? Integer.compare(left, right)
        : Integer.compare(right, left);
  }
}
