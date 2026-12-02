package coreUtils.library.views;

import android.content.Context;
import android.content.res.Configuration;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatDelegate;

public final class Theme {
  
  public static boolean isNightMode(@NonNull Context context) {
    int night = context.getResources()
      .getConfiguration()
      .uiMode & Configuration.UI_MODE_NIGHT_MASK;
    return night == Configuration.UI_MODE_NIGHT_YES;
  }
  
  private Theme() {}
  
  public static void setDefaultNightMode(@NonNull Mode mode) {
    int value = switch (mode) {
      case LIGHT -> AppCompatDelegate.MODE_NIGHT_NO;
      case DARK -> AppCompatDelegate.MODE_NIGHT_YES;
      default -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
    };
    AppCompatDelegate.setDefaultNightMode(value);
  }
  
  @NonNull
  public static String applicationStyle() {
    return "style_application";
  }
  
  public enum Mode {LIGHT, DARK, FOLLOW_SYSTEM}
}
