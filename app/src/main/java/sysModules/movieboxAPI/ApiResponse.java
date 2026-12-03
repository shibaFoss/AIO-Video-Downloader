package sysModules.movieboxAPI;

/**
 * A simple data container for a key-value pair where the key is an integer
 * and the value is a string. This class provides a convenient way to return
 * or pass around paired data in a type-safe manner.
 *
 * <p>Instances are immutable after construction, making them safe for use
 * in concurrent contexts. The class provides getter methods for accessing
 * both the integer key and string value.
 *
 * <p>This is typically used for API responses or method returns where a
 * status code and message need to be paired together, such as HTTP response
 * handling or error reporting.
 *
 * @see #getFirst()
 * @see #getSecond()
 */
public final class ApiResponse {

  private final int first;
  private final String second;

  public ApiResponse(int first, String second) {
    this.first = first;
    this.second = second;
  }

  public int getFirst() {
    return first;
  }

  public String getSecond() {
    return second;
  }
}