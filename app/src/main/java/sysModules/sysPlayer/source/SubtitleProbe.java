package sysModules.sysPlayer.source;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;

import sysModules.sysPlayer.source.MediaSubtitle.MimeTypes;

/**
 * Works out what a subtitle file actually is before it is handed to the player.
 *
 * <p>This is the boundary where a mime type is decided. Nothing downstream guesses: a
 * subtitle that reaches the player without a mime type is not offered at all, because a
 * wrong label is worse than no track.
 */
public final class SubtitleProbe {

  @NonNull
  public static final String LOCAL_ONLY =
      "only local subtitle files are supported";

  private SubtitleProbe() {
  }

  @NonNull
  public static String mimeTypeOf(@Nullable String declaredType,
                                  @Nullable String name) {
    final String declared = declaredType == null
        ? "" : declaredType.trim().toLowerCase(Locale.ROOT);
    if (!declared.isEmpty()) {
      if (declared.contains("vtt") ||
          declared.contains("webvtt")) return MimeTypes.TEXT_VTT;
      if (declared.contains("subrip") ||
          declared.contains("srt")) return MimeTypes.APPLICATION_SUBRIP;
      if (declared.contains("ttml") ||
          declared.contains("dfxp")) return MimeTypes.APPLICATION_TTML;
      if (declared.contains("ssa") ||
          declared.contains("ass")) return MimeTypes.TEXT_SSA;
    }
    return MediaSubtitle.mimeTypeFromExtension(name);
  }

  public static final class Resolved {
    @NonNull public final String mimeType;
    @NonNull public final String displayName;

    Resolved(@NonNull String mimeType, @NonNull String displayName) {
      this.mimeType = mimeType;
      this.displayName = displayName;
    }

    @NonNull
    public String labelFor(@NonNull String uri) {
      if (!displayName.trim().isEmpty()) return displayName.trim();
      final String tail = MediaUris.fileNameOf(uri);
      return tail.isEmpty() ? "" : tail;
    }
  }

  /**
   * Resolves the mime type and display name of a local subtitle.
   */
  @NonNull
  public static Resolved resolve(@NonNull Context context,
                                 @NonNull String uri) throws IOException {
    final String trimmed = MediaUris.normalizeLocal(uri);
    if (trimmed.isEmpty()) {
      throw new IllegalArgumentException("Subtitle URI is empty");
    }
    requireLocal(trimmed);

    if (MediaUris.SCHEME_CONTENT.equals(MediaUris.schemeOf(trimmed))) {
      return resolveContent(context, trimmed);
    }
    return resolveFile(trimmed);
  }

  /**
   * Opens the subtitle and reads a byte from it, which is the only way to know that the
   * picker handed back something real.
   */
  public static void confirmReadable(@NonNull Context context,
                                     @NonNull String uri)
      throws IOException {
    final String trimmed = MediaUris.normalizeLocal(uri);
    requireLocal(trimmed);

    InputStream stream = null;
    try {
      if (MediaUris.SCHEME_FILE.equals(MediaUris.schemeOf(trimmed))) {
        final Uri parsed = Uri.parse(trimmed);
        final String path = parsed.getPath();
        if (path == null || path.isEmpty()) {
          throw new IOException("Subtitle path is missing");
        }
        stream = new FileInputStream(path);
      } else {
        final ContentResolver contentResolver = context.getContentResolver();
        stream = contentResolver.openInputStream(Uri.parse(trimmed));
        if (stream == null) {
          throw new IOException("Subtitle could not be opened");
        }
      }
      if (stream.read() < 0) {
        throw new IOException("Subtitle file is empty");
      }
    } catch (RuntimeException failure) {
      throw new IOException("Subtitle could not be read", failure);
    } finally {
      if (stream != null) {
        try {
          stream.close();
        } catch (IOException ignored) {
        }
      }
    }
  }

  private static void requireLocal(@NonNull String uri) {
    final String scheme = MediaUris.schemeOf(uri);
    if (MediaUris.isHttp(uri)) {
      throw new IllegalArgumentException(LOCAL_ONLY);
    }
    if (!MediaUris.isLocal(uri)) {
      throw new IllegalArgumentException(
          "Subtitle URI is not a local location (" +
              (scheme.isEmpty() ? "no scheme" : scheme) + ")");
    }
  }

  @NonNull
  private static Resolved resolveContent(@NonNull Context context,
                                         @NonNull String uri)
      throws IOException {
    final Uri parsed = Uri.parse(uri);
    final String name = displayName(context, parsed);
    String resolved = mimeTypeOf(context.getContentResolver().getType(parsed), null);
    if (resolved.isEmpty()) resolved = mimeTypeOf(null, name);
    if (resolved.isEmpty()) resolved = systemMimeType(name);
    if (resolved.isEmpty()) {
      throw new IOException("Subtitle format could not be determined " +
          "for the selected document");
    }
    return new Resolved(resolved, name);
  }

  @NonNull
  private static Resolved resolveFile(@NonNull String uri) throws IOException {
    final String name = MediaUris.fileNameOf(uri);
    String resolved = mimeTypeOf(null, name);
    if (resolved.isEmpty()) resolved = mimeTypeOf(null, uri);
    if (resolved.isEmpty()) resolved = systemMimeType(name);
    if (resolved.isEmpty()) {
      throw new IOException("Subtitle format could not be determined for " + name);
    }
    return new Resolved(resolved, name);
  }

  @NonNull
  private static String systemMimeType(@Nullable String name) {
    if (name == null) return "";
    final int dot = name.lastIndexOf('.');
    if (dot < 0 || dot + 1 >= name.length()) return "";
    final String extension = name.substring(dot + 1).toLowerCase(Locale.ROOT);
    if (extension.isEmpty()) return "";
    final MimeTypeMap singleton = MimeTypeMap.getSingleton();
    final String mapped = singleton.getMimeTypeFromExtension(extension);
    return mapped == null ? "" : mimeTypeOf(mapped, null);
  }

  @NonNull
  private static String displayName(@NonNull Context context, @NonNull Uri uri) {
    try (Cursor cursor = context.getContentResolver()
        .query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
      if (cursor != null && cursor.moveToFirst()) {
        final int column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
        if (column >= 0 && !cursor.isNull(column)) return cursor.getString(column);
      }
    } catch (RuntimeException ignored) {
    }
    return "";
  }
}
