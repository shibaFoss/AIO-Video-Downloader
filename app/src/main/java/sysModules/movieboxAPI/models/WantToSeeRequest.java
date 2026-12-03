package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * Request model for marking a movie or TV show as "Want to See" in the user's
 * watchlist. This class encapsulates the subject identifier, action type, and
 * subject type for the request to the remote API.
 *
 * <p>The {@code subjectId} is the unique identifier of the movie or show being
 * marked. The {@code action} field typically uses constants to indicate the
 * operation (e.g., add, remove, update status). The {@code subjectType} field
 * distinguishes between different content types such as movies, TV shows,
 * or episodes.
 *
 * <p>This class provides a default constructor for deserialization and a
 * parameterized constructor for convenience. It includes equals, hashCode,
 * and toString implementations for proper object handling and debugging.
 *
 * @see #getSubjectId()
 * @see #getAction()
 * @see #getSubjectType()
 */
public class WantToSeeRequest {
  private String subjectId;
  private int action;
  private int subjectType;

  public WantToSeeRequest() {}

  public WantToSeeRequest(String subjectId, int action, int subjectType) {
    this.subjectId = subjectId;
    this.action = action;
    this.subjectType = subjectType;
  }

  public String getSubjectId() {
    return subjectId;
  }

  public void setSubjectId(String subjectId) {
    this.subjectId = subjectId;
  }

  public int getAction() {
    return action;
  }

  public void setAction(int action) {
    this.action = action;
  }

  public int getSubjectType() {
    return subjectType;
  }

  public void setSubjectType(int subjectType) {
    this.subjectType = subjectType;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    WantToSeeRequest that = (WantToSeeRequest) o;
    return action == that.action &&
        subjectType == that.subjectType &&
        Objects.equals(subjectId, that.subjectId);
  }

  @Override
  public int hashCode() {
    return Objects.hash(subjectId, action, subjectType);
  }

  @NonNull
  @Override
  public String toString() {
    return "WantToSeeRequest{" +
        "subjectId='" + subjectId + '\'' +
        ", action=" + action +
        ", subjectType=" + subjectType +
        '}';
  }
}