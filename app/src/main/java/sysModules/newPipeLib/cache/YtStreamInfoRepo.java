package sysModules.newPipeLib.cache;

import java.util.List;

import coreUtils.library.process.LoggerUtils;
import coreUtils.library.process.ThreadTask;
import io.objectbox.Box;
import io.objectbox.query.LazyList;
import io.objectbox.query.Query;

/**
 * Repository class for managing cached YouTube stream information in the
 * ObjectBox database. This class provides static methods for CRUD operations,
 * cache management, and background refresh of expired stream info entries.
 *
 * <p><strong>Core responsibilities:</strong>
 * <ul>
 * <li>Initializes the repository with an ObjectBox box instance.</li>
 * <li>Provides CRUD operations: save, saveAll, delete, deleteById, clearAll.</li>
 * <li>Retrieves stream info by URL, stream ID, category, and recently watched.</li>
 * <li>Manages cache expiration with background refresh for expired entries.</li>
 * <li>Prunes old cache entries older than two weeks.</li>
 * <li>Records watch events with timestamps and counters.</li>
 * </ul>
 *
 * <p>The repository follows a singleton/utility pattern with static methods
 * only. It must be initialized once during application startup via
 * {@link #initialize(Box)} before any other operations are performed.
 *
 * <p>Cache entries have a 14-day expiry time. When an expired entry is
 * accessed via {@link #findStreamInfo(String)}, a background refresh is
 * automatically triggered to update the data without blocking the caller.
 *
 * @see YtStreamInfo
 * @see #initialize(Box)
 * @see #findStreamInfo(String)
 * @see #save(YtStreamInfo)
 */
public final class YtStreamInfoRepo {
  private static final LoggerUtils logger = LoggerUtils.from(YtStreamInfoRepo.class);
  private static Box<YtStreamInfo> ytStreamInfoBox;

  /**
   * Private constructor to enforce a non-instability pattern for the
   * {@code YtStreamInfoRepo} repository class. This constructor prevents
   * external instantiation, ensuring that the repository is used exclusively
   * through its static methods. All functionality is provided via static
   * fields and methods, making the class a utility-style singleton without
   * instance state.
   *
   * <p>Attempting to instantiate this class via reflection will result
   * in an {@link IllegalAccessException} at runtime.
   *
   * @see #initialize(Box)
   * @see #save(YtStreamInfo)
   * @see #findStreamInfo(String)
   */
  private YtStreamInfoRepo() {}

  /**
   * Initializes the YtStreamInfo repository with the ObjectBox box instance.
   * This method must be called once during application startup before any
   * database operations are performed. It also prunes old cache entries
   * to free up space on initialization.
   *
   * @param ytStreamInfoBox The ObjectBox box for {@link YtStreamInfo} entities.
   * @see #pruneOldCache()
   */
  public static void initialize(Box<YtStreamInfo> ytStreamInfoBox) {
    YtStreamInfoRepo.ytStreamInfoBox = ytStreamInfoBox;
    YtStreamInfoRepo.pruneOldCache();
  }

  /**
   * Looks up a stream info entry by its URL. This method extracts the video ID
   * from the URL and queries the database for a matching entry. If found and
   * the cache is expired, a background refresh is triggered via
   * {@link #refreshInBackground(YtStreamInfo)}.
   *
   * <p>This is the primary method for retrieving cached stream info. It handles
   * the cache invalidation and refresh process transparently, returning the
   * cached data while updating it in the background if needed.
   *
   * @param url The YouTube URL to look up. If null, the method returns null.
   * @return The cached {@link YtStreamInfo} entry if found, or {@code null}
   *         if not found or the URL is invalid.
   * @see #refreshInBackground(YtStreamInfo)
   */
  public static YtStreamInfo findStreamInfo(String url) {
    if (ytStreamInfoBox == null || url == null) return null;

    String streamId = YtStreamInfo.extractVideoId(url);
    if (streamId == null) return null;

    try (Query<YtStreamInfo> query = ytStreamInfoBox
        .query(YtStreamInfo_.streamId.equal(streamId)).build()) {
      YtStreamInfo cached = query.findFirst();
      if (cached != null) {
        if (cached.isExpired()) {
          logger.debug("Cache expired. Refreshing background...");
          refreshInBackground(cached);
        }
        return cached;
      }
    }
    return null;
  }

  /**
   * Refreshes an expired stream info entry in the background. This method
   * creates a new {@link ThreadTask} that calls {@link YtStreamInfo#updateStreamDetails()}
   * on the expired entry, then saves the updated entry back to the database.
   *
   * <p>The refresh is performed asynchronously on a background thread to avoid
   * blocking the UI. If the update is successful, the entry is saved via
   * {@link #save(YtStreamInfo)}. If an error occurs, it is logged.
   *
   * @param expiredInfo The expired {@link YtStreamInfo} entry to refresh.
   * @see ThreadTask
   * @see YtStreamInfo#updateStreamDetails()
   */
  private static void refreshInBackground(YtStreamInfo expiredInfo) {
    new ThreadTask.Builder<YtStreamInfo, Void>()
        .withBackgroundTask(callback -> {
          expiredInfo.updateStreamDetails();
          return expiredInfo;
        })
        .withResultTask(updatedInfo -> {
          if (updatedInfo != null) {
            save(updatedInfo);
            String message = "Background refresh complete for: " +
                updatedInfo.name;
            logger.debug(message);
          }
        })
        .withErrorTask(error -> {
          String message1 = "Failed to refresh cache in background";
          logger.error(message1, error);
        })
        .build()
        .start();
  }

  /**
   * Removes all stream info entries that have expired and are older than
   * two weeks from the current time. This method prunes old cache entries
   * to free up database space and prevent the repository from growing
   * indefinitely.
   *
   * <p>The query checks for entries where {@code cacheExpiryTime} is less
   * than {@code currentTime - 14 days} and removes them. This is typically
   * called periodically or during app startup for cache maintenance.
   *
   */
  public static void pruneOldCache() {
    long twoWeekAgo = System.currentTimeMillis() - (14 * 24 * 60 * 60 * 1000L);
    try (Query<YtStreamInfo> query = ytStreamInfoBox
        .query(YtStreamInfo_.cacheExpiryTime.less(twoWeekAgo))
        .build()) {
      query.remove();
    }
  }

  /**
   * Saves a {@link YtStreamInfo} entry to the database. If an entry with the
   * same stream ID already exists, the existing entry's ObjectBox ID is
   * copied to the new entry before saving, ensuring the record is updated
   * rather than duplicated.
   *
   * <p>This method performs an upsert (update or insert) operation:
   * <ul>
   * <li>If the stream ID is null, the entry is inserted as a new record.</li>
   * <li>If the stream ID matches an existing entry, the existing ID is reused.</li>
   * <li>If no existing entry is found, a new record is inserted.</li>
   * </ul>
   *
   * @param info The {@link YtStreamInfo} entry to save. If null or the
   *             repository is not initialized, the method returns silently.
   * @see #getByStreamId(String)
   */
  public static void save(YtStreamInfo info) {
    if (info == null || ytStreamInfoBox == null) return;

    if (info.streamId != null) {
      YtStreamInfo existing = getByStreamId(info.streamId);
      if (existing != null) {
        info.objectBoxId = existing.objectBoxId;
      }
    }
    ytStreamInfoBox.put(info);
  }

  /**
   * Saves multiple {@link YtStreamInfo} entries to the database. For each entry,
   * if an existing entry with the same stream ID is found, the existing ObjectBox
   * ID is reused to perform updates rather than insertions.
   *
   * <p>This method is more efficient than calling {@link #save(YtStreamInfo)}
   * individually for bulk operations. It handles null or empty lists gracefully.
   *
   * @param list The list of {@link YtStreamInfo} entries to save. If null,
   *             empty, or the repository is not initialized, the method returns.
   * @see #getByStreamId(String)
   */
  public static void saveAll(List<YtStreamInfo> list) {
    if (ytStreamInfoBox == null || list == null || list.isEmpty()) return;

    for (YtStreamInfo info : list) {
      if (info.streamId != null) {
        YtStreamInfo existing = getByStreamId(info.streamId);
        if (existing != null) {
          info.objectBoxId = existing.objectBoxId;
        }
      }
    }
    ytStreamInfoBox.put(list);
  }

  /**
   * Deletes a specific stream info entry from the database.
   *
   * @param info The {@link YtStreamInfo} entry to delete. If null or the
   *             repository is not initialized, the method returns silently.
   * @see Box#remove(Object)
   */
  public static void delete(YtStreamInfo info) {
    if (info == null || ytStreamInfoBox == null)
      return;
    ytStreamInfoBox.remove(info);
  }

  /**
   * Deletes a stream info entry by its database ID.
   *
   * @param id The database ID of the entry to delete.
   * @see Box#remove(long)
   */
  public static void deleteById(long id) {
    if (ytStreamInfoBox == null)
      return;
    ytStreamInfoBox.remove(id);
  }

  /**
   * Deletes all stream info entries from the database. This method removes
   * all cached YouTube video metadata from the local repository.
   *
   * <p>Use with caution as this operation cannot be undone. Typically called
   * during cache clearing operations or when the user requests to clear
   * the app's local data.
   *
   * @see Box#removeAll()
   */
  public static void clearAll() {
    if (ytStreamInfoBox == null)
      return;
    ytStreamInfoBox.removeAll();
  }
  /**
   * Retrieves a stream info entry by its exact URL. This method uses a
   * query on the {@code url} field to find a matching entity.
   *
   * <p>The URL should be the full YouTube URL (e.g.,
   * "https://www.youtube.com/watch?v=...") as stored in the database.
   *
   * @param url The exact URL of the stream to look up.
   * @return The matching {@link YtStreamInfo} entry, or {@code null} if not found
   *         or the repository is not initialized.
   */
  public static YtStreamInfo getByUrl(String url) {
    if (ytStreamInfoBox == null || url == null)
      return null;
    try (Query<YtStreamInfo> query = ytStreamInfoBox
        .query(YtStreamInfo_.url.equal(url))
        .build()) {
      return query.findFirst();
    }
  }

  /**
   * Retrieves a stream info entry by its unique stream ID (YouTube video ID).
   * This method uses a query on the {@code streamId} field, which stores the
   * 11-character YouTube video identifier extracted from the URL.
   *
   * <p>The stream ID is the canonical YouTube video ID (e.g., "dQw4w9WgXcQ")
   * and provides a reliable lookup key that is independent of URL format variations.
   *
   * @param streamId The 11-character YouTube video ID to look up.
   * @return The matching {@link YtStreamInfo} entry, or {@code null} if not found
   *         or the repository is not initialized.
   */
  public static YtStreamInfo getByStreamId(String streamId) {
    if (ytStreamInfoBox == null || streamId == null) return null;
    try (Query<YtStreamInfo> query = ytStreamInfoBox
        .query(YtStreamInfo_.streamId.equal(streamId))
        .build()) {
      return query.findFirst();
    }
  }

  /**
   * Retrieves a list of stream info entries filtered by category and sorted
   * by creation date (newest first). This method returns up to the specified
   * number of results for the given category.
   *
   * <p>Categories are typically derived from YouTube content categories such
   * as "Entertainment", "Music", "Gaming", etc. The query uses an index on
   * the category field for efficient filtering.
   *
   * @param category The category to filter by (e.g., "Entertainment").
   * @param limit    The maximum number of results to return.
   * @return A list of {@link YtStreamInfo} entries matching the category,
   *         or {@code null} if the repository is not initialized.
   */
  public static List<YtStreamInfo> getByCategory(String category, int limit) {
    if (ytStreamInfoBox == null || category == null) return null;
    try (Query<YtStreamInfo> query = ytStreamInfoBox
        .query(YtStreamInfo_.category.equal(category))
        .orderDesc(YtStreamInfo_.cacheCreatedAt)
        .build()) {
      return query.find(0, limit);
    }
  }

  /**
   * Retrieves a list of recently watched stream info entries, sorted by the
   * most recent watch time. This method returns only entries that have been
   * watched at least once (lastWatchedAt > 0).
   *
   * <p>The results are ordered descending by {@code lastWatchedAt}, showing
   * the most recently watched videos first. This is useful for displaying
   * a "Continue Watching" or "Recent" section in the UI.
   *
   * @param limit The maximum number of results to return.
   * @return A list of {@link YtStreamInfo} entries sorted by recent watch time,
   *         or {@code null} if the repository is not initialized.
   */
  public static List<YtStreamInfo> getRecentlyWatched(int limit) {
    if (ytStreamInfoBox == null) return null;
    try (Query<YtStreamInfo> query = ytStreamInfoBox
        .query(YtStreamInfo_.lastWatchedAt.greater(0))
        .orderDesc(YtStreamInfo_.lastWatchedAt)
        .build()) {
      return query.find(0, limit);
    }
  }
  /**
   * Records a watch event for a YouTube video, incrementing its watch count
   * and updating the last watched timestamp. This method runs asynchronously
   * on a background thread to avoid blocking the UI.
   *
   * <p>If the video exists in the database, the {@code lastWatchedAt} field is
   * updated to the current time and the {@code watchCount} is incremented by 1.
   * The updated entity is then saved via {@link #save(YtStreamInfo)}.
   *
   * @param url The YouTube video URL to record the watch event for.
   * @see #getByUrl(String)
   * @see #save(YtStreamInfo)
   */
  public static void recordWatchEvent(String url) {
    ThreadTask.executeInBackground(() -> {
      YtStreamInfo info = getByUrl(url);
      if (info == null) return;
      info.lastWatchedAt = System.currentTimeMillis();
      info.watchCount++;
      save(info);
      logger.debug("Watch event recorded for: " + info.name);
    });
  }

  /**
   * Retrieves a lazy-loaded list of stream info entries that have expired
   * cache entries (cache expiry time is less than the current time).
   *
   * <p>The query returns expired entries that can be iterated over lazily,
   * which is efficient for processing large result sets. The returned
   * {@link LazyList} loads items on demand and does not load all items
   * into memory at once.
   *
   * <p>If the repository is not initialized ({@code ytStreamInfoBox} is null),
   * the method returns null.
   *
   * @return A lazy list of expired {@link YtStreamInfo} entries, or {@code null}
   *         if the repository is not initialized.
   * @see LazyList
   */
  public static LazyList<YtStreamInfo> getExpiredCache() {
    if (ytStreamInfoBox == null) return null;
    long now = System.currentTimeMillis();
    try (Query<YtStreamInfo> query = ytStreamInfoBox
        .query(YtStreamInfo_.cacheExpiryTime.less(now))
        .build()) {
      return query.findLazyCached();
    }
  }
}
