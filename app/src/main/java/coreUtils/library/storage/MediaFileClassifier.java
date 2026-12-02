package coreUtils.library.storage;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;

import coreUtils.library.media.MimeTypeUtility;

public final class MediaFileClassifier {
	
	private MediaFileClassifier() {}
	
	@NonNull
	public static Kind classify(@Nullable String fileName) {
		if (fileName == null) return Kind.OTHER;
		String mime = MimeTypeUtility.fromFileName(fileName);
		if (MimeTypeUtility.isVideo(mime)) return Kind.VIDEO;
		if (MimeTypeUtility.isAudio(mime)) return Kind.AUDIO;
		if (MimeTypeUtility.isImage(mime)) return Kind.IMAGE;
		if (MimeTypeUtility.isDocument(mime)) return Kind.DOCUMENT;
		if (FileStorageUtility.isArchiveByName(fileName)) return Kind.ARCHIVE;
		if (fileName.toLowerCase(java.util.Locale.ROOT).endsWith(".apk")) return Kind.APK;
		if (FileStorageUtility.isDocumentByName(fileName)) return Kind.DOCUMENT;
		return Kind.OTHER;
	}
	
	@NonNull
	public static Kind classify(@NonNull File file) {
		return classify(file.getName());
	}
	
	public static boolean isVideo(@NonNull File file) {
		return FileStorageUtility.isVideoByName(file.getName());
	}
	
	public static boolean isAudio(@NonNull File file) {
		return FileStorageUtility.isAudioByName(file.getName());
	}
	
	public static boolean isImage(@NonNull File file) {
		return FileStorageUtility.isImageByName(file.getName());
	}
	
	public enum Kind {VIDEO, AUDIO, IMAGE, DOCUMENT, ARCHIVE, APK, OTHER}
}
