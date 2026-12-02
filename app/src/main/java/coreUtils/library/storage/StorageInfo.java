package coreUtils.library.storage;

import android.os.Environment;
import android.os.StatFs;

import androidx.annotation.NonNull;

import java.io.File;

import coreUtils.library.math.NumberUtility;
import coreUtils.library.process.LoggerUtils;

public final class StorageInfo {
	
	private static final LoggerUtils logger = LoggerUtils.from(StorageInfo.class);
	
	private StorageInfo() {}
	
	public static long totalBytes(@NonNull File path) {
		logger.debug("totalBytes", "Getting total bytes for path: " + path.getAbsolutePath());
		return blockCount(path) * blockSize(path);
	}
	
	public static long freeBytes(@NonNull File path) {
		logger.debug("freeBytes", "Getting free bytes for path: " + path.getAbsolutePath());
		return availableBlocks(path) * blockSize(path);
	}
	
	public static float freePercentage(@NonNull File path) {
		long total = totalBytes(path);
		return total <= 0 ? 0f : ((float) freeBytes(path) / total) * 100f;
	}
	
	public static boolean isMounted(@NonNull File path) {
		return path.exists() && path.canRead();
	}
	
	public static boolean isExternalStorageMounted() {
		return Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState());
	}
	
	@NonNull
	public static String humanReadableFree(@NonNull File path) {
		return NumberUtility.humanReadableBytes(freeBytes(path));
	}
	
	private static long blockSize(@NonNull File path) {
		return new StatFs(path.getPath()).getBlockSizeLong();
	}
	
	private static long blockCount(@NonNull File path) {
		return new StatFs(path.getPath()).getBlockCountLong();
	}
	
	private static long availableBlocks(@NonNull File path) {
		return new StatFs(path.getPath()).getAvailableBlocksLong();
	}
}
