package coreUtils.library.process;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

import androidx.annotation.NonNull;

import com.tubeaio.BuildConfig;

public final class BuildInfo {

  private BuildInfo() {}

  @NonNull
  public static String applicationId() {
    return BuildConfig.APPLICATION_ID;
  }

  @NonNull
  public static String versionName() {
    return BuildConfig.VERSION_NAME;
  }

  public static int versionCode() {
    return BuildConfig.VERSION_CODE;
  }

  public static boolean isDebugBuild() {
    return BuildConfig.DEBUG;
  }

  public static boolean isDebugModeOn() {
    return BuildConfig.IS_DEBUG_MODE_ON;
  }

  public static int sdkInt() {
    return android.os.Build.VERSION.SDK_INT;
  }

  @NonNull
  public static String packageName(@NonNull Context context) {
    return context.getPackageName();
  }

  public static int installedVersionCode(@NonNull Context context) {
    try {
      PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
      return (int) androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(info);
    } catch (PackageManager.NameNotFoundException e) {
      return -1;
    }
  }
}
