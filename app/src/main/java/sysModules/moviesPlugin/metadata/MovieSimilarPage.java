package sysModules.moviesPlugin.metadata;

import androidx.annotation.NonNull;

import java.util.Collections;
import java.util.List;

/**
 * One page of comparable titles - the "more like this" list for a single title.
 *
 * <p>Paginated wrapper around a list of {@link MovieSearchResult}, carrying the
 * page position alongside the items so a caller can tell whether more exist.
 *
 * <p><strong>Backs two different requests.</strong>
 * Both a title's similar titles and its recommendations land here, distinguished
 * only by which method asked. The type itself makes no attempt to record which,
 * so a caller that needed to know would have to carry that context itself.
 *
 * <p><strong>Negative {@link #totalPages} means "unknown", not "none".</strong>
 * {@code parsePaged} reads two payload shapes - a bare TMDB results array, and
 * a {@code {"items": [...], "total_pages": N}} wrapper - and only the wrapper
 * carries a page count. Rows written by the ordinary feed path are bare arrays,
 * so parsing one yields {@code totalPages == -1}. That sentinel is currently
 * harmless only because nothing reads this field yet; the moment pagination is
 * driven off it, every cached and shared bare-array row will report -1 as a real
 * page count. Treat a negative value as unknown rather than as the end of the
 * list.
 *
 * <p><strong>Nothing reads the page fields yet.</strong>
 * {@link #page} and {@link #totalPages} have no consumers in the app, and neither
 * has the similar-titles path that produces this type - the ViewModel method that
 * would call it is unwired. The type is built and cached but never displayed.
 * Anything built on it should fill in the page metadata deliberately rather than
 * assuming it is already correct.
 *
 * @see MovieMetadata#fetchSimilar(int, MovieMediaType, int)
 * @see MovieSearchResult
 */
public final class MovieSimilarPage {

  @NonNull public final List<MovieSearchResult> items;
  public final int page;
  public final int totalPages;

  /**
   * Constructs a page of comparable titles.
   *
   * <p>Stored as given - unlike the list fields on {@link MovieDetail}, this
   * list is not defensively copied or wrapped, so a caller retaining a reference
   * to the passed list can still mutate what this page exposes. Every current
   * caller passes a freshly parsed list and discards its own reference.
   *
   * @param items      Titles on this page; may be empty but not {@code null}.
   * @param page       One-based page number. Clamped to at least 1, so a
   *                   zero or negative input cannot produce a page zero.
   * @param totalPages Total pages available, or {@code -1} when the source
   *                   payload did not report it - see the class documentation.
   *                   Not validated, since {@code -1} is the meaningful sentinel.
   */
  public MovieSimilarPage(@NonNull List<MovieSearchResult> items,
                     int page, int totalPages) {
    this.items = items;
    this.page = Math.max(1, page);
    this.totalPages = totalPages;
  }

  /**
   * Builds the empty page returned when a comparable-title request fails.
   *
   * <p>Used by every failure path - missing API key, null response, absent
   * results, an unparseable body, or a title with no comparable titles - so all
   * of them produce the same shape and callers need only check for emptiness.
   *
   * <p>There is an important interaction with the in-memory cache: this empty
   * page is exactly the value that must not be memoised, or a single network
   * blip would pin an empty rail in place and mask the stale-cache fallback
   * underneath it. The cache layer's meaningfulness check is what enforces that.
   *
   * @param page The page that was being requested, clamped to at least 1.
   * @return A page with no items, {@code totalPages} equal to {@code page}.
   */
  @NonNull
  public static MovieSimilarPage empty(int page) {
    int safePage = Math.max(1, page);
    List<MovieSearchResult> results = Collections.emptyList();
    return new MovieSimilarPage(results, safePage, safePage);
  }
}
