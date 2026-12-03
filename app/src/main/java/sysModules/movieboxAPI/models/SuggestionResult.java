package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Response model for movie search suggestions from the remote API.
 * This class encapsulates the server response containing a list of
 * suggested search queries and an optional status code for error handling.
 *
 * <p>The {@code data} field is initialized with an empty list to avoid
 * null pointer exceptions when the response is deserialized. The list
 * is mutable internally but exposed as an unmodifiable view via the
 * getter to prevent external modification.
 *
 * <p>The {@code code} field can be used to indicate success (0) or
 * various error conditions from the server. Use {@link #setCode(int)}
 * to update the status and {@link #getCode()} to retrieve it.
 *
 * @see #getData()
 * @see #setCode(int)
 */
public class SuggestionResult {
  private int code = 0;
  private List<String> data = new ArrayList<>();

  public SuggestionResult() {}

  public SuggestionResult(int code, List<String> data) {
    this.code = code;
    this.data = data != null ? data : new ArrayList<>();
  }

  public int getCode() {
    return code;
  }

  public void setCode(int code) {
    this.code = code;
  }

  public List<String> getData() {
    return data;
  }

  public void setData(List<String> data) {
    this.data = data != null ? data : new ArrayList<>();
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    SuggestionResult that = (SuggestionResult) o;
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
    return "SearchSuggestionsResponse{" +
        "code=" + code +
        ", data=" + data +
        '}';
  }
}