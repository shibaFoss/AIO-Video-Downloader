package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * Request model for fetching a paginated list of movies or TV shows from a
 * specific category. This class encapsulates the category identifier, page
 * number, and page size parameters required for list retrieval API calls.
 *
 * <p>The {@code categoryId} identifies the content category (e.g., trending,
 * popular, new releases, action, comedy). The {@code page} and {@code pageSize}
 * control pagination, allowing the client to request specific result windows.
 *
 * <p>This class provides a default constructor for deserialization and a
 * parameterized constructor for convenience. It includes equals, hashCode,
 * and toString implementations for proper object handling and debugging.
 *
 * @see #getCategoryId()
 * @see #getPage()
 * @see #getPageSize()
 */
public class GetListRequest {
  private int categoryId;
  private int page;
  private int pageSize;

  public GetListRequest() {}

  public GetListRequest(int categoryId, int page, int pageSize) {
    this.categoryId = categoryId;
    this.page = page;
    this.pageSize = pageSize;
  }

  public int getCategoryId() {
    return categoryId;
  }

  public void setCategoryId(int categoryId) {
    this.categoryId = categoryId;
  }

  public int getPage() {
    return page;
  }

  public void setPage(int page) {
    this.page = page;
  }

  public int getPageSize() {
    return pageSize;
  }

  public void setPageSize(int pageSize) {
    this.pageSize = pageSize;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    GetListRequest that = (GetListRequest) o;
    return categoryId == that.categoryId &&
        page == that.page &&
        pageSize == that.pageSize;
  }

  @Override
  public int hashCode() {
    return Objects.hash(categoryId, page, pageSize);
  }

  @NonNull
  @Override
  public String toString() {
    return "GetListRequest{" +
        "categoryId=" + categoryId +
        ", page=" + page +
        ", pageSize=" + pageSize +
        '}';
  }
}