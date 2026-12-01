package coreUtils.library.networks;

import androidx.annotation.NonNull;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.ConnectionPool;
import okhttp3.Dispatcher;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;

/**
 * Provider class for managing a singleton OkHttpClient instance with optimized
 * configuration for network operations. This class provides a centralized way
 * to obtain HTTP clients with consistent settings across the application,
 * including connection pooling, dispatcher configuration, protocol support,
 * and configurable timeouts.
 *
 * <p><strong>Core features:</strong>
 * <ul>
 * <li>Singleton client created lazily on first access.</li>
 * <li>Default timeouts: 15s connect, 20s read/write.</li>
 * <li>Connection pool with 20 idle connections for 5 minutes.</li>
 * <li>Dispatcher with 64 concurrent requests max and 16 per host.</li>
 * <li>Supports HTTP/2 and HTTP/1.1 protocols.</li>
 * <li>Follows redirects and retries on connection failures.</li>
 * </ul>
 *
 * @see OkHttpClient
 * @see ConnectionPool
 * @see Dispatcher
 */
public final class HttpClientProvider {

  private static volatile OkHttpClient okHttpClient;

  private HttpClientProvider() {}

  /**
   * Provides a singleton OkHttpClient instance with configurable timeouts,
   * connection pooling, and dispatcher settings. The client is created lazily
   * on first access with default timeout values (15s connect, 20s read/write)
   * and optimized for network operations with redirect handling and retry support.
   *
   * <p>The singleton pattern ensures efficient resource sharing across the
   * application, while the timeout parameters allow temporary customization
   * for specific operations. If the requested timeouts differ from the
   * defaults, a new client instance is created via {@link OkHttpClient.Builder}
   * to avoid modifying the shared instance.
   *
   * @param connectTimeout The connection timeout in seconds (minimum 1 second).
   * @param readTimeout    The read timeout in seconds (minimum 1 second).
   * @return A non-null OkHttpClient instance configured with the specified timeouts.
   * @see OkHttpClient
   * @see #getConnectionPool()
   * @see #getDispatcher()
   */
  public static OkHttpClient getOkHttpClient(int connectTimeout, int readTimeout) {
    if (okHttpClient == null) {
      synchronized (HttpClientProvider.class) {
        if (okHttpClient == null) {
          okHttpClient = new OkHttpClient.Builder()
              .followRedirects(true)
              .followSslRedirects(true)
              .retryOnConnectionFailure(true)
              .protocols(defaultProtocols())
              .connectTimeout(15, TimeUnit.SECONDS)
              .readTimeout(20, TimeUnit.SECONDS)
              .writeTimeout(20, TimeUnit.SECONDS)
              .connectionPool(getConnectionPool())
              .dispatcher(getDispatcher())
              .build();
        }
      }
    }

    int finalConnectTimeout = Math.max(connectTimeout, 1);
    int finalReadTimeout = Math.max(readTimeout, 1);

    if (okHttpClient.connectTimeoutMillis() != (long) finalConnectTimeout * 1000 ||
        okHttpClient.readTimeoutMillis() != (long) finalReadTimeout * 1000) {
      return okHttpClient.newBuilder()
          .connectTimeout(finalConnectTimeout, TimeUnit.SECONDS)
          .readTimeout(finalReadTimeout, TimeUnit.SECONDS)
          .build();
    }

    return okHttpClient;
  }

  /**
   * Returns a list of default protocols supported by the HTTP client.
   * This method provides a consistent set of protocols including HTTP/2
   * and HTTP/1.1, which are suitable for most network operations.
   *
   * <p>HTTP/2 offers improved performance with multiplexing and header
   * compression, while HTTP/1.1 serves as a fallback for compatibility
   * with older servers that do not support HTTP/2.
   *
   * @return A non-null list containing {@link Protocol#HTTP_2} and
   * {@link Protocol#HTTP_1_1} in that order.
   * @see Protocol
   */
  @NonNull
  private static List<Protocol> defaultProtocols() {
    return Arrays.asList(Protocol.HTTP_2, Protocol.HTTP_1_1);
  }

  /**
   * Creates and returns a connection pool for managing HTTP connections.
   * The pool is configured to keep up to 20 idle connections for 5 minutes
   * before evicting them, balancing resource utilization and connection
   * reuse efficiency.
   *
   * <p>Connection pooling reduces latency by reusing existing connections
   * for subsequent requests to the same host, improving overall network
   * performance.
   *
   * @return A non-null {@link ConnectionPool} with 20 max idle connections
   * and a 5-minute keep-alive duration.
   * @see ConnectionPool
   */
  @NonNull
  private static ConnectionPool getConnectionPool() {
    return new ConnectionPool(20, 5, TimeUnit.MINUTES);
  }

  /**
   * Configures and returns a dispatcher for managing asynchronous request
   * execution. The dispatcher is set to allow up to 64 concurrent requests
   * overall and up to 16 concurrent requests per host, providing a balance
   * between throughput and server load considerations.
   *
   * <p>These limits help prevent resource exhaustion and ensure fair
   * allocation of network resources across multiple hosts.
   *
   * @return A non-null {@link Dispatcher} with configured concurrency limits.
   * @see Dispatcher
   */
  @NonNull
  private static Dispatcher getDispatcher() {
    Dispatcher dispatcher = new Dispatcher();
    dispatcher.setMaxRequests(64);
    dispatcher.setMaxRequestsPerHost(16);
    return dispatcher;
  }
}