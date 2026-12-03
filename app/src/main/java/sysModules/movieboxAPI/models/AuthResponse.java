package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * Response model for authentication operations (login, signup, token refresh).
 * This class encapsulates the server response including status, message,
 * authentication token, and user profile data.
 *
 * <p>The {@code status} field indicates the overall result, typically "success"
 * or "error". The {@code message} field provides a human-readable description
 * of the response, useful for displaying to the user. The {@code token} field
 * contains the session token for authenticated API requests, and {@code user}
 * holds the authenticated user's profile information.
 *
 * <p>All string fields are sanitized to default values if null to prevent
 * null pointer exceptions. The token and user fields may be null if the
 * authentication attempt failed. Includes equals, hashCode, and toString
 * implementations for proper object handling and debugging.
 *
 * @see UserProfile
 * @see #getStatus()
 * @see #getToken()
 * @see #getUser()
 */
public class AuthResponse {
  private String status = "success";
  private String message = "";
  private String token = null;
  private UserProfile user = null;

  public AuthResponse() {}

  public AuthResponse(String status, String message,
                      String token, UserProfile user) {
    this.status = status != null ? status : "success";
    this.message = message != null ? message : "";
    this.token = token;
    this.user = user;
  }

  public String getStatus() {
    return status;
  }

  public void setStatus(String status) {
    this.status = status != null ? status : "success";
  }

  public String getMessage() {
    return message;
  }

  public void setMessage(String message) {
    this.message = message != null ? message : "";
  }

  public String getToken() {
    return token;
  }

  public void setToken(String token) {
    this.token = token;
  }

  public UserProfile getUser() {
    return user;
  }

  public void setUser(UserProfile user) {
    this.user = user;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    AuthResponse that = (AuthResponse) o;
    return Objects.equals(status, that.status) &&
        Objects.equals(message, that.message) &&
        Objects.equals(token, that.token) &&
        Objects.equals(user, that.user);
  }

  @Override
  public int hashCode() {
    return Objects.hash(status, message, token, user);
  }

  @NonNull
  @Override
  public String toString() {
    return "AuthResponse{" +
        "status='" + status + '\'' +
        ", message='" + message + '\'' +
        ", token='" + token + '\'' +
        ", user=" + user +
        '}';
  }
}