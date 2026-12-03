package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Data container for search results from the movie API.
 * This class holds two lists of {@link MovieSubject} objects: a general
 * result list and an items list, which may represent different result
 * categories or filtered views of search results.
 *
 * <p>The {@code list} and {@code items} fields are both initialized to
 * empty ArrayLists to prevent null pointer exceptions during iteration.
 * The constructor and setters both sanitize null inputs to empty lists,
 * ensuring the lists are never null.
 *
 * <p>This class provides a default constructor for deserialization and a
 * parameterized constructor for convenience. It includes equals, hashCode,
 * and toString implementations for proper object handling and debugging.
 *
 * @see MovieSubject
 * @see #getList()
 * @see #getItems()
 */
public class SearchData {
  private List<MovieSubject> list = new ArrayList<>();
  private List<MovieSubject> items = new ArrayList<>();

  public SearchData() {}

  public SearchData(List<MovieSubject> list, List<MovieSubject> items) {
    this.list = list != null ? list : new ArrayList<>();
    this.items = items != null ? items : new ArrayList<>();
  }

  public List<MovieSubject> getList() {
    return list;
  }

  public void setList(List<MovieSubject> list) {
    this.list = list != null ? list : new ArrayList<>();
  }

  public List<MovieSubject> getItems() {
    return items;
  }

  public void setItems(List<MovieSubject> items) {
    this.items = items != null ? items : new ArrayList<>();
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    SearchData that = (SearchData) o;
    return Objects.equals(list, that.list) &&
        Objects.equals(items, that.items);
  }

  @Override
  public int hashCode() {
    return Objects.hash(list, items);
  }

  @NonNull
  @Override
  public String toString() {
    return "SearchData{" +
        "list=" + list +
        ", items=" + items +
        '}';
  }
}