package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * Request model for OTP (One-Time Password) API calls. This class encapsulates
 * the account identifier, authentication type, and operation type required to
 * request or verify a one-time password via email or SMS.
 *
 * <p>The {@code account} field holds the user's email address or phone number
 * where the OTP will be sent. The {@code authType} field indicates the
 * authentication method, with {@code 1} typically representing standard
 * authentication. The {@code type} field specifies the operation type,
 * such as {@code 1} for OTP request or other values for verification purposes.
 *
 * <p>This class provides a default constructor for deserialization and a
 * parameterized constructor for convenience. It includes equals, hashCode,
 * and toString implementations for proper object handling and debugging.
 *
 * @see #getAccount()
 * @see #getAuthType()
 * @see #getType()
 */
public class OtpApiRequest {
  private String account;
  private int authType = 1;
  private int type = 1;

  public OtpApiRequest() {}

  public OtpApiRequest(String account, int authType, int type) {
    this.account = account;
    this.authType = authType;
    this.type = type;
  }

  public String getAccount() {
    return account;
  }

  public void setAccount(String account) {
    this.account = account;
  }

  public int getAuthType() {
    return authType;
  }

  public void setAuthType(int authType) {
    this.authType = authType;
  }

  public int getType() {
    return type;
  }

  public void setType(int type) {
    this.type = type;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    OtpApiRequest that = (OtpApiRequest) o;
    return authType == that.authType &&
        type == that.type &&
        Objects.equals(account, that.account);
  }

  @Override
  public int hashCode() {
    return Objects.hash(account, authType, type);
  }

  @NonNull
  @Override
  public String toString() {
    return "OtpApiRequest{" +
        "account='" + account + '\'' +
        ", authType=" + authType +
        ", type=" + type +
        '}';
  }
}