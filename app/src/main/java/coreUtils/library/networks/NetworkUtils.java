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

/**
 * Utility class providing network-related helper methods for checking connectivity,
 * URL validation, MIME type resolution, and network information retrieval.
 *
 * <p><strong>Core features:</strong>
 * <ul>
 * <li>Internet connectivity checks with actual HTTP request verification.</li>
 * <li>Network availability detection (Wi-Fi and cellular).</li>
 * <li>Wi-Fi enabled status checking.</li>
 * <li>URL accessibility validation via HEAD requests.</li>
 * <li>MIME type resolution from file extensions.</li>
 * <li>URL normalization and redirect resolution.</li>
 * <li>Carrier/ISP information retrieval.</li>
 * <li>Unique domain extraction from URLs.</li>
 * </ul>
 *
 * <p>All methods are static and can be used throughout the application.
 * Network operations should be performed on background threads to avoid
 * blocking the UI thread.
 *
 * @see ConnectivityManager
 * @see WifiManager
 * @see TelephonyManager
 * @see HttpURLConnection
 * @see MimeTypeMap
 */
public final class NetworkUtils {

  private static final LoggerUtils logger = LoggerUtils.from(NetworkUtils.class);

  private NetworkUtils() {}

  /**
   * Checks for actual internet connectivity by attempting a GET request to a
   * well-known, reliable host (google.com). This method goes beyond simply
   * checking network availability and verifies that the device can reach the
   * internet and receive a successful HTTP response.
   *
   * <p>The connection is configured with a 3-second connect timeout and a
   * 5-second read timeout to avoid blocking the calling thread for too long.
   * This method should be called on a background thread to prevent UI freezes.
   *
   * <p>Note: This method makes a network request and should not be called on
   * the main thread without proper threading (AsyncTask, ThreadTask, etc.).
   *
   * @return {@code true} if the internet connection is active and responsive,
   * {@code false} otherwise (network unavailable, timeout, or error).
   * @see HttpURLConnection
   */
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

  /**
   * Checks whether the device has an active network connection (Wi-Fi or cellular).
   * This method uses the ConnectivityManager to get the active network and verifies
   * that it has either Wi-Fi or cellular transport capability.
   *
   * <p>This is useful for checking network availability before performing network
   * operations, allowing the app to show appropriate error messages or fallback
   * behavior when offline.
   *
   * @return {@code true} if Wi-Fi or cellular network is available and active,
   * {@code false} otherwise.
   * @see ConnectivityManager#getActiveNetwork()
   * @see NetworkCapabilities
   */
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

  /**
   * Checks whether Wi-Fi is currently enabled on the device. This method retrieves
   * the WifiManager system service and returns the current Wi-Fi state.
   *
   * <p>Note that Wi-Fi being enabled does not necessarily mean it is connected
   * to a network or has internet access. Use {@link #isNetworkAvailable()} to
   * check active connectivity.
   *
   * @return {@code true} if Wi-Fi is enabled, {@code false} otherwise.
   * @see WifiManager#isWifiEnabled()
   */
  public static boolean isWifiEnabled() {
    BaseApplication appContext = BaseApplication.getInstance();
    Object wifiService = appContext.getSystemService(Context.WIFI_SERVICE);
    WifiManager wifiManager = (WifiManager) wifiService;
    return wifiManager.isWifiEnabled();
  }

  /**
   * Retrieves the MIME type for a given URL based on its file extension.
   * This method extracts the file extension from the URL using
   * {@link MimeTypeMap#getFileExtensionFromUrl(String)}, then looks up the corresponding
   * MIME type from the system's MIME type mapping.
   *
   * <p>This is useful for determining content types before downloading or processing
   * files, allowing appropriate handling based on media type.
   *
   * @param url The URL containing the file extension. Must not be null.
   * @return The MIME type string (e.g., "image/png", "video/mp4"), or {@code null}
   * if the extension is unknown or cannot be resolved.
   * @see MimeTypeMap
   */
  @Nullable
  public static String getMimeTypeFromUrl(@NonNull String url) {
    String fileExtension = MimeTypeMap.getFileExtensionFromUrl(url);
    if (fileExtension != null) {
      String normalizedExtension = fileExtension.toLowerCase();
      return getSingleton().getMimeTypeFromExtension(normalizedExtension);
    }
    return null;
  }

  /**
   * Retrieves the original URL from a redirect response by following HTTP redirects
   * manually. This method sends a HEAD request with redirect following disabled,
   * then checks if the response status code is in the 3xx range and extracts the
   * "Location" header to find the redirect target.
   *
   * <p>This is useful for obtaining the final destination URL when dealing with
   * shortened links or CDN URLs that perform redirects for content distribution.
   *
   * @param fileURL The URL to check for redirects. Must not be null.
   * @return The original URL from the "Location" header, or the original {@code fileURL}
   * if no redirect is present.
   * @throws IOException If the URL is null or a network error occurs.
   */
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

  /**
   * Retrieves the name of the current network service provider (carrier) using the
   * {@link TelephonyManager}. This method returns the carrier name as a string,
   * which can be used for analytics, region-specific features, or debugging.
   *
   * <p>This method requires the {@link android.Manifest.permission#READ_PHONE_STATE}
   * permission to be declared in the manifest.
   *
   * @return The network operator name (carrier name), or {@code null} if the
   * telephony service is unavailable or the permission is missing.
   * @see TelephonyManager#getNetworkOperatorName()
   */
  @Nullable
  public static String getServiceProvider() {
    BaseApplication appContext = BaseApplication.getInstance();
    Object telephonyService = appContext.getSystemService(Context.TELEPHONY_SERVICE);
    TelephonyManager manager = (TelephonyManager) telephonyService;
    if (manager != null) return manager.getNetworkOperatorName();
    else return null;
  }

  /**
   * Checks whether a given URL is accessible by performing an HTTP HEAD request.
   * This method attempts to open a connection to the specified URL and verifies
   * that the server responds with an HTTP 200 OK status code.
   *
   * <p>The HEAD method is used instead of GET to minimize bandwidth usage, as
   * only the response headers are requested. This is suitable for checking
   * URL validity without downloading the full content.
   *
   * @param urlString The URL to check for accessibility. Must not be null.
   * @return {@code true} if the URL returns HTTP 200 OK, {@code false} otherwise.
   */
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

  /**
   * Normalizes a URL by ensuring it ends with a trailing slash. This is useful
   * for constructing consistent URL paths when combining with relative paths.
   *
   * <p>The method first validates the URL using {@link URLUtil#isValidUrl(String)}
   * to ensure it is well-formed. If the URL is valid and does not end with a slash,
   * any existing trailing slash is removed and then re-added to ensure a single slash.
   *
   * @param url The URL to normalize. Must not be null.
   * @return The normalized URL ending with a trailing slash, or the original
   * URL if it is invalid.
   */
  public static String normalizeUrl(@NonNull String url) {
    if (!url.endsWith("/") && URLUtil.isValidUrl(url)) {
      return url.replaceAll("/$", "") + "/";
    }
    return url;
  }

  /**
   * Extracts unique domain names from an array of URLs. This method parses each
   * URL using {@link Uri#parse(String)} and retrieves the host component, then
   * deduplicates the results to return a list of unique domains.
   *
   * <p>This is useful for grouping requests by domain, identifying cross-origin
   * requests, or analyzing network traffic patterns.
   *
   * @param urls An array of URL strings to process. Must not be null.
   * @return An array of unique domain name strings. May be empty if no valid
   * domains are found.
   */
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
