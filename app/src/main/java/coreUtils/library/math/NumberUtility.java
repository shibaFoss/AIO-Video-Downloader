package coreUtils.library.math;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;

import coreUtils.library.process.LoggerUtils;

public final class NumberUtility {
	
	private static final LoggerUtils logger = LoggerUtils.from(NumberUtility.class);
	
	private NumberUtility() {}
	
	public static long clamp(long value,
	                         long min,
	                         long max) {
		return Math.max(min, Math.min(max, value));
	}
	
	public static int clamp(int value,
	                        int min,
	                        int max) {
		return Math.max(min, Math.min(max, value));
	}
	
	public static float clamp(float value,
	                          float min,
	                          float max) {
		return Math.max(min, Math.min(max,
			value));
	}
	
	public static boolean isInteger(@Nullable String value) {
		logger.debug("isInteger", "Checking isInteger for: " + value);
		if (value == null || value.isEmpty()) return false;
		try {
			Long.parseLong(value.trim());
			return true;
		} catch (NumberFormatException e) {
			return false;
		}
	}
	
	@Nullable
	public static Long parseLongOrNull(@Nullable String value) {
		logger.debug("parseLongOrNull", "Parsing long or null for: " + value);
		if (value == null) return null;
		try {
			return Long.parseLong(value.trim());
		} catch (NumberFormatException e) {
			return null;
		}
	}
	
	public static long parseLongOr(@Nullable String value,
	                               long fallback) {
		Long parsed = parseLongOrNull(value);
		return parsed == null ? fallback : parsed;
	}
	
	@NonNull
	public static byte[] longToBytes(long value) {
		byte[] out = new byte[8];
		for (int i = 7; i >= 0; i--) {
			out[i] = (byte) (value & 0xFF);
			value >>>= 8;
		}
		return out;
	}
	
	public static long bytesToLong(@NonNull byte[] bytes) {
		if (bytes.length < 8) throw new IllegalArgumentException("Need 8 bytes");
		long value = 0;
		for (int i = 0; i < 8; i++) value = (value << 8) | (bytes[i] & 0xFFL);
		return value;
	}
	
	@NonNull
	public static String humanReadableBytes(long bytes) {
		logger.debug("humanReadableBytes", "Formatting bytes: " + bytes);
		if (bytes <= 0) return "0 B";
		if (bytes < 1024) return bytes + " B";
		double kb = bytes / 1024.0;
		if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb);
		double mb = kb / 1024.0;
		if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb);
		double gb = mb / 1024.0;
		return String.format(Locale.US, gb >= 100 ? "%.0f GB" : "%.1f GB", gb);
	}
}
