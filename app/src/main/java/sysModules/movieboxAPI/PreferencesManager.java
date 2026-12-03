package sysModules.movieboxAPI;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Manager class for handling application preferences stored in SharedPreferences.
 * This class provides a centralized interface for accessing and modifying various
 * configuration settings including developer bypass values, region detection
 * overrides, session management, and API endpoint configurations.
 *
 * <p>The preferences are stored in a private SharedPreferences file named
 * "moviebox_prefs" and include the following categories:
 * <ul>
 * <li><strong>Developer Bypass:</strong> Mock region and service provider values
 *     for testing purposes (service provider code, local ISO, local country,
 *     country code, developer flag).</li>
 * <li><strong>Session Management:</strong> Session ID cookie for maintaining
 *     authenticated sessions across app restarts.</li>
 * <li><strong>API Configuration:</strong> Mock host URL for redirecting API
 *     requests to custom test servers.</li>
 * </ul>
 *
 * <p>This class is thread-safe as it uses SharedPreferences with apply() for
 * atomic updates. Default values are provided for all preferences to ensure
 * consistent behavior when settings are not explicitly set.
 *
 * @see SharedPreferences
 * @see Context#getSharedPreferences(String, int)
 */
public final class PreferencesManager {
  public static final String KEY_SP_CODE = "sp_code";
  public static final String KEY_LOCAL_ISO = "custom_local_iso";
  public static final String KEY_LOCAL_COUNTRY = "custom_local_country";
  public static final String KEY_COUNTRY_CODE = "custom_country_code";
  public static final String KEY_IS_DEVELOPER = "is_developer";
  public static final String KEY_MOCK_HOST = "mock_host_key";
  public static final String KEY_SESSION_ID_COOKIE = "session_id_cookie";
  private static final String DEFAULT_SP_CODE = "40401";
  private static final String DEFAULT_LOCAL_ISO = "in";
  private static final String DEFAULT_LOCAL_COUNTRY = "India";
  private static final String DEFAULT_COUNTRY_CODE = "91";
  private static final String DEFAULT_MOCK_HOST = "http://127.0.0.1:3000";
  private static final String DEFAULT_SESSION_ID_COOKIE = "";
  private final SharedPreferences prefs;

  /**
   * Constructs a PreferencesManager instance with the specified context.
   * This initializes the SharedPreferences instance with the name
   * "moviebox_prefs" and private mode, which restricts access to the
   * application only.
   *
   * <p>The preferences are used to store various application settings
   * including developer bypass values, country codes, ISO codes,
   * session cookies, mock host configurations, and service provider codes.
   *
   * @param context The application or activity context used to access
   *                SharedPreferences. Must not be null.
   * @see SharedPreferences
   * @see Context#getSharedPreferences(String, int)
   */
  public PreferencesManager(Context context) {
    this.prefs = context.getSharedPreferences(
        "moviebox_prefs", Context.MODE_PRIVATE);
  }

  /**
   * Returns the current service provider code stored in SharedPreferences.
   * This code identifies the mobile network operator (MNO) and is used for
   * network-specific features and content availability checks.
   *
   * @return The service provider code string (e.g., "40401" for India),
   * or the default service provider code if not set.
   * @see #setSpCode(String)
   * @see #DEFAULT_SP_CODE
   */
  public String getSpCode() {
    return prefs.getString(KEY_SP_CODE, DEFAULT_SP_CODE) != null
        ? prefs.getString(KEY_SP_CODE, DEFAULT_SP_CODE)
        : DEFAULT_SP_CODE;
  }

  /**
   * Sets the service provider code in SharedPreferences. This code identifies
   * the mobile network operator (MNO) and is used for network-specific features
   * and content availability checks.
   *
   * <p>This method is typically called when the device's network operator is
   * detected automatically or when the user manually selects a provider.
   *
   * @param value The service provider code to store (e.g., "40401" for India).
   * @see #getSpCode()
   */
  public void setSpCode(String value) {
    prefs.edit().putString(KEY_SP_CODE, value).apply();
  }

  /**
   * Returns the current local ISO code stored in SharedPreferences. This code
   * represents the ISO 3166-1 alpha-2 country code for the user's region.
   *
   * <p>This value is used for region-specific features such as content
   * filtering, language detection, and service availability checks.
   *
   * @return The local ISO code string (e.g., "us", "in", "gb"), or the
   * default local ISO if not set.
   * @see #setLocalIso(String)
   * @see #DEFAULT_LOCAL_ISO
   */
  public String getLocalIso() {
    return prefs.getString(KEY_LOCAL_ISO, DEFAULT_LOCAL_ISO) != null
        ? prefs.getString(KEY_LOCAL_ISO, DEFAULT_LOCAL_ISO)
        : DEFAULT_LOCAL_ISO;
  }

  /**
   * Sets the local ISO code in SharedPreferences. This code represents the
   * ISO 3166-1 alpha-2 country code for the user's region.
   *
   * <p>This value is used for region-specific features such as content
   * filtering, language detection, and service availability checks.
   *
   * @param value The ISO code to store (e.g., "us", "in", "gb").
   * @see #getLocalIso()
   */
  public void setLocalIso(String value) {
    prefs.edit().putString(KEY_LOCAL_ISO, value).apply();
  }

  /**
   * Returns the current local country name stored in SharedPreferences.
   * This is the full country name corresponding to the local ISO code.
   *
   * @return The local country name string (e.g., "India", "United States"),
   * or the default country name if not set.
   * @see #setLocalCountry(String)
   * @see #DEFAULT_LOCAL_COUNTRY
   */
  public String getLocalCountry() {
    return prefs.getString(KEY_LOCAL_COUNTRY, DEFAULT_LOCAL_COUNTRY) != null
        ? prefs.getString(KEY_LOCAL_COUNTRY, DEFAULT_LOCAL_COUNTRY)
        : DEFAULT_LOCAL_COUNTRY;
  }

  /**
   * Sets the local country name in SharedPreferences. This is the full
   * country name corresponding to the local ISO code.
   *
   * <p>This method is typically called when the device's country is
   * detected automatically or when the user manually selects a region.
   *
   * @param value The country name to store (e.g., "India", "United States").
   * @see #getLocalCountry()
   */
  public void setLocalCountry(String value) {
    prefs.edit().putString(KEY_LOCAL_COUNTRY, value).apply();
  }

  /**
   * Returns the current country code stored in SharedPreferences.
   * This code is used for region-specific features such as content
   * filtering, language detection, and service availability checks.
   *
   * @return The country code string (e.g., "US", "IN", "GB"), or the
   * default country code if not set.
   * @see #setCountryCode(String)
   * @see #DEFAULT_COUNTRY_CODE
   */
  public String getCountryCode() {
    return prefs.getString(KEY_COUNTRY_CODE, DEFAULT_COUNTRY_CODE) != null
        ? prefs.getString(KEY_COUNTRY_CODE, DEFAULT_COUNTRY_CODE)
        : DEFAULT_COUNTRY_CODE;
  }

  /**
   * Sets the country code in SharedPreferences. This value is used for
   * region-specific features such as content filtering, language detection,
   * and service availability checks.
   *
   * <p>This method is typically called when the device's country is
   * detected automatically or when the user manually selects a region.
   *
   * @param value The country code to store (e.g., "US", "IN", "GB").
   * @see #getCountryCode()
   */
  public void setCountryCode(String value) {
    prefs.edit().putString(KEY_COUNTRY_CODE, value).apply();
  }

  /**
   * Returns whether developer mode is currently enabled. When developer
   * mode is enabled, the application uses simulated region and service
   * provider values for testing purposes.
   *
   * <p>By default, developer mode is enabled (true) to facilitate
   * development and testing. This can be disabled via
   * {@link #setDeveloper(boolean)} or {@link #clearDeveloperBypass()}.
   *
   * @return {@code true} if developer mode is enabled, {@code false} otherwise.
   * @see #setDeveloper(boolean)
   * @see #clearDeveloperBypass()
   */
  public boolean isDeveloper() {
    return prefs.getBoolean(KEY_IS_DEVELOPER, true);
  }

  /**
   * Sets the developer mode flag in SharedPreferences. This flag controls
   * whether the application should use developer bypass settings for region
   * and service provider detection.
   *
   * <p>When enabled, the app will use simulated region values instead of
   * detecting them from the device. When disabled, the app reverts to
   * standard behavior.
   *
   * @param value {@code true} to enable developer mode, {@code false} to disable.
   * @see #isDeveloper()
   * @see #applyDeveloperBypass()
   */
  public void setDeveloper(boolean value) {
    prefs.edit().putBoolean(KEY_IS_DEVELOPER, value).apply();
  }

  /**
   * Returns the current mock host value for API endpoint testing.
   * If the saved value contains known development patterns (e.g.,
   * "asia-southeast1.run.app" or "ais-dev-") or is empty, the default
   * mock host is returned instead. This ensures that the application
   * falls back to a valid host when invalid or development-specific
   * values are stored.
   *
   * @return The mock host string to use for API requests.
   * @see #setMockHost(String)
   * @see #DEFAULT_MOCK_HOST
   */
  public String getMockHost() {
    String saved = prefs.getString(KEY_MOCK_HOST, DEFAULT_MOCK_HOST) != null
        ? prefs.getString(KEY_MOCK_HOST, DEFAULT_MOCK_HOST)
        : DEFAULT_MOCK_HOST;

    if (saved.contains("asia-southeast1.run.app") ||
        saved.contains("ais-dev-") ||
        saved.isEmpty()) {
      return DEFAULT_MOCK_HOST;
    } else {
      return saved;
    }
  }

  /**
   * Sets the mock host value for API endpoint testing. This allows developers
   * to redirect API requests to a custom server for testing purposes.
   *
   * @param value The mock host URL or domain to use for API endpoints.
   * @see #getMockHost()
   */
  public void setMockHost(String value) {
    prefs.edit().putString(KEY_MOCK_HOST, value).apply();
  }

  /**
   * Returns the current session ID cookie stored in SharedPreferences.
   * This cookie is used for maintaining authenticated sessions with the
   * server across app restarts.
   *
   * @return The session ID cookie string, or the default value if not set.
   * @see #setSessionIdCookie(String)
   * @see #DEFAULT_SESSION_ID_COOKIE
   */
  public String getSessionIdCookie() {
    return prefs.getString(KEY_SESSION_ID_COOKIE, DEFAULT_SESSION_ID_COOKIE) != null
        ? prefs.getString(KEY_SESSION_ID_COOKIE, DEFAULT_SESSION_ID_COOKIE)
        : DEFAULT_SESSION_ID_COOKIE;
  }

  /**
   * Sets the session ID cookie in SharedPreferences. This cookie is used
   * to maintain authenticated session state across application restarts.
   *
   * @param value The session ID cookie string to store.
   * @see #getSessionIdCookie()
   */
  public void setSessionIdCookie(String value) {
    prefs.edit().putString(KEY_SESSION_ID_COOKIE, value).apply();
  }

  /**
   * Clears all developer bypass preferences from SharedPreferences.
   * This method removes all previously set developer bypass values including
   * service provider code, local ISO code, local country name, country code,
   * and the developer flag itself. After calling this method, the application
   * will revert to normal (non-developer) mode for region detection.
   *
   * <p>This is typically used when the user exits developer mode or when
   * testing requires the app to return to standard behavior.
   *
   * @see #applyDeveloperBypass()
   * @see SharedPreferences.Editor#remove(String)
   */
  public void clearDeveloperBypass() {
    prefs.edit()
        .remove(KEY_SP_CODE)
        .remove(KEY_LOCAL_ISO)
        .remove(KEY_LOCAL_COUNTRY)
        .remove(KEY_COUNTRY_CODE)
        .putBoolean(KEY_IS_DEVELOPER, false)
        .apply();
  }

  /**
   * Applies developer bypass preferences to simulate a specific region or
   * service provider for testing purposes. This method sets fixed values for
   * service provider code, local ISO code, country name, and country code,
   * and enables the developer flag.
   *
   * <p>The bypass values are:
   * <ul>
   * <li>Service Provider Code: "40401"</li>
   * <li>Local ISO: "in" (India)</li>
   * <li>Local Country: "India"</li>
   * <li>Country Code: "91"</li>
   * <li>Developer Flag: true</li>
   * </ul>
   *
   * <p>This is useful for testing region-specific features without physically
   * changing the device's location or network settings.
   *
   * @see #clearDeveloperBypass()
   * @see SharedPreferences.Editor#putString(String, String)
   */
  public void applyDeveloperBypass() {
    prefs.edit()
        .putString(KEY_SP_CODE, "40401")
        .putString(KEY_LOCAL_ISO, "in")
        .putString(KEY_LOCAL_COUNTRY, "India")
        .putString(KEY_COUNTRY_CODE, "91")
        .putBoolean(KEY_IS_DEVELOPER, true)
        .apply();
  }
}
