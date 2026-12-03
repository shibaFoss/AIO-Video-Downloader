package dataRepo.downloads;

import java.util.List;

import coreUtils.library.process.LoggerUtils;
import dataRepo.dbManager.ObjectBoxHelper;
import io.objectbox.Box;
import io.objectbox.query.Query;

/**
 * Repository for {@link DownloadInfo} entities, providing the query and mutation
 * surface used by UI screens that display download state, such as the Files &amp;
 * Media dashboard's active-downloads hub.
 *
 * <p>All methods are static and operate on the shared {@link Box} obtained from
 * {@link ObjectBoxHelper#getDownloadInfoBox()}. Queries filter out records marked
 * as deleted or removed so stale entries never reach the UI. Mutations are
 * intentionally minimal (pause/resume toggling) because long-running transfer
 * state is owned by the downloader engine; this repository only persists the
 * status flags the engine reacts to.
 *
 * @see DownloadInfo
 * @see ObjectBoxHelper#getDownloadInfoBox()
 */
public final class DownloadsInfoRepo {

  private static final LoggerUtils logger = LoggerUtils.from(DownloadsInfoRepo.class);

  private DownloadsInfoRepo() {
  }

  /**
   * Returns the shared typed box for {@link DownloadInfo} persistence.
   *
   * @return a non-null {@link Box} backed by the global {@code BoxStore}.
   */
  public static Box<DownloadInfo> box() {
    return ObjectBoxHelper.getDownloadInfoBox();
  }

  /**
   * Returns every in-flight download task, i.e., records whose status is
   * pending, downloading, or paused, ordered by start time descending so the
   * most recently started task appears first.
   *
   * <p>Records flagged {@code isDeleted}/{@code isRemoved} are excluded even if
   * their status still reports an active state, which keeps canceled entries
   * out of UI lists after an interrupted cleanup.
   *
   * @return a possibly-empty list of active downloads; never {@code null}.
   */
  public static List<DownloadInfo> getActiveDownloads() {
    try (Query<DownloadInfo> query = box().query()
        .notEqual(
            DownloadInfo_.downloadStatus,
            DownloadInfo.DOWNLOAD_STATUS_COMPLETED
        )
        .and()
        .notEqual(
            DownloadInfo_.downloadStatus,
            DownloadInfo.DOWNLOAD_STATUS_FAILED
        )
        .and()
        .equal(DownloadInfo_.isDeleted, false)
        .and()
        .equal(DownloadInfo_.isRemoved, false)
        .orderDesc(DownloadInfo_.startTimeDate)
        .build()) {

      return query.find();

    } catch (Exception error) {
      logger.error("Querying active downloads failed", error);
      return List.of();
    }
  }

  /**
   * Returns the most recent completed downloads for "recent files" surfaces,
   * ordered by completion time descending.
   *
   * @param limit Maximum number of records to return; values &lt;= 0 default to
   *              50 so callers cannot accidentally request the entire box.
   * @return a possibly-empty list of completed downloads; never {@code null}.
   */
  public static List<DownloadInfo> getCompletedDownloads(int limit) {
    int safeLimit = limit <= 0 ? 50 : limit;

    try (Query<DownloadInfo> query = box().query()
        .equal(
            DownloadInfo_.downloadStatus,
            DownloadInfo.DOWNLOAD_STATUS_COMPLETED
        )
        .and()
        .equal(DownloadInfo_.isDeleted, false)
        .and()
        .equal(DownloadInfo_.isRemoved, false)
        .orderDesc(DownloadInfo_.completedTimeDate)
        .build()) {

      return query.find(0, safeLimit);

    } catch (Exception error) {
      logger.error("Querying completed downloads failed", error);
      return List.of();
    }
  }

  /**
   * Toggles the pause state of an active download task. A paused task is moved
   * back to pending (the downloader engine picks it up again); a pending or
   * downloading task is paused. Completed/failed tasks are ignored because
   * pausing them has no meaning.
   *
   * <p>The change is persisted immediately; running worker threads observe the
   * new status through their own polling of the same record.
   *
   * @param info The download to toggle; must not be {@code null}. Ignored when
   *             its status is neither pending, downloading, nor paused.
   */
  public static void togglePause(DownloadInfo info) {
    if (info == null || info.downloadId == null || info.downloadId <= 0) return;
    if (info.downloadStatus == DownloadInfo.DOWNLOAD_STATUS_COMPLETED
        || info.downloadStatus == DownloadInfo.DOWNLOAD_STATUS_FAILED) {
      return;
    }

    if (info.downloadStatus == DownloadInfo.DOWNLOAD_STATUS_PAUSED) {
      info.downloadStatus = DownloadInfo.DOWNLOAD_STATUS_PENDING;
      info.downloadStatusInfo = "Queued";
    } else {
      info.downloadStatus = DownloadInfo.DOWNLOAD_STATUS_PAUSED;
      info.downloadStatusInfo = "Paused by user";
    }
    info.isRunning = false;

    try {
      box().put(info);
    } catch (Exception error) {
      logger.error("Persisting download pause toggle failed", error);
    }
  }
}
