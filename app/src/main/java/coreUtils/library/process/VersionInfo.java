package coreUtils.library.process;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.pm.PackageInfoCompat;

/**
 * Utility class for retrieving application version information (version name
 * and version code) with lazy loading and caching for performance. This class
 * provides thread-safe access to version data through the package manager.
 *
 * <p>Version information is loaded lazily on first access and cached to avoid
 * repeated package manager lookups. The class uses double-checked locking to
 * ensure thread safety during cache initialization.
 *
 * <p>The version code is retrieved using {@link PackageInfoCompat}
 * to handle the transition from int to long version codes introduced in Android
 * 9 (API 28). For API 33+, the newer PackageInfoFlags API is used.
 *
 * <p>This class also provides the device SDK version for version-specific logic.
 *
 * @see #getVersionName(Context)
 * @see #getVersionCode(Context)
 * @see #getDeviceSDKVersion()
 * @see PackageInfo
 * @see PackageInfoCompat
 */
public final class VersionInfo {

  private static final LoggerUtils logger = LoggerUtils.from(VersionInfo.class);
  private static final Object LOCK = new Object();
  private static volatile String cachedVersionName;
  private static volatile Long cachedVersionCode;

  private VersionInfo() {}

  /**
   * Ensures that version information is loaded into the cache. This method uses
   * double-checked locking to ensure thread-safe lazy loading of the version name
   * and version code from the package manager.
   *
   * <p>For Android API 33 (Tiramisu) and above, the newer
   * {@link PackageManager.PackageInfoFlags} API is used. For older versions,
   * the legacy method with an integer flag is used.
   *
   * <p>If an error occurs during loading, the method logs the error and leaves
   * the cached values as null. The method is idempotent and will not retry
   * after a failure.
   *
   * @param context The application context used to access the package manager.
   * @see PackageManager#getPackageInfo(String, int)
   * @see PackageManager#getPackageInfo(String, PackageManager.PackageInfoFlags)
   * @see PackageInfoCompat#getLongVersionCode(PackageInfo)
   */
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

  /**
   * Returns the application's version name (e.g., "1.2.3") as a string.
   * The value is loaded from the package manager and cached after the first call
   * to avoid repeated reflection operations.
   *
   * <p>If the version name cannot be retrieved, this method returns {@code null}.
   *
   * @param context The application context used to access the package manager.
   * @return The version name string, or {@code null} if not available.
   * @see PackageManager#getPackageInfo(String, int)
   */
  @Nullable
  public static String getVersionName(@NonNull Context context) {
    ensureCacheLoaded(context);
    return cachedVersionName;
  }

  /**
   * Returns the application's version code as a long value. The version code
   * is a monotonically increasing integer that represents the build number.
   * The value is loaded from the package manager and cached after the first call.
   *
   * <p>If the version code cannot be retrieved, this method returns 0L.
   *
   * @param context The application context used to access the package manager.
   * @return The version code, or 0L if not available.
   * @see PackageManager#getPackageInfo(String, int)
   */
  public static long getVersionCode(@NonNull Context context) {
    ensureCacheLoaded(context);
    return cachedVersionCode != null ? cachedVersionCode : 0L;
  }

  /**
   * Returns the Android SDK version of the current device. This value corresponds
   * to {@link Build.VERSION#SDK_INT} and can be used for version-specific feature
   * checks or fallback logic.
   *
   * <p>Example values: 33 (Android 13/Tiramisu), 34 (Android 14/UpsideDownCake).
   *
   * @return The device's SDK version integer.
   * @see Build.VERSION#SDK_INT
   */
  public static int getDeviceSDKVersion() {
    return Build.VERSION.SDK_INT;
  }
}