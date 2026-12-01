package coreUtils.library.networks;

import static java.nio.charset.StandardCharsets.UTF_8;

import android.os.Build;
import android.util.Patterns;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.jetbrains.annotations.NotNull;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import coreUtils.library.process.LoggerUtils;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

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

  public static boolean isValidURL(@Nullable String url) {
    if (url == null || url.isEmpty()) return false;
    try {
      new URL(url);
      return true;
    } catch (Throwable error) {
      return false;
    }
  }

  @Nullable
  public static String getFileNameFromURL(@NonNull String urlString) {
    try {
      URL url = new URL(urlString);
      String filePath = url.getPath();
      int lastSlashIndex = filePath.lastIndexOf('/');
      if (lastSlashIndex == -1) return filePath;
      else return filePath.substring(lastSlashIndex + 1);
    } catch (Exception error) {
      logger.error("Error found while getting file name from url:", error);
      return null;
    }
  }

  public static boolean isValidDomain(String domain) {
    String domainRegex = "^[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,6}$";
    return domain.matches(domainRegex);
  }

  @Nullable
  public static String ensureHttps(@NonNull String url) {
    if (!isValidDomain(url)) return null;
    String nakedDomain = url.replaceFirst("^(https?://)?(www\\.)?", "");
    if (!nakedDomain.startsWith("https://")) {
      nakedDomain = "https://" + nakedDomain;
    }
    return nakedDomain;
  }

  public static boolean isUrlAccessible(@NonNull String urlString) {
    try {
      URLConnection urlConnection = new URL(urlString).openConnection();
      HttpURLConnection connection = (HttpURLConnection) urlConnection;
      connection.setRequestMethod(HEAD);
      int responseCode = connection.getResponseCode();
      return responseCode == HttpURLConnection.HTTP_OK;
    } catch (Throwable error) {
      logger.error("Error checking url accessibility:", error);
      return false;
    }
  }

  @NonNull
  public static String[] extractLinks(@NonNull String text) {
    List<String> links = new ArrayList<>();
    Pattern pattern = Patterns.WEB_URL;
    Matcher matcher = pattern.matcher(text);
    while (matcher.find()) {
      String url = matcher.group();
      links.add(url);
    }
    return links.toArray(new String[0]);
  }

  public static long getFileSizeFromUrl(@NonNull URL url) {
    HttpURLConnection connection = null;
    try {
      connection = (HttpURLConnection) url.openConnection();
      connection.setRequestMethod(HEAD);
      connection.connect();
      return connection.getContentLength();
    } catch (IOException error) {
      logger.error("Error found while getting file size form url:", error);
      return -1;
    } finally {
      if (connection != null) {
        connection.disconnect();
      }
    }
  }

  public static long getFileSizeFromURL_OkHttp(@NonNull URL url) {
    try {
      OkHttpClient client = new OkHttpClient.Builder()
          .followRedirects(true).followSslRedirects(true).build();

      Request request = new Request.Builder().url(url).head().build();
      try (Response response = client.newCall(request).execute()) {
        if (response.isSuccessful()) {
          String contentLength = response.header(CONTENT_LENGTH);
          if (contentLength != null) return Long.parseLong(contentLength);
          else throw new IOException("Content-Length header is missing");
        } else {
          throw new IOException("Failed to fetch file size: " +
              response.message());
        }
      }
    } catch (Exception error) {
      logger.error("Error getting file name from url:", error);
      return -1;
    }
  }

  public static boolean supportsMultipartDownload(
      @NonNull String fileUrl) throws IOException {
    URLConnection urlConnection = new URL(fileUrl).openConnection();
    HttpURLConnection connection = (HttpURLConnection) urlConnection;
    connection.setRequestMethod(HEAD);
    connection.connect();

    boolean supportsMultipart = false;
    String acceptRanges = connection.getHeaderField(ACCEPT_RANGES);
    if (acceptRanges != null && acceptRanges.equals(BYTES)) {
      supportsMultipart = true;
    }

    connection.disconnect();
    return supportsMultipart;
  }

  public static boolean supportsResumableDownload(
      @NonNull String fileUrl) throws IOException {
    URLConnection urlConnection = new URL(fileUrl).openConnection();
    HttpURLConnection connection = (HttpURLConnection) urlConnection;
    connection.setRequestMethod(HEAD);
    connection.connect();

    boolean supportsResume = false;
    String acceptRanges = connection.getHeaderField(ACCEPT_RANGES);
    String eTag = connection.getHeaderField(E_TAG);
    String lastModified = connection.getHeaderField(LAST_MODIFIED);
    if ((acceptRanges != null && acceptRanges.equals(BYTES)) ||
        eTag != null || lastModified != null) {
      supportsResume = true;
    }

    connection.disconnect();
    return supportsResume;
  }

  @NonNull
  public static String normalizeUrl(@NonNull String url) {
    if (!url.endsWith("/") && url.contains("."))
      return url.replaceAll("/$", "") + "/";
    return url;
  }

  @NonNull
  public static String extractDomainName(@NonNull String url) {
    try {
      URL parsedUrl = new URL(url);
      return parsedUrl.getHost();
    } catch (Throwable error) {
      logger.error("Error found while extracting domain name:", error);
      return "";
    }
  }

  @NonNull
  public static String appendPath(@NonNull String baseUrl,
                                  @NonNull String path) {
    if (!baseUrl.endsWith("/") && !path.startsWith("/")) baseUrl += "/";
    return baseUrl + path;
  }

  @NonNull
  public static String removeQueryParams(@NonNull String url) {
    try {
      URL parsedUrl = new URL(url);
      return parsedUrl.getProtocol() + "://" +
          parsedUrl.getHost() + parsedUrl.getPath();
    } catch (Throwable error) {
      logger.error("Error found while removing query name from url:", error);
      return "";
    }
  }

  @NonNull
  public static String addQueryParam(@NonNull String url, @NonNull String param,
                                     @NonNull String value, boolean encode) {
    try {
      URL baseUrl = new URL(url);
      StringBuilder newUrl = new StringBuilder(baseUrl.toString());

      if (baseUrl.getQuery() == null) newUrl.append('?');
      else newUrl.append('&');

      newUrl.append(param);
      newUrl.append('=');

      if (encode) {
        newUrl.append(URLEncoder.encode(value, StandardCharsets.UTF_8.name()));
      } else newUrl.append(value);
      return newUrl.toString();
    } catch (Throwable error) {
      logger.error("Error found while adding query parameters to url:", error);
      return url;
    }
  }

  @NonNull
  public static List<String> generatePossibleURLs(@NonNull String baseUrl) {
    List<String> possibleURLs = new ArrayList<>();
    for (String domainEnd : URLDomains.TOP_LEVEL_DOMAINS) {
      possibleURLs.add(baseUrl + domainEnd);
    }
    return possibleURLs;
  }

  @Nullable
  public static String getOriginalURL(@NonNull String fileURL) {
    try {
      URLConnection urlConnection = new URL(fileURL).openConnection();
      HttpURLConnection connection = (HttpURLConnection) urlConnection;
      connection.setInstanceFollowRedirects(false);
      int responseCode = connection.getResponseCode();
      if (responseCode == HttpURLConnection.HTTP_MOVED_PERM ||
          responseCode == HttpURLConnection.HTTP_MOVED_TEMP ||
          responseCode == HttpURLConnection.HTTP_SEE_OTHER ||
          responseCode == HttpURLConnection.HTTP_CREATED) {
        return connection.getHeaderField("Location");
      }
      return null;
    } catch (Exception error) {
      logger.error("Error found while getting original url:", error);
      return null;
    }
  }

  @Nullable
  public static String fetchContentDispositionHeader(@NonNull String url) {
    HttpURLConnection connection = null;
    try {
      URL urlObj = new URL(url);
      connection = (HttpURLConnection) urlObj.openConnection();
      connection.setRequestMethod("GET");

      int responseCode = connection.getResponseCode();
      if (responseCode == HttpURLConnection.HTTP_OK) {
        String contentDisposition =
            connection.getHeaderField(CONTENT_DISPOSITION);
        if (contentDisposition != null) return contentDisposition;
      }
    } catch (IOException error) {
      logger.error("Error fetching content disposition header:", error);
    } finally {
      if (connection != null) {
        connection.disconnect();
      }
    }
    return null;
  }

  @NonNull
  public static String encodeURL(@NonNull String url) {
    try {
	    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
		    return URLEncoder.encode(url, UTF_8);
	    } else {
        return URLEncoder.encode(url, UTF_8.name());
      }
    } catch (Exception error) {
      logger.error("Error found while encoding an url:", error);
      return "";
    }
  }

  @NonNull
  public static String decodeURL(@NonNull String url) {
    try {
	    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
		    return URLDecoder.decode(url, UTF_8);
	    } else {
		    return URLDecoder.decode(url, UTF_8.name());
	    }
    } catch (Exception error) {
      logger.error("Error found while decoding an url:", error);
      return "";
    }
  }

  public static String extractHostUrl(String urlString) {
    try {
      URI uri = new URI(urlString);
      return uri.getScheme() + "://" + uri.getHost();
    } catch (Exception error) {
      logger.error("Error extracting host domain from url:", error);
      return "";
    }
  }

  public static boolean isHostOnly(String url) {
    try {
      URL parsedUrl = new URL(url);
      String path = parsedUrl.getPath();
      return path == null || path.isEmpty() || "/".equals(path);
    } catch (Exception error) {
      logger.error("Error retrieving host only domain:", error);
      return false;
    }
  }

  public static boolean isValidEmail(String email) {
    if (email == null || !email.contains("@")) return false;
    String[] parts = email.split("@");
    if (parts.length != 2) return false;

    String local = parts[0];
    String domain = parts[1];

    if (local.isEmpty() || domain.isEmpty()) return false;
    if (!domain.contains(".")) return false;
    return local.matches("^[A-Za-z0-9._%+-]+$");
  }

  public static String getFaviconUrl(String websiteUrl) {
    String standardFaviconUrl = websiteUrl + "/favicon.ico";
    if (isFaviconAvailable(standardFaviconUrl)) return standardFaviconUrl;

    try {
      Document doc = Jsoup.connect(websiteUrl).get();
      String cssQuery = "link[rel~=(icon|shortcut icon)]";
      for (Element element : doc.head().select(cssQuery)) {
        String href = element.attr("href");
        if (href.isEmpty()) continue;

        String faviconUrl = href.startsWith("http")
            ? href
            : websiteUrl + "/" + href;
        if (isFaviconAvailable(faviconUrl)) return faviconUrl;
      }
    } catch (Exception error) {
      logger.error(error);
    }

    return null;
  }

  public static boolean isFaviconAvailable(String faviconUrl) {
    try {
      URL url = new URL(faviconUrl);
      HttpURLConnection connection = (HttpURLConnection) url.openConnection();
      connection.setRequestMethod("HEAD");
      return connection.getResponseCode()
          == HttpURLConnection.HTTP_OK;
    } catch (Exception error) {
      logger.error("Error found while checking favicon url:", error);
      return false;
    }
  }

  public static long fetchFileSize(OkHttpClient httpClient, String url) {
    try {
      Request request = new Request.Builder().url(url).head().build();
      try (Response response = httpClient.newCall(request).execute()) {
        String contentLength = response.header("Content-Length");
        return contentLength != null ? Long.parseLong(contentLength) : -1L;
      }
    } catch (Exception error) {
      logger.error("");
      return -1L;
    }
  }

  public static boolean isInternetConnected() {
    try {
      URL url = new URL("https://www.google.com");
      HttpURLConnection connection = (HttpURLConnection) url.openConnection();
      connection.setRequestMethod("GET");
      connection.setConnectTimeout(1000);
      connection.setReadTimeout(1000);
      connection.connect();

      return connection.getResponseCode() ==
          HttpURLConnection.HTTP_OK;
    } catch (Exception error) {
      logger.error("Error found while checking internet connection:", error);
      return false;
    }
  }

  public static String encodeSpaceAsUrlHex(String inputUrl) {
    return inputUrl.replace(" ", "%20");
  }

  public static String getBaseDomain(@NotNull String urlString) {
    try {
      String domain = new URL(urlString).getHost();
      String[] parts = domain.split("\\.");
      if (parts.length > 2) return parts[parts.length - 2];
      return parts[0];
    } catch (Exception error) {
      logger.error("Error found while getting base domain:", error);
      return null;
    }
  }

  @Nullable
  public static String getHostFromUrl(@NotNull String urlString) {
    try {
      return new URL(urlString).getHost();
    } catch (Exception error) {
      logger.error(error);
      return null;
    }
  }

  public static String getGoogleFaviconUrl(@NotNull String domainUrl) {
    return "https://www.google.com/s2/favicons?domain="
        + domainUrl + "&sz=128";
  }

  public static boolean isUrlExpired(@NotNull String urlString) {
    try {
      URL url = new URL(urlString);
      HttpURLConnection connection = (HttpURLConnection) url.openConnection();
      connection.setRequestMethod("HEAD");
      connection.setConnectTimeout(5000);
      connection.setReadTimeout(5000);
      connection.connect();
      return connection.getResponseCode() >= 400;
    } catch (Exception error) {
      logger.error("Error found while checking url expiration:", error);
      return true;
    }
  }

  public static String removeWwwFromUrl(@NotNull String url) {
    try {
      return url.replaceFirst("www\\.", "");
    } catch (Exception error) {
      logger.error("Error found while removing www from url", error);
      return url;
    }
  }

  public static String fetchWebPageContent(@NotNull String url,
                                           boolean retry, int numOfRetry) {
    if (retry && numOfRetry > 0) {
      int index = 0;
      String htmlBody = "";

      while (index < numOfRetry || htmlBody != null) {
        htmlBody = fetchMobileWebPageContent(url);
        if (htmlBody != null && !htmlBody.isEmpty()) return htmlBody;
        index++;
      }
    }

    return fetchMobileWebPageContent(url);
  }
  
  public static String normalizeEncodedUrl(@NotNull String url) {
    try {
      String unescapedUrl = url.replace("\\/", "/");
      URI uri = new URI(unescapedUrl);
      String baseUrl = uri.getScheme()
        + "://"
        + uri.getHost()
        + uri.getPath();
      
      String query = uri.getQuery();
      if (query == null) return baseUrl;
      Map<String, String> queryParams = new TreeMap<>();
      
      for (String param : query.split("&")) {
        String[] pair = param.split("=");
        String key = urlDecode(pair[0]);
        String value = pair.length > 1 ? urlDecode(pair[1]) : "";
        queryParams.put(key, value);
      }
      
      StringBuilder normalizedQuery = new StringBuilder();
      for (Map.Entry<String, String> entry : queryParams.entrySet()) {
        if (normalizedQuery.length() > 0) normalizedQuery.append("&");
        normalizedQuery.append(urlEncode(entry.getKey()));
        normalizedQuery.append("=");
        normalizedQuery.append(urlEncode(entry.getValue()));
      }
      
      return baseUrl + "?" + normalizedQuery;
    } catch (Exception error) {
      logger.error("Error normalize url", error);
      return url;
    }
  }
  @SuppressWarnings("deprecation")
  private static String urlDecode(String encodedString) {
    try {
      return URLDecoder.decode(encodedString, StandardCharsets.UTF_8.name());
    } catch (UnsupportedEncodingException error) {
      throw new AssertionError("UTF-8 must be supported", error);
    }
  }
  
  private static String urlEncode(String s) {
    try {
      return URLEncoder.encode(s, StandardCharsets.UTF_8.name());
    } catch (UnsupportedEncodingException error) {
      throw new AssertionError("UTF-8 must be supported", error);
    }
  }

  private static String fetchMobileWebPageContent(@NotNull String url) {
    return fetchMobileWebPageContent(url, false, 0, 30);
  }

  public static String fetchMobileWebPageContent(@NotNull String url,
                                                 boolean allowRetry,
                                                 int numOfRetry,
                                                 int timeoutSeconds) {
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
          if (response.isSuccessful()) {
            String body = response.body().string();
            if (!body.isEmpty()) return body;
          }
        }

        if (allowRetry && attempt < maxAttempts - 1) {
          try {
            Thread.sleep(200L * (attempt + 1));
          } catch (InterruptedException ignored) {}
        }

      } catch (Exception error) {
        logger.error("Error fetching mobile web page content:", error);
      }
    }

    return null;
  }

  public interface ResponseHandler<T> {
    void onResult(T value);
  }
}
