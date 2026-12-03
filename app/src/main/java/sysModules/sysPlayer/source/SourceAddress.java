package sysModules.sysPlayer.source;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;

/**
 * Where an item lives, in the form a person can read.
 *
 * <p>The address of a thing is its place, not its name: the name is the title, and
 * the place is what tells one copy of a file from another. A file on a disk is shown
 * by its path, a link is on a host, and a YouTube video is a video id.
 *
 * <p>A content URI has no path that can be shown - the number in it is a row in
 * somebody else's database - so an item that only has one may have no address
 * here. The one exception is a document URI from the system file picker, which
 * carries the path it was opened from inside its document id; that path is
 * decoded and shown because it is the only name for the file a person recognises.
 */
public final class SourceAddress {

  private static final String FILE_SCHEME = "file://";
  private static final String CONTENT_SCHEME = "content://";
  private static final String DOCUMENT_SEGMENT = "/document/";
  private static final String PRIMARY_VOLUME = "primary";
  private static final String PRIMARY_STORAGE = "/storage/emulated/0/";
  private static final String REMOVABLE_STORAGE = "/storage/";
  private static final java.util.regex.Pattern REMOVABLE_VOLUME =
      java.util.regex.Pattern.compile("[0-9A-Fa-f-]{4,}");

  private SourceAddress() {}

  /**
   * The place an item lives, for the kind of item it is.
   *
   * @param type the kind of item, or null when it is not known.
   * @param payload what the item carries.
   * @return the place, or an empty string when there is none to show.
   */
  @NonNull
  public static String of(@Nullable MediaSourceType type, @NonNull Payload payload) {
    if (type == null) return "";
    switch (type) {
      case LOCAL_FILE:
        return localAddress(payload);
      case DOWNLOADED:
        return downloadedAddress(payload);
      case DIRECT_URL:
        return hostOf(payload.get(Payload.KEY_URL));
      case NEW_PIPE:
        return payload.get(Payload.KEY_VIDEO_ID).trim();
      default:
        return "";
    }
  }

  /**
   * The path of a local file, whether it came in as a file URI or as a document URI
   * from the system file picker.
   */
  @NonNull
  private static String localAddress(@NonNull Payload payload) {
    final String uri = payload.get(Payload.KEY_URI);
    final String path = filePathOf(uri);
    return path.isEmpty() ? contentPathOf(uri) : path;
  }

  /**
   * The path of a downloaded file.
   */
  @NonNull
  private static String downloadedAddress(@NonNull Payload payload) {
    final String path = payload.get(Payload.KEY_FILE_PATH).trim();
    if (!path.isEmpty()) return path;
    final String uri = payload.get(Payload.KEY_CONTENT_URI);
    final String fromUri = filePathOf(uri);
    return fromUri.isEmpty() ? contentPathOf(uri) : fromUri;
  }

  /**
   * The path inside a document URI, when the URI carries one.
   *
   * <p>A document URI keeps the path it was opened from in its document id, encoded
   * as {@code primary:Movies/film.mp4}. The volume is either {@code primary}, which
   * is the device's own storage, or the id a removable card is mounted under.
   */
  @NonNull
  private static String contentPathOf(@Nullable String uri) {
    if (uri == null) return "";
    final String trimmed = uri.trim();
    if (!trimmed.startsWith(CONTENT_SCHEME)) return "";
    final int start = trimmed.indexOf(DOCUMENT_SEGMENT);
    if (start < 0) return "";
    String id = trimmed.substring(start + DOCUMENT_SEGMENT.length());
    for (int index = 0; index < id.length(); index++) {
      final char c = id.charAt(index);
      if (c == '?' || c == '#') {
        id = id.substring(0, index);
        break;
      }
    }
    final String decoded = decode(id);
    final int colon = decoded.indexOf(':');
    if (colon <= 0 || colon >= decoded.length() - 1) return "";
    final String volume = decoded.substring(0, colon);
    final String path = decoded.substring(colon + 1);
    if (PRIMARY_VOLUME.equalsIgnoreCase(volume)) return PRIMARY_STORAGE + path;
    if (REMOVABLE_VOLUME.matcher(volume).matches()) {
      return REMOVABLE_STORAGE + volume + "/" + path;
    }
    return "";
  }

  /**
   * Percent-decodes a document id. A malformed sequence is taken as it is.
   */
  @NonNull
  private static String decode(@NonNull String value) {
    try {
      return java.net.URLDecoder.decode(value, java.nio.charset.StandardCharsets.UTF_8);
    } catch (IllegalArgumentException malformed) {
      return value;
    }
  }

  /**
   * The path of a file URI, and nothing at all for any other scheme.
   *
   * <p>A content URI has a path, but it is a path inside somebody else's database
   * and not a place on this device, so showing it would be showing a row number.
   */
  @NonNull
  private static String filePathOf(@Nullable String uri) {
    if (uri == null) return "";
    final String trimmed = uri.trim();
    if (!MediaUris.SCHEME_FILE.equals(MediaUris.schemeOf(trimmed))) return "";
    if (!trimmed.regionMatches(true, 0, FILE_SCHEME, 0, FILE_SCHEME.length())) return "";
    return trimmed.substring(FILE_SCHEME.length());
  }

  /**
   * The folder a path is in, without the name of the file in it.
   */
  @NonNull
  static String folderOf(@Nullable String path) {
    if (path == null) return "";
    final String trimmed = path.trim();
    if (trimmed.isEmpty()) return "";
    final int slash = trimmed.lastIndexOf('/');
    if (slash <= 0) return "";
    return trimmed.substring(0, slash);
  }

  /**
   * The host a link is on, with the folder it is in.
   *
   * <p>The scheme is dropped because everybody knows what an https link is, and the
   * last part of the path is dropped because for a stream it is the name of the
   * playlist and says nothing about where it is.
   */
  @NonNull
  static String hostOf(@Nullable String url) {
    if (url == null) return "";
    final String trimmed = url.trim();
    if (trimmed.isEmpty()) return "";
    final String withoutScheme = stripScheme(trimmed);
    final int slash = withoutScheme.indexOf('/');
    if (slash < 0) return withoutScheme;
    final String host = withoutScheme.substring(0, slash);
    if (host.isEmpty()) return "";
    final String folder = folderOf(withoutScheme.substring(slash));
    return folder.isEmpty() ? host : host + folder;
  }

  @NonNull
  private static String stripScheme(@NonNull String url) {
    final String lower = url.toLowerCase(Locale.ROOT);
    if (lower.startsWith("https://")) return url.substring("https://".length());
    if (lower.startsWith("http://")) return url.substring("http://".length());
    return url;
  }
}
