package sysModules.moviesPlugin.metadata;

import androidx.annotation.NonNull;

/**
 * The browsable shelves of the Movies catalogue - trending charts, top-rated
 * lists, and language, region or provider filters - each mapped to the TMDB
 * endpoint that serves it.
 *
 * <p>A constant is the app's unit of discovery. It supplies the shelf's display
 * {@link #title}, the request {@link #path}, the {@link #mediaType} used to
 * parse its results, a cache lifetime derived from {@link #volatileFeed}, and -
 * for one shelf - a TMDB watch-provider filter.
 *
 * <p><strong>The constant's name is its cache key.</strong>
 * {@link Enum#name()} is written verbatim into every cache row for that shelf,
 * so renaming a constant silently invalidates all of its cached pages. There is
 * no migration step for a rename.
 *
 * <p><strong>Paths are templates, not URLs.</strong>
 * {@link #path} is a relative fragment appended to the TMDB base, and only some
 * of them carry a query string - {@code trending/movie/week} has none while
 * {@code movie/top_rated?region={CC}} does - so the request builder chooses the
 * separator rather than assuming one. The {@code {CC}} placeholder is substituted
 * with the viewer's country at request time. That substitution is why a
 * region-scoped shelf such as {@link #LOCAL_MOVIES} is a distinct constant from
 * an unscoped one, rather than the same entry carrying a parameter.
 *
 * <p><strong>Every shelf is single-typed.</strong>
 * {@link #mediaType} names one concrete type per shelf, never a mixture: five
 * return films and five return series. It is used to pick the response parser
 * and the card style, and because the type is known up front no shelf has to
 * infer it from the individual results.
 *
 * <p><strong>Cache lifetime varies by shelf, and that was the point.</strong>
 * {@link #volatileFeed} separates the weekly trending charts from lists that
 * barely move, and {@link #ttlMillis()} turns that into a TTL applied both to
 * the local ObjectBox row and to the PocketBase mirror, so a shelf keeps the same
 * lifetime on every device that shares it. When all shelves shared one short TTL,
 * browsing the catalogue more than once a day refetched every list - the single
 * largest source of avoidable network traffic in this package.
 *
 * <p>The expiry prune deliberately does not consult {@link #ttlMillis()}; it
 * uses the longest TTL across all shelves, since pruning to a shorter cutoff
 * would delete rows that are still fresh for a slow-moving shelf.
 *
 * <p><strong>Watch-provider filters are re-validated at request time.</strong>
 * {@link #watchProviderId} refers to TMDB-controlled infrastructure, and a
 * provider can be retired. Rather than returning a permanently empty shelf, the
 * request path drops the provider filter and keeps the region when the id no
 * longer resolves.
 *
 * @see #ttlMillis()
 * @see #volatileFeed
 * @see #title
 * @see #path
 * @see #mediaType
 * @see #watchProviderId
 */
public enum MovieFeedCategory {

  TRENDING_MOVIES_WEEK("Trending Movies", "trending/movie/week", MovieMediaType.MOVIE, true),
  TRENDING_SERIES_WEEK("Trending Series", "trending/tv/week", MovieMediaType.TV, true),
  TRENDING_NEAR_YOU("Trending Near You", "trending/movie/week?region={CC}", MovieMediaType.MOVIE, true),
  LOCAL_MOVIES("Local Movies", "discover/movie?with_origin_country={CC}&sort_by=popularity.desc", MovieMediaType.MOVIE),
  LOCAL_SERIES("Local Series", "discover/tv?with_origin_country={CC}&sort_by=popularity.desc", MovieMediaType.TV),
  HINDI_MOVIES("Hindi Movies", "discover/movie?with_original_language=hi&sort_by=popularity.desc", MovieMediaType.MOVIE),
  JIO_HOTSTAR("JioHotstar", "discover/tv?with_watch_providers=2336&watch_region=IN", MovieMediaType.TV, 2336),
  TOP_RATED_MOVIES("Top Rated Movies", "movie/top_rated?region={CC}", MovieMediaType.MOVIE),
  TOP_RATED_SERIES("Top Rated Series", "tv/top_rated?region={CC}", MovieMediaType.TV),
  KOREAN_SHOWS("Korean Shows", "discover/tv?with_original_language=ko&sort_by=popularity.desc", MovieMediaType.TV);

  /**
   * Hours a trending feed stays valid. Trending charts are recomputed by TMDB
   * every week and their ordering is the whole point of the list, so a stale
   * chart is visibly wrong rather than merely old.
   */
  private static final long VOLATILE_HOURS = 24L;

  /**
   * Hours a stable feed stays valid. Top-rated and provider/language-filtered
   * lists barely move day to day - the same titles sit at the top for weeks -
   * so keeping them a week is not a meaningful loss of freshness and removes
   * roughly seven eighths of their network calls.
   */
  private static final long STABLE_HOURS = 168L;

  /**
   * Human-readable display name for this feed, used wherever the feed must be
   * presented to the user — tab labels, section headers, dropdown entries, and
   * navigation menus. The value is expected to be a localized, non-null string
   * already resolved for display, so consumers can assign it directly to a
   * {@link android.widget.TextView} or menu item without further processing.
   */
  @NonNull public final String title;

  /**
   * Request path or query fragment that identifies the remote content source
   * backing this feed. The value is appended to the base endpoint by the
   * networking layer to fetch the feed's payload, and is expected to be a
   * non-null, already-encoded path segment suitable for direct concatenation
   * or URL resolution without further escaping.
   */
  @NonNull public final String path;
  /**
   * Media category this feed returns, such as movie or TV. Used by the
   * rendering and filtering layers to select the correct layout, card style,
   * and detail behaviour for the feed's items, and to route the payload to the
   * appropriate parser when the source mixes content types.
   */
  @NonNull public final MovieMediaType mediaType;

  /**
   * TMDB watch-provider ID this feed filters by, or {@code -1} when the feed
   * has no provider filter. Provider IDs are TMDB-controlled and can be
   * retired, so {@link MovieMetadata} re-validates this at runtime and drops
   * the filter (keeping the region) when the ID disappears.
   */
  public final int watchProviderId;

  /**
   * Whether this feed is time-sensitive. {@code true} for trending charts,
   * whose ordering changes on a weekly cadence; {@code false} for lists that
   * are effectively static over any short window.
   */
  public final boolean volatileFeed;

  /**
   * How long a cached copy of this feed stays fresh.
   *
   * <p>Read from the local ObjectBox row and again on the PocketBase mirror, so
   * a feed keeps the same lifetime on every device that shares it. The
   * comparable-title lists built by {@code fetchTitleList} deliberately do NOT
   * use this value - they are paginated sub-resources of a single title rather
   * than browsable feeds, and they keep their own fixed TTL.
   *
   * @return The TTL in milliseconds for this category.
   */
  public long ttlMillis() {
    return (volatileFeed ? VOLATILE_HOURS : STABLE_HOURS) * 3600L * 1000L;
  }

  /**
   * Constructs a CatalogType enum constant with the specified display title,
   * API path, and media type filter. The title is used for UI display, the
   * path is used to construct API requests, and the media type determines
   * whether the content is movies, TV shows, or mixed.
   *
   * <p>The path may contain a {@code {CC}} placeholder, which should be
   * replaced with the user's country code at runtime.
   *
   * @param title     The display title of the catalogue section.
   * @param path      The API path for fetching content from this section.
   * @param mediaType The media type filter ("movie", "tv", or "mixed").
   */
  MovieFeedCategory(@NonNull String title,
                    @NonNull String path,
                    @NonNull MovieMediaType mediaType) {
    this(title, path, mediaType, -1, false);
  }

  /**
   * Constructs a catalogue shelf that is filtered by a TMDB watch provider.
   *
   * <p>Used for a single shelf such as {@link #JIO_HOTSTAR}, whose path embeds a
   * {@code with_watch_providers=...} parameter. That provider id is TMDB
   * infrastructure rather than app-owned and a provider can be retired, so
   * {@link MovieMetadata} re-validates it on every request and strips the filter
   * - keeping the region - when the id no longer resolves, instead of returning
   * a permanently empty shelf.
   *
   * <p>Delegates with {@code volatileFeed = false}, which is the correct default
   * for a provider shelf: such lists are a stable catalogue rather than a live
   * chart, so they get the long cache lifetime.
   *
   * @param title           Display label for the shelf, already localized.
   * @param path            Relative TMDB path fragment including the
   *                        {@code with_watch_providers} query parameter. May also
   *                        embed {@code {CC}} where the shelf is region-scoped.
   * @param mediaType       Type every result in this shelf has, used to select
   *                        the parser and the card style.
   * @param watchProviderId TMDB provider id for {@link #watchProviderId}.
   * @see #watchProviderId
   */
  MovieFeedCategory(@NonNull String title,
                    @NonNull String path,
                    @NonNull MovieMediaType mediaType,
                    int watchProviderId) {
    this(title, path, mediaType, watchProviderId, false);
  }

  /**
   * Constructs a time-sensitive shelf with no provider filter.
   *
   * <p>Used for the three trending charts, whose ordering is recomputed weekly
   * by TMDB. The ordering is the entire point of a trending list, so a stale chart
   * is visibly wrong rather than merely old, which is why these are marked
   * volatile and take the short cache lifetime from {@link #ttlMillis()} instead
   * of the week-long default.
   *
   * <p>Delegates with {@code watchProviderId = -1}, meaning no provider filter,
   * since a trending chart is scoped by region or language rather than by
   * service. Where a trending shelf is regional it expresses that through
   * {@code region={CC}} in its path instead.
   *
   * @param title        Display label for the shelf, already localized.
   * @param path         Relative TMDB path fragment for the chart, optionally
   *                     carrying {@code region={CC}}.
   * @param mediaType    Type every result in this shelf has.
   * @param volatileFeed Must be {@code true}; the flag is what selects the short
   *                     cache lifetime.
   * @see #volatileFeed
   * @see #ttlMillis()
   */
  MovieFeedCategory(@NonNull String title,
                    @NonNull String path,
                    @NonNull MovieMediaType mediaType,
                    boolean volatileFeed) {
    this(title, path, mediaType, -1, volatileFeed);
  }

  /**
   * Full constructor, and the only one that assigns any field.
   *
   * <p>All three shorter constructors delegate here, which is what keeps this
   * class honest: there is exactly one assignment site for every field, so no
   * variant can leave one unset or set it inconsistently with the others. An
   * enum constant's fields are otherwise easy to forget, because the compiler
   * offers no default and a missed assignment would silently leave
   * {@code false} or {@code -1} in place.
   *
   * @param title           Display label for the shelf, already localized.
   * @param path            Relative TMDB path fragment, possibly with query
   *                        parameters and possibly embedding {@code {CC}}.
   * @param mediaType       Type every result in this shelf has.
   * @param watchProviderId TMDB provider id for {@link #watchProviderId}, or
   *                        {@code -1} for none.
   * @param volatileFeed    Whether the shelf needs the short cache lifetime
   *                        rather than the long one.
   * @see #ttlMillis()
   */
  MovieFeedCategory(@NonNull String title, @NonNull String path,
                    @NonNull MovieMediaType mediaType, int watchProviderId,
                    boolean volatileFeed) {
    this.title = title;
    this.path = path;
    this.mediaType = mediaType;
    this.watchProviderId = watchProviderId;
    this.volatileFeed = volatileFeed;
  }
}