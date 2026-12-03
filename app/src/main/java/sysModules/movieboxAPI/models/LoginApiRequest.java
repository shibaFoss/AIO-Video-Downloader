package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * Request model for user login API calls. This class encapsulates the credentials
 * and authentication type required to authenticate a user with the server.
 *
 * <p>The {@code account} field holds the user's email address or username.
 * The {@code password} field contains the user's password in plain text
 * (should be transmitted over HTTPS only). The {@code authType} field
 * indicates the authentication method, with {@code 1} typically representing
 * standard password authentication.
 *
 * <p>This class provides a default constructor for deserialization and a
 * parameterized constructor for convenience. It includes equals, hashCode,
 * and toString implementations for proper object handling and debugging.
 *
 * <p>Security note: The password field should be handled with care and
 * should not be logged or stored persistently. Use secure communication
 * channels (HTTPS) when transmitting this request.
 *
 * @see #getAccount()
 * @see #getPassword()
 * @see #getAuthType()
 */
public class LoginApiRequest {
  private String account;
  private String password;
  private int authType = 1;

  public LoginApiRequest() {}

  public LoginApiRequest(String account, String password, int authType) {
    this.account = account;
    this.password = password;
    this.authType = authType;
  }

  public String getAccount() {
    return account;
  }

  public void setAccount(String account) {
    this.account = account;
  }

  public String getPassword() {
    return password;
  }

  public void setPassword(String password) {
    this.password = password;
  }

  public int getAuthType() {
    return authType;
  }

  public void setAuthType(int authType) {
    this.authType = authType;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    LoginApiRequest that = (LoginApiRequest) o;
    return authType == that.authType &&
        Objects.equals(account, that.account) &&
        Objects.equals(password, that.password);
  }

  @Override
  public int hashCode() {
    return Objects.hash(account, password, authType);
  }

  @NonNull
  @Override
  public String toString() {
    return "LoginApiRequest{" +
        "account='" + account + '\'' +
        ", password='" + password + '\'' +
        ", authType=" + authType +
        '}';
  }
}