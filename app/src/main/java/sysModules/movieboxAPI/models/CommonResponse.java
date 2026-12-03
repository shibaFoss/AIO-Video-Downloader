package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * Base response model for common API responses from the movie service.
 * This class provides a standardized structure for API responses that
 * include a status code and an optional message string.
 *
 * <p>The {@code code} field indicates the response status, where {@code 0}
 * typically represents success, and non-zero values indicate various error
 * conditions. The {@code message} field contains a human-readable description
 * of the response, useful for displaying error messages to the user or logging.
 *
 * <p>Both fields are mutable with getter and setter methods for flexibility.
 * The message field defaults to an empty string if not explicitly set.
 *
 * @see #getCode()
 * @see #setCode(int)
 * @see #getMessage()
 * @see #setMessage(String)
 */

public class CommonResponse {
  private int code = 0;
  private String message = "";

  public CommonResponse() {}

  public CommonResponse(int code, String message) {
    this.code = code;
    this.message = message != null ? message : "";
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

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    CommonResponse that = (CommonResponse) o;
    return code == that.code &&
        Objects.equals(message, that.message);
  }

  @Override
  public int hashCode() {
    return Objects.hash(code, message);
  }

  @NonNull
  @Override
  public String toString() {
    return "CommonResponse{" +
        "code=" + code +
        ", message='" + message + '\'' +
        '}';
  }
}