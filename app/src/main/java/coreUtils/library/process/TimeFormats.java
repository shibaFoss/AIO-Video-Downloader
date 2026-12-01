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

public final class TimeFormats {
	private static final LoggerUtils logger = LoggerUtils.from(TimeFormats.class);
	
	private TimeFormats() {}
	
	public static final String APP_DEFAULT_DATE_TIME_FORMAT = "yyyy-MM-dd HH:mm:ss";
	public static final String APP_DEFAULT_TIMESTAMP_PATTERN = "%02d:%02d:%02d";
	public static final String APP_DEFAULT_DURATION_PATTERN = "%d:%02d:%02d";
	public static final String APP_DEFAULT_TIME_PATTERN = "%02d:%02d";
	public static final String APP_TIME_FORMAT_12_HOUR = "hh:mm a";
	public static final String APP_TIME_FORMAT_24_HOUR = "HH:mm";
	public static final String APP_TIME_FORMAT_DAY = "d";
	public static final String APP_TIME_FORMAT_MONTH = "MMM";
	public static final String APP_TIME_EMPTY = "00:00";
	private static final ConcurrentHashMap<String, DateTimeFormatter>
		FORMATTER_CACHE = new ConcurrentHashMap<>();
	
	private static final DateTimeFormatter DEFAULT_DATE_FORMATTER =
		getOrCreateFormatter(APP_DEFAULT_DATE_TIME_FORMAT, Locale.ENGLISH);
	
	private static final DateTimeFormatter TIME_12H_FORMATTER =
		getOrCreateFormatter(APP_TIME_FORMAT_12_HOUR, Locale.ENGLISH);
	
	private static final DateTimeFormatter TIME_24H_FORMATTER =
		getOrCreateFormatter(APP_TIME_FORMAT_24_HOUR, Locale.ENGLISH);
	
	private static DateTimeFormatter getOrCreateFormatter(String pattern) {
		return getOrCreateFormatter(pattern, Locale.getDefault());
	}
	
	private static DateTimeFormatter getOrCreateFormatter(String pattern, Locale locale) {
		String safePattern = pattern != null ? pattern : APP_DEFAULT_DATE_TIME_FORMAT;
		String key = safePattern + "-" + locale.getLanguage() + "-" + locale.getCountry();
		DateTimeFormatter dateTimeFormatter = DateTimeFormatter.ofPattern(safePattern, locale);
		return FORMATTER_CACHE.computeIfAbsent(key, k -> dateTimeFormatter);
	}
	
	public static String getCurrentDateTime() {
		return LocalDateTime.now().format(DEFAULT_DATE_FORMATTER);
	}
	
	public static String getCurrentDate(String format) {
		return LocalDateTime.now().format(getOrCreateFormatter(format));
	}
	
	public static String getCurrentTime(String format) {
		return LocalDateTime.now().format(getOrCreateFormatter(format));
	}
	
	public static String timestampToDateString(long timestamp, String format) {
		Instant instant = Instant.ofEpochMilli(timestamp);
		ZonedDateTime dt = ZonedDateTime.ofInstant(instant, ZoneId.systemDefault());
		return dt.format(getOrCreateFormatter(format));
	}
	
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
	
	public static long getDaysDifference(String startDate,
	                                     String endDate,
	                                     String format) {
		if (startDate == null || startDate.isEmpty() ||
			endDate == null || endDate.isEmpty()) {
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
	
	public static String formatDateWithSuffix(long timestamp) {
		Instant instant = Instant.ofEpochMilli(timestamp);
		ZonedDateTime dt = ZonedDateTime.ofInstant(instant, ZoneId.systemDefault());
		int day = dt.getDayOfMonth();
		
		String month = dt.format(getOrCreateFormatter(APP_TIME_FORMAT_MONTH, Locale.US));
		String time = dt.format(getOrCreateFormatter(APP_TIME_FORMAT_24_HOUR, Locale.US));
		return day + getOrdinalSuffix(day) + " " + month + " (" + time + ")";
	}
	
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
	
	public static String getCurrentTimeIn12HourFormat() {
		return LocalDateTime.now().format(TIME_12H_FORMATTER);
	}
	
	public static String getCurrentTimeIn24HourFormat() {
		return LocalDateTime.now().format(TIME_24H_FORMATTER);
	}
	
	public static String formatLastModifiedDate(long lastModifiedTimeDate) {
		Instant instant = Instant.ofEpochMilli(lastModifiedTimeDate);
		ZonedDateTime dt = ZonedDateTime.ofInstant(instant, ZoneId.systemDefault());
		
		int day = dt.getDayOfMonth();
		String month = dt.format(getOrCreateFormatter(APP_TIME_FORMAT_MONTH));
		return day + getOrdinalSuffix(day) + " " + month;
	}
	
	public static String getOrdinalSuffix(int day) {
		if (day >= 11 && day <= 13) return "th";
		
		return switch (day % 10) {
			case 1 -> "st";
			case 2 -> "nd";
			case 3 -> "rd";
			default -> "th";
		};
	}
	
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
	
	public static String formatVideoDuration(Long durationMs) {
		if (durationMs == null || durationMs <= 0) return APP_TIME_EMPTY;
		return toHumanReadableTime(durationMs / 1000);
	}
	
	public static String formatDurationFromMillisecond(long milliseconds) {
		return formatDurationFromMillisecond(milliseconds, "");
	}
	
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
	
	public static String formatDurationFromMillisecond(long milliseconds,
	                                                   String includeSuffix) {
		String time = toHumanReadableTime(milliseconds / 1000);
		if (includeSuffix == null || includeSuffix.isEmpty()) return time;
		return time + " " + includeSuffix;
	}
	
	public static long getDaysPassedSince(long lastModifiedTime) {
		long timeDifference = System.currentTimeMillis() - lastModifiedTime;
		return TimeUnit.MILLISECONDS.toDays(timeDifference);
	}
	
	public static String millisToDateTimeString(long millis) {
		Instant ofEpochMilli = Instant.ofEpochMilli(millis);
		ZonedDateTime dt = ZonedDateTime.ofInstant(ofEpochMilli, ZoneId.systemDefault());
		return dt.format(getOrCreateFormatter(APP_DEFAULT_DATE_TIME_FORMAT));
	}
	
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
	
	public static String calculateTime(float millis) {
		return calculateTime(millis, "");
	}
	
	public static String calculateTime(float millis, String suffix) {
		String time = toHumanReadableTime((long) (millis / 1000));
		if (suffix == null || suffix.isEmpty()) return time;
		return time + " " + suffix;
	}
	
	public static String formatTimeDurationToString(long durationMillis) {
		return toHumanReadableTime(durationMillis / 1000);
	}
}