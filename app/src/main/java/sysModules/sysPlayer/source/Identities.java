package sysModules.sysPlayer.source;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;

/**
 * The canonical identity of an item.
 *
 * <p>Two descriptions of the same thing have to end up with the same identity,
 * otherwise the same video ends up in a queue twice and a cached answer is never
 * found. The forms that have to collapse are the ones people actually paste in:
 * a watch link, a short link and a shorts link are one video, and a link that
 * differs only in its host case or its default port is the same link.
 */
public final class Identities {

  private Identities() {
  }

  /**
   * The video id of a YouTube link, whatever form the link takes.
   */
  @NonNull
  public static String youTubeVideoId(@Nullable String url) {
    if (url == null) return "";
    final String trimmed = url.trim();
    if (trimmed.isEmpty()) return "";
    if (trimmed.length() == 11 && isVideoId(trimmed)) return trimmed;

    String id = null;
    if (trimmed.contains("youtu.be/")) {
      id = trimmed.substring(trimmed.indexOf("youtu.be/") + 9);
    } else if (trimmed.contains("youtube.com/shorts/")) {
      id = trimmed.substring(trimmed.indexOf("shorts/") + 7);
    } else if (trimmed.contains("youtube.com/embed/")) {
      id = trimmed.substring(trimmed.indexOf("embed/") + 6);
    } else if (trimmed.contains("v=")) {
      id = trimmed.substring(trimmed.indexOf("v=") + 2);
    }
    if (id == null) return "";
    final int cut = id.indexOf('&');
    if (cut >= 0) id = id.substring(0, cut);
    if (id.length() < 11) return "";
    final String candidate = id.substring(0, 11);
    return isVideoId(candidate) ? candidate : "";
  }

  /**
   * The key that identifies one episode of one show.
   */
  @NonNull
  public static String tmdbKey(int tmdbId, @Nullable String mediaType, int season, int episode) {
    final String type = mediaType == null || mediaType.trim().isEmpty()
        ? "movie"
        : mediaType.trim().toLowerCase(Locale.ROOT);
    if ("movie".equals(type)) return tmdbId + "|movie";
    return tmdbId + "|" + type + "|" + season + "|" + episode;
  }

  /**
   * A link with its host in lower case and without a default port.
   */
  @NonNull
  public static String normalizedUrl(@Nullable String url) {
    if (url == null) return "";
    final String trimmed = url.trim();
    if (trimmed.isEmpty()) return "";
    final String scheme = MediaUris.schemeOf(trimmed);
    if (!"http".equals(scheme) && !"https".equals(scheme)) return trimmed;

    final String rest = trimmed.substring(scheme.length() + 1);
    final String withoutSlashes = rest.startsWith("//") ? rest.substring(2) : rest;
    final int slash = withoutSlashes.indexOf('/');
    String host = slash < 0 ? withoutSlashes : withoutSlashes.substring(0, slash);
    final String path = slash < 0 ? "" : withoutSlashes.substring(slash);
    host = host.toLowerCase(Locale.ROOT);
    if (host.endsWith(":80") && "http".equals(scheme)) {
      host = host.substring(0, host.length() - 3);
    } else if (host.endsWith(":443") && "https".equals(scheme)) {
      host = host.substring(0, host.length() - 4);
    }
    return scheme + "://" + host + path;
  }

  /**
   * A file path with its separators made the same way on every system.
   */
  @NonNull
  public static String canonicalPath(@Nullable String path) {
    if (path == null) return "";
    final String trimmed = path.trim();
    if (trimmed.isEmpty()) return "";
    return trimmed.replace('\\', '/');
  }

  /**
   * The identity of a content uri, which is already unique.
   */
  @NonNull
  public static String contentUri(@Nullable String uri) {
    if (uri == null) return "";
    final String trimmed = uri.trim();
    if (trimmed.isEmpty()) return "";
    return trimmed;
  }

  /**
   * The identity of a local file.
   *
   * <p>It is the path of the file, so the same file spelled differently is one
   * item: a bare path, a file address and a file address with a doubled
   * separator are all the same file. The address the file is played at is a
   * different thing and travels in the payload.
   *
   * <p>A content address has no path the module can see, so it is its own
   * identity. Two different content addresses may well be the same file, and the
   * module will not guess that: it cannot ask the provider who owns it.
   */
  @NonNull
  public static String localFileId(@Nullable String uri) {
    if (uri == null) return "";
    final String trimmed = uri.trim();
    if (trimmed.isEmpty()) return "";
    final String scheme = MediaUris.schemeOf(trimmed);
    if (MediaUris.SCHEME_CONTENT.equals(scheme)
        || MediaUris.SCHEME_ANDROID_RESOURCE.equals(scheme)) {
      return trimmed;
    }
    if (!MediaUris.SCHEME_FILE.equals(scheme)) {
      return canonicalPath(trimmed);
    }
    final String rest = trimmed.substring(MediaUris.SCHEME_FILE.length() + 3);
    final int slash = rest.indexOf('/');
    if (slash < 0) return canonicalPath(rest);
    return canonicalPath(rest.substring(slash));
  }

  private static boolean isVideoId(@NonNull String value) {
    for (int index = 0; index < value.length(); index++) {
      final char c = value.charAt(index);
      final boolean allowed = (c >= 'a' && c <= 'z')
          || (c >= 'A' && c <= 'Z')
          || (c >= '0' && c <= '9')
          || c == '_' || c == '-';
      if (!allowed) return false;
    }
    return true;
  }
}
