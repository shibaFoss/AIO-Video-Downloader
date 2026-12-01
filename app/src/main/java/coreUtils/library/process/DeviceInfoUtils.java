package coreUtils.library.process;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.telephony.TelephonyManager;
import android.util.DisplayMetrics;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import coreUtils.base.BaseApplication;
import coreUtils.library.networks.NetworkUtils;

/**
 * Utility class for collecting and formatting comprehensive device and system
 * information for diagnostic and reporting purposes. This class gathers hardware
 * specifications, software versions, storage statistics, battery status, network
 * details, and application metadata into a formatted string.
 *
 * <p>Typical usage includes device context in crash logs, feedback,
 * or analytics events to help diagnose issues across different configurations.
 *
 * <p>Information collected includes device ID, app version, device model,
 * manufacturer, Android version, screen resolution, available/total storage,
 * battery status, network operator, SIM operator, and locale settings.
 *
 * @see #getDeviceInformation()
 * @see #getDeviceBatteryStatus(Context)
 * @see DeviceSignature
 * @see VersionInfo
 */
public final class DeviceInfoUtils {
  private static final LoggerUtils logger = LoggerUtils.from(DeviceInfoUtils.class);

  private DeviceInfoUtils() {}

  /**
   * Collects comprehensive device and application information into a formatted
   * string. This method gathers data including device ID, app version, hardware
   * specifications, storage capacity, battery status, network operator, and
   * locale information.
   *
   * <p><strong>Information collected:</strong>
   * <ul>
   * <li>Device ID (unique identifier).</li>
   * <li>App version and package name.</li>
   * <li>Device model, manufacturer, Android version, and API level.</li>
   * <li>Screen resolution and density.</li>
   * <li>Available and total storage space.</li>
   * <li>Network operator and country.</li>
   * <li>SIM operator name.</li>
   * <li>Battery status and charge level.</li>
   * <li>Locale and language settings.</li>
   * </ul>
   *
   * <p>This information is used for crash reports, bug reports, and analytics
   * to help diagnose issues across different devices.
   *
   * @return A formatted string with each information item on a new line,
   * or an error message if collection fails.
   * @see DeviceSignature#generate()
   * @see VersionInfo
   * @see NetworkUtils#getServiceProvider()
   * @see #getDeviceBatteryStatus(Context)
   */
  public static String getDeviceInformation() {
    Context appContext = BaseApplication.getInstance();
    Map<String, Object> data = new LinkedHashMap<>();

    try {
      PackageManager pm = appContext.getPackageManager();
      PackageInfo packageInfo = pm.getPackageInfo(appContext.getPackageName(), 0);
      data.put("Device Id", DeviceSignature.getInstance(appContext).generate());
      data.put("App Version", VersionInfo.getVersionName(appContext) + " ("
          + VersionInfo.getVersionCode(appContext) + ")");

      data.put("App Package Name", packageInfo.packageName);
      data.put("Device Model", Build.MODEL);
      data.put("Manufacturer", Build.MANUFACTURER);
      data.put("Android Version", Build.VERSION.RELEASE);
      data.put("API Level", Build.VERSION.SDK_INT);

      DisplayMetrics metrics = appContext.getResources().getDisplayMetrics();
      data.put("Resolution", metrics.widthPixels + "x" + metrics.heightPixels);
      data.put("Density", metrics.densityDpi + " dpi");
      data.put("Available Storage", formatSize(getStorage(appContext, true)));

      data.put("Total Storage", formatSize(getStorage(appContext, false)));
      Object systemService = appContext.getSystemService(Context.TELEPHONY_SERVICE);
      TelephonyManager telephony = (TelephonyManager) systemService;

      data.put("Network Operator", NetworkUtils.getServiceProvider());
      String networkCountry = "Unknown";

      if (telephony != null && telephony.getNetworkCountryIso() != null
          && !telephony.getNetworkCountryIso().isEmpty()) {
        networkCountry = telephony.getNetworkCountryIso()
            .toUpperCase(Locale.getDefault());
      }

      data.put("Network Country", networkCountry);
      String simOperatorName = Objects.requireNonNull(telephony).getSimOperatorName();
      if (simOperatorName != null) {
        data.put("Sim Operator", simOperatorName.isEmpty()
            ? "Unknown" : simOperatorName);
      }

      BatteryStatus batteryInfo = getDeviceBatteryStatus(appContext);
      if (batteryInfo != null) {
        data.put("Battery Status", batteryInfo.status);
        data.put("Battery Level", batteryInfo.level + "%");
      }

      Locale locale = Locale.getDefault();
      data.put("Locale", locale.getDisplayName());
      data.put("Language", locale.getLanguage());

    } catch (Exception error) {
      logger.error("Error getting device information:", error);
      return "Error: " + error.getMessage();
    }

    StringBuilder builder = new StringBuilder();
    for (Map.Entry<String, Object> entry : data.entrySet()) {
      builder.append(entry.getKey())
          .append(": ")
          .append(entry.getValue())
          .append("\n");
    }

    return builder.toString().trim();
  }

  /**
   * Retrieves the total or available storage space for the device's external
   * storage directory. This method uses {@link StatFs} to query the file system
   * statistics for the external files directory, falling back to the data
   * directory if external storage is not available.
   *
   * <p>The method is private and used internally by {@link DeviceInfoUtils}
   * to collect storage information for device diagnostics.
   *
   * @param context   The application context used to obtain the external files' directory.
   * @param available If {@code true}, returns the available (free) storage space;
   *                  if {@code false}, returns the total storage capacity.
   * @return The storage size in bytes, or 0 if the path is unavailable.
   * @see StatFs
   * @see Environment#getDataDirectory()
   * @see Context#getExternalFilesDir(String)
   */
  private static long getStorage(Context context, boolean available) {
    java.io.File path = context.getExternalFilesDir(null);
    if (path == null) path = Environment.getDataDirectory();
    StatFs stat = new StatFs(path.getAbsolutePath());

    if (available) {
      return stat.getAvailableBlocksLong()
          * stat.getBlockSizeLong();
    } else {
      return stat.getBlockCountLong()
          * stat.getBlockSizeLong();
    }
  }

  /**
   * Formats a file size in bytes to a human-readable string with appropriate units
   * (B, KB, MB, GB, TB). The method uses logarithmic calculation to determine the
   * appropriate unit and rounds the result to two decimal places.
   *
   * <p>Examples:
   * <ul>
   * <li>0 B → "0 B"</li>
   * <li>1024 B → "1.00 KB"</li>
   * <li>1048576 B → "1.00 MB"</li>
   * </ul>
   *
   * @param bytes The file size in bytes.
   * @return A formatted string with the appropriate unit (e.g., "1.23 MB").
   */
  private static String formatSize(long bytes) {
    if (bytes <= 0) return "0 B";
    String[] units = {"B", "KB", "MB", "GB", "TB"};

    int digitGroups = (int) (Math.log10(bytes) / Math.log10(1024));
    double size = bytes / Math.pow(1024, digitGroups);
    return String.format(Locale.getDefault(), "%.2f %s", size, units[digitGroups]);
  }

  /**
   * Retrieves the current device battery status including charging state and
   * charge percentage. This method registers a broadcast receiver to obtain
   * the latest battery information from the system.
   *
   * <p>The returned {@link BatteryStatus} object contains:
   * <ul>
   * <li>Status string: "Charging", "Full", "Discharging", "Not Charging", or "Unknown".</li>
   * <li>Battery level: Percentage (0-100), or -1 if unavailable.</li>
   * </ul>
   *
   * @param context The application context used to register the receiver.
   * @return A {@link BatteryStatus} object containing battery information,
   * or {@code null} if the battery status intent is not available.
   * @see BatteryManager
   * @see Intent#ACTION_BATTERY_CHANGED
   */
  public static BatteryStatus getDeviceBatteryStatus(Context context) {
    IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
    Intent batteryStatus = context.registerReceiver(null, filter);

    if (batteryStatus == null) return null;
    int status = batteryStatus.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
    int level = batteryStatus.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
    int scale = batteryStatus.getIntExtra(BatteryManager.EXTRA_SCALE, -1);

    int batteryPct = scale > 0 ? (level * 100 / scale) : -1;
    String statusString = switch (status) {
      case BatteryManager.BATTERY_STATUS_CHARGING -> "Charging";
      case BatteryManager.BATTERY_STATUS_FULL -> "Full";
      case BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging";
      case BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not Charging";
      default -> "Unknown";
    };

    return new BatteryStatus(statusString, batteryPct);
  }

  /**
   * Data record representing the device's battery status.
   *
   * @param status The charging status as a string. Possible values:
   *               "Charging", "Full", "Discharging", "Not Charging", or "Unknown".
   * @param level  The battery level as a percentage (0-100), or -1 if the
   *               battery level could not be determined.
   * @see BatteryManager
   */
  public record BatteryStatus(String status, int level) {}
}