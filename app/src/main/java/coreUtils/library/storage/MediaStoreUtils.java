package coreUtils.library.storage;

import android.content.ContentUris;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import coreUtils.library.process.LoggerUtils;

public final class MediaStoreUtils {
	
	public static final int KIND_VIDEO = 0;
	public static final int KIND_AUDIO = 1;
	public static final int KIND_IMAGE = 2;
	public static final int KIND_DOWNLOAD = 3;
	public static final int KIND_DOCUMENT = 4;
	public static final int KIND_APK = 5;
	public static final int KIND_ARCHIVE = 6;
	private static final LoggerUtils logger = LoggerUtils.from(MediaStoreUtils.class);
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
	
	private MediaStoreUtils() {}
	
	@NonNull
	public static Map<Integer, CategoryStat> loadStorageOverview(@NonNull Context context) {
		logger.debug("loadStorageOverview", "Loading storage overview");
		Map<Integer, CategoryStat> result = new HashMap<>();
		result.put(-1, new CategoryStat(1,
			Math.max(0L, FileStorageUtility.getTotalStorageSpace())));
		result.put(-2, new CategoryStat(1,
			Math.max(0L, FileStorageUtility.getFreeStorageSpace())));
		result.put(KIND_VIDEO, queryCategoryStat(context,
			MediaStore.Video.Media.EXTERNAL_CONTENT_URI));
		result.put(KIND_AUDIO, queryCategoryStat(context,
			MediaStore.Audio.Media.EXTERNAL_CONTENT_URI));
		result.put(KIND_DOWNLOAD, queryCategoryStat(context,
			MediaStore.Downloads.EXTERNAL_CONTENT_URI));
		result.put(KIND_IMAGE, queryCategoryStat(context,
			MediaStore.Images.Media.EXTERNAL_CONTENT_URI));
		result.put(KIND_DOCUMENT, queryMimeFilteredStat(context, DOCUMENT_MIME_TYPES));
		result.put(KIND_APK, queryMimeFilteredStat(context, new String[]{APK_MIME_TYPE}));
		result.put(KIND_ARCHIVE, queryMimeFilteredStat(context, ARCHIVE_MIME_TYPES));
		return result;
	}
	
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
		} catch (Exception error) {
			logger.error("Error querying mime filtered stat", error);
		}
		return new CategoryStat(0, 0);
	}
	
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
		} catch (Exception error) {
			logger.error("Error querying category stat", error);
		}
		return new CategoryStat(0, 0);
	}
	
	public static long queryTrashedCount(@NonNull Context context) {
		try {
			Bundle options = new Bundle();
			options.putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY);
			android.database.Cursor cursor = context.getContentResolver().query(
				MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL),
				SIZE_PROJECTION, options, null);
			if (cursor != null) {
				try (cursor) {
					if (cursor.moveToFirst()) return cursor.getLong(0);
				}
			}
		} catch (Exception error) {
			logger.error("Error querying trashed count", error);
		}
		return 0;
	}
	
	@NonNull
	public static List<FileEntry> queryRecentFiles(@NonNull Context context,
	                                               int limitKind,
	                                               @NonNull SortMode sortMode,
	                                               int limit) {
		logger.debug("queryRecentFiles",
			"Querying recent files, kind=" + limitKind + ", limit=" + limit);
		List<FileEntry> entries = new ArrayList<>();
		int perCollectionLimit = Math.max(0, limit);
		if (limitKind == -1 || limitKind == KIND_VIDEO) {
			entries.addAll(queryCollection(context,
				MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
				KIND_VIDEO, perCollectionLimit));
		}
		if (limitKind == -1 || limitKind == KIND_AUDIO) {
			entries.addAll(queryCollection(context,
				MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
				KIND_AUDIO, perCollectionLimit));
		}
		if (limitKind == -1 || limitKind == KIND_IMAGE) {
			entries.addAll(queryCollection(context,
				MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
				KIND_IMAGE, perCollectionLimit));
		}
		if (limitKind == -1 || limitKind == KIND_DOWNLOAD) {
			entries.addAll(queryCollection(context,
				MediaStore.Downloads.EXTERNAL_CONTENT_URI,
				KIND_DOWNLOAD, perCollectionLimit));
		}
		
		switch (sortMode) {
			case NAME_ASC:
				entries.sort((a, b) -> String.valueOf(a.displayName)
					.compareToIgnoreCase(String.valueOf(b.displayName)));
				break;
			case SIZE_DESC:
				entries.sort((a, b) ->
					Long.compare(b.sizeBytes, a.sizeBytes));
				break;
			case DATE_DESC:
			default:
				entries.sort((a, b) ->
					Long.compare(b.dateAddedSeconds, a.dateAddedSeconds));
				break;
		}
		
		int end = Math.max(0, Math.min(limit, entries.size()));
		if (entries.size() > end) {
			return new ArrayList<>(entries.subList(0, end));
		}
		return entries;
	}
	
	@NonNull
	private static List<FileEntry> queryCollection(@NonNull Context context,
	                                               @NonNull Uri collection,
	                                               int kind,
	                                               int limit) {
		List<FileEntry> entries = new ArrayList<>();
		try {
			android.database.Cursor cursor = context.getContentResolver().query(
				collection, ENTRY_PROJECTION, null, null,
				MediaStore.MediaColumns.DATE_ADDED + " DESC LIMIT " + Math.max(0, limit));
			if (cursor != null) {
				try {
					while (cursor.moveToNext()) {
						FileEntry entry = new FileEntry();
						entry.id = cursor.getLong(IDX_ID);
						entry.kind = kind;
						entry.displayName = cursor.getString(IDX_NAME);
						entry.sizeBytes = cursor.isNull(IDX_SIZE) ? 0 : cursor.getLong(IDX_SIZE);
						entry.dateAddedSeconds = cursor.isNull(IDX_DATE) ? 0 :
							cursor.getLong(IDX_DATE);
						entry.mimeType = cursor.getString(IDX_MIME);
						entry.path = cursor.getString(IDX_PATH);
						entry.durationMs = cursor.isNull(IDX_DURATION) ? 0 :
							cursor.getLong(IDX_DURATION);
						entry.width = cursor.isNull(IDX_WIDTH) ? 0 : cursor.getInt(IDX_WIDTH);
						entry.height = cursor.isNull(IDX_HEIGHT) ? 0 : cursor.getInt(IDX_HEIGHT);
						entries.add(entry);
					}
				} finally {
					cursor.close();
				}
			}
		} catch (Exception error) {
			logger.error("Error querying collection", error);
		}
		return entries;
	}
	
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
	
	public enum SortMode {DATE_DESC, NAME_ASC, SIZE_DESC}
	
	public static final class CategoryStat {
		public final long count;
		public final long sizeBytes;
		
		public CategoryStat(long count, long sizeBytes) {
			this.count = count;
			this.sizeBytes = sizeBytes;
		}
	}
	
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
		public long dateAddedSeconds;
		public long durationMs;
		public int width;
		public int height;
		
		public long key() {
			return ((long) kind << 56) ^ id;
		}
		
		@NonNull
		public Uri contentUri() {
			Uri base = switch (kind) {
				case KIND_VIDEO -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
				case KIND_AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
				case KIND_IMAGE -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
				default -> MediaStore.Downloads.EXTERNAL_CONTENT_URI;
			};
			return ContentUris.withAppendedId(base, id);
		}
		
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
		
		@NonNull
		public String formattedSize() {
			return formatBytes(sizeBytes);
		}
		
		@NonNull
		public String formattedDate() {
			Date date = new Date(dateAddedSeconds * 1000L);
			Locale locale = Locale.getDefault();
			SimpleDateFormat timeFormat = new SimpleDateFormat("hh:mm a", locale);
			SimpleDateFormat dayFormat = new SimpleDateFormat("dd MMM yyyy", locale);
			
			Calendar today = Calendar.getInstance();
			Calendar entry = Calendar.getInstance();
			entry.setTime(date);
			if (today.get(Calendar.YEAR) == entry.get(Calendar.YEAR)
				&& today.get(Calendar.DAY_OF_YEAR) == entry.get(Calendar.DAY_OF_YEAR)) {
				return timeFormat.format(date);
			}
			today.add(Calendar.DAY_OF_YEAR, -1);
			if (today.get(Calendar.YEAR) == entry.get(Calendar.YEAR)
				&& today.get(Calendar.DAY_OF_YEAR) == entry.get(Calendar.DAY_OF_YEAR)) {
				return "Yesterday";
			}
			return dayFormat.format(date);
		}
	}
}
