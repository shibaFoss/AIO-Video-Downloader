package coreUtils.library.views;

import android.content.Context;
import android.content.res.Configuration;

import androidx.annotation.NonNull;

public final class Theme {

  public enum Mode { LIGHT, DARK, FOLLOW_SYSTEM }

  private Theme() {}

  public static boolean isNightMode(@NonNull Context context) {
    int night = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
    return night == Configuration.UI_MODE_NIGHT_YES;
  }

  public static void setDefaultNightMode(@NonNull Mode mode) {
    int value;
    switch (mode) {
      case LIGHT:
        value = androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO;
        break;
      case DARK:
        value = androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES;
        break;
      case FOLLOW_SYSTEM:
      default:
        value = androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
        break;
    }
    androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(value);
  }

  @NonNull
  public static String applicationStyle() { return "style_application"; }
}
