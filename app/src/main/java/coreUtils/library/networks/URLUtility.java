package coreUtils.library.networks;

import static java.net.URLEncoder.encode;
import static java.nio.charset.StandardCharsets.UTF_8;

import android.os.Build;
import android.util.Patterns;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

import org.jetbrains.annotations.NotNull;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLDecoder;
import java.net.URLEncoder;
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

/**
 * Utility class providing comprehensive URL and web-related helper methods for
 * validation, normalization, content fetching, domain extraction, favicon
 * retrieval, and file size detection.
 *
 * <p><strong>Core features:</strong>
 * <ul>
 * <li>URL validation and normalization (encoding, query sorting, trailing slashes).</li>
 * <li>Domain extraction (host, base domain, TLD handling).</li>
 * <li>Content fetching with mobile user-agent rotation and retry support.</li>
 * <li>Favicon retrieval from standard location and HTML parsing.</li>
 * <li>File size detection via HEAD requests (HttpURLConnection and OkHttp).</li>
 * <li>Redirect resolution and original URL extraction.</li>
 * <li>Email validation and domain validation.</li>
 * <li>MIME type detection from file extensions.</li>
 * <li>Network availability and internet connectivity checks.</li>
 * <li>Multipart download and resumable download support detection.</li>
 * </ul>
 *
 * <p>All methods are static and can be used throughout the application.
 * Network operations should be performed on background threads to avoid
 * blocking the UI thread.
 *
 * @see URL
 * @see HttpURLConnection
 * @see OkHttpClient
 * @see Jsoup
 */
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

  /**
   * Validates whether a string is a properly formatted URL. This method attempts
   * to create a {@link URL} object from the given string; if successful, the
   * URL is considered valid.
   *
   * <p>This method performs a basic syntax check and does not verify whether
   * the URL is accessible or resolves to a valid resource. For accessibility
   * checking, use {@link #isUrlAccessible(String)} instead.
   *
   * <p>A null or empty string is considered invalid.
   *
   * @param url The URL string to validate. May be null.
   * @return {@code true} if the URL is syntactically valid, {@code false} otherwise.
   * @see URL#URL(String)
   * @see #isUrlAccessible(String)
   */
  public static boolean isValidURL(@Nullable String url) {
    if (url == null || url.isEmpty()) return false;
    try {
      new URL(url);
      return true;
    } catch (Throwable error) {
      return false;
    }
  }

  /**
   * Extracts the filename from a URL by parsing the path component and taking
   * the substring after the last slash. This method is useful for determining
   * the suggested filename for downloaded content.
   *
   * <p>Examples:
   * <ul>
   * <li>"https://example.com/files/document.pdf" → "document.pdf"</li>
   * <li>"https://example.com/path/to/file" → "file"</li>
   * <li>"https://example.com/" → ""</li>
   * </ul>
   *
   * @param urlString The URL to extract the filename from. Must not be null.
   * @return The filename string, or {@code null} if an error occurs.
   * @see URL#getPath()
   */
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

  /**
   * Validates whether a string represents a properly formatted domain name.
   * This method checks that the domain contains only allowed characters
   * (letters, digits, dots, hyphens) and ends with a valid TLD of 2-6 letters.
   *
   * <p>The regex pattern: {@code ^[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,6}$}
   *
   * @param domain The domain string to validate. Must not be null.
   * @return {@code true} if the domain is valid, {@code false} otherwise.
   */
  public static boolean isValidDomain(String domain) {
    String domainRegex = "^[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,6}$";
    return domain.matches(domainRegex);
  }

  /**
   * Ensures that a URL uses the HTTPS protocol. This method validates the URL
   * as a domain, removes any existing protocol and "www." prefix, then prepends
   * "https://" to the result.
   *
   * <p>Example: "http://example.com" → "https://example.com"
   *
   * @param url The URL to convert to HTTPS. Must not be null.
   * @return The HTTPS URL string, or {@code null} if the domain is invalid.
   * @see #isValidDomain(String)
   */
  @Nullable
  public static String ensureHttps(@NonNull String url) {
    if (!isValidDomain(url)) return null;
    String nakedDomain = url.replaceFirst("^(https?://)?(www\\.)?", "");
    if (!nakedDomain.startsWith("https://")) {
      nakedDomain = "https://" + nakedDomain;
    }
    return nakedDomain;
  }

  /**
   * Checks whether a given URL is accessible by performing an HTTP HEAD request.
   * This method verifies that the server responds with HTTP 200 OK, indicating
   * that the resource exists and is accessible.
   *
   * <p>The HEAD method is used instead of GET to minimize bandwidth usage,
   * as only response headers are requested.
   *
   * @param urlString The URL to check for accessibility. Must not be null.
   * @return {@code true} if the URL returns HTTP 200 OK, {@code false} otherwise.
   */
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

  /**
   * Extracts all URLs from a given text string using Android's {@link Patterns#WEB_URL}
   * pattern matcher. This method scans the input text and returns all valid web
   * URLs found within it.
   *
   * <p>This is useful for parsing user-generated content, messages, or documents
   * to extract embedded links for display or processing.
   *
   * @param text The text to scan for URLs. Must not be null.
   * @return An array of URL strings found in the text. Returns an empty array
   * if no URLs are found.
   * @see Patterns#WEB_URL
   */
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

  /**
   * Retrieves the file size from a URL by sending an HTTP HEAD request using
   * {@link HttpURLConnection}. This method returns the Content-Length header
   * value if available, which represents the file size in bytes.
   *
   * <p>The HEAD request is used to avoid downloading the entire file content,
   * making this method efficient for checking file sizes before download.
   *
   * @param url The URL to check. Must not be null.
   * @return The file size in bytes, or -1 if the Content-Length header is not
   * provided or an error occurs.
   * @see HttpURLConnection#getContentLength()
   */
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

  /**
   * Retrieves the file size from a URL using OkHttp for more robust HTTP
   * handling with automatic redirect support. This method sends a HEAD request
   * and extracts the Content-Length header from the response.
   *
   * <p>The OkHttp client follows redirects automatically, making this method
   * more reliable for URLs that may redirect to the actual file location.
   *
   * @param url The URL to check. Must not be null.
   * @return The file size in bytes, or -1 if the Content-Length header is
   * missing or an error occurs.
   * @see OkHttpClient
   * @see Response#header(String)
   */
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

  /**
   * Checks whether a server supports multipart/range download requests by
   * examining the "Accept-Ranges" header in the response to a HEAD request.
   * This method verifies that the server supports byte-range requests, which
   * is essential for resumable downloads and parallel chunked downloading.
   *
   * <p>A server that returns {@code Accept-Ranges: bytes} allows clients to
   * request specific byte ranges of a resource, enabling resume capabilities
   * and partial content downloads.
   *
   * @param fileUrl The URL of the file to check. Must not be null.
   * @return {@code true} if the server supports multipart downloads,
   * {@code false} otherwise.
   * @throws IOException If a network error occurs while connecting.
   * @see HttpURLConnection#getHeaderField(String)
   * @see #ACCEPT_RANGES
   * @see #BYTES
   */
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

  /**
   * Determines whether a server supports resumable downloads by checking for
   * the presence of byte-range support headers. This method examines the
   * "Accept-Ranges" header, ETag, and Last-Modified headers to determine if
   * a server can handle partial content requests.
   *
   * <p>A resumable download is supported if any of the following are present:
   * <ul>
   * <li>{@code Accept-Ranges: bytes} - Indicates byte-range support.</li>
   * <li>{@code ETag} - Entity tag for versioning/validation.</li>
   * <li>{@code Last-Modified} - Last modification date for validation.</li>
   * </ul>
   *
   * @param fileUrl The URL of the file to check. Must not be null.
   * @return {@code true} if the server supports resumable downloads,
   * {@code false} otherwise.
   * @throws IOException If a network error occurs while connecting.
   * @see HttpURLConnection#getHeaderField(String)
   * @see #ACCEPT_RANGES
   * @see #E_TAG
   * @see #LAST_MODIFIED
   */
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

  /**
   * Normalizes a URL by ensuring it ends with a trailing slash. This method
   * checks if the URL contains a dot (indicating a domain) and if it does not
   * already end with a slash, it adds one. Any existing trailing slashes are
   * removed before adding a single slash.
   *
   * <p>This is useful for constructing consistent URL paths when combining with
   * relative paths or for preventing duplicate slashes.
   *
   * @param url The URL to normalize. Must not be null.
   * @return The normalized URL ending with a trailing slash, or the original
   * URL if no normalization is needed.
   */
  @NonNull
  public static String normalizeUrl(@NonNull String url) {
    if (!url.endsWith("/") && url.contains("."))
      return url.replaceAll("/$", "") + "/";
    return url;
  }

  /**
   * Extracts and returns the domain name (host) from a URL string. This method
   * uses {@link URL#getHost()} to retrieve the domain component.
   *
   * <p>Example: "https://www.example.com/path" → "www.example.com"
   *
   * @param url The URL to process. Must not be null.
   * @return The domain name (host) string, or an empty string if parsing fails.
   */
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

  /**
   * Appends a path segment to a base URL, ensuring proper slash handling between
   * the base and the path. This method adds a slash to the base URL if it does
   * not already end with one and the path does not start with one.
   *
   * <p>Examples:
   * <ul>
   * <li>"https://example.com" + "api" → "https://example.com/api"</li>
   * <li>"https://example.com/" + "api" → "https://example.com/api"</li>
   * <li>"https://example.com" + "/api" → "https://example.com/api"</li>
   * </ul>
   *
   * @param baseUrl The base URL to append to. Must not be null.
   * @param path    The path segment to append. Must not be null.
   * @return The combined URL string.
   */
  @NonNull
  public static String appendPath(@NonNull String baseUrl,
                                  @NonNull String path) {
    if (!baseUrl.endsWith("/") && !path.startsWith("/")) baseUrl += "/";
    return baseUrl + path;
  }

  /**
   * Removes all query parameters from a URL, returning only the scheme, host,
   * and path components. This is useful for obtaining the base resource URL
   * without any tracking or filtering parameters.
   *
   * <p>Example: "https://example.com/path?query=1" → "https://example.com/path"
   *
   * @param url The URL to process. Must not be null.
   * @return The URL without query parameters, or an empty string if parsing fails.
   */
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

  /**
   * Adds a query parameter to a URL with optional URL encoding. This method
   * handles existing query parameters by appending with "&" or adding a new
   * query string with "?" if none exist. The parameter value can be optionally
   * URL-encoded using UTF-8.
   *
   * <p><strong>Behavior:</strong>
   * <ul>
   * <li>If the URL has no query string, appends "?param=value".</li>
   * <li>If the URL has an existing query string, appends "&param=value".</li>
   * <li>If {@code encode} is true, the value is URL-encoded.</li>
   * </ul>
   *
   * @param url    The base URL to add the parameter to. Must not be null.
   * @param param  The parameter name. Must not be null.
   * @param value  The parameter value. Must not be null.
   * @param encode If true, URL-encode the value using UTF-8.
   * @return The URL with the added query parameter, or the original URL on error.
   * @see URLEncoder#encode(String, String)
   */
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
        newUrl.append(encode(value, UTF_8));
      } else newUrl.append(value);
      return newUrl.toString();
    } catch (Throwable error) {
      logger.error("Error found while adding query parameters to url:", error);
      return url;
    }
  }

  /**
   * Generates a list of possible URLs by appending known top-level domains
   * to a base URL. This method iterates through {@link URLDomains#TOP_LEVEL_DOMAINS}
   * and creates a full URL for each domain extension.
   *
   * <p>This is useful for domain discovery, checking for subdomains, or
   * attempting to find valid website URLs when only a domain prefix is known.
   *
   * @param baseUrl The base URL to append domain endings to. Must not be null.
   * @return A list of possible full URLs, one for each top-level domain.
   * @see URLDomains#TOP_LEVEL_DOMAINS
   */
  @NonNull
  public static List<String> generatePossibleURLs(@NonNull String baseUrl) {
    List<String> possibleURLs = new ArrayList<>();
    for (String domainEnd : URLDomains.TOP_LEVEL_DOMAINS) {
      possibleURLs.add(baseUrl + domainEnd);
    }
    return possibleURLs;
  }

  /**
   * Retrieves the original URL from a redirect response by manually following
   * HTTP redirects. This method sends a request with redirect following disabled
   * and checks for common redirect status codes (301, 302, 303, 201) to extract
   * the "Location" header.
   *
   * <p><strong>Redirect status codes handled:</strong>
   * <ul>
   * <li>301 - Moved Permanently</li>
   * <li>302 - Found (Moved Temporarily)</li>
   * <li>303 - See Other</li>
   * <li>201 - Created</li>
   * </ul>
   *
   * @param fileURL The URL to check for redirects. Must not be null.
   * @return The original URL from the "Location" header, or {@code null} if
   * no redirect is present or an error occurs.
   * @see HttpURLConnection#getHeaderField(String)
   */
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

  /**
   * Fetches the Content-Disposition header from a URL. This header is commonly
   * used by servers to suggest a filename for downloaded content, especially
   * for APKs, PDFs, and other downloadable files.
   *
   * <p>The method performs a GET request and checks if the response status is
   * HTTP 200 OK before reading the header. The connection is properly closed
   * after the operation.
   *
   * @param url The URL to fetch the Content-Disposition header from. Must not be null.
   * @return The Content-Disposition header value, or {@code null} if the header
   * is not present or an error occurs.
   * @see HttpURLConnection#getHeaderField(String)
   * @see #CONTENT_DISPOSITION
   */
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

  /**
   * Encodes a URL string using UTF-8 encoding. This method wraps
   * {@link URLEncoder#encode(String, String)} with error handling and
   * requires Android TIRAMISU (API 33) or higher.
   *
   * <p>This method is useful for encoding query parameters or URL components
   * that may contain special characters.
   *
   * @param url The URL string to encode. Must not be null.
   * @return The encoded URL string, or an empty string if an error occurs.
   * @throws IllegalArgumentException if the URL is null.
   * @see URLEncoder#encode(String, String)
   */
  @NonNull
  @RequiresApi(api = Build.VERSION_CODES.TIRAMISU)
  public static String encodeURL(@NonNull String url) {
    try {
      return encode(url, UTF_8);
    } catch (Exception error) {
      logger.error("Error found while encoding an url:", error);
      return "";
    }
  }

  /**
   * Decodes a URL string using UTF-8 encoding. This method wraps
   * {@link URLDecoder#decode(String, String)} with error handling and
   * requires Android TIRAMISU (API 33) or higher.
   *
   * <p>This method is useful for decoding query parameters or URL components
   * that have been URL-encoded.
   *
   * @param url The URL string to decode. Must not be null.
   * @return The decoded URL string, or an empty string if an error occurs.
   * @throws IllegalArgumentException if the URL is null.
   * @see URLDecoder#decode(String, String)
   */
  @NonNull
  @RequiresApi(api = Build.VERSION_CODES.TIRAMISU)
  public static String decodeURL(@NonNull String url) {
    try {
      return URLDecoder.decode(url, UTF_8);
    } catch (Exception error) {
      logger.error("Error found while decoding an url:", error);
      return "";
    }
  }

  /**
   * Extracts the host URL (scheme + host) from a full URL string. This method
   * returns the base URL without path, query, or fragment components.
   *
   * <p>Example: "https://example.com/path?query=1" → "https://example.com"
   *
   * @param urlString The URL to process. Must not be null.
   * @return The host URL string (scheme + host), or an empty string if parsing fails.
   * @see URI
   */
  public static String extractHostUrl(String urlString) {
    try {
      URI uri = new URI(urlString);
      return uri.getScheme() + "://" + uri.getHost();
    } catch (Exception error) {
      logger.error("Error extracting host domain from url:", error);
      return "";
    }
  }

  /**
   * Checks whether a URL represents only a host (no path or query parameters).
   * This method returns {@code true} if the URL has no path component or the
   * path is "/" (root).
   *
   * <p>Examples:
   * <ul>
   * <li>"https://example.com" → {@code true}</li>
   * <li>"https://example.com/" → {@code true}</li>
   * <li>"https://example.com/path" → {@code false}</li>
   * </ul>
   *
   * @param url The URL to check. Must not be null.
   * @return {@code true} if the URL is host-only, {@code false} otherwise.
   * @see URL#getPath()
   */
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

  /**
   * Validates an email address using basic format checking. This method verifies
   * that the email contains an "@" symbol, has a non-empty local part and domain
   * part, and that the local part contains only allowed characters.
   *
   * <p><strong>Validation rules:</strong>
   * <ul>
   * <li>Email must contain exactly one "@" symbol.</li>
   * <li>Local part (before "@") must not be empty.</li>
   * <li>Domain part (after "@") must not be empty and must contain a dot.</li>
   * <li>Local part must match the regex pattern: {@code ^[A-Za-z0-9._%+-]+$}.</li>
   * </ul>
   *
   * @param email The email address to validate. May be null.
   * @return {@code true} if the email is valid, {@code false} otherwise.
   */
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

  /**
   * Retrieves the favicon URL for a given website by checking common locations
   * and parsing HTML link tags. This method first attempts the standard
   * {@code /favicon.ico} location, then parses the page HTML for any
   * {@code link} tags with {@code rel} attributes containing "icon" or
   * "shortcut icon".
   *
   * <p>Favicon availability is verified via HEAD requests before returning.
   *
   * @param websiteUrl The website URL to fetch the favicon for. Must not be null.
   * @return The favicon URL string, or {@code null} if no favicon is found.
   * @see #isFaviconAvailable(String)
   * @see Jsoup
   */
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

  /**
   * Checks whether a favicon URL is available by sending an HTTP HEAD request
   * and verifying that the server responds with HTTP 200 OK. This method is
   * used by {@link #getFaviconUrl(String)} to validate favicon URLs before
   * returning them.
   *
   * @param faviconUrl The favicon URL to check. Must not be null.
   * @return {@code true} if the favicon URL returns HTTP 200 OK,
   * {@code false} otherwise.
   * @see HttpURLConnection#getResponseCode()
   */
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

  /**
   * Fetches the file size of a remote resource by sending an HTTP HEAD request
   * and reading the "Content-Length" header from the response. This method is
   * useful for determining file sizes before downloading without transferring
   * the entire file content.
   *
   * <p>The HEAD request retrieves only the response headers, making it efficient
   * for checking file metadata. If the server does not provide a Content-Length
   * header, the method returns -1L.
   *
   * @param httpClient The OkHttpClient instance to use for the request.
   * @param url        The URL of the file to check. Must not be null.
   * @return The file size in bytes, or -1L if the server does not provide
   * the Content-Length header or an error occurs.
   * @see Response#header(String)
   */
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

  /**
   * Checks for actual internet connectivity by attempting a GET request to a
   * well-known, reliable host (google.com). This method verifies that the device
   * can reach the internet and receive a successful HTTP 200 response.
   *
   * <p>The connection uses a 1-second timeout for both connect and read operations
   * to provide a quick response without blocking the calling thread. This method
   * should be called on a background thread to prevent UI freezes.
   *
   * @return {@code true} if the internet connection is active and responsive,
   * {@code false} otherwise.
   * @see HttpURLConnection
   */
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

  /**
   * Encodes spaces in a URL string as the URL-encoded hex representation "%20".
   * This is a simple utility for URL encoding spaces without affecting other
   * characters.
   *
   * <p>Example: "<a href="https://example.com/my">...</a> file.txt" →
   * "<a href="https://example.com/my%20file.txt">...</a>"
   *
   * @param inputUrl The URL string to encode. Must not be null.
   * @return The URL string with spaces replaced by "%20".
   */
  public static String encodeSpaceAsUrlHex(String inputUrl) {
    return inputUrl.replace(" ", "%20");
  }

  /**
   * Extracts the base domain (second-level domain) from a URL. This method
   * returns the second-to-last part of the domain name, which typically
   * represents the core domain without subdomains or top-level domains.
   *
   * <p>Examples:
   * <ul>
   * <li>"sub.example.com" → "example"</li>
   * <li>"example.co.uk" → "co" (when split by .)</li>
   * <li>"example.com" → "example"</li>
   * </ul>
   *
   * @param urlString The URL to process. Must not be null.
   * @return The base domain name, or {@code null} if an error occurs.
   */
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

  /**
   * Extracts and returns the host component from a URL string. This method
   * uses {@link URL#getHost()} to retrieve the domain or IP address of the URL.
   *
   * @param urlString The URL to process. May be null.
   * @return The host name or IP address, or {@code null} if the URL is invalid
   * or the input is null.
   */
  @Nullable
  public static String getHostFromUrl(@NotNull String urlString) {
    try {
      return new URL(urlString).getHost();
    } catch (Exception error) {
      logger.error(error);
      return null;
    }
  }

  /**
   * Constructs a Google Favicon service URL for retrieving a website's favicon.
   * This method generates a URL that requests the favicon in 128x128 size.
   *
   * <p>The Google Favicon service provides a convenient way to fetch favicons
   * from any domain without implementing custom scraping logic.
   *
   * @param domainUrl The domain URL (e.g., "example.com"). Must not be null.
   * @return A Google Favicon service URL string.
   * @see <a href="https://www.google.com/s2/favicons">Google Favicon Service</a>
   */
  public static String getGoogleFaviconUrl(@NotNull String domainUrl) {
    return "https://www.google.com/s2/favicons?domain="
        + domainUrl + "&sz=128";
  }

  /**
   * Checks whether a URL has expired by performing an HTTP HEAD request and
   * checking if the response code is 400 or higher. This method is useful for
   * validating that a resource is still accessible before attempting to download
   * or process it.
   *
   * <p>The HEAD request uses 5-second connect and read timeouts to avoid
   * blocking the calling thread for too long.
   *
   * @param urlString The URL to check. Must not be null.
   * @return {@code true} if the URL returns a 400+ status code or if an error
   * occurs (considered expired), {@code false} if the response is successful.
   * @see HttpURLConnection#getResponseCode()
   */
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

  /**
   * Removes the "www." prefix from a URL if present. This is useful for
   * normalizing domain names to a consistent format for comparison or
   * display purposes.
   *
   * <p>Example: "www.example.com" → "example.com"
   *
   * @param url The URL to process. Must not be null.
   * @return The URL with "www." removed, or the original URL if an error occurs.
   */
  public static String removeWwwFromUrl(@NotNull String url) {
    try {
      return url.replaceFirst("www\\.", "");
    } catch (Exception error) {
      logger.error("Error found while removing www from url", error);
      return url;
    }
  }

  /**
   * Fetches web page content with optional retry support. This method wraps
   * {@link #fetchMobileWebPageContent(String)} and retries on failure up to
   * the specified number of attempts.
   *
   * <p>If retry is disabled or {@code numOfRetry} is 0, the method attempts
   * a single fetch without retries.
   *
   * @param url        The target URL to fetch. Must not be null.
   * @param retry      If true, retry on failure up to {@code numOfRetry} times.
   * @param numOfRetry Maximum number of retry attempts.
   * @return The HTML content as a string, or {@code null} if all attempts fail.
   * @see #fetchMobileWebPageContent(String)
   */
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

  /**
   * Normalizes a URL by decoding and re-encoding query parameters in a consistent
   * order. This method extracts the scheme, host, and path from the URL, then
   * processes the query string by decoding each parameter, sorting them
   * alphabetically, and re-encoding them with proper UTF-8 encoding.
   *
   * <p><strong>Normalization steps:</strong>
   * <ol>
   * <li>Replaces escaped slashes ("\\/") with standard slashes ("/").</li>
   * <li>Parses the URL using {@link URI} to extract components.</li>
   * <li>Decodes all query parameters using {@link URLDecoder} with UTF-8.</li>
   * <li>Sorts parameters alphabetically using {@link TreeMap}.</li>
   * <li>Re-encodes parameters using {@link URLEncoder} with UTF-8.</li>
   * <li>Reconstructs the normalized URL with sorted parameters.</li>
   * </ol>
   *
   * <p>This is useful for comparing URLs that may have different parameter orders
   * but represent the same resource. The sorting ensures consistent URL strings
   * for caching or duplicate detection.
   *
   * @param url The URL to normalize. Must not be null.
   * @return The normalized URL with sorted query parameters, or the original URL
   * if normalization fails.
   * @see URI
   * @see URLDecoder
   * @see URLEncoder
   */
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
        String key = URLDecoder.decode(pair[0], UTF_8);
        String value = pair.length > 1
            ? URLDecoder.decode(pair[1], UTF_8)
            : "";
        queryParams.put(key, value);
      }

      StringBuilder normalizedQuery = new StringBuilder();
      for (Map.Entry<String, String> entry : queryParams.entrySet()) {
        if (normalizedQuery.length() > 0) normalizedQuery.append("&");
        String encodedKey = encode(entry.getKey(), UTF_8);
        normalizedQuery.append(encodedKey);
        normalizedQuery.append("=");
        String encodedValue = encode(entry.getValue(), UTF_8);
        normalizedQuery.append(encodedValue);
      }

      return baseUrl + "?" + normalizedQuery;
    } catch (Exception error) {
      logger.error("Error normalize url", error);
      return url;
    }
  }

  /**
   * Convenience method for fetching mobile web page content with default settings.
   * This overload calls {@link #fetchMobileWebPageContent(String, boolean, int, int)}
   * with retry disabled, 0 retry attempts, and a 30-second timeout.
   *
   * @param url The target URL to fetch. Must not be null.
   * @return The HTML content as a string, or {@code null} if the request fails.
   * @see #fetchMobileWebPageContent(String, boolean, int, int)
   */
  private static String fetchMobileWebPageContent(@NotNull String url) {
    return fetchMobileWebPageContent(url, false, 0, 30);
  }

  /**
   * Fetches the HTML content of a mobile web page with optional retry support
   * and user-agent rotation. This method cycles through a list of default mobile
   * user agents to improve success rates on sites that block certain user agents.
   *
   * <p><strong>Features:</strong>
   * <ul>
   * <li>Rotates through multiple mobile user agents for each attempt.</li>
   * <li>Configurable number of retry attempts.</li>
   * <li>Customizable timeout in seconds.</li>
   * <li>Exponential backoff delay between retries (200ms * attempt count).</li>
   * <li>Returns the page content as a string on success.</li>
   * </ul>
   *
   * <p>The method uses {@link HttpClientProvider#getOkHttpClient(int, int)} to
   * create a client with the specified timeout. Retry attempts only occur if
   * {@code allowRetry} is true and {@code numOfRetry} > 0.
   *
   * @param url            The target URL to fetch. Must not be null.
   * @param allowRetry     If true, retry on failure up to {@code numOfRetry} times.
   * @param numOfRetry     Maximum number of retry attempts (ignored if allowRetry false).
   * @param timeoutSeconds Connect and read timeout in seconds.
   * @return The HTML content as a string, or {@code null} if all attempts fail.
   * @see #APP_DEFAULT_MOBILE_AGENTS
   * @see #APP_ALL_MEDIA_TYPES
   */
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

  /**
   * Callback interface for handling asynchronous results from network operations.
   * Implement this interface to receive results when an operation completes.
   *
   * @param <T> The type of the result value.
   */
  public interface ResponseHandler<T> {
    void onResult(T value);
  }
}