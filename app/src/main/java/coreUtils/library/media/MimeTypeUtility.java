package coreUtils.library.media;

import android.webkit.MimeTypeMap;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;
import java.util.Locale;

import coreUtils.library.process.LoggerUtils;
import coreUtils.library.storage.FileStorageUtility;

public final class MimeTypeUtility {
	
	private static final LoggerUtils logger = LoggerUtils.from(MimeTypeUtility.class);
	
	private MimeTypeUtility() {}
	
	@Nullable
	public static String fromExtension(@Nullable String extension) {
		logger.debug("fromExtension", "Getting mime type for extension: " + extension);
		if (extension == null || extension.isEmpty()) return null;
		String ext = extension.startsWith(".") ? extension.substring(1) : extension;
		MimeTypeMap mimeTypeRegistry = MimeTypeMap.getSingleton();
		String lowerCase = ext.toLowerCase(Locale.ROOT);
		return mimeTypeRegistry.getMimeTypeFromExtension(lowerCase);
	}
	
	@Nullable
	public static String fromFileName(@Nullable String fileName) {
		logger.debug("fromFileName", "Getting mime type for filename: " + fileName);
		if (fileName == null) return null;
		String ext = FileStorageUtility.getFileExtension(fileName);
		return fromExtension(ext);
	}
	
	@Nullable
	public static String fromFile(@Nullable File file) {
		if (file == null) return null;
		return fromFileName(file.getName());
	}
	
	public static boolean isVideo(@Nullable String mimeType) {
		logger.debug("isVideo", "Checking isVideo for mimeType: " + mimeType);
		return hasPrefix(mimeType, "video/");
	}
	
	public static boolean isAudio(@Nullable String mimeType) {
		logger.debug("isAudio", "Checking isAudio for mimeType: " + mimeType);
		return hasPrefix(mimeType, "audio/");
	}
	
	public static boolean isImage(@Nullable String mimeType) {
		logger.debug("isImage", "Checking isImage for mimeType: " + mimeType);
		return hasPrefix(mimeType, "image/");
	}
	
	public static boolean isDocument(@Nullable String mimeType) {
		logger.debug("isDocument", "Checking isDocument for mimeType: " + mimeType);
		if (mimeType == null) return false;
		return mimeType.startsWith("text/") ||
			mimeType.contains("pdf") ||
			mimeType.contains("word") ||
			mimeType.contains("officedocument") ||
			mimeType.contains("msword") ||
			mimeType.contains("excel");
	}
	
	public static boolean isVideoFile(@NonNull File file) {
		return FileStorageUtility.isVideoByName(file.getName());
	}
	
	public static boolean isAudioFile(@NonNull File file) {
		return FileStorageUtility.isAudioByName(file.getName());
	}
	
	private static boolean hasPrefix(@Nullable String value,
	                                 @NonNull String prefix) {
		return value != null && value.startsWith(prefix);
	}
}
