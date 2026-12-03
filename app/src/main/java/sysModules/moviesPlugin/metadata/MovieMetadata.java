package sysModules.moviesPlugin.metadata;

import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.nextgen.BuildConfig;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.function.ToLongFunction;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

import coreUtils.library.networks.HttpClientProvider;
import coreUtils.library.process.LoggerUtils;
import coreUtils.library.process.ThreadTask;
import dataRepo.appConfigs.AppConfigsRepo;
import dataRepo.dbManager.ObjectBoxHelper;
import dataRepo.userDetails.AppUser;
import dataRepo.userDetails.AppUserRepo;
import io.objectbox.Box;
import io.objectbox.Property;
import io.objectbox.query.Query;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * The single place the app gets movie and TV information. It talks to TMDB
 * (for search, feeds, and details) and Simkl/Kitsu (for anime IDs), and
 * remembers answers in layered caches so repeat visits are instant and
 * offline screens still show the last known data.
 *
 * <p><b>How to use it:</b> create an instance — or better, go through
 * {@code MoviesViewModel}, which shares one instance and merges duplicate
 * requests — and call {@link #searchMovies}, {@link #fetchFeed},
 * {@link #fetchSimilar}, {@link #getDetail}, or {@link #resolveAnimeIds}.
 * Every public method blocks while it works, so <b>always call from a
 * background thread</b>, never from the main/UI thread.
 *
 * <p><b>Where answers come from, in order:</b>
 * <ol>
 *   <li>ObjectBox on this phone (feeds live 24h, details live 14 days).</li>
 *   <li>PocketBase shared cache, warmed by every user for every user.</li>
 *   <li>TMDB/Simkl over the network — then saved into both caches above.</li>
 *   <li>Stale cache rows when the network fails (offline still shows data).</li>
 * </ol>
 *
 * <p><b>Failure rule:</b> methods here never throw and never return null for
 * lists/details — on any failure you get an empty list or an empty detail
 * object. Logcat (tag {@code MovieMetadata}) tells you what happened.
 *
 * @see MovieDetail
 * @see MovieSearchResult
 * @see MovieAnimeIds
 * @see MovieFeedCategory
 */
public final class MovieMetadata {

  private static final String TMDB_API = "https://api.themoviedb.org/3";
  private static final String TMDB_IMG = "https://image.tmdb.org/t/p/w500";
  private static final String TMDB_IMG_ORIGINAL = "https://image.tmdb.org/t/p/original";
  private static final String SIMKL_API = "https://api.simkl.com";

  /**
   * TMDB genre ID for animation. Used during parsing to help flag titles as
   * anime: a title is treated as probably anime when it carries this genre and
   * its original language is one of Japanese, Chinese, or Korean.
   *
   * @see #hasGenre(JSONObject, int)
   * @see #parseMulti(JSONArray, MovieMediaType)
   * @see #parseDetail(int, MovieMediaType, JSONObject)
   */
  private static final int GENRE_ANIMATION = 16;

  /**
   * Freshness window for cached detail payloads, set to fourteen days. Details
   * describe released content whose fields — title, plot, cast, genres — change
   * only on rare metadata corrections, so a two-week window keeps the app
   * offline-capable without holding indefinitely stale rows.
   *
   * <p>Used everywhere a detail or anime crosswalk freshness is checked: the
   * local row check in {@link #getDetail(int, MovieMediaType)}, the shared row
   * check in {@link #readCloudDetail(int, MovieMediaType)}, the anime
   * crosswalk checks in {@link #readCloudAnimeIds(int, String)} and
   * {@link #resolveAnimeIds(MovieDetail)}, and the prune cutoff in
   * {@link #pruneStaleDetails(Box)}.
   */
  private static final long CACHE_TTL_MS = 14L * 24 * 3600 * 1000;

  /**
   * Freshness window for the comparable-title lists built by
   * {@link #fetchTitleList(String, int, MovieMediaType, int)} — similar and
   * recommendations. Set to 24 hours.
   *
   * <p>These lists are paginated sub-resources of ONE title, not browsable
   * shelves, so they deliberately do NOT follow the per-category
   * {@link MovieFeedCategory#ttlMillis()}. A title's "more like this" set
   * changes about as often as trending does, so a day is long enough to avoid
   * repeat requests without letting the rail go stale.
   */
  private static final long FEED_TTL_MS = 24L * 3600 * 1000;

  /**
   * Freshness window for the cached watch-provider validation result, set to
   * seven days. Provider IDs change rarely, so a single successful check can be
   * trusted for a week without re-hitting TMDB's watch-provider listing on
   * every feed request.
   *
   * <p>Consumed by {@link #isWatchProviderAvailable(int, String, String)}: a
   * cached answer is reused only when it applies to the same provider AND falls
   * inside this window. At most one extra request per provider per week.
   */
  private static final long PROVIDER_CHECK_TTL_MS = 7L * 24 * 3600 * 1000;

  /**
   * Freshness window for cached episode payloads, set to seven days. Episodes
   * change far less often than feeds — an already-aired season is effectively
   * static — so a longer window than the default feed TTL is appropriate and
   * saves repeat requests for the same season.
   *
   * <p>Used by {@link #readCloudEpisode(int, String, int)} to accept or reject
   * shared rows, and by {@link #cleanupExpiredEpisodes(Box)} as the cutoff for
   * pruning local rows.
   */
  private static final long EPISODE_TTL_MS = 7L * 24 * 3600 * 1000;

  /**
   * The longest TTL any feed category uses, currently seven days. The prune
   * cutoff in {@link #cleanupExpiredFeeds(Box)} deliberately uses this LONGEST
   * value rather than a category's own TTL, so that pruning with a shorter
   * window cannot delete rows that are still fresh under a longer-lived
   * category.
   *
   * <p>Concretely: pruning with a 24-hour cutoff would delete 7-day-old rows
   * that are still valid for a stable category, silently reintroducing the
   * network call the longer TTL exists to avoid. Over-retention costs a few
   * kilobytes of storage; under-retention costs a request.
   */
  private static final long MAX_FEED_TTL_MS = 7L * 24 * 3600 * 1000;

  /**
   * Hard ceilings on how many rows each cache table may hold.
   *
   * <p>TTL pruning bounds these tables in the steady state, but it only runs on
   * the write path and only for rows older than their TTL. These caps are the
   * backstop for the case TTL cannot cover: a burst of first-time fetches (a
   * fresh install, or a user working through a whole catalogue) writes many
   * fresh rows at once, and none of them are stale yet, so time-based pruning
   * would let the table grow until they individually aged out. Detail rows are
   * capped lowest in row count but are the largest rows, since each holds a
   * full TMDB payload with cast, crew and similar titles appended.
   *
   * <p>Eviction is oldest-first by {@code updatedAt}, which is indexed on all
   * three tables, so it is a bounded query rather than a full table read.
   */
  private static final int DETAIL_ROW_CAP = 2000;
  private static final int FEED_ROW_CAP = 1000;
  private static final int EPISODE_ROW_CAP = 1500;

  /**
   * Maximum number of crew credits retained per title. The cap is applied
   * inside {@link #parseCrew(JSONObject)} after the list has already been
   * filtered down to directors and creators, so these slots go to credits that
   * are actually displayed rather than to whichever jobs TMDB happened to
   * order first.
   *
   * <p>Filtering before capping matters: TMDB returns crew in department order,
   * and a busy title can carry hundreds of entries — filtering afterwards would
   * discard the director credit for any title whose entry falls past this limit.
   */
  private static final int CREW_LIMIT = 20;

  /**
   * Timestamp of the most recent watch-provider validation, in epoch
   * milliseconds. Paired with {@link #lastProviderId} and
   * {@link #lastProviderValid} to form the process-wide cache behind
   * {@link #isWatchProviderAvailable(int, String, String)}: a cached answer is
   * only reused when it applies to the same provider and falls inside
   * {@link #PROVIDER_CHECK_TTL_MS}.
   *
   * <p>Defaults to {@code 0L}, so a fresh process always misses the cache on
   * the first call and performs a real validation, regardless of what ID is
   * requested.
   *
   * <p>Volatile because it is read and written from whichever thread last
   * performed a validation and published to other threads that consult the
   * cache without holding a lock.
   */
  private static volatile long lastProviderCheckAt = 0L;

  /**
   * Resolution time of the crosswalk returned by the most recent
   * {@link #readCloudAnimeIds} call, or 0 when there was no hit.
   *
   * <p>Carried alongside the returned IDs so {@code saveAnimeIds} can preserve
   * the shared row's age instead of restamping it with the current time. Written
   * and read only inside {@code resolveAnimeIds}' single-threaded section, so
   * no synchronization is needed; volatile only so the value cannot be cached in
   * a register across the call.
   */
  private static volatile long lastCloudAnimeResolvedAt = 0L;

  /**
   * Cached result of the most recent watch-provider availability check, paired
   * with {@link #lastProviderId} and {@link #lastProviderCheckAt} to avoid
   * re-validating the same provider on every feed request. Defaults to
   * {@code true} so that before any check has run, the provider is assumed
   * available — matching the pre-validation behaviour.
   *
   * <p>Volatile because it is read and written from whichever thread last
   * performed a validation, and published to other threads that consult the
   * cache without holding a lock.
   */
  private static volatile boolean lastProviderValid = true;

  /**
   * TMDB watch-provider ID that the cached validation result in
   * {@link #lastProviderValid} describes. Used together with
   * {@link #lastProviderCheckAt} to decide whether the cache is still usable:
   * the fast path in {@code isWatchProviderAvailable} only returns the cached
   * value when the requested provider matches this ID AND the check is within
   * its TTL.
   *
   * <p>Defaults to {@code -1}, which is never a valid TMDB provider ID, so a
   * fresh process cannot accidentally match a real request against the initial
   * value.
   *
   * <p>Volatile because it is read and written from whichever thread last
   * performed a validation and published to other threads that consult the
   * cache without holding a lock.
   */
  private static volatile int lastProviderId = -1;

  private final LoggerUtils logger = LoggerUtils.from(getClass());
  private final OkHttpClient httpClient = HttpClientProvider.getOkHttpClient(15, 20);
  private final MovieCacheCloud feedsCloud = MovieCacheCloud.feeds();
  private final MovieCacheCloud detailsCloud = MovieCacheCloud.details();
  private final MovieCacheCloud episodesCloud = MovieCacheCloud.episodes();

  /**
   * Searches TMDB for movies and TV shows matching a text query.
   *
   * <p>Uses the {@code /search/multi} endpoint, so one call covers both
   * movies and series — people results are dropped, only titles come back.
   * Blank queries and a missing API key return empty immediately without
   * touching the network. Adult titles are included only when the user
   * opted into 18+ content.
   *
   * <p>Note: search results are never cached (queries are one-shot by
   * nature), unlike feeds and details below.
   *
   * @param query What to search for. Blank input returns empty, no network.
   * @param page  Page number, starting at 1. Numbers below 1 count as 1.
   * @return Matching titles, or an empty list when nothing matches or
   * anything fails.
   * @see #parseMulti(JSONArray, MovieMediaType)
   */
  @NonNull
  public List<MovieSearchResult> searchMovies(@NonNull String query, int page) {
    String trimmedQuery = query == null ? "" : query.trim();
    if (trimmedQuery.isEmpty()) {
      logger.debug("Empty search query, skipping TMDB search.");
      return Collections.emptyList();
    }

    String tmdbAPIKey = getTMDBKey();
    if (tmdbAPIKey.isEmpty()) {
      logger.error("No TMDB API key configured, cannot search movies");
      return Collections.emptyList();
    }

    List<MovieSearchResult> movieResults =
        searchOneType(trimmedQuery, page, MovieMediaType.MOVIE);
    List<MovieSearchResult> tvResults =
        searchOneType(trimmedQuery, page, MovieMediaType.TV);

    if (movieResults.isEmpty()) return tvResults;
    if (tvResults.isEmpty()) return movieResults;

    List<MovieSearchResult> merged =
        new ArrayList<>(movieResults.size() + tvResults.size());
    merged.addAll(movieResults);
    merged.addAll(tvResults);
    logger.debug("Cache BYPASS (no persistent tier): search \"" + trimmedQuery
        + "\" p" + page + ", " + merged.size()
        + " results, 2 network calls");
    return merged;
  }

  /**
   * Runs one {@code /search/{type}} request and parses the results under the
   * type that endpoint was asked for. Used by
   * {@link #searchMovies(String, int)} to run separate movie and TV searches,
   * since TMDB's chart endpoints omit {@code media_type} and the caller already
   * knows the type from the URL segment.
   *
   * <p><strong>Query parameters:</strong>
   * The API key, query text, and page number are sent directly; the page is
   * floored at 1 so a caller passing 0 or a negative value still gets a valid
   * request. The {@code include_adult} flag is driven by
   * {@link #isAdultContentEnabled()}, keeping 18+ results excluded by default
   * unless the user opted in.
   *
   * <p>Returns an empty list when the API key is missing, the URL cannot be
   * parsed, the request fails, or the response carries no results. Failures are
   * logged at error level with the redacted URL, and the method never throws.
   *
   * @param query The already-trimmed search term.
   * @param page  The 1-based results page; values below 1 are clamped.
   * @param type  The media type to search, which is also the endpoint segment.
   * @return Matching titles of that type, or an empty list on any failure.
   */
  @NonNull
  private List<MovieSearchResult> searchOneType(@NonNull String query,
                                                int page,
                                                @NonNull MovieMediaType type) {
    String tmdbAPIKey = getTMDBKey();
    if (tmdbAPIKey.isEmpty()) {
      logger.error("No TMDB API key configured, cannot search " + type.tmdbValue());
      return Collections.emptyList();
    }

    HttpUrl url = HttpUrl.parse(TMDB_API + "/search/" + type.tmdbValue());
    if (url == null) return Collections.emptyList();

    HttpUrl full = url.newBuilder()
        .addQueryParameter("api_key", tmdbAPIKey)
        .addQueryParameter("query", query)
        .addQueryParameter("page", String.valueOf(Math.max(1, page)))
        .addQueryParameter("include_adult", Boolean.toString(isAdultContentEnabled()))
        .build();
    try {
      JSONObject response = performGetRequest(full.toString());
      if (response == null) return Collections.emptyList();
      return parseMulti(response.optJSONArray("results"), type);
    } catch (Exception error) {
      logger.error("TMDB " + type.tmdbValue() + " search failed for " + query, error);
      return Collections.emptyList();
    }
  }

  /**
   * Turns a raw TMDB results array into {@link MovieSearchResult} objects.
   *
   * <p><strong>Why a declared type is required:</strong>
   * Every TMDB list endpoint the app uses falls into one of two groups.
   * {@code /search/multi} and {@code /search/movie} return a {@code media_type}
   * on every item, which is read and validated. The chart and discover
   * endpoints — {@code trending}, {@code top_rated}, {@code discover} — omit
   * the field entirely, and there the caller has already declared the type by
   * asking for {@code declaredType}. That is why this is a contract rather than
   * a fallback: it is the only correct answer for those endpoints, and it can
   * never disagree with the endpoint that produced the data.
   *
   * <p><strong>Filtering:</strong>
   * People entries are skipped because the app has no person model. An item
   * whose {@code media_type} is present but unrecognized is skipped and logged,
   * so a future TMDB type cannot be silently re-read as a movie. Items with no
   * title are also skipped, since a title-less card cannot be shown.
   *
   * <p><strong>Per-item fields:</strong>
   * Title and year come from the type-appropriate fields — {@code title} and
   * {@code release_date} for movies, {@code name} and {@code first_air_date}
   * for series. The anime flag is set when the animation genre is present and
   * the original language is one of {@code ja}, {@code zh}, or {@code ko}.
   * Poster paths are resolved via {@link #imageUrl(String, boolean)} at the
   * standard poster size.
   *
   * @param results      Raw TMDB array; {@code null} or empty yields an empty
   *                     list.
   * @param declaredType The type the calling endpoint returns, used when an
   *                     item omits {@code media_type}.
   * @return Parsed titles, never {@code null}.
   */
  @NonNull
  private List<MovieSearchResult> parseMulti(@Nullable JSONArray results,
                                             @NonNull MovieMediaType declaredType) {
    if (results == null || results.length() == 0) return Collections.emptyList();
    List<MovieSearchResult> parsedResults = new ArrayList<>(results.length());
    for (int index = 0; index < results.length(); index++) {
      JSONObject item = results.optJSONObject(index);
      if (item == null) continue;

      String rawType = item.optString("media_type", "");
      MovieMediaType mediaType;
      if (rawType.isEmpty()) {
        mediaType = declaredType;
      } else {
        mediaType = MovieMediaType.fromTmdb(rawType);
        if (mediaType == null) {
          logger.debug("Skipped item " + item.optInt("id", -1)
              + " with unrecognised media_type '" + rawType + "'");
          continue;
        }
      }
      if (mediaType == MovieMediaType.PERSON) continue;

      String title = mediaType == MovieMediaType.MOVIE
          ? item.optString("title", "")
          : item.optString("name", "");
      if (title.isEmpty()) continue;

      int year = MovieSearchResult.parseYear(mediaType == MovieMediaType.MOVIE
          ? item.optString("release_date", "")
          : item.optString("first_air_date", ""));

      String lang = item.optString("original_language", "");
      boolean probablyAnime = hasGenre(item, GENRE_ANIMATION)
          && ("ja".equals(lang) || "zh".equals(lang) || "ko".equals(lang));

      String posterPath = imageUrl(optText(item, "poster_path"), false);
      double voteAverage = item.optDouble("vote_average", 0.0);
      int tmdbId = item.optInt("id", -1);

      MovieSearchResult searchResult =
          new MovieSearchResult(tmdbId, mediaType, title, year,
              posterPath, voteAverage, probablyAnime);
      parsedResults.add(searchResult);
    }
    return parsedResults;
  }

  /**
   * Checks whether a TMDB list item belongs to the given genre by scanning its
   * {@code genre_ids} array. Used during parsing to spot animation titles for
   * the anime flag. A missing or malformed array counts as "no" — the method
   * never throws and never returns a false positive on bad data.
   *
   * @param item    One TMDB result object, such as an entry from a search or
   *                feed response.
   * @param genreId The TMDB genre number to look for (16 = animation).
   * @return {@code true} if the genre is listed; {@code false} otherwise.
   */
  private static boolean hasGenre(@NonNull JSONObject item, int genreId) {
    JSONArray ids = item.optJSONArray("genre_ids");
    if (ids == null) return false;
    for (int i = 0; i < ids.length(); i++) {
      if (ids.optInt(i, -1) == genreId) return true;
    }
    return false;
  }

  /**
   * Loads one page of a catalogue feed — trending, top-rated, region-specific, or
   * any other shelf defined by {@link MovieFeedCategory}. Walks the standard
   * cache chain: fresh ObjectBox row → shared PocketBase row → TMDB network
   * (then saves to both caches) → stale local row when the network fails.
   *
   * <p><strong>TTL source:</strong>
   * The freshness window comes from {@link MovieFeedCategory#ttlMillis()}, which
   * is the single authority for how long each category stays fresh. Passing it
   * through keeps categories with different lifetimes — a stable 7-day list
   * versus a 24-hour trending shelf — from being pruned or expired under a
   * single blanket cutoff.
   *
   * <p><strong>Region and provider:</strong>
   * The {@code {CC}} placeholder in the category's path is replaced with the
   * user's country from {@link #userCountry()}, so feeds stay region-aware.
   * When the category declares a watch-provider filter, its availability is
   * verified once per week via
   * {@link #isWatchProviderAvailable(int, String, String)}; if TMDB has retired
   * the provider ID, the {@code with_watch_providers} filter is stripped from
   * the URL so the feed does not silently come back empty.
   *
   * <p><strong>Failure handling:</strong>
   * Every failure — missing API key, null response, missing results array, or a
   * thrown exception — degrades to {@link #staleFeed(String, String, int,
   * MovieMediaType)}, so an offline user still sees the last known list. Never
   * throws and never returns {@code null}.
   *
   * @param feedCategory Which shelf to load; supplies the path, media type,
   *                     provider ID, and TTL.
   * @param page         The 1-based results page; values below 1 are clamped.
   * @return That page of titles, or an empty list when nothing could be loaded.
   * @see #userCountry()
   * @see #parseMulti(JSONArray, MovieMediaType)
   */
  @NonNull
  public List<MovieSearchResult> fetchFeed(@NonNull MovieFeedCategory feedCategory,
                                           int page) {
    int safePage = Math.max(1, page);
    String country = userCountry();
    MovieMediaType feedType = feedCategory.mediaType;
    long feedTtl = feedCategory.ttlMillis();
    try {
      long obStart = SystemClock.elapsedRealtime();
      MovieFeedCache movieFeedCache =
          findCacheFeedRow(feedCategory.name(), country, safePage);

      if (movieFeedCache != null &&
          !movieFeedCache.itemsJson.isEmpty() &&
          isFreshAt(movieFeedCache.updatedAt, feedTtl)) {
        List<MovieSearchResult> cached =
            parseMulti(new JSONArray(movieFeedCache.itemsJson), feedType);
        if (!cached.isEmpty()) {
          logger.debug("OB feed " + feedCategory.name() + ": " + cached.size()
              + " items, lookup+parse "
              + (SystemClock.elapsedRealtime() - obStart) + " ms (HIT)");
          return cached;
        }
      }
      logger.debug("OB feed " + feedCategory.name() + ": miss in "
          + (SystemClock.elapsedRealtime() - obStart) + " ms");

      // Cache-tier tracing; see getDetail for the naming and level rationale.
      List<MovieSearchResult> shared =
          readCloudFeed(feedCategory.name(), country, safePage, feedType, feedTtl);
      if (shared != null) {
        logger.debug("Cache HIT (PocketBase): feed " + feedCategory.name()
            + " p" + safePage);
        return shared;
      }
      String tmdbAPIKey = getTMDBKey();
      if (tmdbAPIKey.isEmpty()) {
        logger.debug("Cache MISS: feed " + feedCategory.name() + " p" + safePage
            + " but no API key, serving stale instead");
        logger.error("No TMDB API key configured, cannot fetch feed "
            + feedCategory.name() + "; serving whatever is cached");
        return staleFeed(feedCategory.name(), country, safePage, feedType);
      }
      logger.debug("Cache MISS: feed " + feedCategory.name() + " p" + safePage
          + ", fetching from network");

      String path = feedCategory.path.replace("{CC}", country);
      if (feedCategory.watchProviderId > 0
          && !isWatchProviderAvailable(feedCategory.watchProviderId, country, tmdbAPIKey)) {
        path = path.replaceFirst("with_watch_providers=\\d+&", "")
            .replaceFirst("[?&]with_watch_providers=\\d+$", "");
        logger.debug("Watch provider " + feedCategory.watchProviderId
            + " unavailable, dropped filter: " + feedCategory.title);
      }
      String separator = path.contains("?") ? "&" : "?";
      String url = TMDB_API + "/" + path + separator
          + "api_key=" + tmdbAPIKey + "&page=" + safePage;

      JSONObject jsonResponse = performGetRequest(url);
      if (jsonResponse == null) {
        return staleFeed(feedCategory.name(), country, safePage, feedType);
      }
      JSONArray results = jsonResponse.optJSONArray("results");
      if (results == null) {
        return staleFeed(feedCategory.name(), country, safePage, feedType);
      }
      writeFeedToCache(feedCategory.name(), country, safePage, results.toString());
      cloudWriteFeed(feedCategory.name(), country, safePage, results.toString());
      return parseMulti(results, feedType);
    } catch (Exception error) {
      logger.error("TMDB feed failed: " + feedCategory.title, error);
      return staleFeed(feedCategory.name(), country, safePage, feedType);
    }
  }

  /**
   * Offline backup for {@link #fetchFeed(MovieFeedCategory, int)}. Re-reads the
   * saved row ignoring how old it is and returns the items when the row still
   * holds real titles, so an offline user sees the last known list instead of an
   * empty grid. Only reads, never writes — new data is saved solely after a good
   * network response.
   *
   * <p>Goes through {@link #parsePaged(String, MovieMediaType, int)}, so it
   * handles both the wrapper shape and the plain-array shape. Returns an empty
   * list when the row is missing, its payload is empty, the stored JSON cannot
   * be parsed, or the parse yields nothing. Failures are logged at debug level.
   * Never throws.
   *
   * @param feedName The logical name of the feed.
   * @param country  The country code scoping the feed.
   * @param page     The 1-based results page.
   * @param feedType The media type to parse items under.
   * @return The cached items, or an empty list when unavailable.
   */
  @NonNull
  private List<MovieSearchResult> staleFeed(@NonNull String feedName,
                                            @NonNull String country,
                                            int page,
                                            @NonNull MovieMediaType feedType) {
    try {
      MovieFeedCache row = findCacheFeedRow(feedName, country, page);
      if (row == null || row.itemsJson.isEmpty()) return Collections.emptyList();
      MovieSimilarPage paged = parsePaged(row.itemsJson, feedType, page);
      return paged == null ? Collections.emptyList() : paged.items;
    } catch (Exception error) {
      logger.debug("Stale feed fallback failed: " + feedName);
      return Collections.emptyList();
    }
  }

  /**
   * Parses a stored feed payload, tolerating the two shapes it can take: a
   * plain JSON array, written by all classic feeds, or a
   * {@code {"items","total_pages"}} wrapper, written by similar and
   * recommendation rows that also remember how many pages the source reported.
   * The leading character of the trimmed payload decides which path to take —
   * {@code {}} for the wrapper, anything else for the bare array.
   *
   * <p>For wrapped rows, the reported {@code total_pages} is floored at the
   * current page so the paging rail never sees a total smaller than the page it
   * is currently on. For bare arrays, the total is stored as {@code -1}, the
   * sentinel meaning "unknown", letting the rail paginate until an empty result
   * rather than trusting a count that was never recorded.
   *
   * <p>Returns {@code null} when the payload is empty after trimming, parses to
   * zero items, or the parse throws. Failure is silent apart from a debug log,
   * letting the caller fall through to the next cache tier.
   * <p>
   *
   * @param stored    The stored payload, either a JSON array or a wrapper object.
   * @param mediaType The media type to parse items under.
   * @param page      The page number being parsed, used to floor the total and
   *                  to stamp the result.
   * @return The parsed page, or {@code null} when the payload is unusable.
   */
  @Nullable
  private MovieSimilarPage parsePaged(@NonNull String stored,
                                      @NonNull MovieMediaType mediaType,
                                      int page) {
    try {
      String trimmed = stored.trim();
      if (trimmed.startsWith("{")) {
        JSONObject wrapper = new JSONObject(trimmed);
        List<MovieSearchResult> parsed =
            parseMulti(wrapper.optJSONArray("items"), mediaType);
        if (parsed.isEmpty()) return null;
        int total = wrapper.optInt("total_pages", page);
        return new MovieSimilarPage(parsed, page, Math.max(total, page));
      }
      List<MovieSearchResult> parsed = parseMulti(new JSONArray(trimmed), mediaType);
      if (parsed.isEmpty()) return null;
      return new MovieSimilarPage(parsed, page, -1);
    } catch (Exception error) {
      logger.debug("Paged parse failed.");
      return null;
    }
  }

  /**
   * Serializes a list of feed items into the paged JSON envelope expected by
   * cache consumers, pairing the items array with a total page count. The page
   * count is clamped to a minimum of 1 so downstream pagination logic always
   * sees a valid range. If building the envelope fails, the raw items array is
   * serialized directly as a fallback, ensuring a usable string is always
   * returned.
   *
   * @param items      The feed items to serialize.
   * @param totalPages The total number of pages; values below 1 are clamped to 1.
   * @return The paged JSON envelope, or the raw items JSON if wrapping fails.
   */
  @NonNull
  private static String wrapPaged(@NonNull JSONArray items, int totalPages) {
    try {
      return new JSONObject()
          .put("items", items)
          .put("total_pages", Math.max(totalPages, 1))
          .toString();
    } catch (Exception ignored) {
      return items.toString();
    }
  }

  /**
   * Loads one page of "titles like this one" for a movie or show. Runs the
   * same cache chain as feeds (phone storage → shared cache → TMDB, saving
   * along the way, stale backup when offline) under its own
   * {@code sim:<type>:<id>} keys, so no extra cache code was needed.
   *
   * @param tmdbId    The TMDB number of the title to match against.
   * @param mediaType Its type; anything but {@code tv} counts as a movie.
   * @param page      Page number, starting at 1.
   * @return That page of similar titles (possibly empty, never null).
   */
  @NonNull
  public MovieSimilarPage fetchSimilar(int tmdbId,
                                       @NonNull MovieMediaType mediaType,
                                       int page) {
    return fetchTitleList("similar", tmdbId, mediaType, page);
  }

  /**
   * Shared engine behind the similar-titles and recommendations rails: same URL
   * shape, same answer shape, same caching — only the last URL segment and the
   * cache-key prefix ({@code sim} vs {@code rec}) change. Walks the standard
   * cache chain: fresh ObjectBox row → page 1 reconstructed from a cached
   * detail response → shared PocketBase row → TMDB network (then saves to both
   * caches) → stale local row when offline.
   *
   * <p><strong>Detail-response shortcut:</strong>
   * On page 1 only, {@link #similarPageFromDetail(String, int, MovieMediaType,
   * String, String)} is tried before any network call. The detail response
   * already carries the first page of the comparable list, so a user coming
   * from a detail screen pays nothing for the first rail page.
   *
   * <p><strong>Type validation:</strong>
   * The type arrives as a validated {@link MovieMediaType}, so the request path
   * and the cache key are both derived from the caller's actual intent. An
   * unrecognized type cannot arrive here and be silently rewritten — which
   * previously turned a TV show's similar list into a movie's and collided the
   * two in the shared cache.
   *
   * <p><strong>Kind normalization:</strong>
   * An unrecognized {@code kind} is coerced to {@code "similar"}, so a future
   * caller passing the wrong value fails safe rather than building a URL TMDB
   * would reject.
   *
   * <p>Failure paths (no API key, network error, empty response, empty parse)
   * all degrade to {@link #staleTitleList(String, MovieMediaType, int)}, so an
   * offline user still sees the last known page instead of a blank rail.
   *
   * @param kind      {@code "similar"} or {@code "recommendations"}.
   * @param tmdbId    The TMDB identifier of the source title.
   * @param mediaType The media type of the source title.
   * @param page      The 1-based results page; values below 1 are clamped.
   * @return The comparable-title page, never {@code null}.
   */
  @NonNull
  private MovieSimilarPage fetchTitleList(@NonNull String kind,
                                          int tmdbId,
                                          @NonNull MovieMediaType mediaType,
                                          int page) {
    if (!"similar".equals(kind) && !"recommendations".equals(kind)) kind = "similar";
    if (tmdbId <= 0 || !mediaType.hasDetailEndpoint()) {
      logger.error("Rejected " + kind + " request: tmdb:" + tmdbId
          + " type:" + mediaType.tmdbValue());
      return MovieSimilarPage.empty(page);
    }
    int safePage = Math.max(1, page);
    String prefix = "similar".equals(kind) ? "sim" : "rec";
    String typeSegment = mediaType.tmdbValue();
    String feedName = prefix + ":" + typeSegment + ":" + tmdbId;
    String country = "";
    try {
      long obStart = SystemClock.elapsedRealtime();
      MovieFeedCache row = findCacheFeedRow(feedName, country, safePage);
      if (row != null && !row.itemsJson.isEmpty()
          && isFreshAt(row.updatedAt, FEED_TTL_MS)) {
        MovieSimilarPage cached = parsePaged(row.itemsJson, mediaType, safePage);
        if (cached != null) {
          logger.debug("OB " + kind + " " + feedName + ": "
              + cached.items.size() + " items, lookup+parse "
              + (SystemClock.elapsedRealtime() - obStart) + " ms (HIT)");
          return cached;
        }
      }
      logger.debug("OB " + kind + " " + feedName + ": miss in "
          + (SystemClock.elapsedRealtime() - obStart) + " ms");
      if (safePage == 1) {
        MovieSimilarPage fromDetail =
            similarPageFromDetail(kind, tmdbId, mediaType, feedName, country);
        if (fromDetail != null) {
          logger.debug("OB " + kind + " " + feedName
              + ": served page 1 from the cached detail response (no request)");
          return fromDetail;
        }
      }

      MovieSimilarPage shared =
          readCloudPaged(feedName, country, safePage, mediaType, FEED_TTL_MS);
      if (shared != null) return shared;

      String tmdbAPIKey = getTMDBKey();
      if (tmdbAPIKey.isEmpty()) {
        logger.error("No TMDB API key configured, cannot fetch " + kind
            + " for tmdb:" + tmdbId + "; serving whatever is cached");
        return staleTitleList(feedName, mediaType, safePage);
      }

      String url = TMDB_API + "/" + typeSegment + "/" + tmdbId + "/" + kind
          + "?api_key=" + tmdbAPIKey + "&language=" + detailLanguage()
          + "&page=" + safePage;

      JSONObject jsonResponse = performGetRequest(url);
      if (jsonResponse == null) return staleTitleList(feedName, mediaType, safePage);
      JSONArray results = jsonResponse.optJSONArray("results");
      if (results == null) return staleTitleList(feedName, mediaType, safePage);
      int totalPages = jsonResponse.optInt("total_pages", safePage);
      String stored = wrapPaged(results, totalPages);
      writeFeedToCache(feedName, country, safePage, stored);
      cloudWriteFeed(feedName, country, safePage, stored);
      List<MovieSearchResult> parsed = parseMulti(results, mediaType);
      if (parsed.isEmpty()) return MovieSimilarPage.empty(safePage);
      return new MovieSimilarPage(parsed, safePage, Math.max(totalPages, safePage));
    } catch (Exception error) {
      logger.error("TMDB " + kind + " failed for " + feedName, error);
      return staleTitleList(feedName, mediaType, safePage);
    }
  }

  /**
   * Offline backup for similar/recommendation pages, mirroring the role of
   * {@link #staleFeed(String, String, int, MovieMediaType)} for the comparable
   * lists. Same idea as the feed fallback, but it understands the paginated
   * wrapper, so page numbers survive offline and the rail still knows when to
   * stop requesting further pages. Only reads, never writes.
   *
   * <p>Looks up the row using an empty country, matching the key used when the
   * list was written. Returns an empty page carrying the requested page number
   * when the row is missing, its payload is empty, the stored JSON cannot be
   * parsed, or the parse yields nothing. Failures are logged at debug level.
   * Never throws, so callers can use the result directly.
   *
   * @param feedName  The cache key of the comparable-title list.
   * @param mediaType The media type to parse items under.
   * @param page      The page the caller requested.
   * @return The cached page, or an empty page when unavailable.
   */
  @NonNull
  private MovieSimilarPage staleTitleList(@NonNull String feedName,
                                          @NonNull MovieMediaType mediaType,
                                          int page) {
    try {
      MovieFeedCache row = findCacheFeedRow(feedName, "", page);
      if (row == null || row.itemsJson.isEmpty()) return MovieSimilarPage.empty(page);
      MovieSimilarPage paged = parsePaged(row.itemsJson, mediaType, page);
      return paged == null ? MovieSimilarPage.empty(page) : paged;
    } catch (Exception error) {
      logger.debug("Stale title-list fallback failed: " + feedName);
      return MovieSimilarPage.empty(page);
    }
  }

  /**
   * Loads everything known about one movie or show: titles, plot, year,
   * genres, runtime, rating, posters, cast (up to 10), trailer key, season
   * count for series, and flags for anime/Bollywood/Asian cinema — plus
   * IMDb/TVDB IDs for handoff to players and providers.
   *
   * <p>Runs the same cache chain as feeds (phone storage for 14 days →
   * shared cache → TMDB, saving along the way → stale backup offline). The
   * request asks TMDB for English text with credits, videos, and external
   * IDs bundled in, so one call returns the whole page.
   *
   * @param tmdbId    The TMDB number of the title.
   * @param mediaType Its type; anything but {@code tv} counts as a movie.
   * @return The full detail, or an empty detail when nothing could be
   * loaded (check {@code title.isEmpty()}).
   * @see #performGetRequest(String)
   * @see #imageUrl(String, boolean)
   */
  @NonNull
  public MovieDetail getDetail(int tmdbId, @NonNull MovieMediaType mediaType) {
    if (tmdbId <= 0) {
      logger.error("getDetail rejected: tmdb id " + tmdbId + " is not a positive id");
      return MovieDetail.empty(tmdbId, mediaType);
    }
    if (!mediaType.hasDetailEndpoint()) {
      logger.error("getDetail rejected: " + mediaType.tmdbValue()
          + " has no TMDB detail endpoint");
      return MovieDetail.empty(tmdbId, mediaType);
    }
    String typeSegment = mediaType.tmdbValue();

    try {
      MovieDetailCache movieDetailCache = findRow(tmdbId, typeSegment);
      if (movieDetailCache != null &&
          !movieDetailCache.detailJson.isEmpty() && isFresh(movieDetailCache)) {
        JSONObject detailJson = new JSONObject(movieDetailCache.detailJson);
        MovieDetail cached = parseDetail(tmdbId, mediaType, detailJson);
        if (!cached.title.isEmpty()) {
          logger.debug("Cache HIT (ObjectBox): detail tmdb:" + tmdbId);
          return cached;
        }
      }
      MovieDetail sharedDetail = readCloudDetail(tmdbId, mediaType);
      if (sharedDetail != null) {
        logger.debug("Cache HIT (PocketBase): detail tmdb:" + tmdbId);
        return sharedDetail;
      }

      String tmdbAPIKey = getTMDBKey();
      if (tmdbAPIKey.isEmpty()) {
        logger.debug("Cache MISS: detail tmdb:" + tmdbId
            + " but no API key, serving stale instead");
        logger.error("No TMDB API key configured, cannot fetch tmdb:" + tmdbId
            + " " + typeSegment + "; serving whatever is cached");
        return staleDetail(tmdbId, mediaType);
      }
      logger.debug("Cache MISS: detail tmdb:" + tmdbId + ", fetching from network");

      String append = mediaType == MovieMediaType.MOVIE
          ? "external_ids,credits,videos,release_dates,images,similar"
          : "external_ids,credits,videos,content_ratings,images,similar";

      String url = TMDB_API + "/" + typeSegment + "/" + tmdbId
          + "?api_key=" + tmdbAPIKey + "&language=" + detailLanguage()
          + "&append_to_response=" + append;

      JSONObject jsonResponse = performGetRequest(url);
      if (jsonResponse == null) return staleDetail(tmdbId, mediaType);

      saveDetail(tmdbId, typeSegment, jsonResponse.toString());
      cloudWriteDetail(tmdbId, typeSegment, jsonResponse.toString());
      return parseDetail(tmdbId, mediaType, jsonResponse);
    } catch (Exception error) {
      logger.error("TMDB detail failed for " + tmdbId, error);
      return staleDetail(tmdbId, mediaType);
    }
  }

  /**
   * Stale-while-offline fallback for {@link #getDetail(int, MovieMediaType)}.
   * Re-reads the cached detail row ignoring TTL and returns it when it still
   * parses into a titled {@link MovieDetail}, so an offline user sees the last
   * known content instead of an empty screen. Only reads, never writes — new
   * data is saved solely after a good network response.
   *
   * <p>Returns an empty detail carrying the requested identity when the row is
   * missing, its payload is empty, or the stored JSON fails to parse or yields
   * no title. Parse failures are logged at debug level. Never throws, so
   * callers can use the result directly.
   *
   * @param tmdbId    The TMDB identifier of the title.
   * @param mediaType The media type, such as movie or TV.
   * @return The cached detail, or an empty instance when unavailable.
   */
  @NonNull
  private MovieDetail staleDetail(int tmdbId, @NonNull MovieMediaType mediaType) {
    try {
      MovieDetailCache row = findRow(tmdbId, mediaType.tmdbValue());
      if (row == null || row.detailJson.isEmpty()) {
        return MovieDetail.empty(tmdbId, mediaType);
      }
      MovieDetail parsed =
          parseDetail(tmdbId, mediaType, new JSONObject(row.detailJson));
      return parsed.title.isEmpty()
          ? MovieDetail.empty(tmdbId, mediaType) : parsed;
    } catch (Exception error) {
      logger.debug("Stale detail fallback failed for " + tmdbId);
      return MovieDetail.empty(tmdbId, mediaType);
    }
  }

  /**
   * Last-resort fallback for anime resolution when every network source has
   * failed. Reads whatever IDs a previously cached row already holds — without
   * touching its {@code animeResolved} flag — so a failed lookup degrades to
   * stale IDs rather than a blank result.
   *
   * <p><strong>Why the flag is untouched:</strong>
   * Partial IDs are not a completed crosswalk, so marking the row as resolved
   * would let a future lookup skip the network permanently. Leaving the flag
   * alone lets the next attempt try again.
   *
   * <p>Returns an empty {@link MovieAnimeIds} carrying the requested TMDB ID
   * when the row is missing, holds no usable IDs, or the lookup throws. The
   * IMDb ID is still included when available, since the extractor can use it
   * for handoff even without anime-specific IDs. Never throws.
   *
   * @param tmdbId    The TMDB identifier of the title.
   * @param mediaType The validated wire media type.
   * @return The best-effort IDs from cache, or an empty instance.
   */
  @NonNull
  private MovieAnimeIds partialAnimeIds(int tmdbId,
                                        @NonNull String mediaType) {
    try {
      MovieDetailCache row = findRow(tmdbId, mediaType);
      if (row == null) return MovieAnimeIds.empty(tmdbId, "");
      MovieAnimeIds partial = new MovieAnimeIds(
          row.simklId, row.malId, row.anilistId,
          row.kitsuId == null ? "" : row.kitsuId,
          imdbFromRow(row), tmdbId);
      return partial.hasAnimeIds() ? partial
          : MovieAnimeIds.empty(tmdbId, imdbFromRow(row));
    } catch (Exception error) {
      logger.debug("Partial anime fallback failed for tmdb:" + tmdbId);
      return MovieAnimeIds.empty(tmdbId, "");
    }
  }

  /**
   * Reads a raw TMDB detail response into a {@link MovieDetail}. Pulls the
   * title (or name, for series), plot, year, genres, runtime, rating, posters
   * and backdrop, logo, certification, status, release date, crew, up to ten
   * cast members, the trailer key, season summaries for series, and the anime
   * flag, plus the IMDb ID for handoff to players and providers.
   *
   * <p><strong>Field-specific notes:</strong>
   * <ul>
   *   <li><b>Title:</b> an empty title marks the response as unusable and
   *       returns {@link MovieDetail#empty(int, MovieMediaType)}, matching the
   *       failure signal used across the detail pipeline.</li>
   *   <li><b>Runtime:</b> falls back to the first entry of
   *       {@code episode_run_time} when {@code runtime} is absent or zero, so
   *       series still report a per-episode duration.</li>
   *   <li><b>Anime flag:</b> set when the animation genre is present and the
   *       original language is one of {@code zh}, {@code ja}, or {@code ko}.</li>
   *   <li><b>Trailer:</b> the first entry with type {@code Trailer} on YouTube
   *       wins; anything else is skipped.</li>
   *   <li><b>Cast:</b> capped at ten for display, with profile paths resolved
   *       through {@link #imageUrl(String, boolean)}.</li>
   *   <li><b>Seasons:</b> parsed for series only via
   *       {@link #parseSeasons(JSONObject)}; movies get an empty list.</li>
   *   <li><b>Logo, certification, release date, crew:</b> each delegated to a
   *       dedicated helper that picks the best entry across TMDB's region and
   *       ordering quirks.</li>
   * </ul>
   *
   * <p>Parsing never throws to the caller: any exception is logged at error
   * level and results in an empty detail carrying the requested identity, so
   * callers can test for failure with {@code title.isEmpty()}.
   *
   * @param tmdbId    The TMDB identifier of the title.
   * @param mediaType Whether this is a movie or a series.
   * @param res       The TMDB detail response, live or from cache.
   * @return A fully populated {@link MovieDetail}, or an empty instance on
   * failure.
   * @see #parseCertification(JSONObject, MovieMediaType)
   * @see #parseReleaseDate(JSONObject, MovieMediaType, String)
   * @see #parseCrew(JSONObject)
   * @see #parseSeasons(JSONObject)
   * @see #imageUrl(String, boolean)
   */
  @NonNull
  private MovieDetail parseDetail(int tmdbId,
                                  @NonNull MovieMediaType mediaType,
                                  @NonNull JSONObject res) {
    try {
      String title = res.optString(mediaType == MovieMediaType.MOVIE ? "title" : "name", "");
      if (title.isEmpty()) {
        return MovieDetail.empty(tmdbId, mediaType);
      }

      List<MovieGenre> genres = new ArrayList<>();
      JSONArray genreArray = res.optJSONArray("genres");
      if (genreArray != null) {
        for (int i = 0; i < genreArray.length(); i++) {
          JSONObject item = genreArray.optJSONObject(i);
          if (item == null) continue;
          String name = item.optString("name", "");
          if (name.isEmpty()) continue;
          genres.add(new MovieGenre(item.optInt("id", -1), name));
        }
      }

      String lang = res.optString("original_language", "");
      boolean isAnime = false;
      for (MovieGenre genre : genres) {
        if (genre.isAnimation()
            && ("zh".equals(lang) || "ja".equals(lang) || "ko".equals(lang))) {
          isAnime = true;
          break;
        }
      }

      JSONObject external = res.optJSONObject("external_ids");
      String imdbId = external != null ? external.optString("imdb_id", "") : "";

      int runtime = res.optInt("runtime", 0);
      if (runtime <= 0) {
        JSONArray runtimes = res.optJSONArray("episode_run_time");
        if (runtimes != null && runtimes.length() > 0) runtime = runtimes.optInt(0, 0);
      }

      String trailerKey = "";
      JSONObject videos = res.optJSONObject("videos");
      if (videos != null) {
        JSONArray clips = videos.optJSONArray("results");
        if (clips != null) {
          for (int i = 0; i < clips.length(); i++) {
            JSONObject clip = clips.optJSONObject(i);
            if (clip != null && "Trailer".equals(clip.optString("type", ""))
                && "YouTube".equals(clip.optString("site", ""))) {
              trailerKey = clip.optString("key", "");
              break;
            }
          }
        }
      }

      List<MovieDetail.CastMember> cast = new ArrayList<>();
      JSONObject credits = res.optJSONObject("credits");
      if (credits != null) {
        JSONArray members = credits.optJSONArray("cast");
        if (members != null) {
          for (int i = 0; i < Math.min(members.length(), 10); i++) {
            JSONObject member = members.optJSONObject(i);
            if (member == null) continue;
            cast.add(new MovieDetail.CastMember(
                member.optString("name", ""),
                member.optString("character", ""),
                imageUrl(optText(member, "profile_path"), false)));
          }
        }
      }

      List<MovieSeason> seasons = mediaType == MovieMediaType.TV
          ? parseSeasons(res) : Collections.emptyList();
      String date = res.optString(
          mediaType == MovieMediaType.MOVIE ? "release_date" : "first_air_date", "");

      String logoUrl = "";
      JSONObject images = res.optJSONObject("images");
      if (images != null) {
        JSONArray logos = images.optJSONArray("logos");
        for (int i = 0; i < (logos == null ? 0 : logos.length()); i++) {
          JSONObject logo = logos.optJSONObject(i);
          if (logo == null) continue;
          logoUrl = imageUrl(optText(logo, "file_path"), false);
          if (!logoUrl.isEmpty()) break;
        }
      }

      String certification = parseCertification(res, mediaType);
      String status = res.optString("status", "");
      String releaseDate = parseReleaseDate(res, mediaType, date);
      List<MovieCredits> crew = parseCrew(res);

      return new MovieDetail(
          tmdbId, mediaType, title,
          MovieSearchResult.parseYear(date),
          res.optString("overview", ""),
          imageUrl(optText(res, "poster_path"), false),
          imageUrl(optText(res, "backdrop_path"), true),
          logoUrl, certification, status, releaseDate, crew,
          imdbId, genres, runtime,
          res.optDouble("vote_average", 0.0),
          trailerKey, cast, seasons,
          mediaType == MovieMediaType.TV ?
              MovieTvSubtype.fromTmdb(res.optString("type", "")) :
              MovieTvSubtype.UNKNOWN,
          isAnime);

    } catch (Exception error) {
      logger.error("TMDB detail failed for " + tmdbId, error);
      return MovieDetail.empty(tmdbId, mediaType);
    }
  }

  /**
   * Resolves a title's anime-database IDs (Simkl, MAL, AniList, Kitsu) through
   * a layered lookup: fresh local crosswalk → shared cloud crosswalk → Simkl
   * search topped up with Kitsu when Simkl is thin → Kitsu alone when Simkl
   * fails → previously saved IDs as a last resort. Every successful result is
   * cached and shared, so repeat visits cost nothing.
   *
   * <p><strong>Layer order and why:</strong>
   * <ol>
   *   <li>Local row, only when {@code animeResolved} is set and the resolution
   *       is still within {@link #CACHE_TTL_MS}. The fastest hit by far.</li>
   *   <li>Shared cloud row, mirrored locally with the shared row's own age
   *       (see {@link #readCloudAnimeIds}) and without re-uploading, so this
   *       hit is not restamped as new.</li>
   *   <li>Simkl, in two hops. If Simkl returns an entry with no usable IDs,
   *       Kitsu is consulted and its result merged in so partial data is not
   *       discarded.</li>
   *   <li>Kitsu alone, used when Simkl itself failed at the network level.</li>
   *   <li>{@link #partialAnimeIds} — whatever the cache already had, or empty.</li>
   * </ol>
   *
   * <p>Never returns {@code null}; an unresolvable title yields an empty
   * {@link MovieAnimeIds} carrying the requested TMDB ID. Failures are logged
   * at error level and degrade to the partial fallback so the caller can always
   * use the result directly.
   *
   * @param detail The title whose anime IDs should be resolved. Uses its
   *               {@code tmdbId} and {@code mediaType} for cache identity and
   *               its {@code title}/{@code year} for the Kitsu fallback.
   * @return The resolved anime identifiers, or an empty instance when
   * resolution fails.
   * @see #fetchAnimeIds(int)
   * @see #fetchKitsuIds(String, int, int)
   * @see #readCloudAnimeIds(int, String)
   */
  @NonNull
  public MovieAnimeIds resolveAnimeIds(@NonNull MovieDetail detail) {
    int tmdbId = detail.tmdbId;
    String mediaType = detail.mediaType.tmdbValue();
    try {
      MovieDetailCache row = findRow(tmdbId, mediaType);
      if (row != null && row.animeResolved
          && isFreshAt(row.animeResolvedAt, CACHE_TTL_MS)) {
        return new MovieAnimeIds(
            row.simklId,
            row.malId,
            row.anilistId,
            row.kitsuId,
            imdbFromRow(row),
            tmdbId);
      }

      MovieAnimeIds sharedIds = readCloudAnimeIds(tmdbId, mediaType);
      if (sharedIds != null) {
        saveAnimeIds(tmdbId, mediaType, sharedIds, false,
            lastCloudAnimeResolvedAt);
        logger.debug("Cloud anime ids for tmdb:" + tmdbId
            + " (skipped Simkl)");
        return sharedIds;
      }

      MovieAnimeIds fetched = fetchAnimeIds(tmdbId);
      if (fetched == null) {
        MovieAnimeIds kitsu =
            fetchKitsuIds(detail.title, detail.year, tmdbId);

        if (kitsu != null && kitsu.hasAnimeIds()) {
          saveAnimeIds(tmdbId, mediaType, kitsu);
          return kitsu;
        }

        return partialAnimeIds(tmdbId, mediaType);
      }

      if (!fetched.hasAnimeIds()) {
        MovieAnimeIds kitsu =
            fetchKitsuIds(detail.title, detail.year, tmdbId);
        if (kitsu != null) fetched = mergeIds(fetched, kitsu);
      }

      saveAnimeIds(tmdbId, mediaType, fetched);
      return fetched;
    } catch (Exception error) {
      logger.error("Simkl crosswalk failed for tmdb:" + tmdbId, error);
      return partialAnimeIds(tmdbId, mediaType);
    }
  }

  /**
   * Builds page 1 of a comparable-title list from the detail payload the app
   * already has, avoiding a network request entirely. The detail call appends
   * {@code similar} (or {@code recommendations}), so these bytes sit unused in
   * the ObjectBox detail row — TMDB returns only the first page of an appended
   * sub-resource, which is precisely the page this reconstructs. Pages past 1
   * still need their own request.
   *
   * <p><strong>Freshness:</strong>
   * The detail row is consulted only while it is FRESH via
   * {@link #isFresh(MovieDetailCache)}, so this never hands back comparable
   * titles older than the caller would accept from the list's own cache.
   *
   * <p><strong>Mirroring:</strong>
   * A successful reconstruction is written into the list's own cache using the
   * detail row's {@code updatedAt} (not the current time), so the copied entry
   * keeps the source's age. The shared cache also receives the wrapped payload.
   * Subsequent visits then skip even the detail-row parse and hit the list cache
   * directly.
   *
   * <p>Returns {@code null} when the detail row is missing, empty, stale, or
   * carries no usable results block, and also when parsing throws. Failure is
   * silent apart from a debug log, letting the caller proceed to the normal
   * cache chain.
   *
   * @param kind      {@code "similar"} or {@code "recommendations"}.
   * @param tmdbId    The TMDB identifier of the source title.
   * @param mediaType The media type of the source title.
   * @param feedName  The list's cache key to mirror the result under.
   * @param country   The country code for the mirrored cache row.
   * @return Page 1 of the comparable list, or {@code null} when unavailable.
   */
  @Nullable
  private MovieSimilarPage similarPageFromDetail(@NonNull String kind,
                                                 int tmdbId,
                                                 @NonNull MovieMediaType mediaType,
                                                 @NonNull String feedName,
                                                 @NonNull String country) {
    MovieDetailCache row = findRow(tmdbId, mediaType.tmdbValue());
    if (row == null || row.detailJson.isEmpty() || !isFresh(row)) return null;
    try {
      JSONObject detail = new JSONObject(row.detailJson);
      String key = "similar".equals(kind) ? "similar" : "recommendations";
      JSONObject block = detail.optJSONObject(key);
      JSONArray results = block != null
          ? block.optJSONArray("results")
          : detail.optJSONArray(key);
      if (results == null || results.length() == 0) return null;

      int totalPages = block != null ? block.optInt("total_pages", 1) : 1;
      String stored = wrapPaged(results, totalPages);
      writeFeedToCache(feedName, country, 1, stored, row.updatedAt);
      cloudWriteFeed(feedName, country, 1, stored);
      return parsePaged(stored, mediaType, 1);
    } catch (Exception error) {
      logger.debug("Cached similar list unusable for tmdb:" + tmdbId);
      return null;
    }
  }

  /**
   * Reads already-resolved anime IDs off the shared detail record. These IDs
   * are stored as columns on the detail row rather than in a collection of
   * their own, so this is a single indexed lookup against a row the app already
   * knows how to fetch — no second request, no separate schema.
   *
   * <p><strong>Freshness rule:</strong>
   * The record is trusted only when the writer stamped {@code animeResolved}
   * true and {@code animeResolvedAt} is still within {@link #CACHE_TTL_MS},
   * mirroring the check in {@link #readCloudDetail}. A stale or unresolved row
   * is treated as a miss so the caller falls through to Simkl.
   *
   * <p><strong>Side effect:</strong>
   * On a successful hit, the row's {@code animeResolvedAt} is recorded in
   * {@code lastCloudAnimeResolvedAt} so the caller can preserve the shared row's
   * age when writing the local mirror, rather than restamping it as new. The
   * field is cleared at entry, so a miss leaves it at zero.
   *
   * <p>Returns {@code null} when cloud sync is disabled, the ID or media type is
   * invalid, no row exists, the row is not marked resolved, the resolution is
   * stale, all ID fields are empty, or the query throws. Failures are logged at
   * debug level so callers treat a miss and a failed read uniformly.
   *
   * @param tmdbId    The TMDB identifier of the title.
   * @param mediaType The validated wire media type.
   * @return The shared anime identifiers, or {@code null} when unavailable.
   */
  @Nullable
  private MovieAnimeIds readCloudAnimeIds(int tmdbId, @NonNull String mediaType) {
    lastCloudAnimeResolvedAt = 0L;
    if (!MovieCacheCloud.enabled || tmdbId <= 0 || mediaType.isEmpty()) return null;
    try {
      JSONObject record = detailsCloud.queryDetail(tmdbId, mediaType);
      if (record == null) return null;
      if (!record.optBoolean("animeResolved", false)) return null;
      long resolvedAt = record.optLong("animeResolvedAt", 0L);
      if (!isFreshAt(resolvedAt, CACHE_TTL_MS)) {
        return null;
      }

      String kitsuId = MovieCacheCloud.jsonTextOf(record, "kitsuId");
      int simklId = record.optInt("simklId", -1);
      int malId = record.optInt("malId", -1);
      int anilistId = record.optInt("anilistId", -1);
      if (simklId <= 0 && malId <= 0 && anilistId <= 0 && kitsuId.isEmpty()) {
        return null;
      }

      MovieAnimeIds ids = new MovieAnimeIds(simklId, malId, anilistId, kitsuId,
          MovieCacheCloud.jsonTextOf(record, "imdbId"), tmdbId);
      if (!ids.hasAnimeIds()) return null;
      lastCloudAnimeResolvedAt = resolvedAt;
      return ids;
    } catch (Exception error) {
      logger.debug("Cloud anime id read failed for tmdb:" + tmdbId);
      return null;
    }
  }

  /**
   * Combines two {@link MovieAnimeIds} sets into one, keeping the best of each
   * field. Used when Simkl returns a partial result and the Kitsu fallback has
   * filled in the gaps — neither source is authoritative for every ID, so the
   * merge takes each field from whichever side actually has it.
   *
   * <p><strong>Merge rules:</strong>
   * <ul>
   *   <li>{@code simklId} and {@code tmdbId} always come from {@code primary},
   *       since only the Simkl path ever produces a Simkl ID and the TMDB ID is
   *       the shared identity.</li>
   *   <li>{@code malId} and {@code anilistId} take the primary value when it is
   *       positive, otherwise the fallback's.</li>
   *   <li>{@code kitsuId} and {@code imdbId} take whichever side is non-empty,
   *       with primary winning ties.</li>
   * </ul>
   *
   * @param primary  The set that wins every tie.
   * @param fallback The set that fills the gaps in {@code primary}.
   * @return A new merged ID set.
   */
  @NonNull
  private static MovieAnimeIds mergeIds(@NonNull MovieAnimeIds primary,
                                        @NonNull MovieAnimeIds fallback) {
    return new MovieAnimeIds(
        primary.simklId,
        primary.malId > 0 ? primary.malId : fallback.malId,
        primary.anilistId > 0 ? primary.anilistId : fallback.anilistId,
        !primary.kitsuId.isEmpty() ? primary.kitsuId : fallback.kitsuId,
        !primary.imdbId.isEmpty() ? primary.imdbId : fallback.imdbId,
        primary.tmdbId);
  }

  /**
   * Backup lookup for anime IDs when Simkl finds nothing: searches Kitsu by
   * title, picks the entry whose start year matches, and then pulls its
   * mapping entries to recover the MyAnimeList and AniList IDs.
   *
   * <p><strong>Matching rule:</strong>
   * The year match avoids same-name mix-ups — a search for a popular title can
   * return several entries, and the year is what distinguishes them. When
   * {@code year} is not known (0 or negative) and the search returned exactly
   * one candidate, that single entry is accepted instead.
   *
   * <p><strong>Return semantics:</strong>
   * {@code null} signals the Kitsu search itself failed (network or null
   * response) and the caller should give up. An empty {@link MovieAnimeIds}
   * means Kitsu responded but no usable match was found. A populated instance
   * carries the Kitsu ID plus whichever MAL/AniList IDs its mappings supplied,
   * with {@code -1} used for any that were absent.
   *
   * @param title  Title to search for. Blank input returns {@code null}.
   * @param year   Year the matched entry must report, or 0/negative to accept
   *               a sole candidate.
   * @param tmdbId The TMDB ID to attach to the returned IDs so the result stays
   *               linked to the title.
   * @return The resolved IDs, an empty instance when nothing matched, or
   * {@code null} when the lookup failed at the network level.
   */
  @Nullable
  private MovieAnimeIds fetchKitsuIds(@NonNull String title,
                                      int year, int tmdbId) {
    if (title.isEmpty()) return null;
    try {
      HttpUrl search = HttpUrl.parse("https://kitsu.io/api/edge/anime");
      if (search == null) return null;
      JSONObject result = performGetRequest(search.newBuilder()
          .addQueryParameter("filter[text]", title)
          .addQueryParameter("page[limit]", "5")
          .toString());

      if (result == null) return null;
      JSONArray data = result.optJSONArray("data");

      if (data == null || data.length() == 0) return null;
      String kitsuId = null;

      for (int i = 0; i < data.length(); i++) {
        JSONObject entry = data.optJSONObject(i);
        if (entry == null) continue;

        JSONObject attributes = entry.optJSONObject("attributes");
        int startYear = MovieSearchResult.parseYear(
            attributes != null ? attributes.optString("startDate", "") : "");

        if (startYear == year || (year <= 0 && data.length() == 1)) {
          kitsuId = entry.optString("id", "");
          break;
        }
      }

      if (kitsuId == null || kitsuId.isEmpty()) {
        if (data.length() == 1 && data.optJSONObject(0) != null) {
          kitsuId = data.optJSONObject(0).optString("id", "");
        } else {
          return MovieAnimeIds.empty(tmdbId, "");
        }
      }

      if (kitsuId.isEmpty()) return MovieAnimeIds.empty(tmdbId, "");
      HttpUrl mappings = HttpUrl.parse(
          "https://kitsu.io/api/edge/anime/" + kitsuId);

      if (mappings == null) return MovieAnimeIds.empty(tmdbId, "");
      JSONObject full = performGetRequest(mappings.newBuilder()
          .addQueryParameter("include", "mappings")
          .toString());

      int malId = -1;
      int anilistId = -1;
      if (full != null) {
        JSONArray included = full.optJSONArray("included");
        if (included != null) {
          for (int i = 0; i < included.length(); i++) {
            JSONObject mapping = included.optJSONObject(i);
            if (mapping == null) continue;

            JSONObject attributes = mapping.optJSONObject("attributes");
            if (attributes == null) continue;

            String site = attributes.optString("externalSite", "");
            String external = attributes.optString("externalId", "");

            if (external.isEmpty()) continue;
            try {
              int id = Integer.parseInt(external);
              if ("myanimelist/anime".equals(site) && malId <= 0) malId = id;
              if ("anilist/anime".equals(site) && anilistId <= 0) anilistId = id;
            } catch (NumberFormatException ignored) {
            }
          }
        }
      }

      return new MovieAnimeIds(-1, malId, anilistId, kitsuId, "", tmdbId);
    } catch (Exception error) {
      logger.error("Kitsu fallback failed for " + title, error);
      return null;
    }
  }

  /**
   * Extracts just the IMDb ID (for example, {@code "tt1234567"}) from a saved
   * detail row, without parsing the full payload into a {@link MovieDetail}.
   * Used by the anime-ID and partial-fallback paths, which need the IMDb value
   * on its own without paying for a full parse.
   *
   * <p>Reads {@code external_ids.imdb_id} from the stored JSON. Returns an
   * empty string when the row is {@code null}, the payload is empty, the
   * {@code external_ids} block is missing, the field is absent, or parsing
   * fails — never throws, so callers can use the result directly.
   *
   * @param row The saved detail row, or {@code null}.
   * @return The IMDb ID, or {@code ""} when it cannot be read.
   */
  @NonNull
  private static String imdbFromRow(@Nullable MovieDetailCache row) {
    if (row == null || row.detailJson.isEmpty()) return "";
    try {
      JSONObject external = new JSONObject(row.detailJson)
          .optJSONObject("external_ids");
      if (external == null) return "";
      return external.optString("imdb_id", "");
    } catch (Exception ignored) {
      return "";
    }
  }

  /**
   * Looks up a title's anime IDs from Simkl in two hops: first a search by TMDB
   * number to get the Simkl ID and content type, then a detail request for that
   * Simkl record to pull the full crosswalk (MAL, AniList, Kitsu, and IMDb).
   *
   * <p><strong>Return semantics:</strong>
   * The three outcomes are distinct on purpose:
   * <ul>
   *   <li>An empty {@link MovieAnimeIds} means the lookup succeeded but Simkl
   *       has no usable entry — the caller should try the Kitsu fallback.</li>
   *   <li>{@code null} means the network hop itself failed — the caller should
   *       go straight to the partial-from-cache fallback rather than issue more
   *       requests.</li>
   *   <li>A populated instance is the resolved set, ready to cache and share.</li>
   * </ul>
   *
   * <p>Returns empty immediately when Simkl is not configured or the TMDB ID is
   * non-positive, so an unconfigured install costs nothing.
   *
   * @param tmdbId The TMDB number to look up.
   * @return The resolved IDs, an empty instance when Simkl has nothing, or
   * {@code null} when the lookup fails at the network level.
   */
  @Nullable
  private MovieAnimeIds fetchAnimeIds(int tmdbId) {
    String clientId = getSimklKey();
    if (clientId.isEmpty() || tmdbId <= 0) return MovieAnimeIds.empty(tmdbId, "");
    try {
      JSONArray array = getArray(
          SIMKL_API + "/search/id?client_id=" + clientId + "&tmdb=" + tmdbId);
      if (array == null) return null;
      if (array.length() == 0) return MovieAnimeIds.empty(tmdbId, "");

      JSONObject first = array.optJSONObject(0);
      if (first == null) return MovieAnimeIds.empty(tmdbId, "");

      JSONObject hopIds = first.optJSONObject("ids");
      int simklId = MovieAnimeIds.optId(hopIds, "simkl", "simkl_id");

      if (simklId <= 0) return MovieAnimeIds.empty(tmdbId, "");
      String hop2 = detailUrl(clientId, first.optString("type", ""), simklId);

      if (hop2 == null) return MovieAnimeIds.empty(tmdbId, "");
      JSONObject detail = getDetailJson(hop2);

      if (detail == null) return null;
      JSONObject ids = detail.optJSONObject("ids");

      if (ids == null) return MovieAnimeIds.empty(tmdbId, "");
      return new MovieAnimeIds(
          simklId,
          MovieAnimeIds.optId(ids, "mal"),
          MovieAnimeIds.optId(ids, "anilist"),
          MovieAnimeIds.optIdString(ids, "kitsu"),
          MovieAnimeIds.optIdString(ids, "imdb"),
          tmdbId);
    } catch (Exception error) {
      logger.error("Simkl crosswalk failed for tmdb:" + tmdbId, error);
      return null;
    }
  }

  /**
   * Builds a Simkl detail URL for the given content type, translating our
   * internal type words into Simkl's endpoint segments: {@code "anime"} maps
   * to {@code /anime}, {@code "movie"} to {@code /movies}, and {@code "show"},
   * {@code "tv"}, or {@code "series"} to {@code /tv}. The lookup is
   * case-insensitive.
   *
   * <p>Appends {@code extended=full} so the response carries the full ID set,
   * and {@code client_id} for authentication. Returns {@code null} for any
   * unrecognized type, letting the caller treat the unknown as "no URL to
   * fetch".
   *
   * @param clientId The Simkl client ID for access.
   * @param type     The media type word to translate.
   * @param simklId  The Simkl identifier of the title.
   * @return The full URL, or {@code null} for an unknown type.
   */
  @Nullable
  private static String detailUrl(@NonNull String clientId,
                                  @NonNull String type,
                                  int simklId) {
    String segment;
    if ("anime".equalsIgnoreCase(type)) {
      segment = "anime";
    } else if ("movie".equalsIgnoreCase(type)) {
      segment = "movies";
    } else if ("show".equalsIgnoreCase(type)
        || "tv".equalsIgnoreCase(type)
        || "series".equalsIgnoreCase(type)) {
      segment = "tv";
    } else {
      return null;
    }
    return SIMKL_API + "/" + segment + "/" + simklId
        + "?extended=full&client_id=" + clientId;
  }

  /**
   * Loads a JSON object from a URL, swallowing every error and returning
   * {@code null} on failure. Used by the Simkl anime lookup path, where a
   * missing second-hop response should degrade gracefully into "try the next
   * source" rather than propagate an exception. The URL is scrubbed through
   * {@link #redactSecrets(String)} before being logged so the client ID never
   * lands in logcat.
   *
   * <p>Returns {@code null} immediately when the URL itself is null, and also
   * when the request fails for any reason — a dead network, a bad key, or an
   * unexpected response body.
   *
   * @param url The address to fetch, or {@code null} to skip the request.
   * @return The parsed JSON object, or {@code null} when unavailable.
   */
  @Nullable
  private JSONObject getDetailJson(@Nullable String url) {
    if (url == null) return null;
    try {
      return performGetRequest(url);
    } catch (Exception error) {
      logger.debug("Simkl detail fetch failed: " + redactSecrets(url));
      return null;
    }
  }

  /**
   * Packs everything a downstream extractor needs into a single JSON string:
   * the IMDb and TMDB identifiers, the anime crosswalk IDs when available,
   * title, year, season and episode numbers for series, the anime and TV
   * subtype flags, and the media type. This is the payload the detail screen
   * shows and copies on tap — the handoff format between this app and the
   * extractor.
   *
   * <p><strong>Missing anime IDs:</strong>
   * When {@code anime} is {@code null}, its slots are filled with sentinel
   * values ({@code -1} for numeric IDs, {@code ""} for Kitsu) rather than being
   * omitted, so the downstream consumer always sees a consistent key set.
   *
   * <p><strong>TV subtype:</strong>
   * The {@code tvSubtype} key is only emitted when {@link MovieDetail#hasTvSubtype()}
   * returns {@code true}, keeping the payload free of meaningless entries for
   * movies and unrecognized series.
   *
   * <p>If serialization fails for any reason, an empty JSON object {@code "{}"}
   * is returned rather than throwing, so callers always receive a valid string.
   *
   * @param detail  The title's full detail.
   * @param anime   The title's anime IDs, or {@code null} when none exist.
   * @param season  Season number for series, or 0 when not applicable.
   * @param episode Episode number for series, or 0 when not applicable.
   * @return The packed JSON payload, or {@code "{}"} when serialization fails.
   */
  @NonNull
  public static String buildExtractionPayload(@NonNull MovieDetail detail,
                                              @Nullable MovieAnimeIds anime,
                                              int season,
                                              int episode) {
    try {
      JSONObject payload = new JSONObject();
      payload.put("imdbId", detail.imdbId);
      payload.put("tmdbId", detail.tmdbId);
      payload.put("anilistId", anime != null ? anime.anilistId : -1);
      payload.put("malId", anime != null ? anime.malId : -1);
      payload.put("kitsuId", anime != null ? anime.kitsuId : "");
      payload.put("simklId", anime != null ? anime.simklId : -1);
      payload.put("title", detail.title);
      payload.put("year", detail.year);
      payload.put("season", season);
      payload.put("episode", episode);
      payload.put("isAnime", detail.isAnime);
      payload.put("mediaType", detail.mediaType.tmdbValue());
      if (detail.hasTvSubtype()) {
        payload.put("tvSubtype", detail.tvSubtype.tmdbValue());
      }
      return payload.toString();
} catch (Exception error) {
        return "{}";
      }
  }
  
  /**
   * Returns the handful of raw TMDB fields that stream extractors need for
   * provider gating but that are deliberately absent from {@link MovieDetail}.
   *
   * <p>Several CineStream providers are mutually exclusive by market and genre —
   * VegaMovies and RogMovies split on Bollywood, MoviesMod and UHDMovies skip it,
   * Kisskh only runs for Asian releases, and Animesalt and Toonstream only run
   * for animation. Without these values those providers would be silently
   * skipped or silently enabled, so the distinction has to survive.
   *
   * <p><strong>Why not widen {@code MovieDetail}:</strong>
   * {@code originalTitle}, {@code originalLanguage} and the origin-country list
   * are used by one caller only. Storing them on every cached detail row to
   * serve one downstream consumer costs space on all of them, so they are read
   * straight out of the cached raw payload instead. The raw JSON is already
   * persisted by {@link MovieDetailCache#detailJson}, so this costs no extra
   * network work and no extra storage.
   *
   * <p><strong>Returned keys:</strong> {@code originalTitle} (string, may be
   * empty), {@code originalLanguage} (ISO 639-1, may be empty) and
   * {@code originCountries} (array of ISO 3166-1 alpha-2 codes, possibly empty).
   * Every key is always present so callers never need to guard on absence.
   *
   * <p><strong>Freshness:</strong> Unlike {@link #getDetail}, this performs no
   * staleness check. It is intended to be called alongside a {@code getDetail}
   * that has already been through the full cache chain, and reading a slightly
   * older payload is better than returning nothing for a value that changes
   * about once per title.
   *
   * @param tmdbId    The TMDB identifier to look up.
   * @param mediaType The media type, used to find the right cached row.
   * @return A JSON object holding the three keys above, or an object with empty
   *     values when the row is missing, empty, or unparseable.
   */
  @NonNull
  public JSONObject extractionExtras(int tmdbId, @NonNull MovieMediaType mediaType) {
    JSONObject extras = new JSONObject();
    try {
      extras.put("originalTitle", "");
      extras.put("originalLanguage", "");
      extras.put("originCountries", new JSONArray());
    } catch (Exception ignored) {
      // org.json only throws on a null key, which cannot happen for the literals
      // above. An empty object is a valid degraded answer if it somehow does.
      return new JSONObject();
    }
    MovieDetailCache row = findRow(tmdbId, mediaType.tmdbValue());
    if (row == null || row.detailJson.isEmpty()) return extras;
    try {
      JSONObject res = new JSONObject(row.detailJson);
      String originalTitle = res.optString("original_title", "").trim();
      if (!originalTitle.isEmpty()) extras.put("originalTitle", originalTitle);
      String language = res.optString("original_language", "").trim();
      if (!language.isEmpty()) extras.put("originalLanguage", language.toLowerCase());
      JSONArray countries = collectOriginCountries(res);
      if (countries.length() > 0) extras.put("originCountries", countries);
    } catch (Exception error) {
      logger.debug("Extraction extras unreadable for " + tmdbId
          + ": " + error.getMessage());
    }
    return extras;
  }
  
  /**
   * Normalizes the two different places TMDB puts origin countries into one
   * array of upper-case alpha-2 codes.
   *
   * <p>Movies expose {@code production_countries} as objects carrying an
   * {@code iso_3166_1} field, while series expose {@code origin_country} as a
   * flat array of strings. Reading only one shape would silently yield an empty
   * country list for every film or every series, which then breaks the market
   * gating described on {@link #extractionExtras}.
   *
   * @param res A parsed TMDB detail payload.
   * @return Upper-case country codes, or an empty array when absent.
   */
  @NonNull
  private static JSONArray collectOriginCountries(@NonNull JSONObject res) {
    JSONArray out = new JSONArray();
    JSONArray origin = res.optJSONArray("origin_country");
    if (origin != null) {
      for (int i = 0; i < origin.length(); i++) {
        String code = origin.optString(i, "").trim().toUpperCase();
        if (code.length() == 2) out.put(code);
      }
    }
    JSONArray production = res.optJSONArray("production_countries");
    if (production != null) {
      for (int i = 0; i < production.length(); i++) {
        JSONObject item = production.optJSONObject(i);
        if (item == null) continue;
        String code = item.optString("iso_3166_1", "").trim().toUpperCase();
        if (code.length() == 2) out.put(code);
      }
    }
    return out;
  }
  
  /**
   * Opens the phone-storage drawer for saved detail rows. Returns {@code null}
   * instead of throwing when the database is not yet initialized or otherwise
   * unavailable, so every caller can treat {@code null} as "skip the cache" and
   * fall through to the next tier without a null check on the helper itself.
   *
   * @return The {@link Box} for detail cache entities, or {@code null} when
   * unavailable.
   * @see ObjectBoxHelper#getMovieDetailCacheBox()
   */
  @Nullable
  private Box<MovieDetailCache> movieDetailBoxOrNull() {
    try {
      return ObjectBoxHelper.getMovieDetailCacheBox();
    } catch (Exception error) {
      logger.error("Detail cache box unavailable", error);
      return null;
    }
  }

  /**
   * Looks up one saved detail row by TMDB number + type. Searches by the
   * number index first, then picks the matching type from the (tiny) result
   * — fast without needing a combined index. Runs on background threads
   * like everything else here.
   *
   * @param tmdbId    The TMDB number to look up.
   * @param mediaType Its type ("movie" or "tv").
   * @return The saved row, or null when missing or the database is down.
   * @see MovieDetailCache
   */
  @Nullable
  private MovieDetailCache findRow(int tmdbId, @NonNull String mediaType) {
    Box<MovieDetailCache> box = movieDetailBoxOrNull();
    if (box == null) return null;
    try (Query<MovieDetailCache> query = box.query(
        MovieDetailCache_.tmdbId.equal(tmdbId)
            .and(MovieDetailCache_.mediaType.equal(mediaType))).build()) {
      List<MovieDetailCache> found = query.find();
      return found.isEmpty() ? null : found.get(0);
    } catch (Exception error) {
      logger.debug("Cache lookup failed for tmdb:" + tmdbId);
      return null;
    }
  }

  /**
   * Determines whether a saved detail row is still young enough to trust,
   * comparing its {@code updatedAt} against the standard
   * {@link #CACHE_TTL_MS} window. A thin wrapper over
   * {@link #isFreshAt(long, long)} that fills in the detail-cache TTL, so
   * callers only need to supply the row.
   *
   * @param row The saved detail row to check.
   * @return {@code true} when the row is still within the TTL window.
   */
  private boolean isFresh(@NonNull MovieDetailCache row) {
    return isFreshAt(row.updatedAt, CACHE_TTL_MS);
  }

  /**
   * The same "young enough?" check, but for any timestamp + any limit.
   * A zero timestamp counts as expired.
   *
   * @param updatedAt The timestamp when the cache entry was last updated.
   * @param ttlMs     The time-to-live duration in milliseconds.
   * @return {@code true} if the cache entry is fresh and within the TTL,
   * {@code false} if it has expired or has an invalid timestamp.
   */
  private static boolean isFreshAt(long updatedAt, long ttlMs) {
    return updatedAt > 0 && System.currentTimeMillis() - updatedAt < ttlMs;
  }

  /**
   * Convenience overload of
   * {@link #saveDetail(int, String, String, long)} that stamps the row with the
   * current time. Used on the network path, where the payload is freshly fetched
   * and there is no origin timestamp to preserve.
   *
   * @param tmdbId    The TMDB identifier of the title.
   * @param mediaType The validated wire media type.
   * @param json      The serialized detail payload.
   */
  private void saveDetail(int tmdbId, @NonNull String mediaType,
                          @NonNull String json) {
    saveDetail(tmdbId, mediaType, json, 0L);
  }

  /**
   * Writes a title's detail payload to local storage, creating a new row or
   * updating the existing one, then prunes expired rows via
   * {@link #pruneStaleDetails(Box)}. Existing rows retain any anime IDs they
   * already carry, since only the {@code detailJson} and {@code updatedAt}
   * fields are touched.
   *
   * <p><strong>Source timestamp:</strong>
   * When {@code sourceUpdatedAt} is positive, it is preserved as the row's
   * {@code updatedAt} rather than restamped with the current time. This matters
   * when mirroring a payload from the shared cache — restamping would make a
   * nearly-expired row locally fresh again and quietly extend its effective
   * lifetime past {@link #CACHE_TTL_MS}.
   *
   * <p>No-op when the detail box is unavailable. Any failure is logged at debug
   * level and swallowed, so a cache write problem never interrupts the caller.
   *
   * @param tmdbId          The TMDB identifier of the title.
   * @param mediaType       The validated wire media type.
   * @param json            The serialized detail payload.
   * @param sourceUpdatedAt Origin timestamp to keep, or 0 to stamp now.
   */
  private void saveDetail(int tmdbId, @NonNull String mediaType,
                          @NonNull String json, long sourceUpdatedAt) {
    Box<MovieDetailCache> box = movieDetailBoxOrNull();
    if (box == null) return;
    try {
      MovieDetailCache row = findRow(tmdbId, mediaType);
      if (row == null) {
        row = new MovieDetailCache();
        row.tmdbId = tmdbId;
        row.mediaType = mediaType;
      }
      row.detailJson = json;
      row.updatedAt = sourceUpdatedAt > 0L ?
          sourceUpdatedAt : System.currentTimeMillis();
      box.put(row);
      pruneStaleDetails(box);
    } catch (Exception error) {
      logger.debug("Cache write failed for tmdb:" + tmdbId);
    }
  }

  /**
   * Trims a cache table down to a maximum row count, discarding the oldest rows.
   *
   * <p>This deliberately does NOT use {@code box.getAll()}. The obvious
   * implementation - read every row, sort in memory, delete the tail - forces
   * ObjectBox to materialize the whole table including every payload string. On
   * the detail table that is thousands of rows of TMDB JSON, so tens of megabytes
   * of transient allocation, on a background thread, every time the cap is hit.
   *
   * <p>Instead the table is asked for only the rows about to be removed:
   * {@code updatedAt} is indexed on all three cache tables, so ordering by it
   * and bounding the read to {@code excess} results touches only the rows being
   * deleted. ObjectBox orders ascending by default - there is no
   * {@code ASCENDING} flag, descending is the opt-in - so this yields the
   * oldest-first order directly.
   *
   * <p>Rows are evicted strictly by age, so a table over its cap keeps the most
   * recently used rows. Note that a row is only ever evicted here once it is
   * already past this cap; freshness is still decided by the TTL checks, and
   * evicting a fresh row only costs a refetch.
   *
   * @param box    The table to trim.
   * @param ageKey The indexed timestamp property, ascending order is oldest
   *               first.
   * @param cap    Maximum rows to keep.
   * @param idOf   Extracts a row's ObjectBox id. Passed in rather than bounded to
   *               {@code T extends Entity} because the id is a field on each
   *               generated entity class, not something the shared interface
   *               exposes uniformly.
   */
  private <T> void evictOldestBeyond(@NonNull Box<T> box,
                                     @NonNull Property<T> ageKey,
                                     int cap,
                                     @NonNull ToLongFunction<T> idOf) {
    long total = box.count();
    if (total <= cap) return;
    int excess = (int) (total - cap);
    try (Query<T> query = box.query().order(ageKey).build()) {
      List<T> victims = query.find(0, excess);
      if (victims == null || victims.isEmpty()) return;
      long[] ids = new long[victims.size()];
      for (int i = 0; i < victims.size(); i++) {
        ids[i] = idOf.applyAsLong(victims.get(i));
      }
      box.remove(ids);
      logger.debug("Evicted " + ids.length + " rows over the cap of " + cap);
    } catch (Exception error) {
      logger.debug("Row-cap eviction failed.");
    }
  }

  /**
   * Deletes saved detail rows whose {@code updatedAt} falls outside the
   * {@link #CACHE_TTL_MS} window, so the detail table does not grow without
   * bound as the user opens new titles. Queries the expired rows, collects the
   * ObjectBox ids of those with a non-empty payload, and removes them in a
   * single bulk delete.
   *
   * <p>Runs automatically after every detail save. Any failure is logged at
   * debug level and swallowed, since a failed prune is purely a housekeeping
   * issue and must never interrupt the caller.
   *
   * @param box The phone-storage drawer for detail rows.
   */
  private void pruneStaleDetails(@NonNull Box<MovieDetailCache> box) {
    try {
      long cutoff = System.currentTimeMillis() - CACHE_TTL_MS;
      List<MovieDetailCache> expired;
      try (Query<MovieDetailCache> query = box.query(
          MovieDetailCache_.updatedAt.less(cutoff)).build()) {
        expired = query.find();
      }
      if (!expired.isEmpty()) {
        long[] raw = new long[expired.size()];
        for (int i = 0; i < expired.size(); i++) raw[i] = expired.get(i).objectBoxId;
        box.remove(raw);
      }
      evictOldestBeyond(box, MovieDetailCache_.updatedAt,
          DETAIL_ROW_CAP, row -> row.objectBoxId);
    } catch (Exception error) {
      logger.debug("Cache prune failed.");
    }
  }

  /**
   * Convenience overload of
   * {@link #saveAnimeIds(int, String, MovieAnimeIds, boolean, long)} that syncs
   * to the shared cache and stamps the row with the current time. Used on the
   * network path, where the IDs are freshly resolved and there is no origin
   * timestamp to preserve.
   *
   * @param tmdbId    The TMDB identifier of the title.
   * @param mediaType The validated wire media type.
   * @param ids       The resolved anime identifiers to store.
   */
  private void saveAnimeIds(int tmdbId,
                            @NonNull String mediaType,
                            @NonNull MovieAnimeIds ids) {
    saveAnimeIds(tmdbId, mediaType, ids, true, 0L);
  }

  /**
   * Stores resolved anime IDs, optionally syncing them to the shared cache.
   *
   * <p>The {@code syncCloud} flag is {@code false} only when mirroring IDs that
   * were just read from the shared cache - re-uploading them would be a
   * redundant write of identical values on every shared hit.
   *
   * <p>{@code sourceResolvedAt} exists for the same reason its three sibling
   * writers take a source timestamp. This method used to hardcode
   * {@code System.currentTimeMillis()}, so a crosswalk the shared cache
   * considered nearly 14 days old was stored locally as brand new, pushing the
   * effective local crosswalk lifetime to roughly 28 days and letting the same
   * ageing cloud row be re-stamped indefinitely. Passing the origin keeps the
   * local copy exactly as old as the shared one it came from.
   *
   * @param tmdbId           Whose IDs these are.
   * @param mediaType        Its type ("movie" or "tv").
   * @param ids              The resolved IDs.
   * @param syncCloud        Whether to publish to the shared cache.
   * @param sourceResolvedAt Origin timestamp to keep, or 0 to stamp now.
   */
  private void saveAnimeIds(int tmdbId,
                            @NonNull String mediaType,
                            @NonNull MovieAnimeIds ids,
                            boolean syncCloud,
                            long sourceResolvedAt) {
    if (!ids.hasAnimeIds()) {
      logger.debug("Not caching an empty anime crosswalk for tmdb:" + tmdbId
          + " " + mediaType + "; it will be retried");
      return;
    }
    Box<MovieDetailCache> box = movieDetailBoxOrNull();
    if (box == null) return;
    try {
      MovieDetailCache row = findRow(tmdbId, mediaType);
      if (row == null) {
        row = new MovieDetailCache();
        row.tmdbId = tmdbId;
        row.mediaType = mediaType;
      }
      row.animeResolved = true;
      row.animeResolvedAt = sourceResolvedAt > 0L
          ? sourceResolvedAt
          : System.currentTimeMillis();
      row.simklId = ids.simklId;
      row.malId = ids.malId;
      row.anilistId = ids.anilistId;
      row.kitsuId = ids.kitsuId;
      box.put(row);
      if (syncCloud) {
        cloudSyncAnime(tmdbId, mediaType, ids, row.animeResolvedAt);
      }
    } catch (Exception error) {
      logger.debug("Cache write failed for tmdb:" + tmdbId);
    }
  }

  /**
   * Reads a shared-cache feed page and returns only its items, discarding the
   * page-count metadata that {@link #readCloudPaged} also carries. Used by
   * {@link #fetchFeed(MovieFeedCategory, int)} on the classic feed path, where
   * pagination is handled by the caller's own scrolling and the total page
   * count is not needed.
   *
   * <p><strong>TTL is passed in rather than derived from the feed name:</strong>
   * {@link MovieFeedCategory#ttlMillis()} is the single authority for how long a
   * category stays fresh; re-deriving it here would let the two drift. Never
   * throws; {@code null} means "carry on to TMDB".
   *
   * @param feedName  The logical name of the feed.
   * @param country   The country code scoping the feed.
   * @param page      The 1-based results page.
   * @param feedType  The media type to parse items under.
   * @param ttlMillis The freshness window, from {@link MovieFeedCategory#ttlMillis()}.
   * @return The shared feed items, or {@code null} when unavailable or stale.
   */
  @Nullable
  private List<MovieSearchResult> readCloudFeed(@NonNull String feedName,
                                                @NonNull String country,
                                                int page,
                                                @NonNull MovieMediaType feedType,
                                                long ttlMillis) {
    MovieSimilarPage paged =
        readCloudPaged(feedName, country, page, feedType, ttlMillis);
    return paged == null ? null : paged.items;
  }

  /**
   * Reads a paged feed page from the shared cloud cache, handling both
   * {@code {"items","total_pages"}} wrapper rows and legacy bare-array rows via
   * {@link #parsePaged(String, MovieMediaType, int)}. Returns the parsed page
   * only when the payload is non-empty and within {@code ttlMillis}, and only
   * when it parses into at least one item — an empty parse counts as a miss.
   *
   * <p><strong>Local mirroring:</strong>
   * On a fresh hit, the payload is copied into ObjectBox through
   * {@link #writeFeedToCache(String, String, int, String, long)} using the
   * shared row's own {@code updatedAt}, so the local copy keeps the shared row's
   * age rather than restarting its TTL and quietly extending the effective cache
   * lifetime.
   *
   * <p>Returns {@code null} when cloud sync is disabled, no record exists, the
   * payload is empty or stale, the parse yields nothing, or any step throws.
   * Failures are logged at debug level so callers can treat a miss and a failed
   * read uniformly and proceed to the network.
   *
   * @param feedName  The logical name of the feed.
   * @param country   The country code scoping the feed.
   * @param page      The 1-based results page.
   * @param feedType  The media type to parse items under.
   * @param ttlMillis The freshness window; entries older than this are ignored.
   * @return The shared paged feed, or {@code null} when unavailable or stale.
   */
  @Nullable
  private MovieSimilarPage readCloudPaged(@NonNull String feedName,
                                          @NonNull String country,
                                          int page,
                                          @NonNull MovieMediaType feedType,
                                          long ttlMillis) {
    if (!MovieCacheCloud.enabled) return null;
    try {
      JSONObject record =
          feedsCloud.queryFeed(MovieFeedCache.key(feedName, country, page));
      if (record == null) return null;
      String itemsJson = MovieCacheCloud.jsonTextOf(record, "itemsJson");
      long updatedAt = record.optLong("updatedAt", 0);
      if (itemsJson.isEmpty() || !isFreshAt(updatedAt, ttlMillis)) return null;
      MovieSimilarPage paged = parsePaged(itemsJson, feedType, page);
      if (paged == null) return null;
      writeFeedToCache(feedName, country, page, itemsJson, updatedAt);
      return paged;
    } catch (Exception error) {
      logger.debug("Cloud feed fallback failed: " + feedName);
      return null;
    }
  }

  /**
   * Shares a freshly fetched feed with all users through the shared cloud
   * cache. Fire-and-forget on a background thread so the caller is never slowed
   * by the write. The cache key is derived via
   * {@link MovieFeedCache#key(String, String, int)} — the same recipe used by
   * reads — so the row lands where subsequent reads will find it.
   *
   * <p>The current timestamp is captured before dispatch so the stored
   * {@code updatedAt} reflects when the write was initiated. No-op when cloud
   * sync is disabled or the payload is empty. Failures inside the background
   * task are handled by the cloud store's own logging, so a broken shared cache
   * cannot interrupt the local pipeline.
   *
   * @param feedName  The logical name of the feed.
   * @param country   The country code scoping the feed, or empty for non-regional rails.
   * @param page      The 1-based results page.
   * @param itemsJson The serialized feed items to store.
   */
  private void cloudWriteFeed(@NonNull final String feedName,
                              @NonNull final String country,
                              final int page,
                              @NonNull final String itemsJson) {
    if (!MovieCacheCloud.enabled || itemsJson.isEmpty()) return;
    final String key = MovieFeedCache.key(feedName, country, page);
    final long now = System.currentTimeMillis();
    ThreadTask.executeInBackground(() ->
        feedsCloud.upsertFeed(key, itemsJson, now));
  }

  /**
   * Reads a title's full detail from the shared cloud cache, mirroring fresh
   * hits into local storage so offline use keeps working afterward. Returns the
   * record only when the payload is non-empty and within {@link #CACHE_TTL_MS},
   * and only when it parses into a titled {@link MovieDetail} — a title-less
   * parse counts as a miss.
   *
   * <p><strong>Local mirroring:</strong>
   * On a fresh hit, the detail payload is written locally via
   * {@link #saveDetail(int, String, String, long)} using the shared row's own
   * {@code updatedAt}, so the local copy keeps the shared row's age rather than
   * restarting its 14-day window. If the shared row also carries a
   * still-fresh anime crosswalk, its IDs are stored locally too, with
   * {@code syncCloud=false} so the mirroring does not re-upload identical values.
   *
   * <p>Returns {@code null} when cloud sync is disabled, no record exists, the
   * payload is empty or stale, the parse yields no title, or any step throws.
   * Failures are logged at debug level so callers can treat a miss and a failed
   * read uniformly and proceed to the network.
   *
   * @param tmdbId    The TMDB identifier of the title.
   * @param mediaType The media type, such as movie or TV.
   * @return The shared detail, or {@code null} when unavailable or unusable.
   */
  @Nullable
  private MovieDetail readCloudDetail(int tmdbId, @NonNull MovieMediaType mediaType) {
    if (!MovieCacheCloud.enabled) return null;
    String typeSegment = mediaType.tmdbValue();
    try {
      JSONObject record = detailsCloud.queryDetail(tmdbId, typeSegment);
      if (record == null) return null;
      String detailJson = MovieCacheCloud.jsonTextOf(record, "detailJson");
      long updatedAt = record.optLong("updatedAt", 0);
      if (detailJson.isEmpty() || !isFreshAt(updatedAt, CACHE_TTL_MS)) return null;
      MovieDetail parsed = parseDetail(tmdbId, mediaType, new JSONObject(detailJson));
      if (parsed.title.isEmpty()) return null;
      saveDetail(tmdbId, typeSegment, detailJson, updatedAt);
      long animeResolvedAt = record.optLong("animeResolvedAt", 0);
      if (record.optBoolean("animeResolved", false)
          && isFreshAt(animeResolvedAt, CACHE_TTL_MS)) {
        saveAnimeIds(tmdbId, typeSegment, new MovieAnimeIds(
            record.optInt("simklId", -1),
            record.optInt("malId", -1),
            record.optInt("anilistId", -1),
            optText(record, "kitsuId"),
            parsed.imdbId.isEmpty() ?
                imdbFromRow(findRow(tmdbId, typeSegment)) : parsed.imdbId,
            tmdbId), false, animeResolvedAt);
      }
      return parsed;
    } catch (Exception error) {
      logger.debug("Cloud detail fallback failed for " + tmdbId);
      return null;
    }
  }

  /**
   * Reads a season's episode payload from the shared cloud cache. Queries the
   * episode store by TMDB ID, media type, and season number, and returns the
   * record only when it is still within {@link #EPISODE_TTL_MS} — older rows are
   * treated as a miss so the caller falls through to the network, letting the
   * local stale fallback handle offline cases separately.
   *
   * <p>Returns {@code null} when cloud sync is disabled, no record exists, the
   * record is stale, or the query fails. Failures are logged at debug level so
   * callers can treat a missing record and a failed read uniformly and simply
   * proceed to the next tier.
   *
   * @param tmdbId       The TMDB identifier of the series.
   * @param mediaType    The validated wire media type.
   * @param seasonNumber The season to read.
   * @return The shared episode record, or {@code null} when unavailable or stale.
   */
  @Nullable
  private JSONObject readCloudEpisode(int tmdbId,
                                      @NonNull String mediaType,
                                      int seasonNumber) {
    if (!MovieCacheCloud.enabled) return null;
    try {
      JSONObject record = episodesCloud.queryEpisode(tmdbId, mediaType, seasonNumber);
      if (record == null) return null;
      if (!isFreshAt(record.optLong("updatedAt", 0L), EPISODE_TTL_MS)) return null;
      return record;
    } catch (Exception error) {
      logger.debug("Cloud episode fallback failed for tmdb:" + tmdbId
          + " season:" + seasonNumber);
      return null;
    }
  }

  /**
   * Shares a season's episode payload with every user through the shared
   * episode cache. Fire-and-forget on a background thread, matching the feed and
   * detail write paths: returns immediately, and failures inside the background
   * task are handled by the cloud store's own logging, so a cloud write problem
   * never breaks the local read.
   *
   * <p><strong>Source timestamp:</strong>
   * When {@code sourceUpdatedAt} is positive, it is preserved as the row's
   * {@code updatedAt} instead of restamping with the current time. This matters
   * when mirroring a payload fetched from the shared cache — restamping would
   * make a nearly-expired row look fresh again on the server side. A value of 0
   * means "stamp now", used on the network path where the payload is freshly
   * fetched.
   *
   * <p>No-op when cloud sync is disabled or the payload is empty.
   *
   * @param tmdbId          The TMDB identifier of the series.
   * @param mediaType       The validated wire media type.
   * @param seasonNumber    The season being written.
   * @param seasonJson      The slimmed season payload.
   * @param sourceUpdatedAt Origin timestamp to record, or 0 to stamp now.
   */
  private void cloudWriteEpisode(final int tmdbId,
                                 @NonNull final String mediaType,
                                 final int seasonNumber,
                                 @NonNull final String seasonJson,
                                 final long sourceUpdatedAt) {
    if (!MovieCacheCloud.enabled || seasonJson.isEmpty()) return;
    final long now = sourceUpdatedAt > 0L ? sourceUpdatedAt : System.currentTimeMillis();
    ThreadTask.executeInBackground(() ->
        episodesCloud.upsertEpisode(tmdbId, mediaType, seasonNumber, seasonJson, now));
  }

  /**
   * Persists the serialized detail payload to the shared cloud cache on a
   * background thread. No-op when cloud sync is disabled or the payload is
   * empty. Delegates to {@link MovieCacheCloud#upsertDetail(int, String, String, long)},
   * which patches an existing row or creates a new one seeded with identity and
   * default anime fields.
   *
   * <p>The current timestamp is captured before dispatch so the stored
   * {@code updatedAt} reflects when the write was initiated, not when the
   * background task eventually runs. Fire-and-forget: returns immediately, and
   * failures inside the background task are handled by the cloud store's own
   * logging.
   *
   * @param tmdbId     The TMDB identifier of the title.
   * @param mediaType  The validated wire media type.
   * @param detailJson The serialized detail payload to store.
   */
  private void cloudWriteDetail(final int tmdbId,
                                @NonNull final String mediaType,
                                @NonNull final String detailJson) {
    if (!MovieCacheCloud.enabled || detailJson.isEmpty()) return;
    final long now = System.currentTimeMillis();
    ThreadTask.executeInBackground(() ->
        detailsCloud.upsertDetail(tmdbId, mediaType, detailJson, now));
  }

  /**
   * Shares freshly resolved anime IDs with all users, on a background thread.
   * Delegates to {@link MovieCacheCloud#upsertAnimeIds} on the details store,
   * which writes only the ID columns and leaves the detail content alone, so
   * this never clobbers a cached payload written by another device.
   *
   * <p>Fire-and-forget: returns immediately and lets the write proceed off the
   * caller's thread. No-op when cloud sync is disabled. Failures inside the
   * background task are handled by the cloud store's own logging, so a broken
   * shared cache cannot interrupt the local pipeline.
   *
   * @param tmdbId     The TMDB identifier of the title.
   * @param mediaType  The validated wire media type.
   * @param ids        The resolved anime identifiers to store.
   * @param resolvedAt Epoch timestamp when the anime IDs were resolved, preserved
   *                   so the shared row keeps the same age as the local one.
   */
  private void cloudSyncAnime(final int tmdbId,
                              @NonNull final String mediaType,
                              @NonNull final MovieAnimeIds ids,
                              final long resolvedAt) {
    if (!MovieCacheCloud.enabled) return;
    ThreadTask.executeInBackground(() -> detailsCloud.upsertAnimeIds(
        tmdbId, mediaType, ids.simklId, ids.malId, ids.anilistId,
        ids.kitsuId, resolvedAt));
  }

  /**
   * Looks up one saved feed row by its composite cache key, built from the feed
   * name, country, and page via {@link MovieFeedCache#key(String, String, int)}.
   * Uses a single indexed query on the {@code key} field, so the lookup is one
   * hit regardless of how many feeds and pages are cached.
   *
   * <p>Returns {@code null} when the row is missing, the feed box is
   * unavailable, or the query fails; failures are logged at debug level so
   * callers can treat a missing row and a failed lookup uniformly and simply
   * proceed to the next tier. Runs on background threads like everything else in
   * this class.
   *
   * @param feedName The logical name of the feed.
   * @param country  The country code scoping the feed.
   * @param page     The 1-based results page.
   * @return The matching row, or {@code null} if none exists or the lookup fails.
   */
  @Nullable
  private MovieFeedCache findCacheFeedRow(@NonNull String feedName,
                                          @NonNull String country,
                                          int page) {
    Box<MovieFeedCache> box = feedBoxOrNull();
    if (box == null) return null;
    String cacheIdentifier = MovieFeedCache.key(feedName, country, page);
    try (Query<MovieFeedCache> query = box.query(
        MovieFeedCache_.key.equal(cacheIdentifier)).build()) {
      return query.findFirst();
    } catch (Exception error) {
      logger.debug("Feed cache lookup failed: " + feedName);
      return null;
    }
  }

  /**
   * Convenience overload of
   * {@link #writeFeedToCache(String, String, int, String, long)} that stamps the
   * row with the current time. Used on the network path, where the payload is
   * freshly fetched and there is no origin timestamp to preserve.
   *
   * @param feedName  The logical name of the feed.
   * @param country   The country code scoping the feed, or empty for non-regional rails.
   * @param page      The 1-based results page.
   * @param itemsJson The serialized feed items to store.
   */
  private void writeFeedToCache(@NonNull String feedName,
                                @NonNull String country,
                                int page,
                                @NonNull String itemsJson) {
    writeFeedToCache(feedName, country, page, itemsJson, 0L);
  }

  /**
   * Writes a feed row, optionally preserving the age of a payload that came
   * from somewhere else.
   *
   * <p>{@code sourceUpdatedAt} exists for the PocketBase mirror. Mirroring used
   * to restamp the row with the current time, so a shared row written 23h59m
   * ago became locally 24h-fresh the instant it was copied - which quietly
   * doubled the effective feed TTL and, because nothing ever deletes shared
   * rows, let a stale payload be re-mirrored forever. Passing the origin's own
   * timestamp keeps the copy exactly as old as the original.
   *
   * @param feedName        Logical feed name.
   * @param country         Country code, or empty for non-regional rails.
   * @param page            Page number.
   * @param itemsJson       The serialized items.
   * @param sourceUpdatedAt Origin timestamp to keep, or 0 to stamp now.
   */
  private void writeFeedToCache(@NonNull String feedName,
                                @NonNull String country,
                                int page,
                                @NonNull String itemsJson,
                                long sourceUpdatedAt) {
    Box<MovieFeedCache> box = feedBoxOrNull();
    if (box == null) return;
    try {
      MovieFeedCache row = findCacheFeedRow(feedName, country, page);
      if (row == null) {
        row = new MovieFeedCache();
        row.key = MovieFeedCache.key(feedName, country, page);
      }
      row.itemsJson = itemsJson;
      row.updatedAt = sourceUpdatedAt > 0L ?
          sourceUpdatedAt : System.currentTimeMillis();
      box.put(row);
      cleanupExpiredFeeds(box);
    } catch (Exception error) {
      logger.debug("Feed cache write failed: " + feedName);
    }
  }

  /**
   * Throws away saved feeds older than the LONGEST feed TTL, in one bulk
   * delete, so the table stays small. Runs automatically after every save;
   * failures are logged and ignored.
   *
   * <p>The cutoff is deliberately {@link #MAX_FEED_TTL_MS} and not a
   * category's own TTL. Pruning with the shorter 24h cutoff would delete
   * 6-day-old rows that are still fresh under a stable category's 7-day TTL,
   * which would silently reintroduce the very network call the longer TTL
   * exists to avoid. Over-retention costs a few kilobytes; under-retention
   * costs a request.
   *
   * @param box The phone-storage drawer for feeds.
   */
  private void cleanupExpiredFeeds(@NonNull Box<MovieFeedCache> box) {
    try {
      long cutoff = System.currentTimeMillis() - MAX_FEED_TTL_MS;
      List<MovieFeedCache> expired;
      try (Query<MovieFeedCache> query = box.query(
          MovieFeedCache_.updatedAt.less(cutoff)).build()) {
        expired = query.find();
      }
      List<Long> ids = new ArrayList<>();
      for (MovieFeedCache row : expired) {
        if (row != null) ids.add(row.objectBoxId);
      }
      if (!ids.isEmpty()) {
        long[] raw = new long[ids.size()];
        for (int i = 0; i < ids.size(); i++) raw[i] = ids.get(i);
        box.remove(raw);
      }
      evictOldestBeyond(box, MovieFeedCache_.updatedAt,
          FEED_ROW_CAP, row -> row.objectBoxId);
    } catch (Exception error) {
      logger.debug("Feed cache prune failed.");
    }
  }

  /**
   * Opens the phone-storage drawer for saved feed rows. Returns {@code null}
   * instead of throwing when the database is not yet initialized or otherwise
   * unavailable, so every caller can treat {@code null} as "skip the cache" and
   * fall through to the next tier without a null check on the helper itself.
   *
   * @return The {@link Box} for feed cache entities, or {@code null} when
   * unavailable.
   * @see ObjectBoxHelper#getMovieFeedCacheBox()
   */
  @Nullable
  private Box<MovieFeedCache> feedBoxOrNull() {
    try {
      return ObjectBoxHelper.getMovieFeedCacheBox();
    } catch (Exception error) {
      logger.error("Feed cache box unavailable", error);
      return null;
    }
  }

  /**
   * Reads the TMDB API key baked in at build time from {@code TMDB_API_KEY} in
   * the Gradle configuration. Returns an empty string when the value is missing
   * or null, so callers can treat empty as "TMDB is not configured" and skip
   * every network call, falling back to whatever is already cached.
   *
   * @return The TMDB API key, or an empty string if not available.
   */
  @NonNull
  private static String getTMDBKey() {
    String key = BuildConfig.TMDB_API_KEY;
    return key != null ? key : "";
  }

  /**
   * Reads the Simkl client ID baked in at build time from
   * {@code SIMKL_CLIENT_ID} in the Gradle configuration. Returns an empty
   * string when the value is missing or null, so callers can treat empty as
   * "anime lookups are not configured" and skip the network entirely rather
   * than issuing requests that are guaranteed to fail.
   *
   * @return The Simkl client ID string, or an empty string if not available.
   */
  @NonNull
  private static String getSimklKey() {
    String key = BuildConfig.SIMKL_CLIENT_ID;
    return key != null ? key : "";
  }

  /**
   * Returns the resolved content dimensions callers need for cache/dedup
   * keys: country, adult opt-in, and detail language. Country falls back to
   * "IN" and adult to opted-out exactly as the internal helpers behave, so
   * keys stay stable within a session and shift only when the underlying
   * preference actually changes.
   */
  @NonNull
  public String cacheDims() {
    return userCountry() + "|" + (isAdultContentEnabled() ? "adult" : "clean")
        + "|" + detailLanguage();
  }

  /**
   * Language tag used for detail content. Currently fixed to US English;
   * kept as a method (instead of a constant at call sites) so a future
   * locale-aware detail fetch only changes behaviour here plus the detail
   * cache key.
   */
  @NonNull
  public String detailLanguage() {
    return "en-US";
  }

  /**
   * Resolves the user's country as a two-letter ISO code (such as {@code "IN"})
   * for building region-specific feed paths and cache keys. Reads the country
   * from the saved user profile via {@link AppUserRepo#getUser()}, trims and
   * uppercases the value under {@link Locale#US}, and returns it only when it
   * matches the two-letter pattern.
   *
   * <p>Falls back to {@code "IN"} when the profile is missing, the country code
   * is empty or malformed, or the lookup throws — so callers always receive a
   * valid, non-empty country code and can use the result directly without a
   * null check.
   *
   * @return The user's two-letter country code, or {@code "IN"} on any failure.
   */
  @NonNull
  private String userCountry() {
    try {
      AppUser user = AppUserRepo.getUser();
      String code = user != null ? user.countryCode : "";
      if (code != null) {
        code = code.trim().toUpperCase(Locale.US);
        if (code.matches("[A-Z]{2}")) return code;
      }
    } catch (Exception error) {
      logger.debug("Could not read user country, defaulting to IN.");
    }
    return "IN";
  }

  /**
   * Returns whether the user opted into 18+ providers. Read from the app
   * configuration via {@link AppConfigsRepo#getConfig()}; any failure —
   * uninitialized repo, missing profile, or an exception while reading — safely
   * defaults to {@code false} so adult content stays excluded by default. Used
   * to set TMDB's {@code include_adult} search flag.
   *
   * @return {@code true} only when the stored config explicitly enables it.
   */
  private boolean isAdultContentEnabled() {
    try {
      return AppConfigsRepo.getConfig().isAdultContentEnabled;
    } catch (Exception error) {
      logger.debug("Could not read adult preference, excluding adult content.");
      return false;
    }
  }

  /**
   * Verifies that a TMDB watch-provider ID still exists for the given region,
   * guarding against silent empty feeds when TMDB retires a provider ID. Watches
   * up the TV watch-provider listing for the country and confirms the ID appears
   * in the results.
   *
   * <p><strong>Caching:</strong>
   * The result is cached process-wide for {@link #PROVIDER_CHECK_TTL_MS}
   * (seven days) using the static {@code lastProviderId}, {@code lastProviderValid},
   * and {@code lastProviderCheckAt} fields, so at most one extra request is made
   * per week. A fast unlocked check runs first, then a synchronized block
   * re-checks under the class lock to avoid duplicate lookups on concurrent
   * calls.
   *
   * <p><strong>Fail-open:</strong>
   * Any validation failure — network error, unexpected schema, or a null
   * response — assumes the provider is available, matching the pre-validation
   * behaviour so a transient outage cannot silently strip filters.
   *
   * @param providerId The TMDB provider ID from {@link MovieFeedCategory}.
   * @param country    Two-letter region code for the provider listing.
   * @param apiKey     TMDB API key for the listing request.
   * @return {@code false} only when the listing succeeds and omits the ID.
   */
  private boolean isWatchProviderAvailable(int providerId,
                                           @NonNull String country,
                                           @NonNull String apiKey) {
    long now = System.currentTimeMillis();
    if (providerId == lastProviderId
        && now - lastProviderCheckAt < PROVIDER_CHECK_TTL_MS) {
      return lastProviderValid;
    }
    synchronized (MovieMetadata.class) {
      if (providerId == lastProviderId
          && System.currentTimeMillis() -
          lastProviderCheckAt < PROVIDER_CHECK_TTL_MS) {
        return lastProviderValid;
      }
      boolean valid = true;
      try {
        JSONObject json = performGetRequest(TMDB_API + "/watch/providers/tv"
            + "?api_key=" + apiKey + "&watch_region=" + country);
        if (json != null) {
          JSONArray results = json.optJSONArray("results");
          if (results != null) {
            valid = false;
            for (int i = 0; i < results.length(); i++) {
              JSONObject provider = results.optJSONObject(i);
              if (provider != null
                  && provider.optInt("provider_id", -1) == providerId) {
                valid = true;
                break;
              }
            }
          }
        }
      } catch (Exception error) {
        logger.debug("Provider validation failed, assuming available.");
      }
      lastProviderId = providerId;
      lastProviderValid = valid;
      lastProviderCheckAt = System.currentTimeMillis();
      return valid;
    }
  }

  /**
   * Picks a certification for the given title, routing movies and series to
   * the payloads TMDB actually uses for each. Movies have no
   * {@code content_ratings} sub-resource, so they go through
   * {@link #parseMovieCertification(JSONObject)} and read from
   * {@code release_dates}. Series read from {@code content_ratings.results}.
   *
   * <p>For series, the preferred country is fixed to {@code "US"}, matching the
   * {@code en-US} detail language used elsewhere in this class; the first
   * non-empty, non-{@code "UR"} rating found in that country wins, otherwise the
   * first usable rating from any other country is returned as a fallback. The
   * {@code "UR"} sentinel (unrated) is skipped so a real rating is preferred.
   *
   * <p>Returns an empty string when neither payload is present or no usable
   * certification is found.
   *
   * @param res       The detail response.
   * @param mediaType Whether this is a movie or a series.
   * @return A certification string, or {@code ""} when TMDB lists none.
   */
  @NonNull
  private String parseCertification(@NonNull JSONObject res,
                                    @NonNull MovieMediaType mediaType) {
    if (mediaType == MovieMediaType.MOVIE) return parseMovieCertification(res);

    JSONObject wrapper = res.optJSONObject("content_ratings");
    if (wrapper == null) return "";
    JSONArray results = wrapper.optJSONArray("results");
    if (results == null || results.length() == 0) return "";
    String wantedCountry = "US";
    String fallback = "";
    for (int i = 0; i < results.length(); i++) {
      JSONObject item = results.optJSONObject(i);
      if (item == null) continue;
      String certification = optText(item, "rating");
      if (certification.isEmpty() || "UR".equals(certification)) continue;
      if (wantedCountry.equalsIgnoreCase(optText(item, "iso_3166_1"))) return certification;
      if (fallback.isEmpty()) fallback = certification;
    }
    return fallback;
  }

  /**
   * Reads a movie's certification from the release-dates payload, which is
   * where TMDB keeps it. Movies have no {@code content_ratings} sub-resource,
   * so the value lives at
   * {@code release_dates.results[].release_dates[].certification}.
   *
   * <p>Preference order: the viewer's own country first, then any real rating
   * from any other country. Entries with an empty certification or the sentinel
   * value {@code "UR"} (unrated) are skipped so an actual rating wins over an
   * unrated placeholder. The walk shares its source array with
   * {@link #parseReleaseDate}, so both costs come from the single downloaded
   * detail response.
   *
   * <p>Returns an empty string when the response has no release-dates block, no
   * usable certification is found, or the array is malformed.
   *
   * @param res The detail response carrying {@code release_dates}.
   * @return A certification string, or {@code ""} when TMDB lists none.
   */
  @NonNull
  private String parseMovieCertification(@NonNull JSONObject res) {
    JSONObject wrapper = res.optJSONObject("release_dates");
    if (wrapper == null) return "";
    JSONArray countries = wrapper.optJSONArray("results");
    if (countries == null || countries.length() == 0) return "";

    String wantedCountry = userCountry();
    String fallback = "";
    for (int i = 0; i < countries.length(); i++) {
      JSONObject country = countries.optJSONObject(i);
      if (country == null) continue;
      JSONArray entries = country.optJSONArray("release_dates");
      if (entries == null) continue;

      String local = "";
      for (int j = 0; j < entries.length(); j++) {
        JSONObject entry = entries.optJSONObject(j);
        if (entry == null) continue;
        String certification = optText(entry, "certification");
        if (certification.isEmpty() || "UR".equals(certification)) continue;
        if (wantedCountry.equalsIgnoreCase(optText(country, "iso_3166_1"))) {
          return certification;
        }
        if (local.isEmpty()) local = certification;
      }
      if (!local.isEmpty() && fallback.isEmpty()) fallback = local;
    }
    return fallback;
  }

  /**
   * Picks the best release date for a movie from TMDB's release-dates payload,
   * preferring a dated primary theatrical release over the flat top-level date.
   * Ranks candidates in this order: a type-3 (theatrical) entry in the user's
   * own country, then type 3 anywhere, then type 1 or 2 (première/limited),
   * then types 4-5 (digital/physical), then type 6 (TV). Entries shorter than
   * four characters or with unrecognized types are skipped, so an empty or
   * malformed release_dates block degrades to the top-level date.
   *
   * <p>Only applies to movies — TV responses have no release-dates payload and
   * simply return the passed-in {@code topLevelDate}, which the caller already
   * read from {@code first_air_date}. The selected value is passed through
   * {@link #shortenIsoDate(String)} so a full timestamp such as
   * {@code 1999-10-15T00:00:00.000Z} renders as {@code 1999-10-15}, matching
   * the short form used elsewhere on the detail screen.
   *
   * @param res          The detail response carrying {@code release_dates}.
   * @param mediaType    Whether this is a movie or a series.
   * @param topLevelDate The already-read top-level date, used as a fallback.
   * @return A short ISO date string, or the fallback when nothing better is
   * found.
   */
  @NonNull
  private String parseReleaseDate(@NonNull JSONObject res,
                                  @NonNull MovieMediaType mediaType,
                                  @NonNull String topLevelDate) {
    if (mediaType != MovieMediaType.MOVIE) return topLevelDate;
    JSONObject wrapper = res.optJSONObject("release_dates");
    if (wrapper != null) {
      JSONArray results = wrapper.optJSONArray("results");
      int preferredType = 3;
      if (results != null) {
        String wantedCountry = userCountry();
        String best = "";
        int bestRank = Integer.MAX_VALUE;
        for (int i = 0; i < results.length(); i++) {
          JSONObject group = results.optJSONObject(i);
          JSONArray dates = group == null ? null : group.optJSONArray("release_dates");
          if (dates == null) continue;
          String groupCountry = optText(group, "iso_3166_1");
          for (int j = 0; j < dates.length(); j++) {
            JSONObject entry = dates.optJSONObject(j);
            if (entry == null) continue;
            int type = entry.optInt("type", -1);
            String value = optText(entry, "release_date");
            if (value.length() < 4) continue;
            int rank;

            if (type == preferredType)
              rank = wantedCountry.equalsIgnoreCase(groupCountry) ? 0 : 1;
            else if (type == 1 || type == 2) rank = 2;
            else if (type >= 4 && type <= 5) rank = 3;
            else if (type == 6) rank = 4;
            else continue;

            if (rank < bestRank) {
              bestRank = rank;
              best = value;
              if (bestRank == 0) break;
            }
          }
          if (bestRank == 0) break;
        }
        if (bestRank == 0 && !best.isEmpty()) {
          return shortenIsoDate(best);
        }
      }
    }
    return topLevelDate;
  }

  /**
   * Trims an ISO-8601 timestamp down to its date component.
   *
   * <p>Nested {@code release_dates[].release_date} values are full timestamps
   * such as {@code 1999-10-15T00:00:00.000Z}, while the top-level
   * {@code release_date} and every {@code airDate} the UI shows elsewhere are
   * plain {@code yyyy-MM-dd}. Returning the raw timestamp made the detail fact
   * row read "1999-10-15T00:00:00.000Z" while the rest of the screen used the
   * short form. The suffix is cut at the first 'T', and anything without one is
   * already short enough to pass through untouched.
   *
   * @param value The raw date string from TMDB.
   * @return The date component only.
   */
  @NonNull
  private static String shortenIsoDate(@NonNull String value) {
    int timeMark = value.indexOf('T');
    return timeMark > 0 ? value.substring(0, timeMark) : value;
  }

  /**
   * Reads the director and creator credits out of the payload the app was
   * already downloading for the cast.
   *
   * <p><strong>Filtering happens here, before the cap, not in the UI.</strong>
   * TMDB returns {@code credits.crew} in department order rather than by billing
   * importance, and a busy title can carry hundreds of entries: Fight Club has
   * 188, with the first entries being Casting, Original Music Composer, Novel
   * and Editor, and David Fischer's Director credit only at index 47. Keeping the
   * first 20 and filtering afterwards therefore discarded the one person the
   * detail screen actually shows, and the crew row rendered empty. Measuring
   * across titles, Divergent has its director at index 0 while Fight Club has his
   * at 47, so the old code was right or wrong purely by accident of ordering.
   *
   * <p>Filtering first also keeps the cached detail payload small: only credits
   * that will be displayed are stored, rather than 20 entries of which 19 are
   * discarded on every read.
   *
   * <p>Known gap: {@code "Creator"} is not a job label TMDB emits. For a large
   * series neither "Creator" nor "Director" appeared in the crew list at all, so
   * series can still produce an empty crew row. The predicate for series needs
   * to be established against live data before it can be widened.
   *
   * @param res The detail response carrying {@code credits.crew}.
   * @return The matching crew members, at most {@value #CREW_LIMIT} of them.
   */
  @NonNull
  private static List<MovieCredits> parseCrew(@NonNull JSONObject res) {
    List<MovieCredits> crew = new ArrayList<>();
    JSONObject credits = res.optJSONObject("credits");
    if (credits == null) return crew;
    JSONArray members = credits.optJSONArray("crew");
    if (members == null) return crew;
    for (int i = 0; i < members.length() && crew.size() < CREW_LIMIT; i++) {
      JSONObject member = members.optJSONObject(i);
      if (member == null) continue;
      String name = optText(member, "name");
      if (name.isEmpty()) continue;
      MovieCredits credit = new MovieCredits(
          name,
          optText(member, "job"),
          optText(member, "department"),
          imageUrl(optText(member, "profile_path"), false));
      if (credit.isDirector() || credit.isCreator()) crew.add(credit);
    }
    return crew;
  }

  /**
   * Parses the {@code seasons} array of a TV detail response into a sorted
   * list of {@link MovieSeason} objects. Reads each entry's number, name,
   * overview, poster, air date, and episode count, skipping entries that are
   * null or carry a negative season number. String fields go through
   * {@link #optText} so JSON nulls render as empty strings rather than the
   * literal text {@code "null"}, and posters are resolved via
   * {@link #imageUrl(String, boolean)} at the standard poster size.
   *
   * <p>Returns an empty list when the response has no {@code seasons} array, or
   * it is empty, which is the normal case for movies. The result is sorted
   * ascending by season number so callers can index into it directly and the
   * UI receives seasons in broadcast order.
   *
   * @param res The TV detail response carrying {@code seasons}.
   * @return The parsed seasons in ascending order, or an empty list.
   */
  @NonNull
  private static List<MovieSeason> parseSeasons(@NonNull JSONObject res) {
    JSONArray raw = res.optJSONArray("seasons");
    if (raw == null || raw.length() == 0) return Collections.emptyList();

    List<MovieSeason> seasons = new ArrayList<>(raw.length());
    for (int i = 0; i < raw.length(); i++) {
      JSONObject item = raw.optJSONObject(i);
      if (item == null) continue;
      int number = item.optInt("season_number", 0);
      if (number < 0) continue;
      seasons.add(new MovieSeason(
          number,
          optText(item, "name"),
          optText(item, "overview"),
          imageUrl(optText(item, "poster_path"), false),
          optText(item, "air_date"),
          item.optInt("episode_count", 0)));
    }
    seasons.sort(Comparator.comparingInt(season -> season.seasonNumber));
    return seasons;
  }

  /**
   * Fetches the episode list for one season.
   *
   * <p>Seasons arrive free with the detail, but TMDB only lists episode
   * <em>summaries</em> there, so a real episode list costs one request per
   * season: {@code /tv/{id}/season/{n}}. That is why this is lazy and
   * separate from {@link #getDetail} — an eight-season series would otherwise
   * cost nine requests just to render a detail page.
   *
   * <p>Results are cached per (tmdbId, mediaType, seasonNumber) as the raw
   * TMDB JSON, matching how detail rows are stored, so a cached hit reparses
   * through the same code as a network response. Seasons are not shared to
   * PocketBase: the payload is large and season-scoped, unlike the single
   * shared detail blob.
   *
   * @param tmdbId       The TMDB identifier of the series.
   * @param mediaType    The type; anything other than TV yields nothing.
   * @param seasonNumber The season to load, where 0 is specials.
   * @return The episodes in ascending order, or an empty list on any failure.
   */
  @NonNull
  public List<MovieEpisode> getEpisodes(int tmdbId,
                                        @NonNull MovieMediaType mediaType,
                                        int seasonNumber) {
    if (tmdbId <= 0 || seasonNumber < 0) return Collections.emptyList();
    if (mediaType != MovieMediaType.TV) {
      logger.debug("getEpisodes rejected for type " + mediaType.tmdbValue());
      return Collections.emptyList();
    }

    String typeSegment = mediaType.tmdbValue();
    MovieEpisodeCache reusable = findEpisodeRow(tmdbId, typeSegment, seasonNumber);

    // Cache-tier tracing; see getDetail for why these name the store rather than
    // numbering L2/L3, and why debug level is a development aid only.
    if (reusable != null && !reusable.seasonJson.isEmpty()
        && isFreshAt(reusable.updatedAt, EPISODE_TTL_MS)) {
      logger.debug("Cache HIT (ObjectBox): episodes tmdb:" + tmdbId
          + " s" + seasonNumber);
      return parseEpisodesSafe(reusable.seasonJson, seasonNumber);
    }

    JSONObject shared = readCloudEpisode(tmdbId, typeSegment, seasonNumber);
    if (shared != null) {
      String json = MovieCacheCloud.jsonTextOf(shared, "seasonJson");
      long originUpdatedAt = shared.optLong("updatedAt", 0L);
      if (!json.isEmpty()) {
        logger.debug("Cache HIT (PocketBase): episodes tmdb:" + tmdbId
            + " s" + seasonNumber);
        writeEpisodeRow(reusable, tmdbId, typeSegment, seasonNumber, json, originUpdatedAt);
        return parseEpisodesSafe(json, seasonNumber);
      }
    }

    String tmdbAPIKey = getTMDBKey();
    if (tmdbAPIKey.isEmpty()) {
      logger.debug("Cache MISS: episodes tmdb:" + tmdbId + " s" + seasonNumber
          + " but no API key, serving stale instead");
      logger.error("Cannot fetch episodes: no TMDB API key configured for tmdb:"
          + tmdbId + " s" + seasonNumber);
      return staleEpisodes(reusable, seasonNumber);
    }
    logger.debug("Cache MISS: episodes tmdb:" + tmdbId + " s" + seasonNumber
        + ", fetching from network");

    String url = TMDB_API + "/tv/" + tmdbId + "/season/" + seasonNumber
        + "?api_key=" + tmdbAPIKey + "&language=" + detailLanguage();

    JSONObject jsonResponse;
    try {
      jsonResponse = performGetRequest(url);
    } catch (Exception error) {
      logger.error("TMDB season request threw for tmdb:" + tmdbId
          + " season:" + seasonNumber, error);
      return staleEpisodes(reusable, seasonNumber);
    }
    if (jsonResponse == null) {
      logger.error("TMDB season request returned no body for tmdb:" + tmdbId
          + " season:" + seasonNumber + " url=" + redactSecrets(url));
      return staleEpisodes(reusable, seasonNumber);
    }

    String slim = slimSeasonPayload(jsonResponse, seasonNumber);
    writeEpisodeRow(reusable, tmdbId, typeSegment, seasonNumber, slim, 0L);
    cloudWriteEpisode(tmdbId, typeSegment, seasonNumber, slim, 0L);

    return parseEpisodesSafe(slim, seasonNumber);
  }

  /**
   * Rewrites a TMDB season response down to only the fields this app reads.
   *
   * <p>The stored document is still a valid season response, so it reparses
   * through exactly the same {@link #parseEpisodes} as a live response. What
   * changes is that {@code crew}, {@code guest_stars}, {@code popularity},
   * {@code vote_count}, {@code order}, {@code production_code} and
   * {@code episode_type} - none of which are parsed - are dropped instead of
   * being carried into ObjectBox and PocketBase for every episode forever.
   *
   * <p>Kept per episode: episode_number, season_number, name, overview,
   * still_path, air_date, runtime, vote_average. Kept at season level: the
   * header fields the season summary and tests rely on.
   *
   * @param res          The full TMDB season response.
   * @param seasonNumber The season being stored, used as a fallback.
   * @return A serialized, slimmed season response.
   */
  @NonNull
  private String slimSeasonPayload(@NonNull JSONObject res, int seasonNumber) {
    try {
      JSONObject slim = new JSONObject();
      for (String key : new String[]{"_id", "air_date", "name", "overview",
          "poster_path", "season_number", "episode_count", "id"}) {
        if (res.has(key) && !res.isNull(key)) slim.put(key, res.opt(key));
      }
      if (!slim.has("season_number")) slim.put("season_number", seasonNumber);

      JSONArray kept = new JSONArray();
      JSONArray raw = res.optJSONArray("episodes");
      if (raw != null) {
        for (int i = 0; i < raw.length(); i++) {
          JSONObject episode = raw.optJSONObject(i);
          if (episode == null) continue;
          JSONObject copy = new JSONObject();
          for (String key : new String[]{"episode_number", "season_number", "name",
              "overview", "still_path", "air_date", "runtime", "vote_average"}) {
            if (episode.has(key) && !episode.isNull(key)) copy.put(key, episode.opt(key));
          }
          kept.put(copy);
        }
      }
      slim.put("episodes", kept);
      return slim.toString();
    } catch (Exception error) {
      logger.debug("Could not slim season payload for season:" + seasonNumber
          + "; storing it whole");
      return res.toString();
    }
  }

  /**
   * Offline backup for {@link #getEpisodes(int, MovieMediaType, int)}: reparses
   * a saved season row ignoring how old it is, so an offline user still sees the
   * last known episode list instead of an empty screen. Only reads, never writes
   * — new data is saved solely after a good network response.
   *
   * <p>Returns an empty list when the row is {@code null} or holds no payload,
   * and also when the stored JSON cannot be parsed; parse failures are logged at
   * debug level. Never throws.
   *
   * @param row          The cached season row, or {@code null} if none.
   * @param seasonNumber The season the payload belongs to, stamped onto each
   *                     parsed episode.
   * @return The cached episodes, or an empty list when unavailable.
   */
  @NonNull
  private List<MovieEpisode> staleEpisodes(@Nullable MovieEpisodeCache row, int seasonNumber) {
    if (row == null || row.seasonJson.isEmpty()) return Collections.emptyList();
    try {
      return parseEpisodes(new JSONObject(row.seasonJson), seasonNumber);
    } catch (Exception error) {
      logger.debug("Stale episode parse failed for season:" + seasonNumber);
      return Collections.emptyList();
    }
  }

  /**
   * Looks up a single saved episode row by TMDB ID, media type, and season
   * number. Uses a combined query across the three indexed fields so the
   * lookup stays a single indexed hit regardless of how many seasons are
   * cached. The first match is returned; only one row should exist per
   * (tmdbId, mediaType, seasonNumber) triple.
   *
   * <p>Returns {@code null} when the row is missing, the episode box is
   * unavailable, or the query fails; failures are logged at error level so
   * callers can treat a missing row and a failed lookup uniformly. Runs on
   * background threads like everything else in this class.
   *
   * @param tmdbId       The TMDB identifier of the series.
   * @param mediaType    The validated wire media type.
   * @param seasonNumber The season to look up.
   * @return The matching row, or {@code null} if none exists or the lookup fails.
   */
  @Nullable
  private MovieEpisodeCache findEpisodeRow(int tmdbId,
                                           @NonNull String mediaType,
                                           int seasonNumber) {
    Box<MovieEpisodeCache> box = movieEpisodeBoxOrNull();
    if (box == null) return null;
    try (Query<MovieEpisodeCache> query = box.query(
        MovieEpisodeCache_.tmdbId.equal(tmdbId)
            .and(MovieEpisodeCache_.seasonNumber.equal(seasonNumber))
            .and(MovieEpisodeCache_.mediaType.equal(mediaType))).build()) {
      List<MovieEpisodeCache> found = query.find();
      return found.isEmpty() ? null : found.get(0);
    } catch (Exception error) {
      logger.error("Episode cache lookup failed for tmdb:" + tmdbId
          + " season:" + seasonNumber, error);
      return null;
    }
  }

  /**
   * Writes one season's payload to the local episode cache, creating a new row
   * or reusing the supplied one, then prunes expired rows via
   * {@link #cleanupExpiredEpisodes(Box)}.
   *
   * <p><strong>Reuse:</strong>
   * Passing a {@code reusable} row avoids a second lookup on the common path
   * where the caller already read the existing row before deciding to refresh
   * it. A {@code null} value creates a fresh row.
   *
   * <p><strong>Source timestamp:</strong>
   * When {@code sourceUpdatedAt} is positive, it is preserved as the row's
   * {@code updatedAt} rather than restamped with the current time. This matters
   * when mirroring a payload fetched from the shared cache: restamping would
   * make a nearly-expired row locally fresh again and quietly extend its
   * effective lifetime past {@link #EPISODE_TTL_MS}.
   *
   * <p>No-op when the episode box is unavailable or the payload is empty. Any
   * failure is logged at error level and swallowed, so a cache write problem
   * never interrupts the caller.
   *
   * @param reusable        An existing row to update, or {@code null} to create one.
   * @param tmdbId          The TMDB identifier of the series.
   * @param mediaType       The validated wire media type.
   * @param seasonNumber    The season being stored.
   * @param seasonJson      The serialized season payload.
   * @param sourceUpdatedAt Origin timestamp to keep, or 0 to stamp now.
   */
  private void writeEpisodeRow(@Nullable MovieEpisodeCache reusable,
                               int tmdbId,
                               @NonNull String mediaType,
                               int seasonNumber,
                               @NonNull String seasonJson,
                               long sourceUpdatedAt) {
    Box<MovieEpisodeCache> box = movieEpisodeBoxOrNull();
    if (box == null || seasonJson.isEmpty()) return;
    try {
      MovieEpisodeCache row = reusable != null ? reusable : new MovieEpisodeCache();
      row.tmdbId = tmdbId;
      row.mediaType = mediaType;
      row.seasonNumber = seasonNumber;
      row.seasonJson = seasonJson;
      row.updatedAt = sourceUpdatedAt > 0L ? sourceUpdatedAt : System.currentTimeMillis();
      box.put(row);
      cleanupExpiredEpisodes(box);
    } catch (Exception error) {
      logger.error("Episode cache write failed for tmdb:" + tmdbId
          + " season:" + seasonNumber, error);
    }
  }

  /**
   * Deletes episode cache rows whose {@code updatedAt} falls outside the
   * {@link #EPISODE_TTL_MS} window, so the episode table does not grow without
   * bound across seasons and series. Queries the expired rows, collects their
   * ObjectBox ids, and removes them in a single bulk delete, logging the count
   * that was pruned.
   *
   * <p>Runs automatically after every episode write. Any failure is logged at
   * error level and swallowed, since a failed prune is purely a housekeeping
   * issue and must never interrupt the caller.
   *
   * @param box The phone-storage drawer for episode rows.
   */
  private void cleanupExpiredEpisodes(@NonNull Box<MovieEpisodeCache> box) {
    try (Query<MovieEpisodeCache> expired = box.query(
        MovieEpisodeCache_.updatedAt.less(System.currentTimeMillis() - EPISODE_TTL_MS)).build()) {
      List<MovieEpisodeCache> rows = expired.find();
      if (!rows.isEmpty()) {
        long[] ids = new long[rows.size()];
        for (int i = 0; i < rows.size(); i++) ids[i] = rows.get(i).objectBoxId;
        box.remove(ids);
        logger.debug("Pruned " + ids.length + " expired episode cache rows");
      }
      evictOldestBeyond(box, MovieEpisodeCache_.updatedAt,
          EPISODE_ROW_CAP, row -> row.objectBoxId);
    } catch (Exception error) {
      logger.error("Episode cache prune failed", error);
    }
  }

  /**
   * Parses a stored season payload into episodes, treating an unreadable row as
   * no data. The payload is a cache artifact, so it is the one input here that
   * can be corrupt — a truncated write, or JSON left by an older schema. A
   * parse failure must not propagate as an exception out of a cache read, so it
   * is caught, logged at error level, and degraded to an empty list, letting
   * the caller fall through to the next tier.
   *
   * <p>Returns an empty list immediately when the payload is {@code null} or
   * empty, without touching the parser.
   *
   * @param seasonJson   The stored payload, which may be null or empty.
   * @param seasonNumber The season the payload belongs to, stamped onto each
   *                     parsed episode.
   * @return The parsed episodes in ascending order, or an empty list when the
   * payload is unusable.
   */
  @NonNull
  private List<MovieEpisode> parseEpisodesSafe(@Nullable String seasonJson, int seasonNumber) {
    if (seasonJson == null || seasonJson.isEmpty()) return Collections.emptyList();
    try {
      return parseEpisodes(new JSONObject(seasonJson), seasonNumber);
    } catch (Exception error) {
      logger.error("Stored episode payload could not be parsed for season:"
          + seasonNumber, error);
      return Collections.emptyList();
    }
  }

  /**
   * Parses a TMDB season response into a sorted list of {@link MovieEpisode}
   * objects. Reads each entry's number, name, overview, still image, air date,
   * runtime, and vote average, skipping entries that are null or carry a
   * negative episode number. String fields go through {@link #optText} so JSON
   * nulls render as empty strings rather than the literal text {@code "null"},
   * and still images are resolved via {@link #imageUrl(String, boolean)} at the
   * standard poster size.
   *
   * <p>The season number is taken from the caller rather than each episode's
   * own {@code season_number} field, so a live response and a cached slim
   * payload parse identically. The returned list is sorted ascending by episode
   * number, so callers can index into it directly.
   *
   * @param res           The season response, either live or from cache.
   * @param episodeSeason The season number to stamp onto each episode.
   * @return The parsed episodes in ascending order, or an empty list when the
   * payload has no episodes.
   */
  @NonNull
  private static List<MovieEpisode> parseEpisodes(@NonNull JSONObject res, int episodeSeason) {
    JSONArray raw = res.optJSONArray("episodes");
    if (raw == null || raw.length() == 0) return Collections.emptyList();
    List<MovieEpisode> episodes = new ArrayList<>(raw.length());

    for (int i = 0; i < raw.length(); i++) {
      JSONObject item = raw.optJSONObject(i);
      if (item == null) continue;
      int episodeNumber = item.optInt("episode_number", 0);
      if (episodeNumber < 0) continue;
      episodes.add(new MovieEpisode(
          episodeSeason,
          episodeNumber,
          optText(item, "name"),
          optText(item, "overview"),
          imageUrl(optText(item, "still_path"), false),
          optText(item, "air_date"),
          item.optInt("runtime", 0),
          item.optDouble("vote_average", 0.0)));
    }
    episodes.sort(Comparator.comparingInt(episode -> episode.episodeNumber));
    return episodes;
  }

  /**
   * Opens the phone-storage drawer for saved episode rows. Returns {@code null}
   * instead of throwing when the database is not yet initialized or otherwise
   * unavailable, so every caller can treat {@code null} as "skip the cache" and
   * fall through to the next tier without a null check on the helper itself.
   *
   * @return The {@link Box} for episode cache entities, or {@code null} when
   * unavailable.
   * @see ObjectBoxHelper#getMovieEpisodeCacheBox()
   */
  @Nullable
  private Box<MovieEpisodeCache> movieEpisodeBoxOrNull() {
    try {
      return ObjectBoxHelper.getMovieEpisodeCacheBox();
    } catch (Exception error) {
      logger.error("Episode cache box unavailable", error);
      return null;
    }
  }

  /**
   * Reads a string field, treating a JSON null as absent.
   *
   * <p>{@code JSONObject.optString(name, "")} does NOT do this. For a JSON null
   * it routes through {@code String.valueOf} and returns the four-character
   * string {@code "null"}, so an unaired episode's air date arrived as the
   * literal text "null" and a null Kitsu id was cached as the string "null".
   * Use this wherever a missing value is genuinely possible.
   *
   * @param object The object to read from, may be null.
   * @param key    The field name.
   * @return The field value, or an empty string when absent or JSON null.
   */
  @NonNull
  private static String optText(@Nullable JSONObject object, @NonNull String key) {
    if (object == null || object.isNull(key)) return "";
    String value = object.optString(key, "");
    return "null".equals(value) ? "" : value;
  }

  /**
   * Builds a full TMDB image URL from a relative path. The base is chosen by
   * {@code original}: {@link #TMDB_IMG_ORIGINAL} for full-resolution assets
   * such as backdrops, {@link #TMDB_IMG} for the standard {@code w500} size
   * used by posters, stills, cast portraits, and logos.
   *
   * <p>Returns an empty string when the path is {@code null}, empty, or the
   * literal text {@code "null"} — TMDB sometimes serializes a missing path as
   * that string, and treating it as a real path would produce a broken URL.
   *
   * @param path     The relative TMDB path, such as {@code "/abc123.jpg"}.
   * @param original {@code true} to use the original-size base; {@code false}
   *                 to use the standard {@code w500} base.
   * @return The full URL, or an empty string when no path is available.
   */
  @NonNull
  private static String imageUrl(@Nullable String path, boolean original) {
    if (path == null || path.isEmpty() || "null".equals(path)) return "";
    return (original ? TMDB_IMG_ORIGINAL : TMDB_IMG) + path;
  }

  /**
   * Masks API secrets in URLs before they reach logs or crash reports, so keys
   * never land in logcat. Replaces the value of any {@code api_key} or
   * {@code client_id} query parameter with {@code ***}, leaving the rest of the
   * URL intact for debugging. If the regex fails for any reason, a generic
   * {@code "url(redacted)"} placeholder is returned instead, so a broken URL
   * cannot accidentally leak the original text.
   *
   * @param url The URL to scrub.
   * @return The URL with secret values masked, or a safe placeholder on failure.
   */
  @NonNull
  private static String redactSecrets(@NonNull String url) {
    try {
      return url.replaceAll("([?&](?:api_key|client_id)=)[^&]*", "$1***");
    } catch (Exception ignored) {
      return "url(redacted)";
    }
  }

  /**
   * Downloads a web address and reads the answer as a JSON object. Retries up
   * to three times: a {@code 429} waits out the server's Retry-After hint once
   * via {@link #backoffForRateLimit(Response)}, and {@code 5xx} responses or
   * dropped connections back off via {@link #backoffForTransient(int)} before
   * retrying. Anything else — a bad key (401), a 4xx, or a malformed body —
   * gives up immediately and returns {@code null}. URLs are scrubbed through
   * {@link #redactSecrets(String)} before logging.
   *
   * <p>Always runs on background threads; the connection closes itself either
   * way via try-with-resources.
   *
   * @param url The address to download. Must not be null.
   * @return The parsed JSON object, or {@code null} when the request failed.
   * @throws Exception Rethrown only when every attempt died on connection
   *                   errors (callers treat this as "try the stale cache").
   */
  @Nullable
  private JSONObject performGetRequest(@NonNull String url) throws Exception {
    Request request = new Request.Builder().url(url).get().build();
    Exception lastError = null;

    for (int attempt = 0; attempt < 3; attempt++) {
      try (Response response = httpClient.newCall(request).execute()) {
        int code = response.code();
        if (code == 401) {
          logger.error("TMDB unauthorized (401) — " +
              "API key invalid or revoked: " + redactSecrets(url));
          return null;
        }
        if (code == 429 && attempt == 0 &&
            backoffForRateLimit(response)) {
          continue;
        }

        if (code >= 500 && attempt < 2 &&
            backoffForTransient(attempt)) {
          continue;
        }

        if (!response.isSuccessful()) {
          logger.debug("GET failed code=" + code + " " + redactSecrets(url));
          return null;
        }

        ResponseBody body = response.body();
        if (body == null) return null;
        return new JSONObject(body.string());

      } catch (IOException ioError) {
        lastError = ioError;
        if (attempt < 2 && backoffForTransient(attempt)) {
          continue;
        }
        throw ioError;
      }
    }
    if (lastError != null) throw lastError;
    return null;
  }

  /**
   * Handles a "slow down" ({@code 429}) response by sleeping for the server's
   * suggested wait before allowing a single retry. The wait is taken from the
   * {@code Retry-After} header when present — parsed as seconds, capped at ten
   * seconds — and defaults to two seconds when the header is missing,
   * unparseable, or the response code is not 429.
   *
   * <p>Returns {@code true} to signal that the caller should retry once, or
   * {@code false} if the response was not a 429 or the thread was interrupted
   * mid-sleep. On interruption the interrupt flag is restored so the
   * interruption is not swallowed, and the caller should stop retrying.
   * Background threads only.
   *
   * @param response The response that may carry a 429 and a Retry-After hint.
   * @return {@code true} to retry once after the nap; {@code false} otherwise.
   */
  private boolean backoffForRateLimit(@NonNull Response response) {
    if (response.code() != 429) return false;
    long waitMs = 2000L;
    try {
      String retryAfter = response.header("Retry-After");
      if (retryAfter != null) {
        long parseLong = Long.parseLong(retryAfter.trim());
        waitMs = Math.min(parseLong * 1000L, 10_000L);
      }
    } catch (Exception ignored) {
    }
    logger.warning("TMDB rate limited (429), backing off before one retry.");
    try {
      Thread.sleep(Math.max(waitMs, 0));
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      return false;
    }
    return true;
  }

  /**
   * Downloads a web address and reads the answer as a JSON array, sending a
   * {@code Content-Type: application/json} header with the request. Used by the
   * Simkl search endpoint, whose responses are top-level arrays.
   *
   * <p>Retry rules mirror {@link #performGetRequest(String)}: up to three
   * attempts, a 429 waits out the server's Retry-After hint once, and 5xx or
   * connection drops back off before retrying. Anything else — a bad key (401),
   * a 4xx, or a malformed body — gives up immediately and returns {@code null}.
   * URLs are scrubbed through {@link #redactSecrets(String)} before logging.
   *
   * <p>Always runs on background threads; the connection closes itself either
   * way.
   *
   * @param url The address to download. Must not be null.
   * @return The parsed JSON array, or {@code null} when the request failed.
   * @throws Exception Rethrown only when every attempt died on connection
   *                   errors (callers treat this as "try the stale cache").
   */
  @Nullable
  private JSONArray getArray(@NonNull String url) throws Exception {
    Request request = new Request.Builder()
        .url(url)
        .addHeader("Content-Type", "application/json")
        .get()
        .build();
    for (int attempt = 0; attempt < 3; attempt++) {
      try (Response response = httpClient.newCall(request).execute()) {
        int code = response.code();
        if (code == 401) {
          logger.error("TMDB unauthorized (401) — " +
              "API key invalid or revoked: " + redactSecrets(url));
          return null;
        }
        if (code == 429 && attempt == 0 && backoffForRateLimit(response)) {
          continue;
        }
        if (code >= 500 && attempt < 2 && backoffForTransient(attempt)) {
          continue;
        }
        if (!response.isSuccessful()) {
          logger.debug("GET failed code=" + code + " " + redactSecrets(url));
          return null;
        }
        ResponseBody body = response.body();
        if (body == null) return null;
        return new JSONArray(body.string());
      } catch (IOException ioError) {
        if (attempt < 2 && backoffForTransient(attempt)) {
          continue;
        }
        throw ioError;
      }
    }
    return null;
  }

  /**
   * Sleeps before retrying a transient failure — a 5xx response or a dropped
   * connection. The base wait is roughly one second after the first attempt and
   * two seconds after the second, with a small random jitter of up to half a
   * second added so parallel retries do not march in lockstep. The total is
   * capped at eight seconds, and if generating the jitter fails for any reason
   * the sleep falls back to the plain base value.
   *
   * <p>Returns {@code true} to signal that the caller should retry, or
   * {@code false} if the thread was interrupted mid-sleep — in which case the
   * interrupt flag is restored so the interruption is not swallowed, and the
   * caller should stop retrying. Background threads only.
   *
   * @param attempt The zero-based attempt number that just failed; 0 uses a
   *                one-second base, any higher value uses two seconds.
   * @return {@code true} to retry, {@code false} if the sleep was interrupted.
   */
  private boolean backoffForTransient(int attempt) {
    long baseMs = attempt == 0 ? 1000L : 2000L;
    long waitMs;
    try {
      waitMs = Math.min(
          baseMs + ThreadLocalRandom.current().nextInt(500),
          8000L);
    } catch (Exception ignored) {
      waitMs = baseMs;
    }
    try {
      Thread.sleep(waitMs);
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      return false;
    }
    return true;
  }
}
