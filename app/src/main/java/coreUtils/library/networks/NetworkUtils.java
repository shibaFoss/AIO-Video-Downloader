package coreUtils.library.networks;

import static android.webkit.MimeTypeMap.getSingleton;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.telephony.TelephonyManager;
import android.webkit.MimeTypeMap;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

import coreUtils.base.BaseApplication;
import coreUtils.library.process.LogSanitizer;
import coreUtils.library.process.LoggerUtils;

public final class NetworkUtils {

  private static final LoggerUtils logger = LoggerUtils.from(NetworkUtils.class);
  private static final int CONNECTIVITY_CONNECT_TIMEOUT_MS = 3000;
  private static final int CONNECTIVITY_READ_TIMEOUT_MS = 5000;

  private NetworkUtils() {}

  public static boolean isInternetConnected() {
    HttpURLConnection connection = null;
    try {
      URL url = new URL("https://www.google.com");
      connection = (HttpURLConnection) url.openConnection();
      connection.setRequestMethod("HEAD");
      connection.setConnectTimeout(CONNECTIVITY_CONNECT_TIMEOUT_MS);
      connection.setReadTimeout(CONNECTIVITY_READ_TIMEOUT_MS);
      connection.connect();
      int code = connection.getResponseCode();
      return code >= HttpURLConnection.HTTP_OK && code < HttpURLConnection.HTTP_MULT_CHOICE;
    } catch (Exception error) {
      logger.error("Error checking internet connection:", error);
      return false;
    } finally {
      if (connection != null) {
        connection.disconnect();
      }
    }
  }

  public static boolean isNetworkAvailable() {
    Context context = BaseApplication.getInstance();
    if (context == null) return false;
    Object systemService = context.getSystemService(Context.CONNECTIVITY_SERVICE);
    if (!(systemService instanceof ConnectivityManager)) return false;
    ConnectivityManager connectivityManager = (ConnectivityManager) systemService;
    Network activeNetwork = connectivityManager.getActiveNetwork();
    if (activeNetwork == null) return false;
    NetworkCapabilities capabilities =
        connectivityManager.getNetworkCapabilities(activeNetwork);
    if (capabilities == null) return false;
    if (!capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
      return false;
    }
    return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        || capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
        || capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        || capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
  }

  public static boolean isWifiEnabled() {
    Context appContext = BaseApplication.getInstance();
    if (appContext == null) return false;
    Object wifiService = appContext.getSystemService(Context.WIFI_SERVICE);
    if (!(wifiService instanceof WifiManager)) return false;
    return ((WifiManager) wifiService).isWifiEnabled();
  }

  @Nullable
  public static String getMimeTypeFromUrl(@NonNull String url) {
    if (url == null || url.isEmpty()) return null;
    String fileExtension = MimeTypeMap.getFileExtensionFromUrl(url);
    if (fileExtension == null || fileExtension.isEmpty()) {
      String path = Uri.parse(url).getPath();
      if (path != null) {
        int lastSlash = path.lastIndexOf('/');
        String fileName = lastSlash >= 0 ? path.substring(lastSlash + 1) : path;
        int lastDot = fileName.lastIndexOf('.');
        if (lastDot >= 0 && lastDot < fileName.length() - 1) {
          fileExtension = fileName.substring(lastDot + 1);
        }
      }
    }
    if (fileExtension == null || fileExtension.isEmpty()) return null;
    return getSingleton().getMimeTypeFromExtension(fileExtension.toLowerCase(Locale.ROOT));
  }

  @NonNull
  public static String getOriginalUrlFromRedirectedUrl(String fileURL) throws IOException {
    if (fileURL == null || fileURL.trim().isEmpty()) {
      throw new IOException("URL is null or empty");
    }
    String resolved = URLUtility.resolveRedirectChain(fileURL, true);
    if (resolved == null) {
      throw new IOException("Failed to resolve URL: " + LogSanitizer.redactUrl(fileURL));
    }
    return resolved;
  }

  @Nullable
  public static String getServiceProvider() {
    Context appContext = BaseApplication.getInstance();
    if (appContext == null) return null;
    Object telephonyService = appContext.getSystemService(Context.TELEPHONY_SERVICE);
    if (!(telephonyService instanceof TelephonyManager)) return null;
    String operatorName = ((TelephonyManager) telephonyService).getNetworkOperatorName();
    return (operatorName == null || operatorName.isEmpty()) ? null : operatorName;
  }

  public static boolean isUrlAccessible(@NonNull String urlString) {
    return URLUtility.isUrlAccessible(urlString);
  }

  @NonNull
  public static String normalizeUrl(@NonNull String url) {
    return URLUtility.normalizeUrl(url);
  }

  @NonNull
  public static String[] extractUniqueDomains(@NonNull String[] urls) {
    if (urls == null || urls.length == 0) return new String[0];
    Set<String> uniqueDomains = new LinkedHashSet<>();
    for (String url : urls) {
      if (url == null || url.trim().isEmpty()) continue;
      String domain = Uri.parse(url).getHost();
      if (domain != null && !domain.isEmpty()) {
        uniqueDomains.add(domain.toLowerCase(Locale.ROOT));
      }
    }
    return uniqueDomains.toArray(new String[0]);
  }
}
