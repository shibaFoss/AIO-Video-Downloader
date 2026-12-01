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

public final class DeviceInfoUtils {
  private static final LoggerUtils logger = LoggerUtils.from(DeviceInfoUtils.class);

  private DeviceInfoUtils() {}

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

  private static String formatSize(long bytes) {
    if (bytes <= 0) return "0 B";
    String[] units = {"B", "KB", "MB", "GB", "TB"};

    int digitGroups = (int) (Math.log10(bytes) / Math.log10(1024));
    double size = bytes / Math.pow(1024, digitGroups);
    return String.format(Locale.getDefault(), "%.2f %s", size, units[digitGroups]);
  }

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

  public record BatteryStatus(String status, int level) {}
}
