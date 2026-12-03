package sysModules.crashedHandler;

import android.os.Build;

import androidx.annotation.NonNull;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import coreUtils.base.BaseApplication;
import coreUtils.library.process.DeviceInfoUtils;
import coreUtils.library.process.LoggerUtils;
import coreUtils.library.process.VersionInfo;
import dataRepo.appConfigs.AppConfigs;
import dataRepo.appConfigs.AppConfigsRepo;
import dataRepo.dbManager.ObjectBoxHelper;
import dataRepo.userDetails.AppUserRepo;
import io.objectbox.Box;

public final class GlobalCrashedHandler implements Thread.UncaughtExceptionHandler {

  private final LoggerUtils logger = LoggerUtils.from(getClass());

  @NonNull
  private static String getCurrentFormattedTimestamp() {
    Date now = new Date();
    SimpleDateFormat dayFormat = new SimpleDateFormat("d", Locale.US);
    int day = Integer.parseInt(dayFormat.format(now));
    String suffix;
    if (day >= 11 && day <= 13) {
      suffix = "th";
    } else {
      suffix = switch (day % 10) {
        case 1 -> "st";
        case 2 -> "nd";
        case 3 -> "rd";
        default -> "th";
      };
    }
    SimpleDateFormat fullFormat = new SimpleDateFormat(
        "d'" + suffix + "' MMM yyyy '|' hh:mm:ss a", Locale.US);
    return fullFormat.format(now);
  }

  @NonNull
  private static String getAndroidVersion() {
    return "[" + Build.VERSION.SDK_INT + "]" +
        " [" + Build.VERSION.RELEASE + "]";
  }

  @Override
  public void uncaughtException(@NonNull Thread thread,
                                @NonNull Throwable throwable) {
    try {
      logger.debug("Uncaught exception in thread: " + thread.getName());

      String stackTrace;
      try (StringWriter sw = new StringWriter();
           PrintWriter pw = new PrintWriter(sw)) {
        throwable.printStackTrace(pw);
        stackTrace = sw.toString();
      }

      logger.debug("Stack trace successfully captured");
      if (stackTrace.isEmpty()) return;

      Box<AppCrashedInfo> crashedInfoBox = ObjectBoxHelper.getAppCrashedInfoBox();
      crashedInfoBox.removeAll();

      AppCrashedInfo appCrashInfo = getConfiguredAppCrashInfo(stackTrace);
      appCrashInfo.id = AppCrashedInfo.APP_CRASHED_OBJECT_BOX_ID;
      crashedInfoBox.put(appCrashInfo);

      AppConfigs appConfig = AppConfigsRepo.getConfig();
      appConfig.hasAppCrashedRecently = true;
      appConfig.save();

    } catch (Exception error) {
      logger.error("Secondary error during crash handling: ", error);
    }
  }

  private AppCrashedInfo getConfiguredAppCrashInfo(String stackTrace) {
    AppCrashedInfo crashedInfo = new AppCrashedInfo();
    BaseApplication appContext = BaseApplication.globalInstance;

    crashedInfo.setDeviceId(AppUserRepo.getUser().userDeviceId);
    crashedInfo.setUserCountry(AppUserRepo.getUser().countryCode);
    crashedInfo.setApplicationVersion(VersionInfo.getVersionName(appContext));
    crashedInfo.setAndroidVersion(getAndroidVersion());
    crashedInfo.setStackStraceInfo(stackTrace);
    crashedInfo.setDetailedInfo(DeviceInfoUtils.getDeviceInformation());
    crashedInfo.setCrashTimestamp(getCurrentFormattedTimestamp());

    return crashedInfo;
  }
}
