package sysModules.ytdlpWrapper;

import com.yausername.ffmpeg.FFmpeg;
import com.yausername.youtubedl_android.YoutubeDL;

import coreUtils.base.BaseApplication;
import coreUtils.library.networks.NetworkUtils;
import coreUtils.library.process.LoggerUtils;
import coreUtils.library.process.ThreadTask;

/**
 * Manager class for initializing and maintaining the yt-dlp library and
 * FFmpeg services. This class provides static methods to initialize the
 * yt-dlp executable, manage binary updates, and configure the active
 * update channel based on remote cloud configuration.
 *
 * <p><strong>Core responsibilities:</strong>
 * <ul>
 * <li>Initializes yt-dlp and FFmpeg instances with the application context.</li>
 * <li>Checks for internet connectivity before updating binaries.</li>
 * <li>Retrieves the active update channel from PocketBase.</li>
 * <li>Updates yt-dlp binaries to the latest version.</li>
 * <li>Runs initialization asynchronously with a 30-second timeout.</li>
 * </ul>
 *
 * <p>Initialization runs on a background thread to avoid blocking the UI.
 *
 * @see YoutubeDL
 * @see FFmpeg
 * @see YtDlpChannelService
 * @see #initialize(BaseApplication)
 */
public final class YtDlpLibraryManager {

  private static final LoggerUtils logger = LoggerUtils.from(YtDlpLibraryManager.class);
  private static final ThreadTask<Boolean, Boolean> updateYtdlpTask = new ThreadTask<>();

  /**
   * Private constructor to enforce a non-instability pattern for the
   * {@code YtDlpLibraryManager} utility class. This constructor prevents
   * external instantiation, ensuring that the class is used exclusively
   * through its static methods. All functionality is provided via static
   * methods, making the class a utility-style singleton without instance state.
   *
   * <p>The private constructor is intentionally left empty. Attempting to
   * instantiate this class via reflection will result in an
   * {@link IllegalAccessException} at runtime.
   */
  private YtDlpLibraryManager() {}

  /**
   * Initializes the yt-dlp library and FFmpeg services for the application.
   * This method runs asynchronously on a background thread via {@link ThreadTask}
   * with a 30-second execution timeout.
   *
   * <p><strong>Initialization steps:</strong>
   * <ol>
   * <li>Initializes the {@link YoutubeDL} instance with the application context.</li>
   * <li>Initializes the {@link FFmpeg} instance with the application context.</li>
   * <li>If an internet connection is available, updates the yt-dlp binaries
   *     using the active update channel from {@link #getYtDlpUpdateChannel()}.</li>
   * </ol>
   *
   * <p>Result and error callbacks log the outcome and cancel the task.
   * This method should be called once during application startup.
   *
   * @param appContext The application context required for initialization.
   * @see YoutubeDL#init(android.content.Context)
   * @see FFmpeg#init(android.content.Context)
   * @see #getYtDlpUpdateChannel()
   * @see NetworkUtils#isInternetConnected()
   */
  public static void initialize(BaseApplication appContext) {
    updateYtdlpTask.cancel();
    updateYtdlpTask.setBackgroundTask(progressCallback -> {
      try {
        YoutubeDL.getInstance().init(appContext);
        FFmpeg.getInstance().init(appContext);
        if (NetworkUtils.isInternetConnected()) {
          logger.debug("Updating YouTube-DL binaries...");
          YoutubeDL.UpdateChannel ytDlpUpdateChannel = getYtDlpUpdateChannel();
          logger.debug("Update channel: " + ytDlpUpdateChannel);
          YoutubeDL.getInstance().updateYoutubeDL(appContext, ytDlpUpdateChannel);
        }
        return true;
      } catch (Exception error) {
        logger.error("Initialization failed", error);
        return false;
      }
    });
    updateYtdlpTask.setResultTask(result -> {
      if (result) logger.debug("Initialization successful");
      updateYtdlpTask.cancel();
    });
    updateYtdlpTask.setErrorTask(error -> {
      logger.error("Initialization failed", error);
      updateYtdlpTask.cancel();
    });
    updateYtdlpTask.setMaxExecutionTimeMs(30_000);
    updateYtdlpTask.start();
  }

  /**
   * Determines the yt-dlp update channel to use based on the active channel
   * retrieved from the remote PocketBase server. This method fetches the
   * cloud channel configuration via {@link YtDlpChannelService#getActiveYtDlpChannel()}
   * and maps it to the corresponding {@link YoutubeDL.UpdateChannel} enum value.
   *
   * <p><strong>Channel mapping:</strong>
   * <ul>
   * <li>"_STABLE" → {@link YoutubeDL.UpdateChannel#_STABLE}</li>
   * <li>"_NIGHTLY" → {@link YoutubeDL.UpdateChannel#_NIGHTLY}</li>
   * <li>Any other value → {@link YoutubeDL.UpdateChannel#_MASTER}</li>
   * </ul>
   *
   * <p>If the cloud channel is null or cannot be retrieved, the method falls
   * back to {@link YoutubeDL.UpdateChannel#_STABLE} as the default.
   *
   * @return The appropriate {@link YoutubeDL.UpdateChannel} enum value.
   * @see YtDlpChannelService#getActiveYtDlpChannel()
   * @see YoutubeDL.UpdateChannel
   */
  private static YoutubeDL.UpdateChannel getYtDlpUpdateChannel() {
    String cloudChannel = YtDlpChannelService.getActiveYtDlpChannel();
    logger.debug("Cloud channel: " + cloudChannel);
    if (cloudChannel != null) {
      return switch (cloudChannel) {
        case "_STABLE" -> YoutubeDL.UpdateChannel._STABLE;
        case "_NIGHTLY" -> YoutubeDL.UpdateChannel._NIGHTLY;
        default -> YoutubeDL.UpdateChannel._MASTER;
      };
    } else {
      return YoutubeDL.UpdateChannel._STABLE;
    }
  }
}
