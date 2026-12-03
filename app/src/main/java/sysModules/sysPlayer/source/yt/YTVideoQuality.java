package sysModules.sysPlayer.source.yt;

import androidx.annotation.Nullable;

import org.schabi.newpipe.extractor.stream.VideoStream;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class YTVideoQuality {

  private static final YTVideoQuality UNKNOWN = new YTVideoQuality(0, 0);
  private static final Pattern HEIGHT = Pattern.compile("(?i)(\\d{3,4})\\s*p");
  private static final Pattern KILO = Pattern.compile("(?i)(\\d+)\\s*k");
  private static final Pattern FPS = Pattern.compile("(?i)\\d{3,4}\\s*p\\s*(\\d{1,3})");
  private static final Pattern DIGITS = Pattern.compile("(\\d+)");

  private static final Map<String, Integer> SHORTHAND;

  static {
    SHORTHAND = new HashMap<>();
    SHORTHAND.put("sd", 480);
    SHORTHAND.put("hd", 720);
    SHORTHAND.put("fhd", 1080);
    SHORTHAND.put("qhd", 1440);
    SHORTHAND.put("uhd", 2160);
    SHORTHAND.put("2k", 1080);
    SHORTHAND.put("4k", 2160);
    SHORTHAND.put("8k", 4320);
  }

  private final int height;
  private final int fps;

  private YTVideoQuality(int height, int fps) {
    this.height = height;
    this.fps = fps;
  }

  static YTVideoQuality of(@Nullable VideoStream stream) {
    if (stream == null) return UNKNOWN;
    final YTVideoQuality parsed = parse(stream.getResolution());
    final int metaHeight = stream.getHeight();
    final int metaFps = stream.getFps();
    if ((metaHeight <= 0 || metaHeight == parsed.height)
        && (metaFps <= 0 || metaFps == parsed.fps)) {
      return parsed;
    }
    return new YTVideoQuality(
        metaHeight > 0 ? metaHeight : parsed.height,
        metaFps > 0 ? metaFps : parsed.fps);
  }

  static YTVideoQuality parse(@Nullable String label) {
    if (label == null) return UNKNOWN;
    final String value = label.trim();
    if (value.isEmpty()) return UNKNOWN;

    String normalizedValue = value.toLowerCase(Locale.ROOT);
    final Integer shorthand = SHORTHAND.get(normalizedValue);
    if (shorthand != null) {
      return new YTVideoQuality(shorthand, firstInt(FPS, value));
    }

    int height = firstInt(HEIGHT, value);
    if (height <= 0) {
      final int kilo = firstInt(KILO, value);
      if (kilo > 0) height = kilo * 540;
    }
    if (height <= 0) height = firstInt(DIGITS, value);
    return new YTVideoQuality(height, firstInt(FPS, value));
  }

  int height() {
    return height;
  }

  int fps() {
    return fps;
  }

  private static int firstInt(Pattern pattern, String value) {
    final Matcher matcher = pattern.matcher(value);
    if (!matcher.find()) return 0;

    final String matched = matcher.group(matcher.groupCount() > 0 ? 1 : 0);
    if (matched == null) return 0;

    try {
      return Integer.parseInt(matched);
    } catch (NumberFormatException tooLarge) {
      return 0;
    }
  }
}
