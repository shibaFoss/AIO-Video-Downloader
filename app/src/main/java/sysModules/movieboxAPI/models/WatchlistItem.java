package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * Data model representing a single item in a user's watchlist.
 * This class pairs a subject (movie or TV show) with a type indicator
 * that specifies the content category or status of the item.
 *
 * <p>The {@code type} field can be used to distinguish between different
 * content types such as movies, TV series, or episodes. The {@code subject}
 * contains the detailed metadata for the content item.
 *
 * <p>This class provides a default constructor for deserialization and a
 * parameterized constructor for convenience. It includes equals, hashCode,
 * and toString implementations for proper object handling and debugging.
 *
 * @see WatchlistItemSubject
 * @see #getType()
 * @see #getSubject()
 */
public class WatchlistItem {
  private int type = 0;
  private WatchlistItemSubject subject = null;

  public WatchlistItem() {}

  public WatchlistItem(int type, WatchlistItemSubject subject) {
    this.type = type;
    this.subject = subject;
  }

  public int getType() {
    return type;
  }

  public void setType(int type) {
    this.type = type;
  }

  public WatchlistItemSubject getSubject() {
    return subject;
  }

  public void setSubject(WatchlistItemSubject subject) {
    this.subject = subject;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    WatchlistItem that = (WatchlistItem) o;
    return type == that.type &&
        Objects.equals(subject, that.subject);
  }

  @Override
  public int hashCode() {
    return Objects.hash(type, subject);
  }

  @NonNull
  @Override
  public String toString() {
    return "WatchlistItem{" +
        "type=" + type +
        ", subject=" + subject +
        '}';
  }
}