package coreUtils.library.media;

import android.graphics.Bitmap;
import android.media.MediaMetadataRetriever;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;

import coreUtils.library.process.LoggerUtils;

public final class MediaMetadataUtility {
	
	private static final LoggerUtils logger = LoggerUtils.from(MediaMetadataUtility.class);
	
	private MediaMetadataUtility() {}
	
	public static long getDurationMs(@NonNull File file) {
		logger.debug("getDurationMs", "Extracting duration for file: " + file.getAbsolutePath());
		try (MediaMetadataRetriever retriever = new MediaMetadataRetriever()) {
			retriever.setDataSource(file.getAbsolutePath());
			int metadataKeyDuration = MediaMetadataRetriever.METADATA_KEY_DURATION;
			String value = retriever.extractMetadata(metadataKeyDuration);
			return value == null ? 0L : Long.parseLong(value);
		} catch (Exception e) {
			logger.error("Failed to extract duration", e);
			return 0L;
		}
	}
	
	@Nullable
	public static Bitmap getFrameAtTime(@NonNull File file, long timeUs) {
		logger.debug("getFrameAtTime", "Extracting frame at time: " + timeUs);
		try (MediaMetadataRetriever retriever = new MediaMetadataRetriever()) {
			retriever.setDataSource(file.getAbsolutePath());
			int optionClosestSync = MediaMetadataRetriever.OPTION_CLOSEST_SYNC;
			Bitmap frame = retriever.getFrameAtTime(timeUs, optionClosestSync);
			return frame != null ? frame : retriever.getFrameAtTime();
		} catch (Exception e) {
			logger.error("Failed to extract frame at time", e);
			return null;
		}
	}
	
	@Nullable
	public static Bitmap getThumbnail(@NonNull File file, int maxDimension) {
		logger.debug("getThumbnail", "Extracting thumbnail, maxDimension=" + maxDimension);
		Bitmap frame = getFrameAtTime(file, 5_000_000L);
		if (frame == null) return null;
		return scaleDown(frame, maxDimension);
	}
	
	@Nullable
	public static byte[] getEmbeddedArt(@NonNull File file) {
		logger.debug("getEmbeddedArt",
			"Extracting embedded art for file: " + file.getAbsolutePath());
		try (MediaMetadataRetriever retriever = new MediaMetadataRetriever()) {
			retriever.setDataSource(file.getAbsolutePath());
			return retriever.getEmbeddedPicture();
		} catch (Exception e) {
			logger.error("Failed to extract embedded art", e);
			return null;
		}
	}
	
	public static int getWidth(@NonNull File file) {
		int metadataKeyVideoWidth = MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH;
		return extractInt(file, metadataKeyVideoWidth);
	}
	
	public static int getHeight(@NonNull File file) {
		int metadataKeyVideoHeight = MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT;
		return extractInt(file, metadataKeyVideoHeight);
	}
	
	public static int getRotation(@NonNull File file) {
		int metadataKeyVideoRotation = MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION;
		return extractInt(file, metadataKeyVideoRotation);
	}
	
	public static boolean hasVideoTrack(@NonNull File file) {
		int metadataKeyHasVideo = MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO;
		return "yes".equalsIgnoreCase(retrieverKey(file, metadataKeyHasVideo, null));
	}
	
	public static boolean hasAudioTrack(@NonNull File file) {
		int metadataKeyHasAudio = MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO;
		return "yes".equalsIgnoreCase(retrieverKey(file, metadataKeyHasAudio, null));
	}
	
	@Nullable
	public static String getMimeType(@NonNull File file) {
		return retrieverKey(file, MediaMetadataRetriever.METADATA_KEY_MIMETYPE, null);
	}
	
	private static int extractInt(@NonNull File file, int key) {
		String value = retrieverKey(file, key, null);
		if (value == null) return 0;
		try {
			return Integer.parseInt(value);
		} catch (NumberFormatException e) {
			return 0;
		}
	}
	
	@Nullable
	private static String retrieverKey(@NonNull File file, int key,
	                                   @Nullable String fallback) {
		try (MediaMetadataRetriever retriever = new MediaMetadataRetriever()) {
			retriever.setDataSource(file.getAbsolutePath());
			String value = retriever.extractMetadata(key);
			return value != null ? value : fallback;
		} catch (Exception e) {
			return fallback;
		}
	}
	
	private static Bitmap scaleDown(@NonNull Bitmap bitmap,
	                                int maxDimension) {
		int width = bitmap.getWidth();
		int height = bitmap.getHeight();
		int max = Math.max(width, height);
		if (maxDimension <= 0 || max <= maxDimension) return bitmap;
		float scale = (float) maxDimension / max;
		return Bitmap.createScaledBitmap(bitmap,
			Math.max(1, (int) (width * scale)),
			Math.max(1, (int) (height * scale)),
			true);
	}
}
