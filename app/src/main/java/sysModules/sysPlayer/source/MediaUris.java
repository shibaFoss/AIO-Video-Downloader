package sysModules.sysPlayer.source;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;

public final class MediaUris {

  public static final String SCHEME_FILE = "file";
  public static final String SCHEME_CONTENT = "content";
  public static final String SCHEME_ANDROID_RESOURCE = "android.resource";
  public static final String SCHEME_HTTP = "http";
  public static final String SCHEME_HTTPS = "https";

  private MediaUris() {}

  @NonNull
  public static String schemeOf(@Nullable String uri) {
    if (uri == null) return "";
    final String trimmed = uri.trim();
    final int colon = trimmed.indexOf(':');
    if (colon <= 1) return "";
    return trimmed.substring(0, colon).toLowerCase(Locale.ROOT);
  }

  public static boolean isLocal(@Nullable String uri) {
    final String scheme = schemeOf(uri);
    return SCHEME_FILE.equals(scheme)
        || SCHEME_CONTENT.equals(scheme)
        || SCHEME_ANDROID_RESOURCE.equals(scheme);
  }

  public static boolean isHttp(@Nullable String uri) {
    final String scheme = schemeOf(uri);
    return SCHEME_HTTP.equals(scheme) || SCHEME_HTTPS.equals(scheme);
  }

  @NonNull
  public static String normalizeLocal(@Nullable String rawUri) {
    if (rawUri == null) return "";
    final String trimmed = rawUri.trim();
    if (trimmed.isEmpty()) return "";
    if (!trimmed.startsWith("/")) return trimmed;
    if (trimmed.startsWith("//")) return trimmed;
    return "file://" + trimmed;
  }

  @NonNull
  public static String normalizeArtwork(@Nullable String artwork) {
    if (artwork == null) return "";
    final String trimmed = artwork.trim();
    if (trimmed.isEmpty()) return "";
    if (trimmed.startsWith("//")) return "https:" + trimmed;
    if (!trimmed.startsWith("/")) return trimmed;
    return "file://" + trimmed;
  }

  @Nullable
  public static String unsupportedReason(@Nullable String uri) {
    if (uri == null || uri.trim().isEmpty()) return "no url";
    if (isLocal(uri)) return null;
    if (isHttp(uri)) return null;
    return "not a supported uri: " + schemeOf(uri);
  }

  @NonNull
  public static String fileNameOf(@Nullable String uri) {
    if (uri == null) return "";
    final String trimmed = uri.trim();
    final int slash = trimmed.lastIndexOf('/');
    if (slash < 0 || slash + 1 >= trimmed.length()) return "";
    final String tail = trimmed.substring(slash + 1);
    final int query = tail.indexOf('?');
    return query > 0 ? tail.substring(0, query) : tail;
  }
}
