package coreUtils.library.process;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;

import androidx.annotation.NonNull;

import java.util.Locale;

import coreUtils.base.BaseActivity;

/**
 * Utility class for managing application locale and language preferences.
 * This class provides methods for saving, retrieving, and applying language
 * settings across the application, with support for configuration context
 * creation and activity recreation.
 *
 * <p><strong>Core features:</strong>
 * <ul>
 * <li>Save and retrieve language preferences in SharedPreferences.</li>
 * <li>Apply saved language to contexts with configuration contexts.</li>
 * <li>Change language and recreate activities to refresh UI.</li>
 * <li>Fallback to system default locale when no preference is saved.</li>
 * <li>Support for multiple contexts (application, activity, service).</li>
 * </ul>
 *
 * <p><strong>Usage examples:</strong>
 * <pre>
 * // Change language and refresh UI
 * LocaleHelper.changeLanguage("hi", activity);
 *
 * // Apply saved language to a context
 * Context localizedContext = LocaleHelper.applySavedLanguage(context);
 * </pre>
 *
 * <p>Language codes should follow ISO 639-1 standard (e.g., "en", "hi", "es").
 *
 * @see Configuration
 * @see SharedPreferences
 * @see Locale
 */
public final class LocaleHelper {

  private static final String PREF_NAME = "language_manager_pref";
  private static final String KEY_LANGUAGE = "selected_language";

  private LocaleHelper() {}

  /**
   * Changes the application language and recreates the current activity to apply
   * the new locale. This method saves the language preference, applies it to the
   * context, and triggers an activity recreation to refresh the UI.
   *
   * <p>The activity is recreated via {@link BaseActivity#recreate()} to ensure
   * all resources, strings, and layouts are reloaded in the new language.
   *
   * @param languageCode The language code to apply (e.g., "en", "hi", "es").
   *                     Must not be null.
   * @param baseActivity The activity to recreate after language change.
   *                     Must not be null.
   * @see #setLanguage(Context, String)
   * @see #saveLanguage(Context, String)
   */
  public static void changeLanguage(@NonNull String languageCode,
                                    @NonNull BaseActivity<?> baseActivity) {
    LocaleHelper.setLanguage(baseActivity, languageCode);
    baseActivity.recreate();
  }

  /**
   * Sets the application language at the context level without recreating any
   * activities. This method saves the language preference and applies it to both
   * the provided context and the application context.
   *
   * <p>This is useful for background operations or when the UI does not need
   * immediate refresh. For activity-level language changes with UI refresh,
   * use {@link #changeLanguage(String, BaseActivity)} instead.
   *
   * @param context      The context to apply the language to. Must not be null.
   * @param languageCode The language code to set (e.g., "en", "hi", "es").
   *                     Must not be null.
   * @see #saveLanguage(Context, String)
   * @see #applyLanguage(Context, String)
   */
  public static void setLanguage(@NonNull Context context,
                                 @NonNull String languageCode) {
    saveLanguage(context, languageCode);
    applyLanguage(context, languageCode);
    applyLanguage(context.getApplicationContext(), languageCode);
  }

  /**
   * Applies the saved language preference to the given context. This method
   * retrieves the saved language code from SharedPreferences via
   * {@link #getSavedLanguage(Context)}. If no language preference is found,
   * the system default locale is used as a fallback.
   *
   * <p>The returned context is a new configuration context that should be used
   * for inflating layouts and accessing resources in the desired language.
   *
   * @param context The base context to apply the language to. Must not be null.
   * @return A configuration context with the saved language applied.
   * @see #getSavedLanguage(Context)
   * @see #applyLanguage(Context, String)
   */
  @NonNull
  public static Context applySavedLanguage(@NonNull Context context) {
    String language = getSavedLanguage(context);
    if (language.isEmpty()) language = Locale.getDefault().getLanguage();
    return applyLanguage(context, language);
  }

  /**
   * Applies a specific language code to the given context and returns a new
   * configuration context with the specified locale. This method sets the default
   * locale for the application and updates the configuration's locale setting.
   *
   * <p>The returned context should be used as the base context for activities
   * to ensure all resources are loaded in the target language.
   *
   * @param context      The base context to apply the language to. Must not be null.
   * @param languageCode The language code to apply (e.g., "en", "hi", "es").
   *                     Must not be null.
   * @return A configuration context with the specified language applied.
   * @see Configuration#setLocale(Locale)
   * @see Context#createConfigurationContext(Configuration)
   */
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

  /**
   * Retrieves the saved language code from SharedPreferences. This method returns
   * the language code that was previously stored via {@link #saveLanguage(Context, String)}.
   * If no language preference has been saved, an empty string is returned.
   *
   * <p>The language code is stored in a shared preferences file named
   * {@link #PREF_NAME} under the key {@link #KEY_LANGUAGE}.
   *
   * @param context The context used to access SharedPreferences. Must not be null.
   * @return The saved language code (e.g., "en", "hi"), or an empty string
   * if no preference has been saved.
   * @see #saveLanguage(Context, String)
   * @see SharedPreferences
   */
  @NonNull
  public static String getSavedLanguage(@NonNull Context context) {
    SharedPreferences preferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    preferences.getString(KEY_LANGUAGE, "");
    return preferences.getString(KEY_LANGUAGE, "");
  }

  /**
   * Saves the selected language code to SharedPreferences. This method stores
   * the language code persistently so it can be retrieved across app sessions
   * via {@link #getSavedLanguage(Context)}.
   *
   * <p>The language code is stored in a shared preferences file named
   * {@link #PREF_NAME} under the key {@link #KEY_LANGUAGE} using atomic
   * {@link SharedPreferences.Editor#apply()} for asynchronous persistence.
   *
   * @param context      The context used to access SharedPreferences. Must not be null.
   * @param languageCode The language code to save (e.g., "en", "hi", "es").
   *                     Must not be null.
   * @see #getSavedLanguage(Context)
   * @see SharedPreferences.Editor#apply()
   */
  private static void saveLanguage(@NonNull Context context,
                                   @NonNull String languageCode) {
    SharedPreferences preferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    preferences.edit().putString(KEY_LANGUAGE, languageCode).apply();
  }

}