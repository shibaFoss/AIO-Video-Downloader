package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Data container for a user's watchlist response from the API.
 * This class holds a list of {@link WatchlistItem} objects representing
 * movies and shows that the user has marked as "Want to See".
 *
 * <p>The {@code items} list is initialized to an empty ArrayList to prevent
 * null pointer exceptions during iteration. The constructor and setter
 * both sanitize null inputs to empty lists, ensuring the list is never null.
 *
 * <p>This class provides a default constructor for deserialization and a
 * parameterized constructor for convenience. It includes equals, hashCode,
 * and toString implementations for proper object handling and debugging.
 *
 * @see WatchlistItem
 * @see #getItems()
 * @see #setItems(List)
 */
public class WatchlistData {
  private List<WatchlistItem> items = new ArrayList<>();

  public WatchlistData() {}

  public WatchlistData(List<WatchlistItem> items) {
    this.items = items != null ? items : new ArrayList<>();
  }

  public List<WatchlistItem> getItems() {
    return items;
  }

  public void setItems(List<WatchlistItem> items) {
    this.items = items != null ? items : new ArrayList<>();
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    WatchlistData that = (WatchlistData) o;
    return Objects.equals(items, that.items);
  }

  @Override
  public int hashCode() {
    return Objects.hash(items);
  }

  @NonNull
  @Override
  public String toString() {
    return "WatchlistData{" +
        "items=" + items +
        '}';
  }
}