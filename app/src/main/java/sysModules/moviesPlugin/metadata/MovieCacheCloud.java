package sysModules.moviesPlugin.metadata;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONObject;

import coreUtils.library.networks.HttpClientProvider;
import coreUtils.library.process.LoggerUtils;
import dataRepo.dbManager.PocketBaseClient;

/**
 * Cloud-backed cache store for movie feed, detail, and episode data, layered
 * over {@link PocketBaseClient}. Each instance is bound to a single remote
 * collection and exposes typed read and write helpers that serialize to and
 * from JSON records.
 *
 * <p><strong>Core responsibilities:</strong>
 * <ul>
 * <li>Reads and upserts feed records keyed by an opaque cache key.</li>
 * <li>Reads and upserts detail records keyed by TMDB ID and media type.</li>
 * <li>Reads and upserts per-season episode payloads.</li>
 * <li>Writes resolved anime identifiers onto detail rows.</li>
 * <li>Sanitizes filter values before building remote queries.</li>
 * <li>Reports its target collection to the shared client base.</li>
 * </ul>
 *
 * <p><strong>Availability:</strong>
 * Every operation is gated on the {@code enabled} flag, so callers can invoke
 * reads and writes unconditionally when cloud sync is disabled. Read failures
 * return {@code null} and write failures are logged, keeping the local
 * pipeline resilient to backend outages.
 *
 * <p><strong>Instantiation:</strong>
 * Use the static factories {@link #feeds()}, {@link #details()}, and
 * {@link #episodes()} to obtain a store scoped to the appropriate collection.
 *
 * @see PocketBaseClient
 * @see #feeds()
 * @see #details()
 * @see #episodes()
 */
public class MovieCacheCloud extends PocketBaseClient {

  public static final String COLLECTION_FEED = "cacheMoviesFeed";
  public static final String COLLECTION_DETAILS = "cacheMoviesDetails";
  public static final String COLLECTION_EPISODES = "cacheMoviesEpisodes";
  public static volatile boolean enabled = true;

  private final LoggerUtils logger = LoggerUtils.from(getClass());
  private final String pocketbaseCollectionName;

  /**
   * Creates a cloud cache store bound to the given remote collection and
   * installs a custom OkHttp client for its requests. The client is sourced
   * from {@link HttpClientProvider#getOkHttpClient(int, int)} with a 5-second
   * connect and 5-second read timeout, keeping cloud cache calls short-lived
   * so a slow or unreachable backend cannot stall the metadata pipeline.
   *
   * @param pocketbaseCollectionName The remote collection name this store targets.
   */
  private MovieCacheCloud(@NonNull String pocketbaseCollectionName) {
    this.pocketbaseCollectionName = pocketbaseCollectionName;
    setCustomOKHttpClient(HttpClientProvider.getOkHttpClient(5, 5));
  }

  /**
   * Creates a cloud cache store bound to the feeds' collection. Each call
   * returns a new {@link MovieCacheCloud} instance scoped to
   * {@link #COLLECTION_FEED}, keeping feed reads and writes isolated from the
   * detail collection.
   *
   * @return A new store targeting the feed's collection.
   */
  @NonNull
  public static MovieCacheCloud feeds() {
    return new MovieCacheCloud(COLLECTION_FEED);
  }

  /**
   * Creates a cloud cache store bound to the details' collection. Each call
   * returns a new {@link MovieCacheCloud} instance scoped to
   * {@link #COLLECTION_DETAILS}, keeping detail reads and writes isolated from
   * the feed collection.
   *
   * @return A new store targeting the details' collection.
   */
  @NonNull
  public static MovieCacheCloud details() {
    return new MovieCacheCloud(COLLECTION_DETAILS);
  }

  /**
   * Creates a cloud cache store bound to the episodes' collection. Scoped like
   * the other two so season reads and writes stay isolated.
   *
   * @return A new store targeting the episodes' collection.
   */
  @NonNull
  public static MovieCacheCloud episodes() {
    return new MovieCacheCloud(COLLECTION_EPISODES);
  }

  /**
   * Reads one season's shared episode payload. The filter is built from an int
   * and a validated wire media type rather than free text, so nothing reaches
   * PocketBase unvalidated — the base client strips quotes and backslashes from
   * string filter values, which is the wrong tool for numbers.
   *
   * <p>Returns {@code null} when cloud sync is disabled, the TMDB ID is
   * non-positive, the season number is negative, the media type is empty, no
   * matching record exists, or the query fails. Failures are logged at debug
   * level, so callers can treat a missing record and a failed read uniformly.
   *
   * @param tmdbId       The TMDB identifier of the series.
   * @param mediaType    The validated wire media type.
   * @param seasonNumber The season to read.
   * @return The matching record, or {@code null} if unavailable.
   */
  @Nullable
  public JSONObject queryEpisode(int tmdbId,
                                 @NonNull String mediaType,
                                 int seasonNumber) {
    if (!enabled || tmdbId <= 0 || seasonNumber < 0) return null;
    if (mediaType == null || mediaType.isEmpty()) return null;
    try {
      return query("tmdbId=" + tmdbId
          + " && seasonNumber=" + seasonNumber
          + " && mediaType=\"" + mediaType + "\"", null);
    } catch (Exception error) {
      logger.debug("Cloud episode read failed.");
      return null;
    }
  }

  /**
   * Writes one season's shared episode payload, or updates the existing row.
   * Resolves the target record via {@link #episodeRecordId(int, String, int)};
   * on a hit, patches the existing row with the season JSON and timestamp;
   * otherwise, posts a new record.
   *
   * <p><strong>Guards:</strong>
   * Mirrors {@link #queryEpisode(int, String, int)} exactly. A write that the
   * read path would refuse would leave an unreachable row on the server, and
   * since {@link PocketBaseClient} has no DELETE verb nothing could ever
   * reclaim it. No-op when cloud sync is disabled, the TMDB ID is
   * non-positive, the season number is negative, or the media type or season
   * JSON is empty.
   *
   * <p><strong>Race note:</strong>
   * This is a read-modify-write with a gap, like the feed and detail upserts,
   * so a simultaneous creation from another device can still lose a
   * unique-constraint race unless the collection has a unique index on
   * {@code (tmdbId, mediaType, seasonNumber)}. Failures are caught and logged
   * at warning level, so a failed write never interrupts the caller.
   *
   * @param tmdbId       The TMDB identifier of the series.
   * @param mediaType    The validated wire media type.
   * @param seasonNumber The season being written.
   * @param seasonJson   The slimmed season payload.
   * @param updatedAt    Timestamp to record, in epoch millis.
   */
  public void upsertEpisode(int tmdbId,
                            @NonNull String mediaType,
                            int seasonNumber,
                            @NonNull String seasonJson,
                            long updatedAt) {
    if (!enabled || tmdbId <= 0 || seasonNumber < 0 || mediaType.isEmpty()
        || seasonJson.isEmpty()) {
      return;
    }
    try {
      String recordId = episodeRecordId(tmdbId, mediaType, seasonNumber);
      JSONObject data = new JSONObject()
          .put("tmdbId", tmdbId)
          .put("mediaType", mediaType)
          .put("seasonNumber", seasonNumber)
          .put("seasonJson", seasonJson)
          .put("updatedAt", updatedAt);
      if (recordId != null) {
        patch(recordId, data);
      } else if (post(data) == null) {
        String retryId = episodeRecordId(tmdbId, mediaType, seasonNumber);
        if (retryId != null) {
          patch(retryId, data);
        } else {
          logger.warning("Cloud episode write rejected for tmdb:" + tmdbId
              + " season:" + seasonNumber + " and no record to patch");
        }
      }
    } catch (Exception error) {
      logger.warning("Cloud episode write failed.");
    }
  }

  /**
   * Looks up the record id for one season so a write can patch instead of
   * posting a duplicate row. Queries by TMDB ID, season number, and media type
   * with an id-only projection, and returns the resolved id only when it is
   * non-empty. Returns {@code null} if the media type is empty, no matching
   * record exists, or the query fails; failures are logged at debug level so
   * callers can treat a missing record and a failed lookup uniformly.
   *
   * <p><strong>Race note:</strong>
   * Used by {@link #upsertEpisode(int, String, int, String, long)} as part of
   * a read-modify-write with a gap, exactly like the feed and detail upserts,
   * so a simultaneous creation from another device can still lose a
   * unique-constraint race unless the collection has a unique index on
   * {@code (tmdbId, mediaType, seasonNumber)}.
   *
   * @param tmdbId       The TMDB identifier of the series.
   * @param mediaType    The validated wire media type.
   * @param seasonNumber The season being looked up.
   * @return The remote record id, or {@code null} if unavailable.
   */
  @Nullable
  private String episodeRecordId(int tmdbId,
                                 @NonNull String mediaType,
                                 int seasonNumber) {
    if (mediaType.isEmpty()) return null;
    try {
      JSONObject record = query("tmdbId=" + tmdbId
          + " && seasonNumber=" + seasonNumber
          + " && mediaType=\"" + mediaType + "\"", "id");
      if (record == null) return null;
      String id = record.optString("id", "");
      return id.isEmpty() ? null : id;
    } catch (Exception error) {
      logger.debug("Cloud episode id lookup failed.");
      return null;
    }
  }

  /**
   * Returns the remote collection name this store reads from and writes to.
   * Supplied to the base implementation so the shared query, patch, and post
   * helpers target the correct PocketBase collection. The value is fixed at
   * construction time by the static factory that created this instance, so a
   * single store never spans more than one collection.
   *
   * @return The collection name backing this store.
   */
  @NonNull
  @Override
  protected String getCollectionName() {
    return pocketbaseCollectionName;
  }

  /**
   * Reads a JSON payload field as text regardless of how the server stores it:
   * a plain string, for rows written before the columns became JSON type, or a
   * structured object or array for current rows. Callers reparse the result,
   * so re-serialization formatting is irrelevant.
   *
   * <p>Returns an empty string when the record is {@code null}, the field is
   * missing, the value is {@link JSONObject#NULL}, or reading fails. Never
   * returns {@code null}, so callers can compare and reparse without null
   * checks.
   *
   * @param record The record to read from, or {@code null}.
   * @param field  The field name whose value should be returned as text.
   * @return The field's value as text, or an empty string if unavailable.
   */
  @NonNull
  public static String jsonTextOf(@Nullable JSONObject record,
                                  @NonNull String field) {
    if (record == null) return "";
    try {
      Object value = record.opt(field);
      if (value == null
          || JSONObject.NULL.equals(value)) return "";
      if (value instanceof String) return (String) value;
      return value.toString();
    } catch (Exception ignored) {
      return "";
    }
  }

  /**
   * Looks up a stored feed record by its key. The key is first passed through
   * {@link #sanitizeFilterValue(String)} to neutralize characters that would
   * break the PocketBase filter expression; if sanitization yields a
   * {@code null} or empty result, the lookup is skipped and {@code null} is
   * returned. Failures are caught and logged at debug level, so callers can
   * treat a missing record and a failed read uniformly.
   *
   * <p>No-op returning {@code null} when cloud sync is disabled, so callers
   * can invoke this unconditionally and simply fall back to the local pipeline.
   *
   * @param key The cache key identifying the feed.
   * @return The matching feed record, or {@code null} if none exists, the key
   * is unsafe, or the read fails.
   */
  @Nullable
  public JSONObject queryFeed(@NonNull String key) {
    if (!enabled) return null;
    String safe = sanitizeFilterValue(key);
    if (safe == null || safe.isEmpty()) return null;
    try {
      return query("key=\"" + safe + "\"", null);
    } catch (Exception error) {
      logger.debug("Cloud feed read failed.");
      return null;
    }
  }

  /**
   * Resolves the remote record id for a stored feed entry, querying by its
   * cache key. The key is passed through
   * {@link #sanitizeFilterValue(String)} before being embedded in the filter
   * expression, so untrusted values cannot break the query, and only the
   * record's {@code id} field is fetched to keep the response minimal.
   *
   * <p>Used by {@link #upsertFeed(String, String, long)} to decide between
   * patching an existing row and posting a new one. Returns {@code null} if
   * sanitization fails, no matching record exists, the record's ID field is
   * empty, or the query throws; failures are logged at debug level so callers
   * can treat a missing record and a failed lookup uniformly.
   *
   * @param key The cache key identifying the feed.
   * @return The remote record ID, or {@code null} if unavailable.
   */
  @Nullable
  private String feedRecordId(@NonNull String key) {
    String safe = sanitizeFilterValue(key);
    if (safe == null || safe.isEmpty()) return null;
    try {
      JSONObject record = query("key=\"" + safe + "\"", "id");
      if (record == null) return null;
      String id = record.optString("id", "");
      return id.isEmpty() ? null : id;
    } catch (Exception error) {
      logger.debug("Cloud feed id lookup failed.");
      return null;
    }
  }

  /**
   * Resolves the remote record id for a stored detail entry, querying by TMDB
   * ID and media type. The media type is passed through
   * {@link #sanitizeFilterValue(String)} before being embedded in the filter
   * expression, so untrusted values cannot break the query, and only the
   * record's {@code id} field is fetched to keep the response minimal.
   *
   * <p>Used by {@link #upsertDetail(int, String, String, long)} and
   * {@link #upsertAnimeIds(int, String, int, int, int, String, long)} to
   * decide between patching an existing row and creating a new one. Returns
   * {@code null} if sanitization fails, no matching record exists, the
   * record's ID field is empty, or the query throws; failures are logged at
   * debug level so callers can treat a missing record and a failed lookup
   * uniformly.
   *
   * @param tmdbId    The TMDB identifier of the title.
   * @param mediaType The media type, such as movie or TV.
   * @return The remote record ID, or {@code null} if unavailable.
   */
  @Nullable
  private String detailRecordId(int tmdbId, @NonNull String mediaType) {
    String safeType = sanitizeFilterValue(mediaType);
    if (safeType == null || safeType.isEmpty()) return null;
    try {
      JSONObject record = query(
          "tmdbId=" + tmdbId + " && mediaType=\"" + safeType + "\"", "id");
      if (record == null) return null;
      String id = record.optString("id", "");
      return id.isEmpty() ? null : id;
    } catch (Exception error) {
      logger.debug("Cloud detail id lookup failed.");
      return null;
    }
  }

  /**
   * Persists the serialized feed payload for the given key, or updates the
   * existing row. Existence is checked via an id-only lookup through
   * {@link #feedRecordId(String)}; on a hit, the record is patched with
   * {@code itemsJson} and {@code updatedAt} along with the key, otherwise a
   * new record is posted with the same fields.
   *
   * <p>No-op when cloud sync is disabled or the payload is empty. A
   * simultaneous creation from another device may lose the unique-constraint
   * race with a 400, which is caught below and logged at warning level — the
   * winner's row already holds equivalent content, so the failure is benign.
   *
   * @param key       The cache key identifying the feed.
   * @param itemsJson The serialized feed items to store.
   * @param updatedAt Epoch timestamp of when the feed was last updated.
   */
  public void upsertFeed(@NonNull String key,
                         @NonNull String itemsJson,
                         long updatedAt) {
    if (!enabled || itemsJson.isEmpty()) return;
    try {
      String recordId = feedRecordId(key);
      JSONObject data = new JSONObject()
          .put("itemsJson", itemsJson)
          .put("updatedAt", updatedAt);
      if (recordId != null) {
        data.put("key", key);
        patch(recordId, data);
      } else {
        data.put("key", key);
        if (post(data) == null) {
          String retryId = feedRecordId(key);
          if (retryId != null) {
            patch(retryId, data);
          } else {
            logger.warning("Cloud feed write rejected for key:" + key
                + " and no record to patch");
          }
        }
      }
    } catch (Exception error) {
      logger.warning("Cloud feed write failed.");
    }
  }

  /**
   * Looks up a stored detail record by TMDB ID and media type. Builds a
   * PocketBase filter expression matching both fields and delegates to
   * {@link #query(String, Object)}. Returns {@code null} when cloud sync is
   * disabled, the TMDB ID is non-positive, no matching record exists, or the
   * query fails; failures are logged at debug level and swallowed so callers
   * can treat a missing record and a failed read uniformly.
   *
   * @param tmdbId    The TMDB identifier of the title.
   * @param mediaType The media type, such as movie or TV.
   * @return The matching detail record, or {@code null} if none exists or the
   * read fails.
   */
  @Nullable
  public JSONObject queryDetail(int tmdbId, @NonNull String mediaType) {
    if (!enabled || tmdbId <= 0) return null;
    String safeType = sanitizeFilterValue(mediaType);
    if (safeType == null || safeType.isEmpty()) return null;
    try {
      return query("tmdbId=" + tmdbId + " && mediaType=\"" + safeType + "\"", null);
    } catch (Exception error) {
      logger.debug("Cloud detail read failed.");
      return null;
    }
  }

  /**
   * Persists the serialized detail payload for the given TMDB title to the
   * remote store. Looks up an existing record by TMDB ID and media type; if one
   * is found, patches it with the new {@code detailJson} and {@code updatedAt}.
   * Otherwise, creates a new record seeded with the identity fields and default
   * anime fields, so the row is well-formed before anime resolution runs.
   *
   * <p>No-op when cloud sync is disabled, the TMDB ID is non-positive, or the
   * detail JSON is empty. Failures are caught and logged at debug level, so a
   * failed write never interrupts the caller.
   *
   * @param tmdbId     The TMDB identifier of the title.
   * @param mediaType  The media type, such as movie or TV.
   * @param detailJson The serialized detail payload to store.
   * @param updatedAt  Epoch timestamp of when the detail was last updated.
   */
  public void upsertDetail(int tmdbId,
                           @NonNull String mediaType,
                           @NonNull String detailJson,
                           long updatedAt) {
    if (!enabled || tmdbId <= 0 || detailJson.isEmpty()) return;
    try {
      String recordId = detailRecordId(tmdbId, mediaType);
      JSONObject data = new JSONObject()
          .put("detailJson", detailJson)
          .put("updatedAt", updatedAt);
      if (recordId != null) {
        patch(recordId, data);
      } else {
        data.put("tmdbId", tmdbId)
            .put("mediaType", mediaType)
            .put("simklId", -1)
            .put("malId", -1)
            .put("anilistId", -1)
            .put("kitsuId", "")
            .put("animeResolved", false)
            .put("animeResolvedAt", 0);
        if (post(data) == null) {
          String retryId = detailRecordId(tmdbId, mediaType);
          if (retryId != null) {
            JSONObject patchData = new JSONObject()
                .put("detailJson", detailJson)
                .put("updatedAt", updatedAt);
            patch(retryId, patchData);
          } else {
            logger.warning("Cloud detail write rejected for tmdb:" + tmdbId
                + " and no record to patch");
          }
        }
      }
    } catch (Exception error) {
      logger.warning("Cloud detail write failed.");
    }
  }

  /**
   * Writes resolved anime identifiers for the given TMDB title to the remote
   * store. Looks up the existing record by TMDB ID and media type, and only
   * proceeds if a record with a non-empty server ID exists. The update patches
   * the record with the SIMKL, MAL, AniList, and Kitsu IDs, marks it as anime
   * resolved, and stamps the resolution time. Missing or {@code null} Kitsu IDs
   * are stored as empty strings.
   *
   * <p>No-op when cloud sync is disabled or the TMDB ID is non-positive.
   * Failures are caught and logged at debug level, so a failed write never
   * interrupts the caller.
   *
   * @param tmdbId          The TMDB identifier of the title.
   * @param mediaType       The media type, such as movie or TV.
   * @param simklId         The SIMKL identifier, or {@code -1} if unknown.
   * @param malId           The MyAnimeList identifier, or {@code -1} if unknown.
   * @param anilistId       The AniList identifier, or {@code -1} if unknown.
   * @param kitsuId         The Kitsu identifier, or {@code null} if unknown.
   * @param animeResolvedAt Epoch timestamp when the anime IDs were resolved.
   */
  public void upsertAnimeIds(int tmdbId,
                             @NonNull String mediaType,
                             int simklId,
                             int malId,
                             int anilistId,
                             @NonNull String kitsuId,
                             long animeResolvedAt) {
    if (!enabled || tmdbId <= 0) return;
    try {
      String recordId = detailRecordId(tmdbId, mediaType);
      if (recordId == null) return;
      JSONObject data = new JSONObject()
          .put("simklId", simklId)
          .put("malId", malId)
          .put("anilistId", anilistId)
          .put("kitsuId", kitsuId == null ? "" : kitsuId)
          .put("animeResolved", true)
          .put("animeResolvedAt", animeResolvedAt);
      patch(recordId, data);
    } catch (Exception error) {
      logger.warning("Cloud anime write failed.");
    }
  }
}
