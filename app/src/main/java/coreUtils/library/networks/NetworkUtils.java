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
import android.webkit.URLUtil;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.util.ArrayList;
import java.util.List;

import coreUtils.base.BaseApplication;
import coreUtils.library.process.LoggerUtils;

public final class NetworkUtils {

  private static final LoggerUtils logger = LoggerUtils.from(NetworkUtils.class);

  private NetworkUtils() {}

  public static boolean isInternetConnected() {
    HttpURLConnection connection = null;

    try {
      URL url = new URL("https://www.google.com");
      connection = (HttpURLConnection) url.openConnection();

      connection.setRequestMethod("GET");
      connection.setConnectTimeout(3000);
      connection.setReadTimeout(5000);
      connection.connect();

      return connection.getResponseCode() == HttpURLConnection.HTTP_OK;

    } catch (Exception error) {
      logger.error(error);
      return false;

    } finally {
      if (connection != null) {
        connection.disconnect();
      }
    }
  }

  public static boolean isNetworkAvailable() {
    Context context = BaseApplication.getInstance();
    Object systemService = context.getSystemService(Context.CONNECTIVITY_SERVICE);
    ConnectivityManager connectivityManager = (ConnectivityManager) systemService;
    if (connectivityManager == null) return false;
    Network activeNetwork = connectivityManager.getActiveNetwork();
    NetworkCapabilities capabilities = connectivityManager.
        getNetworkCapabilities(activeNetwork);

    return capabilities != null &&
        (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR));
  }

  public static boolean isWifiEnabled() {
    BaseApplication appContext = BaseApplication.getInstance();
    Object wifiService = appContext.getSystemService(Context.WIFI_SERVICE);
    WifiManager wifiManager = (WifiManager) wifiService;
    return wifiManager.isWifiEnabled();
  }

  @Nullable
  public static String getMimeTypeFromUrl(@NonNull String url) {
    String fileExtension = MimeTypeMap.getFileExtensionFromUrl(url);
    if (fileExtension != null) {
      String normalizedExtension = fileExtension.toLowerCase();
      return getSingleton().getMimeTypeFromExtension(normalizedExtension);
    }
    return null;
  }

  public static String getOriginalUrlFromRedirectedUrl(String fileURL) throws IOException {
    if (fileURL == null) throw new IOException("URL is null");
    URLConnection urlConnection = new URL(fileURL).openConnection();
    HttpURLConnection connection = (HttpURLConnection) urlConnection;
    connection.setInstanceFollowRedirects(false);
    connection.connect();
    int responseCode = connection.getResponseCode();
    if (responseCode >= 300 && responseCode < 400) {
      String originalUrl = connection.getHeaderField("Location");
      if (originalUrl != null) return originalUrl;
    }
    return fileURL;
  }

  @Nullable
  public static String getServiceProvider() {
    BaseApplication appContext = BaseApplication.getInstance();
    Object telephonyService = appContext.getSystemService(Context.TELEPHONY_SERVICE);
    TelephonyManager manager = (TelephonyManager) telephonyService;
    if (manager != null) return manager.getNetworkOperatorName();
    else return null;
  }

  public static boolean isUrlAccessible(@NonNull String urlString) {
    try {
      URLConnection urlConnection = new URL(urlString).openConnection();
      HttpURLConnection connection = (HttpURLConnection) urlConnection;
      connection.setRequestMethod("HEAD");
      int responseCode = connection.getResponseCode();
      return responseCode == HttpURLConnection.HTTP_OK;
    } catch (Throwable error) {
      logger.error("Error found while checking URL accessibility:", error);
      return false;
    }
  }

  public static String normalizeUrl(@NonNull String url) {
    if (!url.endsWith("/") && URLUtil.isValidUrl(url)) {
      return url.replaceAll("/$", "") + "/";
    }
    return url;
  }

  public static String[] extractUniqueDomains(@NonNull String[] urls) {
    List<String> uniqueDomains = new ArrayList<>();
    for (String url : urls) {
      String domain = Uri.parse(url).getHost();
      if (domain != null && !uniqueDomains.contains(domain)) {
        uniqueDomains.add(domain);
      }
    }
    return uniqueDomains.toArray(new String[0]);
  }
}
