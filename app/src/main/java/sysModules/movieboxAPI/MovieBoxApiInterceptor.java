package sysModules.movieboxAPI;

import static okhttp3.OkHttpClient.Builder;

import android.util.Base64;

import androidx.annotation.NonNull;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.HttpUrl;
import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.Buffer;

/**
 * OkHttp interceptor that handles request signing, header injection, and
 * mock server routing for the MovieBox API client. This interceptor performs
 * three primary functions:
 *
 * <ol>
 * <li><strong>Request Routing:</strong> When a mock host is configured, rewrites
 *     request URLs to point to the mock server and transforms API paths to
 *     match the mock server's endpoint structure.</li>
 * <li><strong>Request Signing:</strong> Generates HMAC-MD5 signatures using
 *     a canonical string of request metadata, including method, accept header,
 *     content type, body length, timestamp, body hash, and canonical path.</li>
 * <li><strong>Header Injection:</strong> Adds required headers for API
 *     authentication including User-Agent, X-Client-Token, X-Client-Info,
 *     and x-tr-signature.</li>
 * </ol>
 *
 * <p>The interceptor also rewrites JSON responses using {@link JsonRewriter}
 * to normalize data structures for consistent client-side parsing. Path
 * transformations include mapping API endpoints to mock server equivalents
 * (e.g., /search → /search, /get → /detail/{id}, /play-info → /stream/{id}).
 *
 * @see Interceptor
 * @see PreferencesManager
 * @see JsonRewriter
 * @see DigestProvider
 */
public final class MovieBoxApiInterceptor implements Interceptor {

  private final PreferencesManager prefs;

  /**
   * Constructs a new MovieBoxSignatureInterceptor with the specified
   * PreferencesManager instance. The interceptor uses the preferences to
   * access mock host configuration, region settings, and service provider
   * codes for request routing and authentication header generation.
   *
   * <p>The interceptor is typically added to an OkHttpClient instance via
   * {@link Builder#addInterceptor(Interceptor)} to intercept
   * and modify all outgoing requests and incoming responses for the MovieBox API.
   *
   * @param prefs The PreferencesManager instance providing configuration values
   *              such as mock host, local ISO, country code, and service
   *              provider code. Must not be null.
   * @see PreferencesManager
   * @see Builder#addInterceptor(Interceptor)
   */
  public MovieBoxApiInterceptor(PreferencesManager prefs) {
    this.prefs = prefs;
  }

  /**
   * Intercepts HTTP requests and rewrites responses for the MovieBox API client.
   * This interceptor performs two main functions:
   *
   * <ol>
   * <li><strong>Request Routing:</strong> When a mock host is configured, it
   *     rewrites the request URL to point to the mock server and transforms
   *     API paths to match the mock server's endpoint structure. POST requests
   *     to "/get-list" are converted to GET requests with encoded paths.</li>
   * <li><strong>Authentication & Headers:</strong> Adds required headers including
   *     User-Agent, X-Client-Token, X-Client-Info, and x-tr-signature for
   *     API authentication. The signature is computed using HMAC-MD5 with
   *     a canonical string of request metadata.</li>
   * </ol>
   *
   * <p><strong>Mock URL transformation:</strong>
   * <ul>
   * <li>/search → /search?q={query}&page={page}</li>
   * <li>/get → /detail/{subjectId}</li>
   * <li>/play-info → /stream/{subjectId}?season={se}&episode={ep}</li>
   * <li>/trending/v2 → /trending</li>
   * <li>/get-list (POST) → GET /{category}?page={page}</li>
   * </ul>
   *
   * <p>Response rewriting is handled by {@link JsonRewriter} to normalize
   * JSON structures for consistent client-side parsing.
   *
   * @return The intercepted response with modified request or response body.
   * @throws IOException If an I/O error occurs during network operations.
   */
  @NonNull
  @Override
  public Response intercept(Chain chain) throws IOException {
    Request originalRequest = chain.request();
    String mockHost = prefs.getMockHost();

    if (!mockHost.isEmpty()) {
      HttpUrl originalUrl = originalRequest.url();
      List<String> pathSegments = originalUrl.pathSegments();
      String fullPath = String.join("/", pathSegments);

      HttpUrl.Builder newUrlBuilder = originalUrl.newBuilder();
      HttpUrl mockUrl = HttpUrl.parse(mockHost);
      if (mockUrl != null) {
        newUrlBuilder.scheme(mockUrl.scheme());
        newUrlBuilder.host(mockUrl.host());
        newUrlBuilder.port(mockUrl.port());
      }

      boolean isPostToGet = false;
      String requestBodyString = "";

      if (fullPath.contains("wefeed-mobile-bff/subject-api/search")
          || fullPath.endsWith("search")) {
        String q = originalUrl.queryParameter("q") != null
            ? originalUrl.queryParameter("q") : "";

        String page = originalUrl.queryParameter("page") != null
            ? originalUrl.queryParameter("page") : "1";

        newUrlBuilder.encodedPath("/search")
            .setQueryParameter("q", q)
            .setQueryParameter("page", page)
            .removeAllQueryParameters("pageSize");

      } else if (fullPath.contains("wefeed-mobile-bff/subject-api/get")
          || fullPath.endsWith("get")) {
        String subjectId = originalUrl.queryParameter("subjectId") != null
            ? originalUrl.queryParameter("subjectId") : "";

        newUrlBuilder.encodedPath("/detail/" + subjectId)
            .removeAllQueryParameters("subjectId")
            .removeAllQueryParameters("host");

      } else if (fullPath.contains("wefeed-mobile-bff/subject-api/play-info")
          || fullPath.endsWith("play-info")) {
        String subjectId = originalUrl.queryParameter("subjectId") != null
            ? originalUrl.queryParameter("subjectId") : "";
        String se = originalUrl.queryParameter("se") != null
            ? originalUrl.queryParameter("se") : "1";
        String ep = originalUrl.queryParameter("ep") != null
            ? originalUrl.queryParameter("ep") : "1";
        String quality = originalUrl.queryParameter("quality") != null
            ? originalUrl.queryParameter("quality") : "720p";

        String resourceId = originalUrl.queryParameter("resourceId");
        newUrlBuilder.encodedPath("/stream/" + subjectId)
            .setQueryParameter("season", se)
            .setQueryParameter("episode", ep)
            .setQueryParameter("quality", quality);

        if (resourceId != null) {
          newUrlBuilder.setQueryParameter("resource_id", resourceId);
        }

        newUrlBuilder.removeAllQueryParameters("subjectId")
            .removeAllQueryParameters("se")
            .removeAllQueryParameters("ep")
            .removeAllQueryParameters("quality")
            .removeAllQueryParameters("resourceId");

      } else if (fullPath.contains("wefeed-mobile-bff/subject-api/trending/v2")
          || fullPath.contains("trending")) {
        newUrlBuilder.encodedPath("/trending")
            .removeAllQueryParameters("page")
            .removeAllQueryParameters("pageSize");

      } else if (fullPath.contains("home/v2/get-list") ||
          fullPath.endsWith("get-list")) {
        RequestBody body = originalRequest.body();
        if (body != null) {
          Buffer buffer = new Buffer();
          body.writeTo(buffer);
          requestBodyString = buffer.readUtf8();
        }

        int categoryId = extractIntFromJson(requestBodyString, "\"categoryId\"\\s*:\\s*(\\d+)", 2);
        int page = extractIntFromJson(requestBodyString, "\"page\"\\s*:\\s*(\\d+)", 1);

        String endpoint = switch (categoryId) {
          case 8 -> "anime";
          case 18 -> "asian";
          case 5 -> "western";
          default -> "movies";
        };

        newUrlBuilder.encodedPath("/" + endpoint)
            .setQueryParameter("page", String.valueOf(page));

        isPostToGet = true;
      } else if (fullPath.endsWith("login") || fullPath.contains("/login")) {
        newUrlBuilder.encodedPath("/login");
      } else if (fullPath.endsWith("register") || fullPath.contains("/register")) {
        newUrlBuilder.encodedPath("/register");
      } else if (fullPath.endsWith("request-otp") || fullPath.contains("/request-otp")) {
        newUrlBuilder.encodedPath("/request-otp");
      } else if (fullPath.endsWith("logout") || fullPath.contains("/logout")) {
        newUrlBuilder.encodedPath("/logout");
      } else if (fullPath.endsWith("user-info") || fullPath.contains("/user-info")) {
        newUrlBuilder.encodedPath("/user-info");
      } else if (fullPath.contains("search-suggestions") || fullPath.endsWith("search-suggestions")) {
        String q = originalUrl.queryParameter("q");
        newUrlBuilder.encodedPath("/search-suggestions");
        if (q != null) {
          newUrlBuilder.setQueryParameter("q", q);
        }
      }

      HttpUrl newUrl = newUrlBuilder.build();
      Request.Builder builder = originalRequest.newBuilder()
          .url(newUrl)
          .header("User-Agent", "MovieBoxPro/16.2.1 (Android 12; Pixel 6)")
          .header("Accept", "application/json");

      if (isPostToGet) {
        builder.method("GET", null);
      }

      Response response = chain.proceed(builder.build());
      if (response.isSuccessful()) {
        ResponseBody responseBody = response.body();
        if (responseBody != null) {
          String rawJson = responseBody.string();
          String rewrittenJson;
          try {
            String path = newUrl.encodedPath();
            if (path.contains("movies") || path.contains("anime") ||
                path.contains("asian") || path.contains("western")) {
              rewrittenJson = JsonRewriter.flattenCategoryJson(rawJson);
            } else if (path.contains("trending")) {
              rewrittenJson = JsonRewriter.rewriteTrendingJson(rawJson);
            } else if (path.contains("stream")) {
              rewrittenJson = JsonRewriter.rewriteStreamJson(rawJson);
            } else if (path.endsWith("search") || path.contains("/search")) {
              rewrittenJson = JsonRewriter.rewriteSearchJson(rawJson);
            } else if (path.contains("/detail/")) {
              String subjectId = extractSubjectIdFromPath(path);
              rewrittenJson = JsonRewriter.rewriteDetailJson(rawJson, subjectId, mockHost);
            } else {
              rewrittenJson = rawJson;
            }
          } catch (Exception e) {
            rewrittenJson = rawJson;
          }

          MediaType contentType = responseBody.contentType();
          ResponseBody newBody = ResponseBody.Companion
              .create(rewrittenJson, contentType);
          return response.newBuilder()
              .body(newBody)
              .build();
        }
      }
      return response;
    }

    String timestamp = String.valueOf(System.currentTimeMillis());
    String reversed = new StringBuilder(timestamp).reverse().toString();
    String clientToken = timestamp + "," + DigestProvider.md5(reversed);

    HttpUrl url = originalRequest.url();
    List<String> queryParamNames = new ArrayList<>(url.queryParameterNames());
    Collections.sort(queryParamNames);

    StringBuilder sortedQueryStringBuilder = new StringBuilder();
    for (int i = 0; i < queryParamNames.size(); i++) {
      String name = queryParamNames.get(i);
      String value = url.queryParameter(name) != null ? url.queryParameter(name) : "";
      if (i > 0) {
        sortedQueryStringBuilder.append("&");
      }
      sortedQueryStringBuilder.append(name).append("=").append(value);
    }
    String sortedQueryString = sortedQueryStringBuilder.toString();

    String accept = "application/json";
    String contentType = "application/json;charset=UTF-8";
    String actualBodyLength = "";
    String bodyHash = "";
    RequestBody requestBody = originalRequest.body();
    if (requestBody != null) {
      try {
        Buffer buffer = new Buffer();
        requestBody.writeTo(buffer);
        byte[] bytes = buffer.readByteArray();
        if (bytes.length > 0) {
          actualBodyLength = String.valueOf(bytes.length);
          int limit = Math.min(bytes.length, 102400);
          byte[] subBytes = new byte[limit];
          System.arraycopy(bytes, 0, subBytes, 0, limit);

          MessageDigest md = MessageDigest.getInstance("MD5");
          byte[] digest = md.digest(subBytes);
          bodyHash = bytesToHex(digest);
        }
      } catch (Exception ignored) {}
    }

    String method = originalRequest.method();
    String canonicalPathAndQuery = url.encodedPath() +
        (sortedQueryString.isEmpty() ? "" : "?" + sortedQueryString);

    String canonicalString = method + "\n" + accept + "\n" + contentType + "\n" +
        actualBodyLength + "\n" + timestamp + "\n" + bodyHash + "\n" +
        canonicalPathAndQuery;

    String signatureHeader = "";
    try {
      String keyStr = "76iRl07s0xSN9jqmEWAt79EBJZulIQIsV64FZr2O";
      byte[] keyBytes;
      try {
        keyBytes = Base64.decode(keyStr, Base64.DEFAULT);
      } catch (Exception e) {
        keyBytes = keyStr.getBytes(StandardCharsets.UTF_8);
      }

      byte[] signatureDigest = DigestProvider.hmacMd5(keyBytes,
          canonicalString.getBytes(StandardCharsets.UTF_8));
      String base64Sig = Base64.encodeToString(signatureDigest, Base64.NO_WRAP);
      signatureHeader = timestamp + "|2|" + base64Sig;
    } catch (Exception ignored) {}

    Request.Builder builder = originalRequest.newBuilder()
        .header("User-Agent", "MovieBoxPro/16.2.1 (Android 12; Pixel 6)")
        .header("X-M-Version", "16.2.1")
        .header("Accept", accept)
        .header("Content-Type", contentType)
        .header("Referer", "https://api6.aoneroom.com/")
        .header("X-Client-Token", clientToken)
        .header("x-tr-signature", signatureHeader)
        .header("X-Play-Mode", "2");

    String clientInfoJson = getClientInfoJson();
    builder.header("X-Client-Info", clientInfoJson);

    return chain.proceed(builder.build());
  }

  /**
   * Constructs a JSON string containing client information for API headers.
   * This includes device details, app version, region, service provider code,
   * and timezone information used for request authentication and analytics.
   *
   * <p>The values are populated from SharedPreferences with fallbacks to
   * default values. The region is always in uppercase format.
   *
   * @return A JSON string with client information.
   */
  @NonNull
  private String getClientInfoJson() {
    String spCode = !prefs.getSpCode().isEmpty() ? prefs.getSpCode() : "40401";
    String region = !prefs.getLocalIso().isEmpty() ? prefs.getLocalIso().toUpperCase() : "IN";
    String timezone = region.equals("US") ? "America/New_York" : "Asia/Kolkata";

    return "{" +
        "\"package_name\":\"com.community.oneroom\"," +
        "\"version_name\":\"3.0.03.0529.03\"," +
        "\"version_code\":50020042," +
        "\"os\":\"android\"," +
        "\"os_version\":\"12\"," +
        "\"install_ch\":\"ps\"," +
        "\"device_id\":\"8c5da15be6ca34e724a27bc102cd8bcf\"," +
        "\"install_store\":\"ps\"," +
        "\"gaid\":\"4b6c3748-8dfa-4fb6-bda9-163a98e8dfa9\"," +
        "\"brand\":\"Google\"," +
        "\"model\":\"Pixel 6\"," +
        "\"system_language\":\"en\"," +
        "\"net\":\"NETWORK_WIFI\"," +
        "\"region\":\"" + region + "\"," +
        "\"timezone\":\"" + timezone + "\"," +
        "\"sp_code\":\"" + spCode + "\"," +
        "\"X-Play-Mode\":\"2\"" +
        "}";
  }

  /**
   * Extracts an integer value from a JSON string using a regular expression
   * pattern. This method compiles the provided regex, searches the JSON for a
   * matching group, and attempts to parse the captured group as an integer.
   *
   * <p>If no match is found or parsing fails, the default value is returned.
   *
   * @param json         The JSON string to search.
   * @param regex        The regular expression pattern with a capture group
   *                     for the numeric value (e.g., {@code "versionCode\\s*[:=]\\s*(\\d+)"}).
   * @param defaultValue The default value to return if extraction fails.
   * @return The extracted integer value, or the default value.
   */
  private int extractIntFromJson(String json, String regex, int defaultValue) {
    Pattern pattern = Pattern.compile(regex);
    Matcher matcher = pattern.matcher(json);

    if (matcher.find()) {
      String value = matcher.group(1);
      if (value != null) {
        try {
          return Integer.parseInt(value);
        } catch (NumberFormatException ignored) {}
      }
    }

    return defaultValue;
  }

  /**
   * Extracts the subject ID from a URL path string. This method assumes the
   * path contains "/detail/" followed by the subject ID, which may include
   * query parameters or additional path segments.
   *
   * <p>The extraction process:
   * <ol>
   * <li>Finds the position of "/detail/" and extracts the substring after it.</li>
   * <li>Removes any query parameters (everything after "?").</li>
   * <li>Removes any trailing path segments (everything after "/").</li>
   * </ol>
   *
   * @param path The URL path containing the subject ID.
   * @return The extracted subject ID string.
   */
  private String extractSubjectIdFromPath(String path) {
    String subjectId = path.substring(path.indexOf("/detail/") + 8);
    int queryIndex = subjectId.indexOf("?");
    if (queryIndex != -1) {
      subjectId = subjectId.substring(0, queryIndex);
    }
    int slashIndex = subjectId.indexOf("/");
    if (slashIndex != -1) {
      subjectId = subjectId.substring(0, slashIndex);
    }
    return subjectId;
  }

  /**
   * Converts a byte array to a hexadecimal string representation. This method
   * is commonly used for encoding hash values, digests, or binary data for
   * debugging, logging, or storage purposes.
   *
   * @param bytes The byte array to convert.
   * @return A hexadecimal string representation of the byte array.
   */
  private String bytesToHex(byte[] bytes) {
    StringBuilder hexString = new StringBuilder();
    for (byte b : bytes) {
      String hex = Integer.toHexString(0xff & b);
      if (hex.length() == 1) {
        hexString.append('0');
      }
      hexString.append(hex);
    }
    return hexString.toString();
  }
}