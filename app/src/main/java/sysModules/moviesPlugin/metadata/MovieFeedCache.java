package sysModules.moviesPlugin.metadata;

import androidx.annotation.NonNull;

import io.objectbox.annotation.Entity;
import io.objectbox.annotation.Id;
import io.objectbox.annotation.Index;

/**
 * ObjectBox row holding one cached list of titles, keyed by an opaque string
 * rather than by structured columns.
 *
 * <p>This is the phone-local tier for everything list-shaped in the metadata
 * package, and it serves <em>two</em> kinds of content:
 * <ul>
 * <li><strong>Catalogue feeds.</strong> One row per page of a browsable shelf -
 *     trending, top-rated, language and provider filtered - identified by the
 *     enum constant's name.</li>
 * <li><strong>Comparable-title lists.</strong> One row per page of a single
 *     title's similar or recommended titles, identified by a synthetic name of
 *     the form {@code sim:<mediaType>:<tmdbId>}.</li>
 * </ul>
 * Sharing one table between them is why the key is a string rather than a
 * set of typed columns: the two live in different namespaces that cannot
 * collide, because enum names are upper-case identifiers and the synthetic names
 * are lower-case and colon-delimited. Both payloads are lists of titles with
 * essentially identical shape, so a second table would have stored the same kind
 * of row twice.
 *
 * <p><strong>Two payload shapes exist.</strong>
 * {@link #itemsJson} may hold either a bare TMDB results array or a
 * {@code {"items": [...], "total_pages": N}} wrapper. The wrapper form carries
 * the page count so pagination can continue; the bare form is what the ordinary
 * feed path writes. The reader accepts both and keys off the leading character,
 * so a row written by one path stays readable by the other.
 *
 * <p><strong>Why a string key at all.</strong>
 * It lets the country code, page number and feed name collapse into one indexed
 * equality lookup. The country belongs in the key because several feeds are
 * region-scoped, so the same shelf for two users in different countries is
 * genuinely different content.
 *
 * <p><strong>Freshness is per-category.</strong>
 * {@link #updatedAt} is interpreted against the owning category's own TTL rather
 * than a single global value, which is why nothing in this class needs to know
 * what it is caching. The expiry prune uses the longest TTL any category has, so
 * a slow-moving feed is never reclaimed while it is still considered fresh.
 *
 * <p><strong>Shared with other users.</strong>
 * Rows are mirrored to the {@code cacheMoviesFeed} PocketBase collection and read
 * back on a miss, so the first user to open a shelf pays for everyone after.
 * A mirror preserves the origin timestamp rather than restamping, which stops a
 * shared row re-mirroring itself in perpetuity.
 *
 * <p>This class holds no behaviour beyond key construction - every read, write,
 * freshness test and prune lives in {@link MovieMetadata}.
 *
 * @see MovieMetadata
 * @see MovieFeedCategory
 * @see #key(String, String, int)
 */
@Entity
public class MovieFeedCache {

  @Id public long objectBoxId = 0L;
  @Index @NonNull public String key = "";
  @NonNull public String itemsJson = "";
  @Index public long updatedAt = 0L;

  /**
   * Builds the composite cache key identifying one cached list.
   *
   * <p>Every reader and writer of this table derives its key through this single
   * method, which is what keeps the naming consistent. A key built ad hoc
   * anywhere else would be invisible to the index and silently never hit.
   *
   * <p>Format is {@code feedName|countryCode|page}. The pipe separator cannot
   * appear in any component, so the parts cannot run together ambiguously.
   *
   * @param feedName    Which list - an enum constant name for a catalogue feed, or
   *                    a synthetic {@code sim:} / {@code rec:} name for a
   *                    title's comparable titles. {@link MovieMetadata} supplies
   *                    it; callers do not build these strings themselves.
   * @param countryCode Region code, non-empty for region-scoped feeds. Pass an
   *                    empty string for lists that are not regional, which is
   *                    what the comparable-title paths do.
   * @param page        One-based page number.
   * @return The key to store and to look up by.
   */
  @NonNull
  static String key(@NonNull String feedName,
                    @NonNull String countryCode,
                    int page) {
    return feedName + "|" + countryCode + "|" + page;
  }
}