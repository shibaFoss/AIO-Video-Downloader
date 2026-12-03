package sysModules.movieboxAPI;

/**
 * A data class representing a cached HTTP response entry. This class stores
 * the response body along with the timestamp when the response was cached,
 * enabling time-based cache invalidation for API responses.
 *
 * <p>Instances are immutable after construction, making them safe for use
 * in concurrent contexts. The timestamp is typically used to check if the
 * cached response is still valid (e.g., within a 5-minute TTL window).
 *
 * <p>This class is used internally by {@link LocalApiEmulator} and
 * {@link MovieBoxApiInterceptor} to cache responses for frequently
 * accessed endpoints, reducing network usage and improving performance.
 *
 * @see LocalApiEmulator
 * @see MovieBoxApiInterceptor
 * @see #getTimestamp()
 * @see #getBody()
 */
public final class ResponseCacheEntry {
  private final long timestamp;
  private final String body;

  public ResponseCacheEntry(long timestamp, String body) {
    this.timestamp = timestamp;
    this.body = body;
  }

  public long getTimestamp() {
    return timestamp;
  }

  public String getBody() {
    return body;
  }
}