package coreUtils.library.networks;

import static java.nio.charset.StandardCharsets.UTF_8;

import android.os.Build;
import android.util.Patterns;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import coreUtils.library.process.LogSanitizer;
import coreUtils.library.process.LoggerUtils;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public final class URLUtility {

  public static final String CONTENT_DISPOSITION = "Content-Disposition";
  public static final String ACCEPT_RANGES = "Accept-Ranges";
  public static final String BYTES = "bytes";
  public static final String LAST_MODIFIED = "Last-Modified";
  public static final String E_TAG = "ETag";
  public static final String HEAD = "HEAD";
  public static final String CONTENT_LENGTH = "Content-Length";
  public static final List<String> APP_DEFAULT_MOBILE_AGENTS =
      List.of("Mozilla/5.0 (iPhone; CPU iPhone OS 18_7_8 like Mac OS X) AppleWebKit/605.1.15 (KHTML, " +
              "like Gecko) Version/26.0 Mobile/15E148 Safari/604.1",
          "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) " +
              "Chrome/150.0.0.0 Mobile Safari/537.36",
          "Mozilla/5.0 (Android 16; Mobile; rv:152.0) Gecko/152.0 Firefox/152.0");
  public static final String APP_ALL_MEDIA_TYPES =
      "text/html,application/xhtml+xml,application/xml;q=0.9," +
          "image/webp,image/apng,image/avif,image/jpeg,image/png,image/gif,image/svg+xml,image/*," +
          "*/*;q=0.8";

  private static final LoggerUtils logger = LoggerUtils.from(URLUtility.class);
  private static final int DEFAULT_CONNECT_TIMEOUT_MS = 5000;
  private static final int DEFAULT_READ_TIMEOUT_MS = 5000;
  private static final int MAX_REDIRECTS = 5;
  private static final Pattern DOMAIN_PATTERN = Pattern.compile(
      "^(?=.{1,253}$)([a-zA-Z0-9]([a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?\\.)+[a-zA-Z]{2,63}$");
  private static final Pattern EMAIL_LOCAL_PATTERN =
      Pattern.compile("^[A-Za-z0-9._%+-]+$");
  private static final Pattern SCHEME_AND_WWW_PATTERN =
      Pattern.compile("(?i)^(https?://)?(www\\.)?");
  private static final Pattern HOST_WWW_PATTERN =
      Pattern.compile("(?i)^((?:https?://)?)www\\.");

  private URLUtility() {}

  public static boolean isValidURL(@Nullable String url) {
    if (url == null || url.trim().isEmpty()) return false;
    try {
      URL parsed = new URL(url);
      URI uri = parsed.toURI();
      return uri.getScheme() != null
          && parsed.getHost() != null
          && !parsed.getHost().isEmpty();
    } catch (Exception error) {
      return false;
    }
  }

  @Nullable
  public static String getFileNameFromURL(@NonNull String urlString) {
    if (urlString == null || urlString.isEmpty()) return null;
    try {
      URL url = new URL(urlString);
      String filePath = url.getPath();
      int lastSlashIndex = filePath.lastIndexOf('/');
      if (lastSlashIndex == -1) return filePath;
      return filePath.substring(lastSlashIndex + 1);
    } catch (Exception error) {
      logger.error("Error getting file name from url: " +
          LogSanitizer.redactUrl(urlString), error);
      return null;
    }
  }

  public static boolean isValidDomain(@Nullable String domain) {
    if (domain == null || domain.isEmpty()) return false;
    return DOMAIN_PATTERN.matcher(domain).matches();
  }

  @Nullable
  public static String ensureHttps(@NonNull String url) {
    if (url == null) return null;
    String trimmed = url.trim();
    if (trimmed.isEmpty()) return null;
    int schemeIndex = trimmed.indexOf("://");
    if (schemeIndex >= 0) {
      String scheme = trimmed.substring(0, schemeIndex).toLowerCase(Locale.ROOT);
      if (!"http".equals(scheme) && !"https".equals(scheme)) return null;
    }
    String naked = SCHEME_AND_WWW_PATTERN.matcher(trimmed).replaceFirst("");
    int hostEnd = naked.length();
    for (int i = 0; i < naked.length(); i++) {
      char c = naked.charAt(i);
      if (c == '/' || c == '?' || c == '#' || c == ':') {
        hostEnd = i;
        break;
      }
    }
    String host = naked.substring(0, hostEnd);
    if (!isValidDomain(host)) return null;
    return "https://" + naked;
  }

  public static boolean isUrlAccessible(@NonNull String urlString) {
    if (!isValidURL(urlString)) return false;
    HttpURLConnection connection = null;
    try {
      connection = openConnection(urlString, HEAD,
          DEFAULT_CONNECT_TIMEOUT_MS, DEFAULT_READ_TIMEOUT_MS);
      int responseCode = connection.getResponseCode();
      return responseCode >= HttpURLConnection.HTTP_OK && responseCode < 400;
    } catch (Exception error) {
      logger.error("Error checking url accessibility: " +
          LogSanitizer.redactUrl(urlString), error);
      return false;
    } finally {
      if (connection != null) {
        connection.disconnect();
      }
    }
  }

  @NonNull
  public static String[] extractLinks(@NonNull String text) {
    if (text == null || text.isEmpty()) return new String[0];
    List<String> links = new ArrayList<>();
    Matcher matcher = Patterns.WEB_URL.matcher(text);
    while (matcher.find()) {
      links.add(matcher.group());
    }
    return links.toArray(new String[0]);
  }

  public static long getFileSizeFromUrl(@NonNull URL url) {
    if (url == null) return -1L;
    HttpURLConnection connection = null;
    try {
      connection = (HttpURLConnection) url.openConnection();
      connection.setRequestMethod(HEAD);
      connection.setConnectTimeout(DEFAULT_CONNECT_TIMEOUT_MS);
      connection.setReadTimeout(DEFAULT_READ_TIMEOUT_MS);
      connection.connect();
      int code = connection.getResponseCode();
      if (code < HttpURLConnection.HTTP_OK || code >= HttpURLConnection.HTTP_MULT_CHOICE) {
        return -1L;
      }
      return connection.getContentLengthLong();
    } catch (IOException error) {
      logger.error("Error getting file size from url: " +
          LogSanitizer.redactUrl(url.toString()), error);
      return -1L;
    } finally {
      if (connection != null) {
        connection.disconnect();
      }
    }
  }

  public static long getFileSizeFromURL_OkHttp(@NonNull URL url) {
    if (url == null) return -1L;
    OkHttpClient client = HttpClientProvider.getOkHttpClient(15, 20);
    return fetchFileSize(client, url.toString());
  }

  public static boolean supportsMultipartDownload(
      @NonNull String fileUrl) throws IOException {
    if (fileUrl == null || fileUrl.isEmpty()) return false;
    HttpURLConnection connection = null;
    try {
      connection = openConnection(fileUrl, HEAD,
          DEFAULT_CONNECT_TIMEOUT_MS, DEFAULT_READ_TIMEOUT_MS);
      int code = connection.getResponseCode();
      if (code < HttpURLConnection.HTTP_OK || code >= HttpURLConnection.HTTP_MULT_CHOICE) {
        return false;
      }
      String acceptRanges = connection.getHeaderField(ACCEPT_RANGES);
      return acceptRanges != null && BYTES.equalsIgnoreCase(acceptRanges.trim());
    } finally {
      if (connection != null) {
        connection.disconnect();
      }
    }
  }

  public static boolean supportsResumableDownload(
      @NonNull String fileUrl) throws IOException {
    if (fileUrl == null || fileUrl.isEmpty()) return false;
    HttpURLConnection connection = null;
    try {
      connection = openConnection(fileUrl, HEAD,
          DEFAULT_CONNECT_TIMEOUT_MS, DEFAULT_READ_TIMEOUT_MS);
      int code = connection.getResponseCode();
      if (code < HttpURLConnection.HTTP_OK || code >= HttpURLConnection.HTTP_MULT_CHOICE) {
        return false;
      }
      String acceptRanges = connection.getHeaderField(ACCEPT_RANGES);
      String eTag = connection.getHeaderField(E_TAG);
      String lastModified = connection.getHeaderField(LAST_MODIFIED);
      return (acceptRanges != null && BYTES.equalsIgnoreCase(acceptRanges.trim()))
          || eTag != null
          || lastModified != null;
    } finally {
      if (connection != null) {
        connection.disconnect();
      }
    }
  }

  @NonNull
  public static String normalizeUrl(@NonNull String url) {
    if (url == null || url.isEmpty()) return "";
    try {
      URI uri = new URI(url);
      if (uri.getScheme() == null || uri.getHost() == null) return url;
      String path = uri.getRawPath();
      if ((path == null || path.isEmpty())
          && uri.getRawQuery() == null
          && uri.getRawFragment() == null
          && !url.endsWith("/")) {
        return url + "/";
      }
      return url;
    } catch (Exception error) {
      return url;
    }
  }

  @NonNull
  public static String extractDomainName(@NonNull String url) {
    if (url == null || url.isEmpty()) return "";
    try {
      String host = new URL(url).getHost();
      return host != null ? host : "";
    } catch (Exception error) {
      logger.error("Error extracting domain name from url: " +
          LogSanitizer.redactUrl(url), error);
      return "";
    }
  }

  @NonNull
  public static String appendPath(@NonNull String baseUrl, @NonNull String path) {
    if (baseUrl == null) return path != null ? path : "";
    if (path == null || path.isEmpty()) return baseUrl;
    if (baseUrl.endsWith("/") && path.startsWith("/")) {
      return baseUrl + path.substring(1);
    }
    if (!baseUrl.endsWith("/") && !path.startsWith("/")) {
      return baseUrl + "/" + path;
    }
    return baseUrl + path;
  }

  @NonNull
  public static String removeQueryParams(@NonNull String url) {
    if (url == null || url.isEmpty()) return "";
    try {
      URI uri = new URI(url);
      if (uri.getScheme() == null || uri.getHost() == null) return url;
      StringBuilder rebuilt = new StringBuilder();
      rebuilt.append(uri.getScheme()).append("://").append(uri.getHost());
      if (uri.getPort() != -1) {
        rebuilt.append(':').append(uri.getPort());
      }
      if (uri.getRawPath() != null) {
        rebuilt.append(uri.getRawPath());
      }
      return rebuilt.toString();
    } catch (Exception error) {
      logger.error("Error removing query params from url: " +
          LogSanitizer.redactUrl(url), error);
      return "";
    }
  }

  @NonNull
  public static String addQueryParam(@NonNull String url, @NonNull String param,
                                     @NonNull String value, boolean encode) {
    if (url == null || param == null || value == null) {
      return url != null ? url : "";
    }
    try {
      int hashIndex = url.indexOf('#');
      String basePart = hashIndex >= 0 ? url.substring(0, hashIndex) : url;
      String fragmentPart = hashIndex >= 0 ? url.substring(hashIndex) : "";
      new URL(basePart);

      StringBuilder newUrl = new StringBuilder(basePart);
      if (!basePart.contains("?")) {
        newUrl.append('?');
      } else if (!basePart.endsWith("?") && !basePart.endsWith("&")) {
        newUrl.append('&');
      }

      newUrl.append(encode ? encodeURL(param) : param);
      newUrl.append('=');
      newUrl.append(encode ? encodeURL(value) : value);
      newUrl.append(fragmentPart);
      return newUrl.toString();
    } catch (Exception error) {
      logger.error("Error adding query parameters to url: " +
          LogSanitizer.redactUrl(url), error);
      return url;
    }
  }

  @NonNull
  public static List<String> generatePossibleURLs(@NonNull String baseUrl) {
    List<String> possibleURLs = new ArrayList<>();
    if (baseUrl == null) return possibleURLs;
    for (String domainEnd : URLDomains.TOP_LEVEL_DOMAINS) {
      possibleURLs.add(baseUrl + domainEnd);
    }
    return possibleURLs;
  }

  @Nullable
  public static String getOriginalURL(@NonNull String fileURL) {
    if (fileURL == null || fileURL.isEmpty()) return null;
    try {
      return resolveRedirectChain(fileURL, false);
    } catch (IOException error) {
      logger.error("Error getting original url: " +
          LogSanitizer.redactUrl(fileURL), error);
      return null;
    }
  }

  @Nullable
  static String resolveRedirectChain(@NonNull String fileURL,
                                     boolean returnInputWhenUnredirected) throws IOException {
    String current = fileURL;
    boolean redirected = false;
    for (int hop = 0; hop < MAX_REDIRECTS; hop++) {
      HttpURLConnection connection = null;
      try {
        connection = openConnection(current, HEAD,
            DEFAULT_CONNECT_TIMEOUT_MS, DEFAULT_READ_TIMEOUT_MS);
        connection.setInstanceFollowRedirects(false);
        int responseCode = connection.getResponseCode();
        if (responseCode >= 300 && responseCode < 400) {
          String location = connection.getHeaderField("Location");
          if (location == null || location.isEmpty()) {
            break;
          }
          current = new URL(new URL(current), location).toString();
          redirected = true;
        } else {
          break;
        }
      } finally {
        if (connection != null) {
          connection.disconnect();
        }
      }
    }
    if (redirected) return current;
    return returnInputWhenUnredirected ? fileURL : null;
  }

  @Nullable
  public static String fetchContentDispositionHeader(@NonNull String url) {
    if (!isValidURL(url)) return null;
    HttpURLConnection connection = null;
    try {
      connection = openConnection(url, HEAD,
          DEFAULT_CONNECT_TIMEOUT_MS, DEFAULT_READ_TIMEOUT_MS);
      int responseCode = connection.getResponseCode();
      if (responseCode == HttpURLConnection.HTTP_BAD_METHOD) {
        connection.disconnect();
        connection = openConnection(url, "GET",
            DEFAULT_CONNECT_TIMEOUT_MS, DEFAULT_READ_TIMEOUT_MS);
        responseCode = connection.getResponseCode();
      }
      if (responseCode >= HttpURLConnection.HTTP_OK
          && responseCode < HttpURLConnection.HTTP_MULT_CHOICE) {
        return connection.getHeaderField(CONTENT_DISPOSITION);
      }
    } catch (IOException error) {
      logger.error("Error fetching content disposition header for " +
          LogSanitizer.redactUrl(url), error);
    } finally {
      if (connection != null) {
        connection.disconnect();
      }
    }
    return null;
  }

  @NonNull
  public static String encodeURL(@NonNull String url) {
    if (url == null) return "";
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        return URLEncoder.encode(url, UTF_8);
      }
      return URLEncoder.encode(url, UTF_8.name());
    } catch (Exception error) {
      logger.error("Error encoding url", error);
      return "";
    }
  }

  @NonNull
  public static String decodeURL(@NonNull String url) {
    if (url == null) return "";
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        return URLDecoder.decode(url, UTF_8);
      }
      return URLDecoder.decode(url, UTF_8.name());
    } catch (Exception error) {
      logger.error("Error decoding url", error);
      return "";
    }
  }

  @NonNull
  public static String extractHostUrl(@Nullable String urlString) {
    if (urlString == null || urlString.trim().isEmpty()) return "";
    try {
      URI uri = new URI(urlString);
      String scheme = uri.getScheme();
      String host = uri.getHost();
      if (scheme == null || host == null || host.isEmpty()) return "";
      if (uri.getPort() != -1) {
        return scheme + "://" + host + ":" + uri.getPort();
      }
      return scheme + "://" + host;
    } catch (Exception error) {
      logger.error("Error extracting host domain from url: " +
          LogSanitizer.redactUrl(urlString), error);
      return "";
    }
  }

  public static boolean isHostOnly(@Nullable String url) {
    if (url == null || url.trim().isEmpty()) return false;
    try {
      URL parsedUrl = new URL(url);
      if (parsedUrl.getHost() == null || parsedUrl.getHost().isEmpty()) return false;
      String path = parsedUrl.getPath();
      boolean emptyPath = path == null || path.isEmpty() || "/".equals(path);
      return emptyPath && parsedUrl.getQuery() == null && parsedUrl.getRef() == null;
    } catch (Exception error) {
      logger.error("Error checking host only domain: " +
          LogSanitizer.redactUrl(url), error);
      return false;
    }
  }

  public static boolean isValidEmail(@Nullable String email) {
    if (email == null || !email.contains("@")) return false;
    String[] parts = email.split("@", -1);
    if (parts.length != 2) return false;

    String local = parts[0];
    String domain = parts[1];

    if (local.isEmpty() || local.startsWith(".") || local.endsWith(".")
        || local.contains("..")) {
      return false;
    }
    if (!EMAIL_LOCAL_PATTERN.matcher(local).matches()) return false;
    return isValidDomain(domain);
  }

  @Nullable
  public static String getFaviconUrl(@Nullable String websiteUrl) {
    if (!isValidURL(websiteUrl)) return null;
    try {
      URL baseUrl = new URL(websiteUrl);
      String standardFaviconUrl = new URL(baseUrl, "/favicon.ico").toString();
      if (isFaviconAvailable(standardFaviconUrl)) return standardFaviconUrl;

      Document doc = Jsoup.connect(websiteUrl)
          .timeout(DEFAULT_READ_TIMEOUT_MS)
          .get();
      Element head = doc.head();
      if (head == null) return null;
      String cssQuery = "link[rel~=(icon|shortcut icon)]";
      for (Element element : head.select(cssQuery)) {
        String href = element.attr("href");
        if (href.isEmpty()) continue;

        String faviconUrl = new URL(baseUrl, href).toString();
        if (isFaviconAvailable(faviconUrl)) return faviconUrl;
      }
    } catch (Exception error) {
      logger.error("Error getting favicon url for " +
          LogSanitizer.redactUrl(websiteUrl), error);
    }

    return null;
  }

  public static boolean isFaviconAvailable(@Nullable String faviconUrl) {
    if (!isValidURL(faviconUrl)) return false;
    HttpURLConnection connection = null;
    try {
      connection = openConnection(faviconUrl, HEAD,
          DEFAULT_CONNECT_TIMEOUT_MS, DEFAULT_READ_TIMEOUT_MS);
      int responseCode = connection.getResponseCode();
      return responseCode >= HttpURLConnection.HTTP_OK
          && responseCode < HttpURLConnection.HTTP_MULT_CHOICE;
    } catch (Exception error) {
      logger.error("Error checking favicon url: " +
          LogSanitizer.redactUrl(faviconUrl), error);
      return false;
    } finally {
      if (connection != null) {
        connection.disconnect();
      }
    }
  }

  public static long fetchFileSize(@NonNull OkHttpClient httpClient, @NonNull String url) {
    if (httpClient == null || !isValidURL(url)) return -1L;
    try {
      Request request = new Request.Builder().url(url).head().build();
      try (Response response = httpClient.newCall(request).execute()) {
        if (!response.isSuccessful()) return -1L;
        String contentLength = response.header(CONTENT_LENGTH);
        return contentLength != null ? Long.parseLong(contentLength) : -1L;
      }
    } catch (Exception error) {
      logger.error("Error fetching file size for " +
          LogSanitizer.redactUrl(url), error);
      return -1L;
    }
  }

  public static boolean isInternetConnected() {
    return NetworkUtils.isInternetConnected();
  }

  @Nullable
  public static String encodeSpaceAsUrlHex(@Nullable String inputUrl) {
    if (inputUrl == null) return null;
    return inputUrl.replace(" ", "%20");
  }

  @Nullable
  public static String getBaseDomain(@NonNull String urlString) {
    if (urlString == null || urlString.isEmpty()) return null;
    try {
      String host = new URL(urlString).getHost();
      if (host == null || host.isEmpty()) return null;
      if (host.endsWith(".")) {
        host = host.substring(0, host.length() - 1);
      }
      if (host.isEmpty()) return null;

      String lowerHost = host.toLowerCase(Locale.ROOT);
      String matchedSuffix = null;
      for (String suffix : URLDomains.TOP_LEVEL_DOMAINS) {
        if (lowerHost.endsWith(suffix)
            && (matchedSuffix == null || suffix.length() > matchedSuffix.length())) {
          matchedSuffix = suffix;
        }
      }
      if (matchedSuffix != null && host.length() > matchedSuffix.length()) {
        String withoutSuffix = host.substring(0, host.length() - matchedSuffix.length());
        int lastDot = withoutSuffix.lastIndexOf('.');
        return lastDot >= 0 ? withoutSuffix.substring(lastDot + 1) : withoutSuffix;
      }

      String[] parts = host.split("\\.");
      if (parts.length > 2) return parts[parts.length - 2];
      return parts[0];
    } catch (Exception error) {
      logger.error("Error getting base domain for " +
          LogSanitizer.redactUrl(urlString), error);
      return null;
    }
  }

  @Nullable
  public static String getHostFromUrl(@NonNull String urlString) {
    if (urlString == null || urlString.isEmpty()) return null;
    try {
      String host = new URL(urlString).getHost();
      return (host == null || host.isEmpty()) ? null : host;
    } catch (Exception error) {
      logger.error("Error getting host from url: " +
          LogSanitizer.redactUrl(urlString), error);
      return null;
    }
  }

  @NonNull
  public static String getGoogleFaviconUrl(@NonNull String domainUrl) {
    if (domainUrl == null) return "";
    return "https://www.google.com/s2/favicons?domain="
        + encodeURL(domainUrl) + "&sz=128";
  }

  public static boolean isUrlExpired(@NonNull String urlString) {
    if (!isValidURL(urlString)) return true;
    HttpURLConnection connection = null;
    try {
      connection = openConnection(urlString, HEAD,
          DEFAULT_CONNECT_TIMEOUT_MS, DEFAULT_READ_TIMEOUT_MS);
      int code = connection.getResponseCode();
      if (code == HttpURLConnection.HTTP_BAD_METHOD) {
        connection.disconnect();
        connection = openConnection(urlString, "GET",
            DEFAULT_CONNECT_TIMEOUT_MS, DEFAULT_READ_TIMEOUT_MS);
        connection.setRequestProperty("Range", "bytes=0-0");
        code = connection.getResponseCode();
      }
      return code >= HttpURLConnection.HTTP_BAD_REQUEST;
    } catch (Exception error) {
      logger.error("Error checking url expiration for " +
          LogSanitizer.redactUrl(urlString), error);
      return true;
    } finally {
      if (connection != null) {
        connection.disconnect();
      }
    }
  }

  @NonNull
  public static String removeWwwFromUrl(@NonNull String url) {
    if (url == null || url.isEmpty()) return "";
    try {
      return HOST_WWW_PATTERN.matcher(url).replaceFirst("$1");
    } catch (Exception error) {
      logger.error("Error removing www from url", error);
      return url;
    }
  }

  @Nullable
  public static String fetchWebPageContent(@NonNull String url,
                                           boolean retry, int numOfRetry) {
    return fetchMobileWebPageContent(url, retry, numOfRetry, 30);
  }

  @NonNull
  public static String normalizeEncodedUrl(@NonNull String url) {
    if (url == null || url.isEmpty()) return "";
    try {
      String unescapedUrl = url.replace("\\/", "/");
      URI uri = new URI(unescapedUrl);
      if (uri.getScheme() == null || uri.getHost() == null) return url;

      StringBuilder baseUrl = new StringBuilder();
      baseUrl.append(uri.getScheme()).append("://").append(uri.getHost());
      if (uri.getPort() != -1) {
        baseUrl.append(':').append(uri.getPort());
      }
      if (uri.getRawPath() != null) {
        baseUrl.append(uri.getRawPath());
      }

      String query = uri.getRawQuery();
      String fragment = uri.getRawFragment();
      if (query == null || query.isEmpty()) {
        return fragment != null ? baseUrl + "#" + fragment : baseUrl.toString();
      }

      Map<String, List<String>> queryParams = new TreeMap<>();
      for (String param : query.split("&")) {
        if (param.isEmpty()) continue;
        String[] pair = param.split("=", 2);
        String key = decodeURL(pair[0]);
        String value = pair.length > 1 ? decodeURL(pair[1]) : "";
        queryParams.computeIfAbsent(key, ignored -> new ArrayList<>()).add(value);
      }

      StringBuilder normalizedQuery = new StringBuilder();
      for (Map.Entry<String, List<String>> entry : queryParams.entrySet()) {
        String encodedKey = encodeURL(entry.getKey());
        for (String val : entry.getValue()) {
          if (normalizedQuery.length() > 0) normalizedQuery.append('&');
          normalizedQuery.append(encodedKey).append('=').append(encodeURL(val));
        }
      }

      String result = normalizedQuery.length() > 0
          ? baseUrl + "?" + normalizedQuery
          : baseUrl.toString();
      return fragment != null ? result + "#" + fragment : result;
    } catch (Exception error) {
      logger.error("Error normalizing url: " + LogSanitizer.redactUrl(url), error);
      return url;
    }
  }

  @Nullable
  public static String fetchMobileWebPageContent(@NonNull String url,
                                                 boolean allowRetry,
                                                 int numOfRetry,
                                                 int timeoutSeconds) {
    if (!isValidURL(url)) {
      logger.error("Invalid URL provided to fetchMobileWebPageContent: " +
          LogSanitizer.redactUrl(url));
      return null;
    }

    List<String> userAgents = APP_DEFAULT_MOBILE_AGENTS;
    OkHttpClient httpClient = HttpClientProvider
        .getOkHttpClient(timeoutSeconds, timeoutSeconds);

    int maxAttempts = (allowRetry && numOfRetry > 0) ? numOfRetry : 1;
    for (int attempt = 0; attempt < maxAttempts; attempt++) {
      try {
        String acceptLanguage = "en-US,en;q=0.5";
        int index = attempt % userAgents.size();
        String userAgent = userAgents.get(index);

        Request request = new Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", APP_ALL_MEDIA_TYPES)
            .header("Accept-Language", acceptLanguage)
            .build();

        try (Response response = httpClient.newCall(request).execute()) {
          ResponseBody responseBody = response.body();
          if (response.isSuccessful() && responseBody != null) {
            String body = responseBody.string();
            if (!body.isEmpty()) return body;
          }
        }

        if (allowRetry && attempt < maxAttempts - 1) {
          try {
            Thread.sleep(200L * (attempt + 1));
          } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return null;
          }
        }
      } catch (Exception error) {
        logger.error("Error fetching mobile web page content for " +
            LogSanitizer.redactUrl(url), error);
      }
    }

    return null;
  }

  @NonNull
  private static HttpURLConnection openConnection(@NonNull String urlString,
                                                  @NonNull String method,
                                                  int connectTimeoutMs,
                                                  int readTimeoutMs) throws IOException {
    URL url = new URL(urlString);
    HttpURLConnection connection = (HttpURLConnection) url.openConnection();
    connection.setRequestMethod(method);
    connection.setConnectTimeout(connectTimeoutMs);
    connection.setReadTimeout(readTimeoutMs);
    return connection;
  }

  public interface ResponseHandler<T> {
    void onResult(T value);
  }
}
