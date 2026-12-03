package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.Map;
import java.util.Objects;

/**
 * Data model representing the subject (movie or TV show) within a watchlist item.
 * This class contains the core metadata for a content item including its
 * unique identifier, type, title, cover image, IMDB rating, and release date.
 *
 * <p>The {@code subjectId} uniquely identifies the movie or show. The
 * {@code subjectType} distinguishes between different content types such as
 * movies (1) or TV series (2). The {@code cover} field is a map containing
 * image URLs for different sizes (e.g., "small", "medium", "large").
 *
 * <p>All string fields are sanitized to empty strings if null to prevent
 * null pointer exceptions. The cover map may be null if no cover images
 * are available. Includes equals, hashCode, and toString implementations
 * for proper object handling and debugging.
 *
 * @see WatchlistItem
 * @see #getSubjectId()
 * @see #getSubjectType()
 * @see #getTitle()
 * @see #getCover()
 */
public class WatchlistItemSubject {
  private String subjectId = "";
  private int subjectType = 1;
  private String title = "";
  private Map<String, String> cover = null;
  private String imdbRatingValue = "";
  private String releaseDate = "";

  public WatchlistItemSubject() {}

  public WatchlistItemSubject(String subjectId, int subjectType, String title,
                              Map<String, String> cover, String imdbRatingValue,
                              String releaseDate) {
    this.subjectId = subjectId != null ? subjectId : "";
    this.subjectType = subjectType;
    this.title = title != null ? title : "";
    this.cover = cover;
    this.imdbRatingValue = imdbRatingValue != null ? imdbRatingValue : "";
    this.releaseDate = releaseDate != null ? releaseDate : "";
  }

  public String getSubjectId() {
    return subjectId;
  }

  public void setSubjectId(String subjectId) {
    this.subjectId = subjectId != null ? subjectId : "";
  }

  public int getSubjectType() {
    return subjectType;
  }

  public void setSubjectType(int subjectType) {
    this.subjectType = subjectType;
  }

  public String getTitle() {
    return title;
  }

  public void setTitle(String title) {
    this.title = title != null ? title : "";
  }

  public Map<String, String> getCover() {
    return cover;
  }

  public void setCover(Map<String, String> cover) {
    this.cover = cover;
  }

  public String getImdbRatingValue() {
    return imdbRatingValue;
  }

  public void setImdbRatingValue(String imdbRatingValue) {
    this.imdbRatingValue = imdbRatingValue != null ? imdbRatingValue : "";
  }

  public String getReleaseDate() {
    return releaseDate;
  }

  public void setReleaseDate(String releaseDate) {
    this.releaseDate = releaseDate != null ? releaseDate : "";
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    WatchlistItemSubject that = (WatchlistItemSubject) o;
    return subjectType == that.subjectType &&
        Objects.equals(subjectId, that.subjectId) &&
        Objects.equals(title, that.title) &&
        Objects.equals(cover, that.cover) &&
        Objects.equals(imdbRatingValue, that.imdbRatingValue) &&
        Objects.equals(releaseDate, that.releaseDate);
  }

  @Override
  public int hashCode() {
    return Objects.hash(subjectId, subjectType, title,
        cover, imdbRatingValue, releaseDate);
  }

  @NonNull
  @Override
  public String toString() {
    return "WatchlistItemSubject{" +
        "subjectId='" + subjectId + '\'' +
        ", subjectType=" + subjectType +
        ", title='" + title + '\'' +
        ", cover=" + cover +
        ", imdbRatingValue='" + imdbRatingValue + '\'' +
        ", releaseDate='" + releaseDate + '\'' +
        '}';
  }
}