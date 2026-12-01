package coreUtils.library.process;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;
import java.util.Map;

/**
 * Sanitizes log output so secrets never reach logcat or crash reports. Provides
 * a small set of static helpers that scrub URLs, headers, and free-form
 * messages before they are written by {@link LoggerUtils}.
 *
 * <p><strong>What is redacted:</strong>
 * <ul>
 *   <li>Userinfo in a URL's authority, such as {@code user:password@host}.</li>
 *   <li>Opaque path segments that look like tokens or signed values.</li>
 *   <li>Query string values, while keeping the parameter names and separators
 *       intact so a log remains comparable to the raw URL.</li>
 *   <li>Header values whose names are sensitive — cookies, authorization,
 *       referer, origin, tokens, sessions — and non-exempt values longer than
 *       the allowed limit.</li>
 *   <li>Any URL found inside a free-form message.</li>
 * </ul>
 *
 * <p><strong>What is preserved:</strong>
 * Everything that is not a secret — hosts, paths, query keys, header names,
 * non-sensitive headers within the length limit, and the surrounding prose of
 * a message — so a log still tells a reader what happened, only without the
 * parts they should not see.
 *
 * <p>All methods are null-safe and never throw. The class is {@code final} and
 * exposes only static members, serving as a stateless utility facade over the
 * redaction helpers.
 *
 * @see LoggerUtils
 */
public final class LogSanitizer {

  /**
   * Placeholder written in place of any value the sanitizer redacts. The three
   * asterisks are deliberately short and unambiguous, so a log reader can tell
   * at a glance that a value was removed rather than truncated, misread, or
   * merely empty. Used by {@link #redactUrl(String)},
   * {@link #redactQuery(String)}, {@link #redactPathSignatures(String)}, and
   * {@link #redactHeaders(Map)}.
   */
  private static final String REDACTED = "***";

  /**
   * Maximum length of a header value that may be logged verbatim. Values longer
   * than this are replaced with the {@code REDACTED} marker rather than
   * truncated, so no part of a long payload or token leaks through. Headers
   * listed by {@link #isExemptFromLengthLimit(String)} bypass this limit and are
   * logged in full.
   *
   * <p>256 is chosen to comfortably fit ordinary diagnostics — content types,
   * cache control, short version strings — while cutting off the sizes typical
   * of authorization blobs, cookies, and encoded request bodies.
   */
  private static final int MAX_HEADER_VALUE_LENGTH = 256;

  /**
   * Lowercase substrings used by {@link #isSensitiveHeader(String)} to flag
   * header names whose values must be masked before logging. Matching is
   * case-insensitive substring based, so entries such as {@code "auth"} catch
   * {@code Authorization}, {@code X-Auth-Token}, and
   * {@code X-Amz-Security-Token} alike.
   *
   * <p>Kept deliberately short and broad: each entry is a fragment that
   * appears in the headers a service typically uses to carry credentials,
   * signatures, or expiry information. Adding a hint only widens redaction,
   * which is the safe direction to err in for log output.
   */
  private static final String[] SENSITIVE_HINTS = {
      "token", "auth", "sig", "signature", "key", "secret", "session",
      "policy", "expire", "expires", "pass", "pwd", "credential", "hdnea",
  };

  private LogSanitizer() {}

  /**
   * Redacts credentials, opaque path tokens, and query values from a URL before
   * it is logged, so keys, tokens, and signed values never reach logcat or
   * crash reports. Applied in three passes:
   *
   * <p><strong>1. Userinfo:</strong>
   * When the URL has a {@code scheme://authority} prefix and the authority
   * contains a {@code @}, everything between the scheme and the {@code @} is
   * replaced with the {@code REDACTED} marker — covering the common
   * {@code user:password@host} form. The search for {@code @} stops before the
   * first {@code [} inside the authority, so an IPv6 host such as
   * {@code [::1]} is not mistaken for userinfo.
   *
   * <p><strong>2. Path signatures:</strong>
   * Delegated to {@link #redactPathSignatures(String)}, which replaces
   * long opaque path segments with the same marker.
   *
   * <p><strong>3. Query values:</strong>
   * Delegated to {@link #redactQuery(String)}, which preserves parameter names
   * and separators while masking values. The query ends at the first {@code #},
   * so any fragment is copied through untouched.
   *
   * <p>Returns the input unchanged when it is {@code null} or empty. Never
   * throws.
   *
   * @param url The URL to redact, or {@code null}.
   * @return The redacted URL, or the original when {@code null}/empty.
   */
  @Nullable
  public static String redactUrl(@Nullable String url) {
    if (url == null || url.isEmpty()) return url;
    String result = url;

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

      if (at > authorityStart) {
        result = result.substring(0, authorityStart) +
            REDACTED + result.substring(at);
      }
    }

    result = redactPathSignatures(result);

    final int queryStart = result.indexOf('?');
    if (queryStart < 0) return result;

    final int fragmentStart = result.indexOf('#', queryStart);
    final int queryEnd = fragmentStart < 0 ? result.length() : fragmentStart;
    final String query = result.substring(queryStart + 1, queryEnd);

    return result.substring(0, queryStart)
        + "?"
        + redactQuery(query)
        + result.substring(queryEnd);
  }

  /**
   * Finds the end of the authority component in a URL, starting from
   * {@code authorityStart}. The authority ends at the first {@code /},
   * {@code ?}, or {@code #}, or at the end of the string when none appears —
   * so a URL with no path, query, or fragment returns its full length.
   *
   * <p>Used by the path-redaction pass to isolate the authority so path
   * scanning can begin at the right offset.
   *
   * @param url            The URL being scanned.
   * @param authorityStart The index just past {@code "://"}.
   * @return The index where the authority ends.
   */
  private static int findAuthorityEnd(@NonNull String url, int authorityStart) {
    for (int i = authorityStart; i < url.length(); i++) {
      final char c = url.charAt(i);
      if (c == '/' || c == '?' || c == '#') {
        return i;
      }
    }
    return url.length();
  }

  /**
   * Redacts the values of a URL query string while preserving its shape. Each
   * {@code key=value} pair becomes {@code key=REDACTED}, so log readers can see
   * which parameters were sent without seeing their values. Bare keys with no
   * {@code =} are passed through unchanged, since there is nothing to hide.
   *
   * <p><strong>Structural fidelity:</strong>
   * Ampersand separators and empty segments are preserved so the redacted
   * string round-trips the same structure as the input, including trailing
   * separators. This keeps the log comparable to the raw URL for debugging
   * where the difference actually lies.
   *
   * @param query The raw query string, without the leading {@code ?}.
   * @return The query string with values replaced by {@code REDACTED}.
   */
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

  /**
   * Renders a header map as a single log-safe line, redacting sensitive names
   * and over-long values so credentials and payloads never reach logcat.
   *
   * <p><strong>Per-entry rules:</strong>
   * <ul>
   *   <li>A header matched by {@link #isSensitiveHeader(String)} is logged as
   *       the {@code REDACTED} marker regardless of value length.</li>
   *   <li>A {@code null} value is also logged as {@code REDACTED}, since a
   *       missing value tells the reader nothing useful.</li>
   *   <li>A header matched by {@link #isExemptFromLengthLimit(String)} is
   *       logged in full — diagnostics such as {@code User-Agent} are meant to
   *       be long.</li>
   *   <li>Any other value within {@code MAX_HEADER_VALUE_LENGTH} is logged
   *       verbatim; longer values are replaced with {@code REDACTED} rather
   *       than truncated, so a partial secret cannot leak through.</li>
   * </ul>
   *
   * <p>Entries are joined with {@code ", "} in iteration order. Returns
   * {@code "(none)"} when the map is {@code null} or empty, so callers always
   * get a printable string. Never throws.
   *
   * @param headers The headers to render, or {@code null}.
   * @return A single loggable string, or {@code "(none)"} when nothing to log.
   */
  @NonNull
  public static String redactHeaders(@Nullable Map<String, String> headers) {
    if (headers == null || headers.isEmpty()) return "(none)";
    final StringBuilder out = new StringBuilder();
    for (final Map.Entry<String, String> entry : headers.entrySet()) {
      if (out.length() > 0) out.append(", ");
      final String name = entry.getKey();
      out.append(name).append(": ");
      if (isSensitiveHeader(name)) {
        out.append(REDACTED);
      } else {
        final String value = entry.getValue();
        if (value == null) {
          out.append(REDACTED);
        } else if (isExemptFromLengthLimit(name) ||
            value.length() <= MAX_HEADER_VALUE_LENGTH) {
          out.append(value);
        } else {
          out.append(REDACTED);
        }
      }
    }
    return out.toString();
  }

  /**
   * Reports whether a header name is exempt from the header-value length
   * truncation applied during logging. Diagnostic headers such as
   * {@code User-Agent}, content negotiation hints, and forwarding chain headers
   * are commonly long and are useful in full, so truncating them would remove
   * the very information a log reader needs.
   *
   * <p>The comparison is case-insensitive, using {@link Locale#ROOT} so the
   * result does not depend on the device locale.
   *
   * @param name The header name to test.
   * @return {@code true} if the header should be logged in full.
   */
  private static boolean isExemptFromLengthLimit(@NonNull String name) {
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

  /**
   * Reports whether a header name is sensitive and its value must be masked
   * before logging. Two layers of matching are applied: a set of known
   * substrings in {@code SENSITIVE_HINTS}, then additional patterns for headers
   * that carry credentials or session context — {@code cookie},
   * {@code referer}, {@code origin}, {@code authorization},
   * {@code authenticate}, {@code token}, and {@code session}.
   *
   * <p>Matching is substring-based and case-insensitive, using
   * {@link Locale#ROOT} for locale independence, so headers like
   * {@code X-Auth-Token} and {@code X-Session-Id} are caught along with the
   * standard names.
   *
   * @param name The header name to test.
   * @return {@code true} if the header value should be redacted.
   */
  private static boolean isSensitiveHeader(@NonNull String name) {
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

  /**
   * Replaces opaque-token segments in a URL's path with a redaction marker, so
   * signed URLs and token-in-path APIs do not leak their secrets into logs.
   *
   * <p><strong>Path extraction:</strong>
   * When the URL has a {@code scheme://authority} prefix, the path starts at the
   * first {@code /} after the authority. A URL whose authority is not followed
   * by a slash is returned unchanged, since there is no path to scrub. A URL
   * without a scheme is treated as path-only and scanned from the beginning.
   *
   * <p><strong>Boundaries:</strong>
   * The path ends at the first {@code ?} or {@code #}, so query strings and
   * fragments are left for their own redaction passes and are not scanned here.
   *
   * <p><strong>Segment replacement:</strong>
   * Each slash-separated segment is tested by
   * {@link #looksOpaqueToken(String)}; matches are replaced with the
   * {@code REDACTED} marker. If nothing matched, the original URL is returned
   * unchanged — avoiding an unnecessary rebuild and preserving the exact input
   * bytes on the common case where nothing needs hiding.
   *
   * @param url The URL to scan for opaque path segments.
   * @return The URL with opaque segments replaced, or the input unchanged when
   * nothing matched or no path is present.
   */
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

  /**
   * Reports whether a URL path segment looks like an opaque token — a long,
   * dot-free string of letters and digits with token-safe punctuation, carrying
   * both character classes. Used by the URL redaction pass to decide whether a
   * segment is likely a secret (an API key, session token, signed value) and
   * should be replaced rather than logged.
   *
   * <p>Requires at least 24 characters, which keeps short human-readable
   * segments like {@code "search"} out of scope. Rejects anything containing a
   * dot past the first character, so filenames and versioned paths pass through
   * untouched. Accepts only letters, digits, {@code - _ ~ + =}, so punctuation
   * that rarely appears in tokens does not match. Requires at least one letter
   * and one digit so all-alpha words and all-numeric IDs are both excluded.
   *
   * @param segment The URL path segment to test.
   * @return {@code true} if the segment looks like an opaque token.
   */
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

  /**
   * Redacts sensitive material from an arbitrary message before it is logged,
   * so API keys, session tokens, and signed values never reach logcat or crash
   * reports. Walks the message, finds each URL via
   * {@link #indexOfUrlStart(String, int)} and {@link #endOfUrl(String, int)},
   * trims trailing punctuation from the matched range so sentence-ending
   * periods and commas stay in the output, and replaces each URL's sensitive
   * parts via {@code redactUrl}. Non-URL text is copied through untouched.
   *
   * <p>Returns the input unchanged when it is {@code null} or empty. When no
   * further URL is found, the remainder of the message is appended as-is. Never
   * throws.
   *
   * @param message The message to redact, or {@code null}.
   * @return The redacted message, or the original when {@code null}/empty.
   */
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
    return out.toString();
  }

  /**
   * Reports whether a character is trailing punctuation that commonly clings to
   * the end of a URL in prose — a period, comma, semicolon, exclamation mark, or
   * question mark. Used by the URL redaction pass to trim such characters off
   * before logging, so a sentence-ending period is not swallowed into the URL.
   *
   * @param c The character to test.
   * @return {@code true} for {@code . , ; ! ?}; {@code false} otherwise.
   */
  private static boolean isTrailingPunctuation(char c) {
    return c == '.' || c == ',' || c == ';' || c == '!' || c == '?';
  }

  /**
   * Finds the index of the next URL start in the text, scanning from
   * {@code from}. Looks for a case-insensitive {@code "http"} prefix, so both
   * {@code http://} and {@code https://} match, and returns {@code -1} when no
   * further occurrence is found.
   *
   * <p>The loop stops at {@code text.length() - 4} so the
   * {@link String#regionMatches} call can never read past the end of the string.
   *
   * @param text The text to search.
   * @param from The index to start scanning from.
   * @return The index of the next URL start, or {@code -1} if none remains.
   */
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

  /**
   * Scans forward from {@code start} to find the end of a URL within the text,
   * stopping at the first character that typically terminates a URL in prose:
   * whitespace, a quote, an apostrophe, a closing parenthesis, or a closing
   * angle bracket. Returns the index of that terminator, or {@code text.length()}
   * when none is found.
   *
   * <p>Used by the URL-redaction pass to slice out the address without pulling
   * in surrounding punctuation or trailing words.
   *
   * @param text  The text being scanned.
   * @param start The index where the URL begins.
   * @return The index just past the end of the URL.
   */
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

  /**
   * Null-safe form of {@link #isSensitiveHeader(String)}: reports whether the
   * given header name should be masked before logging. Returns {@code false}
   * for a {@code null} name, so callers can pass any header name without a
   * separate null check.
   *
   * @param name The header name to test, or {@code null}.
   * @return {@code true} if the header name is sensitive; {@code false}
   * otherwise.
   */
  public static boolean isSensitiveHeaderName(@Nullable String name) {
    return name != null && isSensitiveHeader(name);
  }
}
