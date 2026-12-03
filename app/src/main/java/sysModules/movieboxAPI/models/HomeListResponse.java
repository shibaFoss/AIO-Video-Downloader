package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * Response model for home screen movie list API requests.
 * This class encapsulates the server response including a status code
 * and the home list data payload containing movie subjects.
 *
 * <p>The {@code code} field indicates the response status, where {@code 200}
 * typically represents success, and other values indicate various error
 * conditions. The {@code data} field contains the actual home screen content
 * with movie lists for different categories when the request is successful.
 *
 * <p>This class provides a default constructor for deserialization and a
 * parameterized constructor for convenience. Both fields are mutable with
 * getter and setter methods. Includes equals, hashCode, and toString
 * implementations for proper object handling and debugging.
 *
 * @see HomeListData
 * @see #getCode()
 * @see #getData()
 */
public class HomeListResponse {
  private int code = 200;
  private HomeListData data = null;

  public HomeListResponse() {}

  public HomeListResponse(int code, HomeListData data) {
    this.code = code;
    this.data = data;
  }

  public int getCode() {
    return code;
  }

  public void setCode(int code) {
    this.code = code;
  }

  public HomeListData getData() {
    return data;
  }

  public void setData(HomeListData data) {
    this.data = data;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    HomeListResponse that = (HomeListResponse) o;
    return code == that.code &&
        Objects.equals(data, that.data);
  }

  @Override
  public int hashCode() {
    return Objects.hash(code, data);
  }

  @NonNull
  @Override
  public String toString() {
    return "HomeListResponse{" +
        "code=" + code +
        ", data=" + data +
        '}';
  }
}