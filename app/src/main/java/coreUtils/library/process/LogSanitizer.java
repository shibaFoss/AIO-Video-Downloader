package coreUtils.library.process;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;
import java.util.Map;

public final class LogSanitizer {
	
	private static final String REDACTED = "***";
	private static final int MAX_HEADER_VALUE_LENGTH = 256;
	private static final String[] SENSITIVE_HINTS = {
		"token", "auth", "sig", "signature", "key", "secret", "session",
		"policy", "expire", "expires", "pass", "pwd", "credential", "hdnea",
	};
	
	private LogSanitizer() {}
	
	@Nullable
	public static String redactUrl(@Nullable String url) {
		if (url == null || url.isEmpty()) return url;
		String result = url;
		
		String fragment = "";
		final int fragmentStart = result.indexOf('#');
		if (fragmentStart >= 0) {
			fragment = result.substring(fragmentStart);
			result = result.substring(0, fragmentStart);
		}
		
		final int schemeEnd = result.indexOf("://");
		if (schemeEnd >= 0) {
			final int authorityStart = schemeEnd + 3;
			final int authorityEnd = findAuthorityEnd(result, authorityStart);
			final int bracketStart = result.indexOf('[', authorityStart);
			final int searchEnd = (bracketStart >=
				authorityStart && bracketStart < authorityEnd)
				? bracketStart
				: authorityEnd;
			final int at = result.lastIndexOf('@', searchEnd - 1);
			
			if (at >= authorityStart) {
				result = result.substring(0, authorityStart) +
					REDACTED + result.substring(at);
			}
		}
		
		result = redactPathSignatures(result);
		
		final int queryStart = result.indexOf('?');
		if (queryStart >= 0) {
			final String query = result.substring(queryStart + 1);
			result = result.substring(0, queryStart)
				+ "?"
				+ redactQuery(query);
		}
		
		return sanitizeInline(result + redactFragment(fragment));
	}
	
	@NonNull
	private static String redactFragment(@NonNull String fragment) {
		if (fragment.isEmpty()) return "";
		final String body = fragment.substring(1);
		if (body.indexOf('=') < 0) return fragment;
		return "#" + redactQuery(body);
	}
	
	@NonNull
	private static String sanitizeInline(@Nullable String value) {
		if (value == null) return "";
		return value.replace("\r", " ").replace("\n", " ").replace("\t", " ");
	}
	
	private static int findAuthorityEnd(@NonNull String url,
                                      int authorityStart) {
		for (int i = authorityStart; i < url.length(); i++) {
			final char c = url.charAt(i);
			if (c == '/' || c == '?' || c == '#') {
				return i;
			}
		}
		return url.length();
	}
	
	@NonNull
	private static String redactQuery(@NonNull String query) {
		if (query.isEmpty()) return "";
		final StringBuilder redacted = new StringBuilder(query.length());
		int start = 0;
		final int len = query.length();
		while (start < len) {
			int end = query.indexOf('&', start);
			if (end < 0) {
				end = len;
			}
			if (start < end) {
				if (redacted.length() > 0) {
					redacted.append('&');
				}
				final int equals = query.indexOf('=', start);
				if (equals >= start && equals < end) {
					redacted.append(query, start, equals).append('=').append(REDACTED);
				} else {
					redacted.append(query, start, end);
				}
			} else if (start == end && start < len) {
				if (redacted.length() > 0 || start == 0) {
					redacted.append('&');
				}
			}
			start = end + 1;
		}
		if (len > 0 && query.charAt(len - 1) == '&' &&
			redacted.length() > 0 &&
			redacted.charAt(redacted.length() - 1) != '&') {
			redacted.append('&');
		}
		return redacted.toString();
	}
	
	@NonNull
	public static String redactHeaders(@Nullable Map<String, String> headers) {
		if (headers == null || headers.isEmpty()) return "(none)";
		final StringBuilder out = new StringBuilder();
		for (final Map.Entry<String, String> entry : headers.entrySet()) {
			if (out.length() > 0) out.append(", ");
			final String name = entry.getKey();
			out.append(name == null ? "" : sanitizeInline(name)).append(": ");
			if (isSensitiveHeader(name)) {
				out.append(REDACTED);
			} else {
				final String value = entry.getValue();
				if (value == null) {
					out.append(REDACTED);
				} else if (isExemptFromLengthLimit(name) ||
					value.length() <= MAX_HEADER_VALUE_LENGTH) {
					out.append(sanitizeInline(value));
				} else {
					out.append(REDACTED);
				}
			}
		}
		return out.toString();
	}
	
	private static boolean isExemptFromLengthLimit(@Nullable String name) {
		if (name == null) return false;
		final String lower = name.toLowerCase(Locale.ROOT);
		return lower.equals("user-agent")
			|| lower.equals("accept")
			|| lower.equals("accept-language")
			|| lower.equals("accept-encoding")
			|| lower.equals("content-type")
			|| lower.equals("forwarded")
			|| lower.equals("via")
			|| lower.equals("x-forwarded-for");
	}
	
	private static boolean isSensitiveHeader(@Nullable String name) {
		if (name == null) return true;
		final String lower = name.toLowerCase(Locale.ROOT);
		for (String hint : SENSITIVE_HINTS) {
			if (lower.contains(hint)) {
				return true;
			}
		}
		return lower.contains("cookie")
			|| lower.contains("referer")
			|| lower.contains("origin")
			|| lower.contains("authorization")
			|| lower.contains("authenticate")
			|| lower.contains("token")
			|| lower.contains("session");
	}
	
	@NonNull
	private static String redactPathSignatures(@NonNull String url) {
		final int schemeEnd = url.indexOf("://");
		final int pathStart;
		if (schemeEnd >= 0) {
			final int authorityStart = schemeEnd + 3;
			final int authEnd = findAuthorityEnd(url, authorityStart);
			if (authEnd < url.length() && url.charAt(authEnd) == '/') {
				pathStart = authEnd;
			} else {
				return url;
			}
		} else {
			pathStart = 0;
		}
		
		final int queryStart = url.indexOf('?', pathStart);
		final int fragmentStart = url.indexOf('#', pathStart);
		int pathEnd = url.length();
		if (queryStart >= 0) pathEnd = Math.min(pathEnd, queryStart);
		if (fragmentStart >= 0) pathEnd = Math.min(pathEnd, fragmentStart);
		if (pathEnd <= pathStart) return url;
		
		final String path = url.substring(pathStart, pathEnd);
		final String[] segments = path.split("/", -1);
		boolean changed = false;
		for (int i = 0; i < segments.length; i++) {
			if (looksOpaqueToken(segments[i])) {
				segments[i] = REDACTED;
				changed = true;
			}
		}
		
		if (!changed) return url;
		return url.substring(0, pathStart) +
			String.join("/", segments) +
			url.substring(pathEnd);
	}
	
	private static boolean looksOpaqueToken(@NonNull String segment) {
		if (segment.length() < 24) return false;
		if (segment.lastIndexOf('.') > 0) return false;
		boolean sawLetter = false;
		boolean sawDigit = false;
		for (int i = 0; i < segment.length(); i++) {
			final char c = segment.charAt(i);
			final boolean letter = Character.isLetterOrDigit(c);
			if (!letter && c != '-' &&
				c != '_' && c != '~' &&
				c != '+' && c != '=') {
				return false;
			}
			
			if (Character.isLetter(c)) sawLetter = true;
			if (Character.isDigit(c)) sawDigit = true;
		}
		return sawLetter && sawDigit;
	}
	
	@Nullable
	public static String redactMessage(@Nullable String message) {
		if (message == null || message.isEmpty()) return message;
		final StringBuilder out = new StringBuilder(message.length());
		int cursor = 0;
		while (cursor < message.length()) {
			final int start = indexOfUrlStart(message, cursor);
			if (start < 0) {
				out.append(message, cursor, message.length());
				break;
			}
			final int end = endOfUrl(message, start);
			int urlEnd = end;
			while (urlEnd > start && isTrailingPunctuation(message.charAt(urlEnd - 1))) {
				urlEnd--;
			}
			out.append(message, cursor, start)
				.append(redactUrl(message.substring(start, urlEnd)))
				.append(message, urlEnd, end);
			cursor = end;
		}
		return sanitizeInline(out.toString());
	}
	
	private static boolean isTrailingPunctuation(char c) {
		return c == '.' || c == ',' || c == ';' || c == '!' || c == '?';
	}
	
	private static int indexOfUrlStart(@NonNull String text, int from) {
		for (int index = from; index < text.length() - 4; index++) {
			final char c = text.charAt(index);
			if ((c == 'h' || c == 'H') &&
				text.regionMatches(true, index, "http", 0, 4)) {
				return index;
			}
		}
		return -1;
	}
	
	private static int endOfUrl(@NonNull String text, int start) {
		int index = start;
		while (index < text.length()) {
			final char c = text.charAt(index);
			if (Character.isWhitespace(c) ||
				c == '"' || c == '\'' || c == ')' ||
				c == '>') break;
			index++;
		}
		return index;
	}
	
	public static boolean isSensitiveHeaderName(@Nullable String name) {
		return name != null && isSensitiveHeader(name);
	}
}