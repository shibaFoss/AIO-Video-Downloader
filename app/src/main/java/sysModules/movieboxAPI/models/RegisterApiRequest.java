package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * Request model for user registration API calls. This class encapsulates the
 * account identifier, password, OTP (one-time password) for verification,
 * and authentication type required to create a new user account.
 *
 * <p>The {@code account} field holds the user's email address or username.
 * The {@code password} field contains the user's password (should be
 * transmitted over HTTPS only). The {@code otp} field holds the one-time
 * password delivered to the user's email or phone for verification. The
 * {@code authType} field indicates the authentication method, with {@code 1}
 * typically representing standard email/password registration.
 *
 * <p>This class provides a default constructor for deserialization and a
 * parameterized constructor for convenience. It includes equals, hashCode,
 * and toString implementations for proper object handling and debugging.
 *
 * <p>Security note: The password and OTP fields should be handled with care
 * and should not be logged or stored persistently. Use secure communication
 * channels (HTTPS) when transmitting this request.
 *
 * @see #getAccount()
 * @see #getPassword()
 * @see #getOtp()
 * @see #getAuthType()
 */
public class RegisterApiRequest {
  private String account;
  private String password;
  private String otp;
  private int authType = 1;

  public RegisterApiRequest() {}

  public RegisterApiRequest(String account, String password,
                            String otp, int authType) {
    this.account = account;
    this.password = password;
    this.otp = otp;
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

  public String getOtp() {
    return otp;
  }

  public void setOtp(String otp) {
    this.otp = otp;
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
    RegisterApiRequest that = (RegisterApiRequest) o;
    return authType == that.authType &&
        Objects.equals(account, that.account) &&
        Objects.equals(password, that.password) &&
        Objects.equals(otp, that.otp);
  }

  @Override
  public int hashCode() {
    return Objects.hash(account, password, otp, authType);
  }

  @NonNull
  @Override
  public String toString() {
    return "RegisterApiRequest{" +
        "account='" + account + '\'' +
        ", password='" + password + '\'' +
        ", otp='" + otp + '\'' +
        ", authType=" + authType +
        '}';
  }
}