package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * Response model for search API requests. This class encapsulates the server
 * response including a status code and the search result data containing
 * matching movie or TV show subjects.
 *
 * <p>The {@code code} field indicates the response status, where {@code 200}
 * typically represents success, and other values indicate various error
 * conditions. The {@code data} field contains the actual search results
 * with movie subjects when the request is successful.
 *
 * <p>This class provides a default constructor for deserialization and a
 * parameterized constructor for convenience. Both fields are mutable with
 * getter and setter methods. Includes equals, hashCode, and toString
 * implementations for proper object handling and debugging.
 *
 * @see SearchData
 * @see #getCode()
 * @see #getData()
 */
public class SearchResponse {
  private int code = 200;
  private SearchData data = null;

  public SearchResponse() {}

  public SearchResponse(int code, SearchData data) {
    this.code = code;
    this.data = data;
  }

  public int getCode() {
    return code;
  }

  public void setCode(int code) {
    this.code = code;
  }

  public SearchData getData() {
    return data;
  }

  public void setData(SearchData data) {
    this.data = data;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    SearchResponse that = (SearchResponse) o;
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
    return "SearchResponse{" +
        "code=" + code +
        ", data=" + data +
        '}';
  }
}