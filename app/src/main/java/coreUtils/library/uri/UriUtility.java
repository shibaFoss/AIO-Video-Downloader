package coreUtils.library.uri;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;
import android.provider.OpenableColumns;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;

import coreUtils.library.process.LoggerUtils;

public final class UriUtility {

  private static final LoggerUtils logger = LoggerUtils.from(UriUtility.class);

  private UriUtility() {}

  public static boolean isContentUri(@Nullable Uri uri) {
    return uri != null && "content".equals(uri.getScheme());
  }

  public static boolean isFileUri(@Nullable Uri uri) {
    return uri != null && "file".equals(uri.getScheme());
  }

  public static boolean isHttpUri(@Nullable Uri uri) {
    if (uri == null) return false;
    String scheme = uri.getScheme();
    return "http".equals(scheme) || "https".equals(scheme);
  }

  @Nullable
  public static String getFileName(@NonNull Context context,
                                   @NonNull Uri uri) {
    logger.debug("getFileName", "Getting filename for URI: " + uri);
    if (isContentUri(uri)) {
      try (android.database.Cursor cursor = context.getContentResolver()
        .query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
        if (cursor != null && cursor.moveToFirst()) {
          int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
          if (idx != -1) return cursor.getString(idx);
        }
      } catch (RuntimeException error) {
        logger.error("Error querying cursor for filename", error);
      }
      return null;
    }
    
    if (isFileUri(uri)) {
      String path = uri.getPath();
      return path == null ? null : new File(path).getName();
    }
    return null;
  }

  @Nullable
  public static InputStream openInputStream(@NonNull Context context,
                                            @NonNull Uri uri) {
    logger.debug("openInputStream", "Opening input stream for URI: " + uri);
    ContentResolver resolver = context.getContentResolver();
    try {
      return resolver.openInputStream(uri);
    } catch (Exception e) {
      logger.error("Failed to open input stream", e);
      return null;
    }
  }

  @Nullable
  public static OutputStream openOutputStream(@NonNull Context context,
                                              @NonNull Uri uri) {
    logger.debug("openOutputStream", "Opening output stream for URI: " + uri);
    ContentResolver resolver = context.getContentResolver();
    try {
      return resolver.openOutputStream(uri);
    } catch (Exception e) {
      logger.error("Failed to open output stream", e);
      return null;
    }
  }

  @Nullable
  public static Uri toFileUri(@NonNull File file) {
    return Uri.fromFile(file);
  }

  @Nullable
  public static File toFile(@Nullable Uri uri) {
    if (!isFileUri(uri)) return null;
    String path = uri.getPath();
    return path == null ? null : new File(path);
  }

  @NonNull
  public static Uri appendQueryParameter(@NonNull Uri uri,
                                         @NonNull String key,
                                         @NonNull String value) {
    logger.debug("appendQueryParameter", "Appending query parameter: " + key);
    return uri.buildUpon().appendQueryParameter(key, value).build();
  }

  @Nullable
  public static String getQueryParameter(@NonNull Uri uri,
                                         @NonNull String key) {
    try {
      return uri.getQueryParameter(key);
    } catch (UnsupportedOperationException e) {
      logger.error("Failed to get query parameter: " + key, e);
      return null;
    }
  }
}
