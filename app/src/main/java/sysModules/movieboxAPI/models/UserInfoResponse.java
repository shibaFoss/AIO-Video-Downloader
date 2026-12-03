package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * Response model for user information API requests. This class encapsulates
 * the server response including login status, user mode, user profile data,
 * and session identifier for the authenticated user.
 *
 * <p>The {@code logged_in} flag indicates whether the user is currently
 * logged in. The {@code mode} field indicates the access mode, defaulting
 * to "Guest Access" if the user is not logged in. The {@code user} field
 * contains the complete {@link UserProfile} with user details. The
 * {@code session_id} field holds the session identifier for the current
 * session, used for subsequent authenticated API requests.
 *
 * <p>String fields are sanitized to default values if null. The user and
 * session_id fields may be null for guest users. Includes equals, hashCode,
 * and toString implementations for proper object handling and debugging.
 *
 * @see UserProfile
 * @see #isLogged_in()
 * @see #getMode()
 * @see #getUser()
 * @see #getSession_id()
 */
public class UserInfoResponse {
  private boolean logged_in = false;
  private String mode = "Guest Access";
  private UserProfile user = null;
  private String session_id = null;

  public UserInfoResponse() {}

  public UserInfoResponse(boolean logged_in, String mode,
                          UserProfile user, String session_id) {
    this.logged_in = logged_in;
    this.mode = mode != null ? mode : "Guest Access";
    this.user = user;
    this.session_id = session_id;
  }

  public boolean isLogged_in() {
    return logged_in;
  }

  public void setLogged_in(boolean logged_in) {
    this.logged_in = logged_in;
  }

  public String getMode() {
    return mode;
  }

  public void setMode(String mode) {
    this.mode = mode != null ? mode : "Guest Access";
  }

  public UserProfile getUser() {
    return user;
  }

  public void setUser(UserProfile user) {
    this.user = user;
  }

  public String getSession_id() {
    return session_id;
  }

  public void setSession_id(String session_id) {
    this.session_id = session_id;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    UserInfoResponse that = (UserInfoResponse) o;
    return logged_in == that.logged_in &&
        Objects.equals(mode, that.mode) &&
        Objects.equals(user, that.user) &&
        Objects.equals(session_id, that.session_id);
  }

  @Override
  public int hashCode() {
    return Objects.hash(logged_in, mode, user, session_id);
  }

  @NonNull
  @Override
  public String toString() {
    return "UserInfoResponse{" +
        "logged_in=" + logged_in +
        ", mode='" + mode + '\'' +
        ", user=" + user +
        ", session_id='" + session_id + '\'' +
        '}';
  }
}
