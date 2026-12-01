package coreUtils.library.process;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Utility class for date and time formatting, parsing, and conversion operations.
 * This class provides thread-safe date/time handling using Java 8's
 * {@link java.time} API with caching for improved performance.
 *
 * <p>Core features include converting timestamps to formatted date strings,
 * parsing date strings to timestamps, calculating days between dates, and
 * retrieving current date/time in custom formats. All DateTimeFormatter
 * instances are cached by pattern and locale to optimize performance.
 *
 * <p>All methods use the system default time zone and support custom format
 * patterns. The default format is {@link #APP_DEFAULT_DATE_TIME_FORMAT} for
 * consistent fallback behavior when no pattern is specified.
 *
 * @see DateTimeFormatter
 * @see LocalDateTime
 * @see ZonedDateTime
 * @see Duration
 */
public final class TimeFormats {

  public static final String APP_DEFAULT_DATE_TIME_FORMAT = "yyyy-MM-dd HH:mm:ss";
  public static final String APP_DEFAULT_TIMESTAMP_PATTERN = "%02d:%02d:%02d";
  public static final String APP_DEFAULT_DURATION_PATTERN = "%d:%02d:%02d";
  public static final String APP_DEFAULT_TIME_PATTERN = "%02d:%02d";
  public static final String APP_TIME_FORMAT_12_HOUR = "hh:mm a";
  public static final String APP_TIME_FORMAT_24_HOUR = "HH:mm";
  public static final String APP_TIME_FORMAT_DAY = "d";
  public static final String APP_TIME_FORMAT_MONTH = "MMM";
  public static final String APP_TIME_EMPTY = "00:00";
  private static final LoggerUtils logger = LoggerUtils.from(TimeFormats.class);
  private static final ConcurrentHashMap<String, DateTimeFormatter>
      FORMATTER_CACHE = new ConcurrentHashMap<>();

  private static final DateTimeFormatter DEFAULT_DATE_FORMATTER =
      getOrCreateFormatter(APP_DEFAULT_DATE_TIME_FORMAT, Locale.ENGLISH);

  private static final DateTimeFormatter TIME_12H_FORMATTER =
      getOrCreateFormatter(APP_TIME_FORMAT_12_HOUR, Locale.ENGLISH);

  private static final DateTimeFormatter TIME_24H_FORMATTER =
      getOrCreateFormatter(APP_TIME_FORMAT_24_HOUR, Locale.ENGLISH);

  private TimeFormats() {}

  /**
   * Retrieves or creates a cached DateTimeFormatter for the given pattern using
   * the system default locale. This overload delegates to
   * {@link #getOrCreateFormatter(String, Locale)} with {@link Locale#getDefault()}.
   *
   * <p>The formatter is cached to avoid repeated object creation for the same
   * pattern-locale combination, improving performance for repeated formatting
   * operations.
   *
   * @param pattern The date format pattern (e.g., "yyyy-MM-dd HH:mm:ss").
   * @return A cached {@link DateTimeFormatter} instance using the default locale.
   * @see #getOrCreateFormatter(String, Locale)
   * @see Locale#getDefault()
   */
  private static DateTimeFormatter getOrCreateFormatter(String pattern) {
    return getOrCreateFormatter(pattern, Locale.getDefault());
  }

  /**
   * Retrieves or creates a cached DateTimeFormatter for the given pattern and locale.
   * The formatter is cached to avoid repeated object creation for the same pattern-locale
   * combination, improving performance for repeated formatting operations.
   *
   * <p>If the pattern is null, the default format {@link #APP_DEFAULT_DATE_TIME_FORMAT}
   * is used. The cache key is constructed from the pattern and locale components.
   *
   * @param pattern The date format pattern (e.g., "yyyy-MM-dd HH:mm:ss").
   * @param locale  The locale for formatting.
   * @return A cached {@link DateTimeFormatter} instance.
   * @see DateTimeFormatter#ofPattern(String, Locale)
   */
  private static DateTimeFormatter getOrCreateFormatter(String pattern, Locale locale) {
    String safePattern = pattern != null ? pattern : APP_DEFAULT_DATE_TIME_FORMAT;
    String key = safePattern + "-" + locale.getLanguage() + "-" + locale.getCountry();
    DateTimeFormatter dateTimeFormatter = DateTimeFormatter.ofPattern(safePattern, locale);

    return FORMATTER_CACHE.computeIfAbsent(key, k -> dateTimeFormatter);
  }

  /**
   * Returns the current date and time formatted using the default date-time format.
   *
   * @return The current date-time as a formatted string.
   * @see LocalDateTime#now()
   * @see #DEFAULT_DATE_FORMATTER
   */
  public static String getCurrentDateTime() {
    return LocalDateTime.now().format(DEFAULT_DATE_FORMATTER);
  }

  /**
   * Returns the current date formatted using the specified pattern.
   *
   * @param format The date format pattern to apply.
   * @return The current date as a formatted string.
   * @see #getOrCreateFormatter(String)
   */
  public static String getCurrentDate(String format) {
    return LocalDateTime.now().format(getOrCreateFormatter(format));
  }

  /**
   * Returns the current time formatted using the specified pattern.
   *
   * @param format The time format pattern to apply.
   * @return The current time as a formatted string.
   * @see #getOrCreateFormatter(String)
   */
  public static String getCurrentTime(String format) {
    return LocalDateTime.now().format(getOrCreateFormatter(format));
  }

  /**
   * Converts a timestamp (milliseconds since epoch) to a formatted date string.
   * The method uses the system default time zone and applies the provided format
   * pattern via {@link #getOrCreateFormatter(String)}.
   *
   * @param timestamp The timestamp in milliseconds since epoch.
   * @param format    The date format pattern (e.g., "yyyy-MM-dd HH:mm:ss").
   * @return The formatted date string.
   * @see ZonedDateTime
   * @see DateTimeFormatter
   */
  public static String timestampToDateString(long timestamp, String format) {
    Instant instant = Instant.ofEpochMilli(timestamp);
    ZonedDateTime dt = ZonedDateTime.ofInstant(instant, ZoneId.systemDefault());
    return dt.format(getOrCreateFormatter(format));
  }

  /**
   * Parses a date string into a timestamp (milliseconds since epoch). The method
   * uses the system default time zone and the provided format pattern via
   * {@link #getOrCreateFormatter(String)}.
   *
   * <p>If the input date string is null, empty, or parsing fails, the method
   * returns 0L and logs the error.
   *
   * @param dateString The date string to parse.
   * @param format     The date format pattern (e.g., "yyyy-MM-dd").
   * @return The timestamp in milliseconds since epoch, or 0L on failure.
   * @see LocalDateTime#parse(CharSequence, DateTimeFormatter)
   */
  public static long dateStringToTimestamp(String dateString, String format) {
    if (dateString == null || dateString.isEmpty()) return 0L;

    try {
      DateTimeFormatter formatter = getOrCreateFormatter(format);
      LocalDateTime dateTime = LocalDateTime.parse(dateString, formatter);

      return dateTime.atZone(ZoneId.systemDefault())
          .toInstant()
          .toEpochMilli();
    } catch (Exception error) {
      logger.error("Error converting date string to timestamp", error);
      return 0L;
    }
  }

  /**
   * Calculates the number of days between two date strings. Both dates are parsed
   * using the provided format pattern and the system default time zone.
   *
   * <p>If either date string is null, empty, or parsing fails, the method returns
   * 0L and logs the error.
   *
   * @param startDate The start date string.
   * @param endDate   The end date string.
   * @param format    The date format pattern (e.g., "yyyy-MM-dd").
   * @return The number of days between the two dates, or 0L on failure.
   * @see Duration#between(java.time.temporal.Temporal, java.time.temporal.Temporal)
   */
  public static long getDaysDifference(String startDate, String endDate, String format) {
    if (startDate == null || startDate.isEmpty() || endDate == null || endDate.isEmpty()) {
      return 0L;
    }

    try {
      DateTimeFormatter formatter = getOrCreateFormatter(format);
      LocalDateTime start = LocalDateTime.parse(startDate, formatter);
      LocalDateTime end = LocalDateTime.parse(endDate, formatter);

      return Duration.between(start, end).toDays();
    } catch (Exception error) {
      logger.error("Error getting days difference", error);
      return 0L;
    }
  }

  /**
   * Formats a timestamp to a human-readable date string with ordinal suffix,
   * month name, and 24-hour time. The output format is:
   * "{day}{ordinal} {month} ({HH:mm})", e.g., "15th June (14:30)".
   *
   * @param timestamp The timestamp in milliseconds.
   * @return A formatted date-time string with ordinal suffix and time.
   * @see #getOrdinalSuffix(int)
   */
  public static String formatDateWithSuffix(long timestamp) {
    Instant instant = Instant.ofEpochMilli(timestamp);
    ZonedDateTime dt = ZonedDateTime.ofInstant(instant, ZoneId.systemDefault());
    int day = dt.getDayOfMonth();

    String month = dt.format(getOrCreateFormatter(APP_TIME_FORMAT_MONTH, Locale.US));
    String time = dt.format(getOrCreateFormatter(APP_TIME_FORMAT_24_HOUR, Locale.US));
    return day + getOrdinalSuffix(day) + " " + month + " (" + time + ")";
  }

  /**
   * Checks whether the current time falls within a specified time range.
   * This method parses the start and end times using the provided format
   * and compares them with the current system time.
   *
   * <p>The range is exclusive of the boundaries: {@code now.isAfter(start)}
   * and {@code now.isBefore(end)}. If either time string is null or empty,
   * or if parsing fails, {@code false} is returned.
   *
   * @param startTime The start time string in the specified format.
   * @param endTime   The end time string in the specified format.
   * @param format    The date-time format of the input strings.
   * @return {@code true} if the current time is within the range,
   * {@code false} otherwise.
   */
  public static boolean isCurrentTimeInRange(String startTime,
                                             String endTime, String format) {
    if (startTime == null || startTime.isEmpty() ||
        endTime == null || endTime.isEmpty()) {
      return false;
    }

    try {
      DateTimeFormatter formatter = getOrCreateFormatter(format);
      LocalDateTime start = LocalDateTime.parse(startTime, formatter);
      LocalDateTime end = LocalDateTime.parse(endTime, formatter);
      LocalDateTime now = LocalDateTime.now();

      return now.isAfter(start) && now.isBefore(end);
    } catch (Exception error) {
      logger.error("Error checking time range", error);
      return false;
    }
  }

  /**
   * Converts a date string from one format to another. This method parses the
   * input string using the specified source format, then reformats it using the
   * target format. If parsing fails, the error is logged and null is returned.
   *
   * <p>Example:
   * <pre>
   * convertDateFormat("2026-07-27", "yyyy-MM-dd", "dd/MM/yyyy")
   * // Returns "27/07/2026"
   * </pre>
   *
   * @param dateString The date string to convert. May be null or empty.
   * @param fromFormat The format of the input date string.
   * @param toFormat   The desired output format.
   * @return The converted date string, or null if conversion fails.
   * @see DateTimeFormatter
   */
  public static String convertDateFormat(String dateString,
                                         String fromFormat,
                                         String toFormat) {
    if (dateString == null || dateString.isEmpty()) return null;
    try {
      DateTimeFormatter formatter = getOrCreateFormatter(fromFormat);
      LocalDateTime dateTime = LocalDateTime.parse(dateString, formatter);

      return dateTime.format(getOrCreateFormatter(toFormat));
    } catch (Exception error) {
      logger.error("Error formatting date string", error);
      return null;
    }
  }

  /**
   * Returns the current time formatted in 12-hour format (hh:mm:ss a).
   * Example output: "02:30:45 PM"
   *
   * @return The current time in 12-hour format.
   * @see #TIME_12H_FORMATTER
   */
  public static String getCurrentTimeIn12HourFormat() {
    return LocalDateTime.now().format(TIME_12H_FORMATTER);
  }

  /**
   * Returns the current time formatted in 24-hour format (HH:mm:ss).
   * Example output: "14:30:45"
   *
   * @return The current time in 24-hour format.
   * @see #TIME_24H_FORMATTER
   */
  public static String getCurrentTimeIn24HourFormat() {
    return LocalDateTime.now().format(TIME_24H_FORMATTER);
  }

  /**
   * Formats a timestamp to a human-readable date string with ordinal suffix.
   * The output format is "{day}{ordinal} {month}", e.g., "15th June".
   *
   * <p>Examples:
   * <ul>
   * <li>1st January</li>
   * <li>15th June</li>
   * <li>23rd December</li>
   * </ul>
   *
   * @param lastModifiedTimeDate The timestamp in milliseconds.
   * @return A formatted date string with ordinal suffix.
   * @see #getOrdinalSuffix(int)
   */
  public static String formatLastModifiedDate(long lastModifiedTimeDate) {
    Instant instant = Instant.ofEpochMilli(lastModifiedTimeDate);
    ZonedDateTime dt = ZonedDateTime.ofInstant(instant, ZoneId.systemDefault());

    int day = dt.getDayOfMonth();
    String month = dt.format(getOrCreateFormatter(APP_TIME_FORMAT_MONTH));
    return day + getOrdinalSuffix(day) + " " + month;
  }

  /**
   * Returns the ordinal suffix (st, nd, rd, th) for a given day number.
   *
   * <p>Rules:
   * <ul>
   * <li>Days 11-13 → "th" (exception to standard rules).</li>
   * <li>Days ending in 1 → "st" (1st, 21st, 31st).</li>
   * <li>Days ending in 2 → "nd" (2nd, 22nd).</li>
   * <li>Days ending in 3 → "rd" (3rd, 23rd).</li>
   * <li>All other days → "th".</li>
   * </ul>
   *
   * @param day The day of the month (1-31).
   * @return The ordinal suffix string.
   */
  public static String getOrdinalSuffix(int day) {
    if (day >= 11 && day <= 13) return "th";

    return switch (day % 10) {
      case 1 -> "st";
      case 2 -> "nd";
      case 3 -> "rd";
      default -> "th";
    };
  }

  /**
   * Converts a duration in seconds to a human-readable time string using
   * the default format patterns. For durations of one hour or more, the
   * format is "Xh Ym Zs". For shorter durations, the format is "Ym Zs".
   *
   * <p>Examples:
   * <ul>
   * <li>3665 seconds → "1h 1m 5s"</li>
   * <li>125 seconds → "2m 5s"</li>
   * <li>45 seconds → "45s"</li>
   * </ul>
   *
   * @param totalSeconds The duration in seconds.
   * @return A formatted time string.
   */
  public static String toHumanReadableTime(long totalSeconds) {
    long hours = totalSeconds / 3600;
    long minutes = (totalSeconds % 3600) / 60;
    long seconds = totalSeconds % 60;

    if (hours > 0) {
      return String.format(Locale.getDefault(),
          APP_DEFAULT_TIMESTAMP_PATTERN, hours, minutes, seconds);
    } else {
      return String.format(Locale.getDefault(),
          APP_DEFAULT_TIME_PATTERN, minutes, seconds);
    }
  }

  /**
   * Formats a video duration in milliseconds to a human-readable time string.
   * If the duration is null, zero, or negative, a placeholder string
   * ({@link #APP_TIME_EMPTY}) is returned.
   *
   * @param durationMs The video duration in milliseconds.
   * @return A formatted time string (e.g., "2h 30m 15s"), or the empty placeholder.
   * @see #toHumanReadableTime(long)
   */
  public static String formatVideoDuration(Long durationMs) {
    if (durationMs == null || durationMs <= 0) return APP_TIME_EMPTY;
    return toHumanReadableTime(durationMs / 1000);
  }

  /**
   * Formats a duration in milliseconds to a human-readable time string.
   * This is a convenience method that delegates to
   * {@link #formatDurationFromMillisecond(long, String)} with an empty suffix.
   *
   * @param milliseconds The duration in milliseconds.
   * @return A formatted time string (e.g., "2m 30s").
   * @see #formatDurationFromMillisecond(long, String)
   */
  public static String formatDurationFromMillisecond(long milliseconds) {
    return formatDurationFromMillisecond(milliseconds, "");
  }

  /**
   * Formats a duration in seconds to a time string in the format "MM:SS" or
   * "HH:MM:SS" for durations of one hour or more. This method provides a
   * compact, clock-style representation of time.
   *
   * <p>Examples:
   * <ul>
   * <li>90 seconds → "01:30"</li>
   * <li>3600 seconds → "01:00:00"</li>
   * <li>0 seconds → "00:00"</li>
   * </ul>
   *
   * @param seconds The duration in seconds.
   * @return A formatted time string in "MM:SS" or "HH:MM:SS" format.
   */
  public static String formatDurationFromSecond(long seconds) {
    if (seconds <= 0) return "00:00";
    long h = seconds / 3600;
    long m = (seconds % 3600) / 60;
    long s = seconds % 60;
    if (h > 0) {
      return String.format(Locale.ENGLISH, "%d:%02d:%02d", h, m, s);
    } else {
      return String.format(Locale.ENGLISH, "%02d:%02d", m, s);
    }
  }

  /**
   * Formats a duration in milliseconds to a human-readable time string with an
   * optional suffix appended to the result. This method converts the duration
   * to seconds and delegates to {@link #toHumanReadableTime(long)}.
   *
   * <p>If the suffix is null or empty, only the time string is returned.
   *
   * @param milliseconds  The duration in milliseconds.
   * @param includeSuffix The suffix to append to the time string.
   * @return A formatted time string with optional suffix.
   * @see #toHumanReadableTime(long)
   */
  public static String formatDurationFromMillisecond(long milliseconds, String includeSuffix) {
    String time = toHumanReadableTime(milliseconds / 1000);
    if (includeSuffix == null || includeSuffix.isEmpty()) return time;
    return time + " " + includeSuffix;
  }

  /**
   * Calculates the number of days that have passed since a given timestamp.
   * This method computes the difference between the current system time and
   * the provided timestamp in milliseconds, then converts the difference to days.
   *
   * @param lastModifiedTime The timestamp in milliseconds to compare against.
   * @return The number of days passed since the given timestamp.
   * @see System#currentTimeMillis()
   * @see TimeUnit#MILLISECONDS
   */
  public static long getDaysPassedSince(long lastModifiedTime) {
    long timeDifference = System.currentTimeMillis() - lastModifiedTime;
    return TimeUnit.MILLISECONDS.toDays(timeDifference);
  }

  /**
   * Converts a timestamp in milliseconds to a formatted date-time string using
   * the default date-time format pattern defined by {@link #APP_DEFAULT_DATE_TIME_FORMAT}.
   * The conversion uses the system's default time zone.
   *
   * <p>Example output: "2026-07-27 14:30:45"
   *
   * @param millis The timestamp in milliseconds.
   * @return A formatted date-time string.
   * @see #APP_DEFAULT_DATE_TIME_FORMAT
   * @see DateTimeFormatter
   */
  public static String millisToDateTimeString(long millis) {
    Instant ofEpochMilli = Instant.ofEpochMilli(millis);
    ZonedDateTime dt = ZonedDateTime.ofInstant(ofEpochMilli, ZoneId.systemDefault());
    return dt.format(getOrCreateFormatter(APP_DEFAULT_DATE_TIME_FORMAT));
  }

  /**
   * Converts a date-time string to a Unix timestamp in milliseconds using the
   * default date-time format pattern defined by {@link #APP_DEFAULT_DATE_TIME_FORMAT}.
   * The method uses the system's default time zone for conversion.
   *
   * <p>If parsing fails, the error is logged and 0L is returned.
   *
   * @param dateTimeString The date-time string to parse.
   * @return The timestamp in milliseconds, or 0L if parsing fails.
   * @see #APP_DEFAULT_DATE_TIME_FORMAT
   * @see DateTimeFormatter
   */
  public static long dateTimeStringToMillis(String dateTimeString) {
    try {
      DateTimeFormatter formatter;
      formatter = getOrCreateFormatter(APP_DEFAULT_DATE_TIME_FORMAT);
      LocalDateTime dt = LocalDateTime.parse(dateTimeString, formatter);

      return dt.atZone(ZoneId.systemDefault())
          .toInstant()
          .toEpochMilli();
    } catch (Exception error) {
      logger.error("Error converting date string to millis", error);
      return 0L;
    }
  }

  /**
   * Calculates a human-readable time string from a duration in milliseconds.
   * This is a convenience method that delegates to
   * {@link #calculateTime(float, String)} with an empty suffix.
   *
   * @param millis The duration in milliseconds.
   * @return A human-readable time string (e.g., "2m 30s").
   * @see #calculateTime(float, String)
   */
  public static String calculateTime(float millis) {
    return calculateTime(millis, "");
  }

  /**
   * Calculates a human-readable time string from a duration in milliseconds
   * with an optional suffix appended to the result. This method converts the
   * duration to seconds and delegates to {@link #toHumanReadableTime(long)}.
   *
   * <p>If the suffix is null or empty, only the time string is returned.
   *
   * @param millis The duration in milliseconds.
   * @param suffix The suffix to append to the time string.
   * @return A formatted time string with optional suffix.
   * @see #toHumanReadableTime(long)
   */
  public static String calculateTime(float millis, String suffix) {
    String time = toHumanReadableTime((long) (millis / 1000));
    if (suffix == null || suffix.isEmpty()) return time;
    return time + " " + suffix;
  }

  /**
   * Formats a duration in milliseconds to a human-readable time string.
   * This method converts milliseconds to seconds and delegates to
   * {@link #toHumanReadableTime(long)}.
   *
   * @param durationMillis The duration in milliseconds.
   * @return A human-readable time string (e.g., "1h 30m 15s").
   * @see #toHumanReadableTime(long)
   */
  public static String formatTimeDurationToString(long durationMillis) {
    return toHumanReadableTime(durationMillis / 1000);
  }
}