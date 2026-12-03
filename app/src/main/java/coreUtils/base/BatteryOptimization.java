package coreUtils.base;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.PowerManager;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;

import com.nextgen.R;

/**
 * Asks the system to spare the app when it is in the background.
 *
 * <p>On several manufacturer skins — realme UI, ColorOS, MIUI — a swipe out of the
 * recents list reaps the app even when it runs a foreground service. The battery
 * optimisation exemption is the setting those skins read: with it, the process is
 * allowed to stay, and the next launch is the warm one {@link KeepAliveService}
 * exists for. Without it the service is restarted by the system and the app opens
 * from a cold process again.
 *
 * <p>It is asked once. A user who says no is not asked again; the setting is in
 * the system's battery screen whenever they change their mind.
 */
public final class BatteryOptimization {

  private static final String PREFS = "app_prefs";
  private static final String ASKED = "battery_exemption_asked";

  private BatteryOptimization() {
  }

  /**
   * Whether the system already exempts this app from battery optimization.
   */
  public static boolean isIgnoring(@NonNull Context context) {
    final PowerManager power =
        (PowerManager) context.getSystemService(Context.POWER_SERVICE);
    return power != null && power.isIgnoringBatteryOptimizations(context.getPackageName());
  }

  /**
   * Shows the one-time request, unless the app is already exempt or the user has
   * already answered.
   *
   * <p>Call it from a screen the user has reached on purpose, not from the
   * onboarding screens: it is a system dialog and it interrupts.
   */
  public static void askOnceIfNeeded(@NonNull Activity activity) {
    if (isIgnoring(activity)) return;
    final SharedPreferences preferences =
        activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    if (preferences.getBoolean(ASKED, false)) return;
    // Written before the dialog is shown: a dialog that is dismissed by a
    // configuration change is still an answer given, and asking again on the next
    // resume would be nagging.
    preferences.edit().putBoolean(ASKED, true).apply();

    new AlertDialog.Builder(activity)
        .setTitle(R.string.battery_exemption_title)
        .setMessage(R.string.battery_exemption_message)
        .setPositiveButton(R.string.battery_exemption_allow,
            (dialog, which) -> request(activity))
        .setNegativeButton(R.string.battery_exemption_not_now, null)
        .show();
  }

  /**
   * Opens the direct request. A device whose settings app does not have it falls
   * back to the battery optimization list, where the app can be found by name.
   */
  private static void request(@NonNull Activity activity) {
    try {
      activity.startActivity(new Intent(
          Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
          Uri.parse("package:" + activity.getPackageName())));
    } catch (ActivityNotFoundException unavailable) {
      try {
        activity.startActivity(
            new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
      } catch (ActivityNotFoundException ignored) {
        // Nothing to open on this device. The service still runs; it is just the
        // skin's reaper that is not told to spare it.
      }
    }
  }
}
