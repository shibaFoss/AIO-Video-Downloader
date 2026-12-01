package coreUtils.library.storage;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Utility for reading device-wide media information from {@link MediaStore}:
 * per-category size/count statistics for the storage overview, trashed-item
 * totals, and recent file entries for list surfaces.
 *
 * <p>All query methods perform synchronous disk/Cursor work and must be invoked
 * on a background thread. Read access relies on {@code MANAGE_EXTERNAL_STORAGE}
 * (All Files Access); when the permission is missing, collection queries throw
 * {@link SecurityException}, which every method converts into empty results so
 * callers can degrade gracefully instead of crashing.
 *
 * <p>Category mapping: videos from {@link MediaStore.Video}, audios from
 * {@link MediaStore.Audio}, photos from {@link MediaStore.Images}, downloads
 * from {@link MediaStore.Downloads} (API 29+), documents/APKs/archives via
 * mime-filtered {@link MediaStore.Files} queries, and trash via the API 30+
 * trashed-match query argument.
 *
 * @see ContentResolver
 * @see FileStorageUtility#getTotalStorageSpace()
 */
public final class MediaStoreUtils {

  public static final int KIND_VIDEO = 0;
  public static final int KIND_AUDIO = 1;
  public static final int KIND_IMAGE = 2;
  public static final int KIND_DOWNLOAD = 3;
  public static final int KIND_DOCUMENT = 4;
  public static final int KIND_APK = 5;
  public static final int KIND_ARCHIVE = 6;

  private static final String[] SIZE_PROJECTION = {"COUNT(*) AS count", "SUM(size)"};

  private static final String[] DOCUMENT_MIME_TYPES = {
      "application/pdf", "text/plain", "text/html", "application/msword",
      "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
      "application/vnd.ms-excel",
      "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
      "application/vnd.ms-powerpoint",
      "application/vnd.openxmlformats-officedocument.presentationml.presentation"
  };

  private static final String[] ARCHIVE_MIME_TYPES = {
      "application/zip", "application/x-zip-compressed", "application/gzip",
      "application/x-gzip", "application/x-rar-compressed", "application/vnd.rar",
      "application/x-7z-compressed", "application/x-tar"
  };

  private static final String APK_MIME_TYPE = "application/vnd.android.package-archive";

  private static final String[] ENTRY_PROJECTION = {
      MediaStore.MediaColumns._ID,
      MediaStore.MediaColumns.DISPLAY_NAME,
      MediaStore.MediaColumns.SIZE,
      MediaStore.MediaColumns.DATE_ADDED,
      MediaStore.MediaColumns.MIME_TYPE,
      MediaStore.MediaColumns.DATA,
      MediaStore.MediaColumns.DURATION,
      MediaStore.MediaColumns.WIDTH,
      MediaStore.MediaColumns.HEIGHT
  };

  private static final int IDX_ID = 0;
  private static final int IDX_NAME = 1;
  private static final int IDX_SIZE = 2;
  private static final int IDX_DATE = 3;
  private static final int IDX_MIME = 4;
  private static final int IDX_PATH = 5;
  private static final int IDX_DURATION = 6;
  private static final int IDX_WIDTH = 7;
  private static final int IDX_HEIGHT = 8;

  private MediaStoreUtils() {
  }

  /**
   * Loads total/free device storage plus byte sizes for the four primary media
   * categories shown in the segmented storage bar.
   *
   * @param context Any context; only its {@link ContentResolver} is used.
   * @return Map keyed by {@link #KIND_VIDEO}/{@link #KIND_AUDIO}/
   * {@link #KIND_DOWNLOAD}/{@link #KIND_IMAGE} to their stats; missing keys
   * mean the collection could not be read (permission denied).
   * Total and free bytes come from {@link FileStorageUtility} StatFs helpers
   * under the keys {@code -1} (total) and {@code -2} (free).
   */
  @NonNull
  public static Map<Integer, CategoryStat> loadStorageOverview(@NonNull Context context) {
    Map<Integer, CategoryStat> result = new HashMap<>();
    result.put(-1, new CategoryStat(1,
        Math.max(0L, FileStorageUtility.getTotalStorageSpace())));
    result.put(-2, new CategoryStat(1,
        Math.max(0L, FileStorageUtility.getFreeStorageSpace())));
    result.put(KIND_VIDEO, queryCategoryStat(context, MediaStore.Video.Media.EXTERNAL_CONTENT_URI));
    result.put(KIND_AUDIO, queryCategoryStat(context, MediaStore.Audio.Media.EXTERNAL_CONTENT_URI));
    result.put(KIND_DOWNLOAD, queryCategoryStat(context, MediaStore.Downloads.EXTERNAL_CONTENT_URI));
    result.put(KIND_IMAGE, queryCategoryStat(context, MediaStore.Images.Media.EXTERNAL_CONTENT_URI));
    result.put(KIND_DOCUMENT, queryMimeFilteredStat(context, DOCUMENT_MIME_TYPES));
    result.put(KIND_APK, queryMimeFilteredStat(context, new String[]{APK_MIME_TYPE}));
    result.put(KIND_ARCHIVE, queryMimeFilteredStat(context, ARCHIVE_MIME_TYPES));
    return result;
  }

  /**
   * Aggregates count/size over the {@link MediaStore.Files} collection filtered
   * by a set of MIME types; used for document/APK/archive category cards that
   * have no dedicated MediaStore collection. Requires All Files Access on
   * API 30+; unreadable collections yield an all-zero stat.
   */
  @NonNull
  private static CategoryStat queryMimeFilteredStat(@NonNull Context context,
                                                    @NonNull String[] mimeTypes) {
    StringBuilder selection = new StringBuilder("mime_type IN (");
    String[] args = new String[mimeTypes.length];
    for (int i = 0; i < mimeTypes.length; i++) {
      if (i > 0) selection.append(",");
      selection.append("?");
      args[i] = mimeTypes[i];
    }
    selection.append(")");
    try {
      android.database.Cursor cursor = context.getContentResolver().query(
          MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL),
          SIZE_PROJECTION, selection.toString(), args, null);
      if (cursor != null) {
        try {
          if (cursor.moveToFirst()) {
            long count = cursor.getLong(0);
            long size = cursor.isNull(1) ? 0 : cursor.getLong(1);
            return new CategoryStat(count, size);
          }
        } finally {
          cursor.close();
        }
      }
    } catch (Exception ignored) {
      // Files collection requires broader access than media collections.
    }
    return new CategoryStat(0, 0);
  }

  /**
   * Queries count/size aggregates for one MediaStore collection using a single
   * aggregate projection ({@code COUNT(*)} + {@code SUM(size)}), which avoids
   * transferring full rows to the app just to compute totals.
   *
   * @return the stat, or an all-zero stat when the collection is unreadable.
   */
  @NonNull
  private static CategoryStat queryCategoryStat(@NonNull Context context,
                                                @NonNull Uri collection) {
    try {
      android.database.Cursor cursor = context.getContentResolver().query(
          collection, SIZE_PROJECTION, null, null, null);
      if (cursor != null) {
        try {
          if (cursor.moveToFirst()) {
            long count = cursor.getLong(0);
            long size = cursor.isNull(1) ? 0 : cursor.getLong(1);
            return new CategoryStat(count, size);
          }
        } finally {
          cursor.close();
        }
      }
    } catch (Exception ignored) {
      // Permission missing or collection unavailable: report zeros.
    }
    return new CategoryStat(0, 0);
  }

  /**
   * Counts trashed items across all collections using the API 30+ trashed-only
   * match argument on the Files collection.
   *
   * @return total trashed item count, or 0 when unavailable.
   */
  public static long queryTrashedCount(@NonNull Context context) {
    try {
      Bundle options = new Bundle();
      options.putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY);
      android.database.Cursor cursor = context.getContentResolver().query(
          MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL),
          SIZE_PROJECTION, options, null);
      if (cursor != null) {
        try {
          if (cursor.moveToFirst()) return cursor.getLong(0);
        } finally {
          cursor.close();
        }
      }
    } catch (Exception ignored) {
      // Trashed queries require All Files Access on some builds.
    }
    return 0;
  }

  /**
   * Loads recent entries across media collections, merged and sorted.
   *
   * <p>Collections are queried independently (Video, Audio, Images, Downloads),
   * mapped to {@link FileEntry} objects, then combined. When {@code limitKind}
   * is a valid kind only that collection contributes; otherwise all four are
   * merged, sorted by the requested mode, and truncated to {@code limit}.
   *
   * @param context   Any context.
   * @param limitKind One of the {@code KIND_*} constants to restrict the source
   *                  collection, or {@code -1} to merge all collections.
   * @param sortMode  Ordering applied after merging.
   * @param limit     Maximum number of entries returned.
   * @return possibly-empty list; never {@code null}.
   */
  @NonNull
  public static List<FileEntry> queryRecentFiles(@NonNull Context context,
                                                 int limitKind,
                                                 @NonNull SortMode sortMode,
                                                 int limit) {
    List<FileEntry> entries = new ArrayList<>();
    if (limitKind == -1 || limitKind == KIND_VIDEO) {
      entries.addAll(queryCollection(context, MediaStore.Video.Media.EXTERNAL_CONTENT_URI, KIND_VIDEO));
    }
    if (limitKind == -1 || limitKind == KIND_AUDIO) {
      entries.addAll(queryCollection(context, MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, KIND_AUDIO));
    }
    if (limitKind == -1 || limitKind == KIND_IMAGE) {
      entries.addAll(queryCollection(context, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, KIND_IMAGE));
    }
    if (limitKind == -1 || limitKind == KIND_DOWNLOAD) {
      entries.addAll(queryCollection(context, MediaStore.Downloads.EXTERNAL_CONTENT_URI, KIND_DOWNLOAD));
    }

    switch (sortMode) {
      case NAME_ASC:
        entries.sort((a, b) -> String.valueOf(a.displayName)
            .compareToIgnoreCase(String.valueOf(b.displayName)));
        break;
      case SIZE_DESC:
        entries.sort((a, b) -> Long.compare(b.sizeBytes, a.sizeBytes));
        break;
      case DATE_DESC:
      default:
        entries.sort((a, b) -> Long.compare(b.dateAddedSeconds, a.dateAddedSeconds));
        break;
    }

    if (entries.size() > limit) {
      return new ArrayList<>(entries.subList(0, limit));
    }
    return entries;
  }

  /**
   * Reads one MediaStore collection into {@link FileEntry} models ordered by
   * {@code DATE_ADDED DESC}; unreadable collections yield an empty list.
   */
  @NonNull
  private static List<FileEntry> queryCollection(@NonNull Context context,
                                                 @NonNull Uri collection,
                                                 int kind) {
    List<FileEntry> entries = new ArrayList<>();
    try {
      android.database.Cursor cursor = context.getContentResolver().query(
          collection, ENTRY_PROJECTION, null, null,
          MediaStore.MediaColumns.DATE_ADDED + " DESC");
      if (cursor != null) {
        try {
          while (cursor.moveToNext()) {
            FileEntry entry = new FileEntry();
            entry.id = cursor.getLong(IDX_ID);
            entry.kind = kind;
            entry.displayName = cursor.getString(IDX_NAME);
            entry.sizeBytes = cursor.isNull(IDX_SIZE) ? 0 : cursor.getLong(IDX_SIZE);
            entry.dateAddedSeconds = cursor.isNull(IDX_DATE) ? 0 : cursor.getLong(IDX_DATE);
            entry.mimeType = cursor.getString(IDX_MIME);
            entry.path = cursor.getString(IDX_PATH);
            entry.durationMs = cursor.isNull(IDX_DURATION) ? 0 : cursor.getLong(IDX_DURATION);
            entry.width = cursor.isNull(IDX_WIDTH) ? 0 : cursor.getInt(IDX_WIDTH);
            entry.height = cursor.isNull(IDX_HEIGHT) ? 0 : cursor.getInt(IDX_HEIGHT);
            entries.add(entry);
          }
        } finally {
          cursor.close();
        }
      }
    } catch (Exception ignored) {
      // Permission missing: skip this collection silently.
    }
    return entries;
  }

  /**
   * Formats a byte count into a compact human string ("45.2 MB", "42 GB"),
   * using binary-adjacent SI units (1024 divisions) matching typical file
   * manager conventions. Values below 1 KB render as "N B".
   */
  @NonNull
  public static String formatBytes(long bytes) {
    if (bytes <= 0) return "0 B";
    if (bytes < 1024) return bytes + " B";
    double kb = bytes / 1024.0;
    if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb);
    double mb = kb / 1024.0;
    if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb);
    double gb = mb / 1024.0;
    return String.format(Locale.US, gb >= 100 ? "%.0f GB" : "%.1f GB", gb);
  }

  /**
   * Sort orders supported by {@link #queryRecentFiles}.
   */
  public enum SortMode {DATE_DESC, NAME_ASC, SIZE_DESC}

  /**
   * Immutable aggregate for one media category: item count plus total size in
   * bytes. Instances are cheap value objects; {@code count} is always the row
   * count while {@code sizeBytes} may be zero when no rows exist.
   */
  public static final class CategoryStat {
    public final long count;
    public final long sizeBytes;

    public CategoryStat(long count, long sizeBytes) {
      this.count = count;
      this.sizeBytes = sizeBytes;
    }
  }

  /**
   * Lightweight UI model describing a single media/file entry on the device.
   * Populated from MediaStore cursors and consumed directly by adapters.
   */
  public static final class FileEntry {
    public long id;
    public int kind;
    @Nullable
    public String path;
    @Nullable
    public String displayName;
    @Nullable
    public String mimeType;
    public long sizeBytes;
    /**
     * Seconds since epoch, exactly as stored in {@code DATE_ADDED}.
     */
    public long dateAddedSeconds;
    public long durationMs;
    public int width;
    public int height;

    /**
     * Stable key used for async thumbnail binding and click payloads.
     */
    public long key() {
      return ((long) kind << 56) ^ id;
    }

    /**
     * Content URI of the entry inside its MediaStore collection, usable with
     * {@code ACTION_VIEW} without requiring a FileProvider.
     */
    @NonNull
    public Uri contentUri() {
      Uri base;
      switch (kind) {
        case KIND_VIDEO:
          base = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
          break;
        case KIND_AUDIO:
          base = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
          break;
        case KIND_IMAGE:
          base = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
          break;
        default:
          base = MediaStore.Downloads.EXTERNAL_CONTENT_URI;
          break;
      }
      return ContentUris.withAppendedId(base, id);
    }

    /**
     * Human-readable badge such as "1080p", "MP4", or "PDF" derived from the
     * video height (media) or file extension (other kinds).
     */
    @NonNull
    public String formatTag() {
      if (kind == KIND_VIDEO && height > 0) {
        if (height >= 2160) return "4K";
        if (height >= 1440) return "1440p";
        if (height >= 1080) return "1080p";
        if (height >= 720) return "720p";
        if (height >= 480) return "480p";
        return height + "p";
      }
      String name = displayName == null ? "" : displayName;
      int dot = name.lastIndexOf('.');
      if (dot >= 0 && dot < name.length() - 1) {
        return name.substring(dot + 1).toUpperCase(Locale.US);
      }
      return mimeType == null ? "" : mimeType.toUpperCase(Locale.US);
    }

    /**
     * Duration formatted as {@code mm:ss} (or {@code h:mm:ss}); "" when absent.
     */
    @NonNull
    public String formattedDuration() {
      if (durationMs <= 0) return "";
      long totalSec = durationMs / 1000;
      long h = totalSec / 3600;
      long m = (totalSec % 3600) / 60;
      long s = totalSec % 60;
      if (h > 0) return String.format(Locale.US, "%d:%02d:%02d", h, m, s);
      return String.format(Locale.US, "%02d:%02d", m, s);
    }

    /**
     * Size formatted via {@link #formatBytes(long)}.
     */
    @NonNull
    public String formattedSize() {
      return formatBytes(sizeBytes);
    }

    /**
     * Date formatted as Today HH:mma, Yesterday, or dd MMM yyyy.
     */
    @NonNull
    public String formattedDate() {
      Date date = new Date(dateAddedSeconds * 1000L);
      Locale locale = Locale.getDefault();
      SimpleDateFormat timeFormat = new SimpleDateFormat("hh:mm a", locale);
      SimpleDateFormat dayFormat = new SimpleDateFormat("dd MMM yyyy", locale);

      java.util.Calendar today = java.util.Calendar.getInstance();
      java.util.Calendar entry = java.util.Calendar.getInstance();
      entry.setTime(date);
      if (today.get(java.util.Calendar.YEAR) == entry.get(java.util.Calendar.YEAR)
          && today.get(java.util.Calendar.DAY_OF_YEAR) == entry.get(java.util.Calendar.DAY_OF_YEAR)) {
        return timeFormat.format(date);
      }
      today.add(java.util.Calendar.DAY_OF_YEAR, -1);
      if (today.get(java.util.Calendar.YEAR) == entry.get(java.util.Calendar.YEAR)
          && today.get(java.util.Calendar.DAY_OF_YEAR) == entry.get(java.util.Calendar.DAY_OF_YEAR)) {
        return "Yesterday";
      }
      return dayFormat.format(date);
    }
  }
}
