package coreUtils.library.process;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.telephony.TelephonyManager;

import com.tubeaio.R;

import java.util.Locale;
import java.util.TimeZone;

import coreUtils.library.strings.StringHelper;

public final class HardwareProvider {

  private HardwareProvider() {}

  public static float getDeviceScreenDensity(Context context) {
    return context.getResources().getDisplayMetrics().density;
  }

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

    return StringHelper.getText(R.string.unknown);
  }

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
