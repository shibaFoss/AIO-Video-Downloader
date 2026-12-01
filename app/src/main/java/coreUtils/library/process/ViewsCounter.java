package coreUtils.library.process;

import java.util.Objects;
import java.util.TreeMap;

/**
 * Utility class for formatting large numbers (view counts, subscriber counts,
 * etc.) into compact, human-readable strings with suffix abbreviations.
 *
 * <p>This class provides a static method to format numeric values with
 * appropriate suffixes for thousands (K), millions (M), billions (B), and
 * trillions (T). The formatting automatically applies when the number exceeds
 * 1,000, rounding to one decimal place for values above 1,000 and showing
 * only the integer part when the decimal is zero.
 *
 * <p>This is commonly used for YouTube-style view counts, social media
 * metrics, and other large numeric displays where full precision is not
 * necessary and compact representation is preferred.
 *
 * <p>Examples:
 * <ul>
 * <li>500 → "500"</li>
 * <li>1500 → "1.5K"</li>
 * <li>1234567 → "1.2M"</li>
 * <li>1234567890 → "1.2B"</li>
 * <li>1234567890123 → "1.2T"</li>
 * </ul>
 *
 * @see #formatViewsCount(long)
 */
public final class ViewsCounter {

  private static final TreeMap<Long, String> SUFFIXES = new TreeMap<>();

  static {
    SUFFIXES.put(1_000L, "K");
    SUFFIXES.put(1_000_000L, "M");
    SUFFIXES.put(1_000_000_000L, "B");
    SUFFIXES.put(1_000_000_000_000L, "T");
  }

  private ViewsCounter() {}

  /**
   * Formats a view count or similar large number into a compact, human-readable
   * format using suffix abbreviations (K for thousands, M for millions, B for
   * billions, T for trillions). The method rounds to one decimal place when
   * necessary for values above 1,000.
   *
   * <p>Examples:
   * <ul>
   * <li>500 → "500"</li>
   * <li>1500 → "1.5K"</li>
   * <li>1234567 → "1.2M"</li>
   * <li>1234567890 → "1.2B"</li>
   * <li>1234567890123 → "1.2T"</li>
   * </ul>
   *
   * <p>This formatting is commonly used for YouTube view counts, subscriber
   * counts, and other large numeric metrics where full precision is not necessary.
   *
   * @param count The numeric value to format.
   * @return A compact formatted string with appropriate suffix abbreviation.
   */
  public static String formatViewsCount(long count) {
    if (count < 1000) return String.valueOf(count);
    var entry = SUFFIXES.floorEntry(count);
    Long divider = Objects.requireNonNull(entry).getKey();

    String suffix = entry.getValue();
    long value = count / divider;
    long remainder = (count % divider) / (divider / 10);

    if (remainder == 0) return value + suffix;
    return value + "." + remainder + suffix;
  }
}
