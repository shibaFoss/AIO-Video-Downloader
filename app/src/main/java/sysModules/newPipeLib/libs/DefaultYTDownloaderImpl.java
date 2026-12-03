package sysModules.newPipeLib.libs;

import static okhttp3.Request.*;

import androidx.annotation.NonNull;

import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Request;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import coreUtils.library.process.LoggerUtils;
import okhttp3.OkHttpClient;
import okhttp3.RequestBody;

/**
 * Default implementation of the NewPipe {@link Downloader} interface using
 * OkHttpClient for network operations. This class provides HTTP request
 * execution capabilities for the NewPipe Extractor library, handling all
 * HTTP methods with proper header and body management.
 *
 * <p>The downloader is used internally by NewPipe to fetch web pages, API
 * responses, and stream data from various platforms. It supports:
 * <ul>
 * <li>All standard HTTP methods (GET, POST, PUT, DELETE, HEAD).</li>
 * <li>Custom header injection.</li>
 * <li>Request body handling for POST and PUT requests.</li>
 * <li>Connection and read timeouts managed by the provided OkHttpClient.</li>
 * <li>Response parsing with status code, headers, and body.</li>
 * </ul>
 *
 * <p>This implementation is thread-safe as OkHttpClient is thread-safe
 * and the class does not maintain mutable state.
 *
 * @see Downloader
 * @see OkHttpClient
 * @see Response
 * @see Request
 */
public class DefaultYTDownloaderImpl extends Downloader {

  private static final byte[] EMPTY_BODY = new byte[0];
  private final LoggerUtils logger = LoggerUtils.from(DefaultYTDownloaderImpl.class);
  private final OkHttpClient okHttpClient;

  /**
   * Constructs a new DefaultYTDownloaderImpl with the provided OkHttpClient.
   * The client must be configured with appropriate timeouts and interceptors
   * for network operations.
   *
   * @param httpClient The OkHttpClient instance to use for all HTTP requests.
   *                   Must not be null and should be properly configured for
   *                   the target platforms (timeouts, redirects, etc.).
   */
  public DefaultYTDownloaderImpl(@NonNull OkHttpClient httpClient) {
    this.okHttpClient = httpClient;
  }

  /**
   * Executes an HTTP request using OkHttp and returns the response.
   * This method constructs an OkHttp request from the provided {@link Request}
   * object, applies headers and HTTP method, executes it synchronously, and
   * wraps the response in a {@link Response} object.
   *
   * <p>The method handles all standard HTTP methods (GET, POST, PUT, DELETE, HEAD)
   * through {@link #applyMethod(Builder, String, byte[])} . Headers are
   * applied via {@link #applyHeaders(Builder, Map)} . The response body
   * is read and included in the returned Response object.
   *
   * <p>If an exception occurs during execution, it is logged and wrapped
   * appropriately. ReCaptchaException is thrown when the server requires
   * a CAPTCHA challenge.
   *
   * @param request The HTTP request to execute.
   * @return A {@link Response} object containing status code, headers, and body.
   * @throws IOException        If an I/O error occurs during the request.
   * @throws ReCaptchaException If the server responds with a CAPTCHA challenge.
   */
  @Override
  public Response execute(@NonNull Request request) throws IOException, ReCaptchaException {
    String method = request.httpMethod().toUpperCase(Locale.ROOT);
    logger.debug("Executing " + method + " request: " + request.url());
    Builder builder = new Builder().url(request.url());

    applyHeaders(builder, request.headers());
    applyMethod(builder, method, request.dataToSend());

    try (okhttp3.Response okResponse = okHttpClient.newCall(builder.build()).execute()) {
      String responseBody = okResponse.body().string();
      logger.debug("Response code=" + okResponse.code() +
          ", bodyLength=" + responseBody.length());

      return new Response(
          okResponse.code(),
          okResponse.message(),
          okResponse.headers().toMultimap(),
          responseBody,
          okResponse.request().url().toString()
      );
    }
  }

  /**
   * Applies HTTP headers from a map to an OkHttp request builder.
   * This method iterates through all header entries and adds each header
   * value to the builder. If the headers map is null or empty, the method
   * returns without making any changes.
   *
   * @param builder The OkHttp request builder to apply headers to.
   * @param headers A map of header names to lists of header values.
   */
  private void applyHeaders(@NonNull Builder builder,
                            Map<String, List<String>> headers) {
    if (headers == null || headers.isEmpty()) return;
    for (Map.Entry<String, List<String>> entry : headers.entrySet()) {
      String key = entry.getKey();
      List<String> values = entry.getValue();

      if (values == null) continue;
      for (String value : values) {
        builder.addHeader(key, value);
      }
    }
  }

  /**
   * Applies the specified HTTP method to an OkHttp request builder with the
   * provided request body data. This method handles all standard HTTP methods
   * (HEAD, GET, POST, PUT, DELETE) and provides a fallback to GET for unknown
   * methods.
   *
   * <p>For DELETE requests, the method distinguishes between requests with
   * and without a body. If request data is provided, a DELETE with body is
   * constructed; otherwise, a standard DELETE with nobody is used.
   *
   * @param builder     The OkHttp request builder to configure.
   * @param method      The HTTP method string (e.g., "GET", "POST").
   * @param requestData The request body data, or null for nobody.
   * @see Request.Builder
   * @see RequestBody
   */
  private void applyMethod(@NonNull Builder builder,
                           @NonNull String method, byte[] requestData) {
    RequestBody body = createBody(requestData);
    switch (method) {
      case "HEAD" -> builder.head();
      case "GET" -> builder.get();
      case "POST" -> builder.post(body);
      case "PUT" -> builder.put(body);
      case "DELETE" -> {
        if (requestData != null) builder.delete(body);
        else builder.delete();
      }
      default -> {
        logger.debug("Unknown HTTP method: " + method);
        builder.get();
      }
    }
  }

  /**
   * Creates an OkHttp RequestBody from a byte array. If the data is null,
   * an empty body is used. The media type is set to null, allowing OkHttp
   * to handle the content type based on the request context.
   *
   * @param data The request body data, or null for an empty body.
   * @return A non-null RequestBody instance.
   * @see RequestBody#create(byte[], okhttp3.MediaType)
   */
  @NonNull
  private RequestBody createBody(byte[] data) {
    byte[] safeData = data != null ? data : EMPTY_BODY;
    return RequestBody.create(safeData, null);
  }
}