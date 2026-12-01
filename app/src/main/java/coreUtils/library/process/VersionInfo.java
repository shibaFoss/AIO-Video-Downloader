package coreUtils.library.process;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.pm.PackageInfoCompat;

public final class VersionInfo {
	
	private static final LoggerUtils logger = LoggerUtils.from(VersionInfo.class);
	private static final Object LOCK = new Object();
	private static volatile String cachedVersionName;
	private static volatile Long cachedVersionCode;
	
	private VersionInfo() {}
	
	private static void ensureCacheLoaded(@NonNull Context context) {
		if (cachedVersionName != null && cachedVersionCode != null) return;
		synchronized (LOCK) {
			if (cachedVersionName != null && cachedVersionCode != null) return;
			try {
				String packageName = context.getPackageName();
				PackageManager packageManager = context.getPackageManager();
				PackageInfo info;
				
				if (Build.VERSION.SDK_INT >= 33) {
					PackageManager.PackageInfoFlags flags =
						PackageManager.PackageInfoFlags.of(0);
					info = packageManager.getPackageInfo(packageName, flags);
				} else {
					info = packageManager.getPackageInfo(packageName, 0);
				}
				
				cachedVersionName = info.versionName;
				cachedVersionCode = PackageInfoCompat.getLongVersionCode(info);
			} catch (Exception error) {
				logger.error("Failed to get app version info", error);
			}
		}
	}
	
	@Nullable
	public static String getVersionName(@NonNull Context context) {
		ensureCacheLoaded(context);
		return cachedVersionName;
	}
	
	public static long getVersionCode(@NonNull Context context) {
		ensureCacheLoaded(context);
		return cachedVersionCode != null ? cachedVersionCode : 0L;
	}
	
	public static int getDeviceSDKVersion() {
		return Build.VERSION.SDK_INT;
	}
}