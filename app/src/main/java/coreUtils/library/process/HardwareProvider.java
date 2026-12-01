package coreUtils.library.process;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.telephony.TelephonyManager;
import android.util.DisplayMetrics;

import com.nextgen.R;

import java.util.Locale;
import java.util.TimeZone;

import coreUtils.library.networks.NetworkUtils;
import coreUtils.library.strings.StringHelper;

/**
 * Utility class for retrieving hardware and system information about the device.
 * This class provides methods to access device identification, screen density,
 * country detection, network connectivity status, and phone number normalization.
 *
 * <p><strong>Core features:</strong>
 * <ul>
 * <li>Device country detection via network, SIM, locale, and timezone.</li>
 * <li>Screen density retrieval (float value and DPI category string).</li>
 * <li>Device manufacturer and model name formatting.</li>
 * <li>Indian phone number normalization.</li>
 * <li>Network connectivity status checking.</li>
 * <li>Active internet connection detection.</li>
 * </ul>
 *
 * <p>All methods are static and can be used throughout the application without
 * instance creation. Telephony and connectivity services require appropriate
 * permissions to be declared in the manifest.
 *
 * @see TelephonyManager
 * @see ConnectivityManager
 * @see Build
 * @see DisplayMetrics
 */
public final class HardwareProvider {

  private HardwareProvider() {}

  /**
   * Returns the device screen density multiplier. This value represents the
   * scale factor for converting dp (density-independent pixels) to actual
   * screen pixels. A density of 1.0 corresponds to mdpi (160 dpi), 2.0 to
   * xhdpi (320 dpi), 3.0 to xxhdpi (480 dpi), etc.
   *
   * <p><strong>Common density values:</strong>
   * <ul>
   * <li>ldpi → 0.75</li>
   * <li>mdpi → 1.0</li>
   * <li>hdpi → 1.5</li>
   * <li>xhdpi → 2.0</li>
   * <li>xxhdpi → 3.0</li>
   * <li>xxxhdpi → 4.0</li>
   * </ul>
   *
   * @param context The application context used to access display metrics.
   * @return The screen density multiplier (e.g., 1.5, 2.0, 3.0).
   * @see DisplayMetrics#density
   */
  public static float getDeviceScreenDensity(Context context) {
    return context.getResources().getDisplayMetrics().density;
  }

  /**
   * Returns the device screen density as a standardized DPI category string.
   * This method maps the display density to Android's density qualifier names
   * (xxxhdpi, xxhdpi, xhdpi, hdpi, mdpi, ldpi).
   *
   * <p><strong>Mapping:</strong>
   * <ul>
   * <li>density ≥ 4.0 → "xxxhdpi" (4x)</li>
   * <li>density ≥ 3.0 → "xxhdpi" (3x)</li>
   * <li>density ≥ 2.0 → "xhdpi" (2x)</li>
   * <li>density ≥ 1.5 → "hdpi" (1.5x)</li>
   * <li>density ≥ 1.0 → "mdpi" (1x)</li>
   * <li>density < 1.0 → "ldpi" (0.75x)</li>
   * </ul>
   *
   * @param context The application context used to access display metrics.
   * @return The density category string (e.g., "xxhdpi").
   */
  public static String getDeviceScreenDensityInFormat(Context context) {
    float density = context.getResources().getDisplayMetrics().density;

    if (density >= 4.0f) {
      return "xxxhdpi";
    } else if (density >= 3.0f) {
      return "xxhdpi";
    } else if (density >= 2.0f) {
      return "xhdpi";
    } else if (density >= 1.5f) {
      return "hdpi";
    } else if (density >= 1.0f) {
      return "mdpi";
    } else {
      return "ldpi";
    }
  }

  /**
   * Returns the device manufacturer and model name in a properly formatted string.
   * This method combines the manufacturer and model names, capitalizing the first
   * letter of the result.
   *
   * <p>If the model name already starts with the manufacturer name, only the
   * model name is returned (e.g., "Samsung Galaxy S21"). Otherwise, both are
   * combined (e.g., "OnePlus 9 Pro").
   *
   * @return The formatted manufacturer and model name, or an empty string
   * if capitalization fails.
   */
  public static String getDeviceManufactureModelName() {
    String manufacturer = Build.MANUFACTURER;
    String model = Build.MODEL;

    String name;
    String manufacturerName = manufacturer.toLowerCase(Locale.ROOT);
    if (model.toLowerCase(Locale.ROOT).startsWith(manufacturerName)) {
      name = model;
    } else {
      name = manufacturer + " " + model;
    }

    String capitalized = StringHelper.capitalizeFirstLetter(name);
    return capitalized != null ? capitalized : "";
  }

  /**
   * Checks whether the device has an active internet connection using the
   * ConnectivityManager. This method verifies that the device is connected to
   * Wi-Fi, cellular, Ethernet, or Bluetooth network with active transport.
   *
   * <p>Unlike {@link NetworkUtils#isInternetConnected()} which performs an
   * actual HTTP request to Google, this method only checks for network
   * availability and does not verify end-to-end internet connectivity.
   *
   * @param context The application context used to access connectivity service.
   * @return {@code true} if the device is connected to a network,
   * {@code false} otherwise.
   * @see ConnectivityManager#getActiveNetwork()
   * @see NetworkCapabilities
   */
  public static boolean isDeviceConnectedToInternet(Context context) {
    Context applicationContext = context.getApplicationContext();
    Object systemService = applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE);
    ConnectivityManager connectivityManager = (ConnectivityManager) systemService;
    if (connectivityManager == null) return false;

    Network network = connectivityManager.getActiveNetwork();
    if (network == null) return false;

    NetworkCapabilities capabilities =
        connectivityManager.getNetworkCapabilities(network);
    if (capabilities == null) return false;

    return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        || capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
        || capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        || capabilities.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH);
  }

  /**
   * Retrieves the user's country code from the system locale or SIM card.
   * This method first attempts to get the country from the default locale,
   * falling back to the SIM card's country ISO if locale is empty.
   *
   * <p>The country code is returned in uppercase (e.g., "IN", "US", "GB").
   * If no country information is available, returns the string "Unknown".
   *
   * @param context The application context used to access telephony services.
   * @return The country code in uppercase, or "Unknown" if unavailable.
   * @see Locale#getDefault()
   * @see TelephonyManager#getSimCountryIso()
   */
  public static String getDeviceUserCountry(Context context) {
    String localeCountry = Locale.getDefault().getCountry();
    if (!localeCountry.isEmpty()) return localeCountry;
    Context applicationContext = context.getApplicationContext();

    TelephonyManager tm = (TelephonyManager)
        applicationContext.getSystemService(Context.TELEPHONY_SERVICE);

    if (tm != null) {
      String simCountry = tm.getSimCountryIso();
      if (simCountry != null && !simCountry.isEmpty()) {
        return simCountry.toUpperCase(Locale.getDefault());
      }
    }

    return StringHelper.getText(R.string.label_unknown);
  }

  /**
   * Determines whether the user is located in India based on network information,
   * SIM card country, system locale, and timezone. This method checks multiple
   * sources to provide a reliable location detection.
   *
   * <p><strong>Detection sources (in order):</strong>
   * <ol>
   * <li>Network country ISO (cellular network location).</li>
   * <li>SIM card country ISO (carrier origin).</li>
   * <li>System default locale country.</li>
   * <li>Device timezone (checks for "Asia/Kolkata").</li>
   * </ol>
   *
   * <p>The method returns {@code true} if any of the sources indicate India.
   *
   * @param context The application context used to access telephony services.
   * @return {@code true} if the user is determined to be in India,
   * {@code false} otherwise.
   * @see TelephonyManager#getNetworkCountryIso()
   * @see TelephonyManager#getSimCountryIso()
   */
  public static boolean isUserFromIndia(Context context) {
    final String indiaCode = "in";
    Context applicationContext = context.getApplicationContext();
    String telephonyService = Context.TELEPHONY_SERVICE;
    Object systemService = applicationContext.getSystemService(telephonyService);
    TelephonyManager tm = (TelephonyManager) systemService;

    if (tm != null) {
      String networkCountry = tm.getNetworkCountryIso();
      String simCountry = tm.getSimCountryIso();

      if (networkCountry != null) {
        if (networkCountry.equalsIgnoreCase(indiaCode)) return true;
      }

      if (simCountry != null) {
        if (simCountry.equalsIgnoreCase(indiaCode)) return true;
      }
    }

    String country = Locale.getDefault().getCountry();
    if (country.equalsIgnoreCase(indiaCode)) return true;

    return TimeZone.getDefault().getID()
        .equalsIgnoreCase("Asia/Kolkata");
  }

  /**
   * Normalizes an Indian phone number by extracting only digits and removing
   * country codes and leading zeros. This method handles common Indian phone
   * number formats to produce a standard 10-digit number.
   *
   * <p><strong>Normalization rules:</strong>
   * <ul>
   * <li>If the number starts with "91" and is 12 digits long → removes "91".</li>
   * <li>If the number starts with "0" and is 11 digits long → removes the leading zero.</li>
   * <li>Otherwise, returns the extracted digits as-is.</li>
   * </ul>
   *
   * <p>Examples:
   * <ul>
   * <li>"+91 9876543210" → "9876543210"</li>
   * <li>"919876543210" → "9876543210"</li>
   * <li>"09876543210" → "9876543210"</li>
   * <li>"9876543210" → "9876543210"</li>
   * </ul>
   *
   * @param phoneNumber The raw phone number string.
   * @return The normalized 10-digit number, or an empty string if the input is null.
   */
  public static String normalizeIndianNumber(String phoneNumber) {
    if (phoneNumber == null) return "";
    StringBuilder digitsBuilder = new StringBuilder();

    for (char c : phoneNumber.toCharArray()) {
      if (Character.isDigit(c)) digitsBuilder.append(c);
    }

    String digits = digitsBuilder.toString();
    if (digits.length() == 12 && digits.startsWith("91")) {
      return digits.substring(2);
    } else if (digits.length() == 11 && digits.startsWith("0")) {
      return digits.substring(1);
    }

    return digits;
  }
}