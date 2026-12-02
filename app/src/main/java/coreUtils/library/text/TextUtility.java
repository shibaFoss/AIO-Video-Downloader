package coreUtils.library.text;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.text.Normalizer;

import coreUtils.library.process.LoggerUtils;

public final class TextUtility {

  private static final LoggerUtils logger = LoggerUtils.from(TextUtility.class);

  private TextUtility() {}

  @NonNull
  public static String slugify(@Nullable String input) {
    logger.debug("slugify", "Slugifying text");
    if (input == null) return "";
    String normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
      .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
	  return normalized.toLowerCase(java.util.Locale.ROOT)
	    .replaceAll("[^a-z0-9]+", "-")
	    .replaceAll("(^-+)|(-+$)", "");
  }

  public static boolean isBlank(@Nullable CharSequence value) {
    if (value == null) return true;
    int len = value.length();
    for (int i = 0; i < len; i++) {
      if (!Character.isWhitespace(value.charAt(i))) return false;
    }
    return true;
  }

  @NonNull
  public static String normalizeWhitespace(@Nullable String value) {
    logger.debug("normalizeWhitespace", "Normalizing whitespace");
    if (value == null) return "";
    return value.trim().replaceAll("\\s+", " ");
  }

  @NonNull
  public static String truncate(@Nullable String value,
                                int maxLength,
                                @Nullable String ellipsis) {
    logger.debug("truncate", "Truncating text, maxLength=" + maxLength);
    if (value == null) return "";
    if (maxLength < 0) return "";
    if (value.codePointCount(0, value.length()) <= maxLength) return value;
    String suffix = ellipsis == null ? "" : ellipsis;
    int end = value.offsetByCodePoints(0, maxLength);
    return value.substring(0, end) + suffix;
  }

  public static int countCodePoints(@Nullable String value) {
    if (value == null) return 0;
    return value.codePointCount(0, value.length());
  }

  @NonNull
  public static String removeNewlines(@Nullable String value) {
    logger.debug("removeNewlines", "Removing newlines");
    if (value == null) return "";
    return value.replace("\r", "").replace("\n", " ");
  }

  @NonNull
  public static String stripTags(@Nullable String html) {
    logger.debug("stripTags", "Stripping tags from text");
    if (html == null) return "";
    return html.replaceAll("<[^>]*>", "");
  }
}
