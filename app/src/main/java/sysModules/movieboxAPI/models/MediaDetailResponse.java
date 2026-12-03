package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Response model for subject detail API requests. This class encapsulates the
 * server response including a status code, message, and the full movie or
 * TV show subject data along with its resource detectors for streaming
 * availability.
 *
 * <p>The {@code code} field indicates the response status, where {@code 200}
 * typically represents success. The {@code message} field provides a
 * human-readable description, defaulting to "success" if not provided.
 * The {@code data} field contains the complete {@link MovieSubject} with
 * all metadata including seasons, cast, and genres. The
 * {@code resourceDetectors} field lists available streaming platforms where
 * the content can be watched.
 *
 * <p>String fields are sanitized to default values if null. The data field
 * may be null if the request failed or the subject was not found. Includes
 * equals, hashCode, and toString implementations for proper object handling.
 *
 * @see MovieSubject
 * @see ResourceDetector
 * @see #getCode()
 * @see #getData()
 * @see #getResourceDetectors()
 */
public class MediaDetailResponse {
  private int code = 200;
  private String message = "success";
  private MovieSubject data = null;
  private List<ResourceDetector> resourceDetectors = new ArrayList<>();

  public MediaDetailResponse() {}

  public MediaDetailResponse(int code, String message, MovieSubject data,
                             List<ResourceDetector> resourceDetectors) {
    this.code = code;
    this.message = message != null ? message : "success";
    this.data = data;
    this.resourceDetectors = resourceDetectors != null ? resourceDetectors : new ArrayList<>();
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
    this.message = message != null ? message : "success";
  }

  public MovieSubject getData() {
    return data;
  }

  public void setData(MovieSubject data) {
    this.data = data;
  }

  public List<ResourceDetector> getResourceDetectors() {
    return resourceDetectors;
  }

  public void setResourceDetectors(List<ResourceDetector> resourceDetectors) {
    this.resourceDetectors = resourceDetectors != null ? resourceDetectors : new ArrayList<>();
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    MediaDetailResponse that = (MediaDetailResponse) o;
    return code == that.code &&
        Objects.equals(message, that.message) &&
        Objects.equals(data, that.data) &&
        Objects.equals(resourceDetectors, that.resourceDetectors);
  }

  @Override
  public int hashCode() {
    return Objects.hash(code, message, data, resourceDetectors);
  }

  @NonNull
  @Override
  public String toString() {
    return "SubjectDetailResponse{" +
        "code=" + code +
        ", message='" + message + '\'' +
        ", data=" + data +
        ", resourceDetectors=" + resourceDetectors +
        '}';
  }
}