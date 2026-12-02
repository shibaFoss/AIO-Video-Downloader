package coreUtils.library.time;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import androidx.annotation.NonNull;

import com.tubeaio.R;

import coreUtils.library.process.LoggerUtils;

public final class TimeUtility {
	
	private static final LoggerUtils logger = LoggerUtils.from(TimeUtility.class);
	
	private TimeUtility() {}
	
	public static long nowMillis() {
		return System.currentTimeMillis();
	}
	
	@NonNull
	public static Instant now() {
		return Instant.now();
	}
	
	@NonNull
	public static String format(@NonNull Instant instant,
	                            @NonNull String pattern,
	                            @NonNull Locale locale) {
		logger.debug("format", "Formatting instant with pattern: " + pattern);
		return DateTimeFormatter.ofPattern(pattern, locale).format(instant);
	}
	
	public static long secondsToMillis(long seconds) {
		return seconds * 1000L;
	}
	
	public static long minutesToMillis(long minutes) {
		return minutes * 60_000L;
	}
	
	public static long hoursToMillis(long hours) {
		return hours * 3_600_000L;
	}
	
	@NonNull
	public static String humanizeDuration(long millis) {
		logger.debug("humanizeDuration", "Humanizing duration millis=" + millis);
		long totalSec = Math.max(0, millis / 1000);
		long h = totalSec / 3600;
		long m = (totalSec % 3600) / 60;
		long s = totalSec % 60;
		if (h > 0) return String.format(Locale.US, "%d:%02d:%02d", h, m, s);
		return String.format(Locale.US, "%02d:%02d", m, s);
	}
	
	public static boolean isSameDay(long millisA, long millisB) {
		logger.debug("isSameDay", "Checking if same day");
		ZoneId zone = ZoneId.systemDefault();
		LocalDate a = Instant.ofEpochMilli(millisA).atZone(zone).toLocalDate();
		LocalDate b = Instant.ofEpochMilli(millisB).atZone(zone).toLocalDate();
		return a.equals(b);
	}
	
	public static boolean isYesterday(long millis) {
		logger.debug("isYesterday", "Checking if yesterday");
		ZoneId zone = ZoneId.systemDefault();
		LocalDate date = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate();
		return date.equals(LocalDate.now(zone).minusDays(1));
	}
}
