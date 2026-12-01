package coreUtils.library.process;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;

import androidx.annotation.NonNull;
import androidx.preference.PreferenceManager;

import java.util.Locale;

import coreUtils.base.BaseActivity;

public final class LocaleHelper {
  
  private static final String KEY_LANGUAGE = "selected_language";
  
  private LocaleHelper() {}
  
  public static void changeLanguage(@NonNull String languageCode,
                                    @NonNull BaseActivity<?> baseActivity) {
    LocaleHelper.setLanguage(baseActivity, languageCode);
    baseActivity.recreate();
  }
  
  public static void setLanguage(@NonNull Context context,
                                 @NonNull String languageCode) {
    saveLanguage(context, languageCode);
    applyLanguage(context, languageCode);
    applyLanguage(context.getApplicationContext(), languageCode);
  }
  
  @NonNull
  public static Context applySavedLanguage(@NonNull Context context) {
    String language = getSavedLanguage(context);
    if (language.isEmpty()) language = Locale.getDefault().getLanguage();
    return applyLanguage(context, language);
  }
  
  @NonNull
  public static Context applyLanguage(@NonNull Context context,
                                      @NonNull String languageCode) {
    Locale locale = Locale.forLanguageTag(languageCode);
    Locale.setDefault(locale);
    Resources resources = context.getResources();
    Configuration resourcesConfiguration = resources.getConfiguration();
    Configuration configuration = new Configuration(resourcesConfiguration);
    configuration.setLocale(locale);
    configuration.uiMode = resources.getConfiguration().uiMode;
    return context.createConfigurationContext(configuration);
  }
  
  @NonNull
  public static String getSavedLanguage(@NonNull Context context) {
    SharedPreferences preferences =
      PreferenceManager.getDefaultSharedPreferences(context.getApplicationContext());
    String language = preferences.getString(KEY_LANGUAGE, "");
    return language != null ? language : "";
  }
  
  private static void saveLanguage(@NonNull Context context,
                                   @NonNull String languageCode) {
    SharedPreferences preferences =
      PreferenceManager.getDefaultSharedPreferences(context.getApplicationContext());
    preferences.edit().putString(KEY_LANGUAGE, languageCode).apply();
  }
}