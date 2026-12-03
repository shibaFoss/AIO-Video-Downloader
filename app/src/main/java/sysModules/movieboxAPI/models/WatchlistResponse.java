package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * Response model for watchlist API operations (view, add, update, remove).
 * This class encapsulates the server response including a status code,
 * human-readable message, and the watchlist data payload.
 *
 * <p>The {@code code} field indicates the response status, where {@code 0}
 * typically represents success, and non-zero values indicate various error
 * conditions. The {@code message} field provides a human-readable description,
 * useful for displaying error messages to the user. The {@code data} field
 * contains the actual watchlist content when the operation is successful.
 *
 * <p>This class provides a default constructor for deserialization and a
 * parameterized constructor for convenience. All fields are mutable with
 * getter and setter methods, with null sanitization for message strings.
 * Includes equals, hashCode, and toString implementations for proper
 * object handling and debugging.
 *
 * @see WatchlistData
 * @see #getCode()
 * @see #getMessage()
 * @see #getData()
 */
public class WatchlistResponse {
  private int code = 0;
  private String message = "";
  private WatchlistData data = null;

  public WatchlistResponse() {}

  public WatchlistResponse(int code, String message, WatchlistData data) {
    this.code = code;
    this.message = message != null ? message : "";
    this.data = data;
  }

  public int getCode() {
    return code;
  }

  public void setCode(int code) {
    this.code = code;
  }

  public String getMessage() {
    return message;
  }

  public void setMessage(String message) {
    this.message = message != null ? message : "";
  }

  public WatchlistData getData() {
    return data;
  }

  public void setData(WatchlistData data) {
    this.data = data;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    WatchlistResponse that = (WatchlistResponse) o;
    return code == that.code &&
        Objects.equals(message, that.message) &&
        Objects.equals(data, that.data);
  }

  @Override
  public int hashCode() {
    return Objects.hash(code, message, data);
  }

  @NonNull
  @Override
  public String toString() {
    return "WatchlistResponse{" +
        "code=" + code +
        ", message='" + message + '\'' +
        ", data=" + data +
        '}';
  }
}