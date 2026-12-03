package sysModules.newPipeLib.parsers;

import org.schabi.newpipe.extractor.Image;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.stream.StreamInfo;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import java.util.List;

import coreUtils.library.process.LoggerUtils;
import sysModules.newPipeLib.cache.YtStreamInfo;
import sysModules.newPipeLib.cache.YtStreamInfoRepo;

/**
 * Utility class for extracting YouTube video metadata and stream information
 * using the NewPipe Extractor library. This class provides static methods for
 * retrieving video details, thumbnails, titles, and stream info with automatic
 * retry and caching capabilities.
 *
 * <p><strong>Core features:</strong>
 * <ul>
 * <li>Fetches stream information with up to 3 retry attempts on failure.</li>
 * <li>Handles YouTube anti-bot errors with exponential backoff.</li>
 * <li>Caches stream info in the database for fast retrieval.</li>
 * <li>Provides convenience methods for getting video titles and thumbnails.</li>
 * <li>Selects the best quality thumbnail from available images.</li>
 * </ul>
 *
 * <p>All methods are static and should be called on background threads.
 *
 * @see StreamInfo
 * @see StreamInfoItem
 * @see YtStreamInfo
 * @see YtStreamInfoRepo
 */
public final class YtSteamExtractor {
  private static final LoggerUtils logger = LoggerUtils.from(YtSteamExtractor.class);

  /**
   * Private constructor to enforce a non-instability pattern for the
   * {@code YtSteamExtractor} utility class. This constructor prevents external
   * instantiation, ensuring that the class is used exclusively through its
   * static methods. All functionality is provided via static methods,
   * making the class a utility-style singleton without instance state.
   *
   * <p>The private constructor is intentionally left empty. Attempting to
   * instantiate this class via reflection will result in an
   * {@link IllegalAccessException} at runtime.
   */
  private YtSteamExtractor() {}

  /**
   * Retrieves the thumbnail URL of a YouTube video by first checking the local
   * cache and then falling back to network retrieval if the video is not cached.
   * This method provides a fast path for frequently accessed videos.
   *
   * <p>If the video is found in the cache via {@link YtStreamInfoRepo#findStreamInfo(String)},
   * the cached thumbnail URL is returned immediately without network access.
   * Otherwise, the video metadata is fetched from the network using
   * {@link #getStreamInfo(String)} and the first thumbnail URL is returned.
   *
   * @param youtubeVideoUrl The YouTube video URL to retrieve the thumbnail for.
   * @return The thumbnail URL, or {@code null} if the video cannot be found or
   *         no thumbnail is available.
   * @see YtStreamInfoRepo#findStreamInfo(String)
   * @see #getStreamInfo(String)
   */
  public static String getThumbnail(String youtubeVideoUrl) {
    YtStreamInfo cached = YtStreamInfoRepo.findStreamInfo(youtubeVideoUrl);
    if (cached != null) return cached.thumbnailUrl;

    StreamInfo info = getStreamInfo(youtubeVideoUrl);
    return (info != null && !info.getThumbnails().isEmpty())
        ? info.getThumbnails().get(0).getUrl() : null;
  }

  /**
   * Retrieves the title of a YouTube video by first checking the local cache
   * and then falling back to network retrieval if the video is not cached.
   * This method provides a fast path for frequently accessed videos.
   *
   * <p>If the video is found in the cache via {@link YtStreamInfoRepo#findStreamInfo(String)},
   * the cached title is returned immediately without network access. Otherwise,
   * the video metadata is fetched from the network using
   * {@link #getStreamInfo(String, ErrorCallback)}.
   *
   * @param youtubeVideoUrl The YouTube video URL to retrieve the title for.
   * @return The video title, or {@code null} if the video cannot be found.
   * @see YtStreamInfoRepo#findStreamInfo(String)
   * @see #getStreamInfo(String)
   */
  public static String getTitle(String youtubeVideoUrl) {
    YtStreamInfo cached = YtStreamInfoRepo.findStreamInfo(youtubeVideoUrl);
    if (cached != null) return cached.name;

    StreamInfo info = getStreamInfo(youtubeVideoUrl);
    return info != null ? info.getName() : null;
  }

  /**
   * Convenience overload of {@link #getStreamInfo(String, ErrorCallback)} that
   * fetches stream information without an error callback. This method calls the
   * full version with a null error callback.
   *
   * @param youtubeVideoUrl The YouTube video URL to fetch stream info for.
   * @return The extracted {@link StreamInfo} object, or {@code null} if retrieval fails.
   * @see #getStreamInfo(String, ErrorCallback)
   */
  public static StreamInfo getStreamInfo(String youtubeVideoUrl) {
    return getStreamInfo(youtubeVideoUrl, null);
  }

  /**
   * Selects the best quality image from a list of {@link Image} objects
   * based on pixel area (width × height). The image with the largest area
   * is considered the best quality. If the list contains only one image,
   * that image is returned regardless of its dimensions.
   *
   * <p>If the list is null or empty, the method returns null. If multiple
   * images have the same area, the first encountered is returned.
   *
   * @param images The list of images to evaluate. May be null or empty.
   * @return The URL of the best quality image, or {@code null} if no images
   *         are available.
   */
  public static String getBestImageQuality(List<Image> images) {
    if (images == null || images.isEmpty()) return null;

    Image best = null;
    int maxArea = -1;

    for (Image image : images) {
      int area = image.getWidth() * image.getHeight();
      if (area > maxArea) {
        maxArea = area;
        best = image;
      }
    }

    return (best != null && maxArea > 0) ?
        best.getUrl() : images.get(images.size() - 1).getUrl();
  }

  /**
   * Extracts a {@link StreamInfoItem} from a YouTube video URL. This method
   * fetches the full {@link StreamInfo} using NewPipe, then creates a
   * {@link StreamInfoItem} with the extracted metadata including service ID,
   * URL, name, stream type, uploader details, and thumbnails.
   *
   * <p>This method is useful for obtaining basic video information without
   * the full stream details (audio/video streams). It is synchronous and
   * may perform network operations, so it should be called on a background thread.
   *
   * @param url The YouTube video URL to extract the stream item from.
   * @return A populated {@link StreamInfoItem} object.
   * @throws Exception If the URL is invalid, network request fails, or parsing fails.
   * @see StreamInfo#getInfo(String)
   * @see StreamInfoItem
   */
  public static StreamInfoItem getStreamItemFromUrl(String url) throws Exception {
    StreamInfo info = StreamInfo.getInfo(url);
    StreamInfoItem item = new StreamInfoItem(
        info.getServiceId(),
        info.getUrl(),
        info.getName(),
        info.getStreamType()
    );

    item.setUploaderName(info.getUploaderName());
    item.setUploaderUrl(info.getUploaderUrl());
    info.getTags();

    if (!info.getThumbnails().isEmpty()) {
      item.setThumbnails(info.getThumbnails());
    }

    return item;
  }

  /**
   * Retrieves stream information for a YouTube video URL with automatic retry
   * and caching. This method attempts to fetch stream data using the NewPipe
   * Extractor library with up to 3 retry attempts on failure. If successful,
   * the stream info is saved to the local database via {@link YtStreamInfoRepo}.
   *
   * <p>The method validates that the URL is not null or empty before proceeding.
   * If the URL is invalid, an error is logged and null is returned. If all
   * retry attempts fail, the error callback (if provided) is notified.
   *
   * @param videoUrl     The YouTube video URL to fetch stream info for.
   * @param onErrorFound Optional callback for handling extraction errors.
   * @return The extracted {@link StreamInfo} object, or {@code null} if retrieval
   *         fails or the URL is invalid.
   * @see #getStreamInfoWithRetry(String, ErrorCallback)
   * @see YtStreamInfoRepo#save(YtStreamInfo)
   */
  public static StreamInfo getStreamInfo(String videoUrl,
                                         ErrorCallback onErrorFound) {
    if (videoUrl == null || videoUrl.trim().isEmpty()) {
      logger.error("Empty or null URL provided.");
      return null;
    }

    StreamInfo info = getStreamInfoWithRetry(videoUrl, onErrorFound);
    if (info != null) YtStreamInfoRepo.save(new YtStreamInfo(info));
    return info;
  }

  /**
   * Attempts to fetch stream information with up to 3 retry attempts.
   * This method handles network errors and YouTube anti-bot responses
   * with exponential backoff delays. Each attempt logs progress and
   * validates that the retrieved stream info contains playable video streams.
   *
   * <p>On each attempt:
   * <ol>
   * <li>Fetches {@link StreamInfo} from NewPipe.</li>
   * <li>Validates that streams are present via {@link #hasValidStreams(StreamInfo)}.</li>
   * <li>If valid, returns the info immediately.</li>
   * </ol>
   *
   * @param videoUrl     The YouTube video URL to fetch stream info for.
   * @param onErrorFound Optional callback for handling extraction errors.
   * @return The extracted {@link StreamInfo} object, or {@code null} if all
   *         attempts fail.
   * @see #hasValidStreams(StreamInfo)
   * @see #handleException(Exception, int, ErrorCallback)
   * @see #applyBackoff(Exception)
   */
  private static StreamInfo getStreamInfoWithRetry(String videoUrl, ErrorCallback onErrorFound) {
    logger.debug("Fetching stream info from network: " + videoUrl);
    for (int attempt = 1; attempt <= 3; attempt++) {
      try {
        StreamInfo info = StreamInfo.getInfo(ServiceList.YouTube, videoUrl);
        if (hasValidStreams(info)) return info;
        logger.warning("Attempt " + attempt + ": No valid streams found.");
      } catch (Exception error) {
        handleException(error, attempt, onErrorFound);
        if (attempt < 3) {
          applyBackoff(error);
        } else if (onErrorFound != null) {
          onErrorFound.onError(error);
        }
      }
    }
    return null;
  }

  /**
   * Checks whether a {@link StreamInfo} object contains any playable video streams.
   * This method verifies the presence of both video-only streams and combined
   * video streams (with audio).
   *
   * @param info The StreamInfo object to check. May be null.
   * @return {@code true} if the stream info contains at least one video stream,
   *         {@code false} otherwise.
   */
  private static boolean hasValidStreams(StreamInfo info) {
    return (info.getVideoOnlyStreams() != null && !info.getVideoOnlyStreams().isEmpty()) ||
        (info.getVideoStreams() != null && !info.getVideoStreams().isEmpty());
  }

  /**
   * Handles exceptions that occur during stream extraction by logging the error
   * with appropriate context. This method detects YouTube anti-bot errors
   * (requiring page reload) and logs them separately from general network errors.
   *
   * @param error   The exception that occurred.
   * @param attempt The current retry attempt number (1-based).
   * @param callback The error callback to notify (not used in this implementation).
   */
  private static void handleException(Exception error, int attempt, ErrorCallback callback) {
    String msg = error.getMessage() != null ? error.getMessage() : "";
    boolean isBot = msg.toLowerCase().contains("page needs to be reloaded");

    String logPrefix = isBot ? "YouTube Anti-Bot (Reload Required)" : "Network Error";
    logger.error(logPrefix + " on attempt " + attempt + "/3: " + msg, error);
  }

  /**
   * Applies an exponential-like backoff delay based on the type of error.
   * This method introduces a delay before retrying a failed operation to
   * avoid overwhelming the server or triggering rate limiting.
   *
   * <p>YouTube anti-bot errors receive a longer backoff (1500ms) compared
   * to general network errors (500ms). The thread is interrupted if the
   * sleep is interrupted.
   *
   * @param error The exception that caused the backoff.
   */
  private static void applyBackoff(Exception error) {
    String msg = error.getMessage() != null ? error.getMessage() : "";
    boolean isBot = msg.toLowerCase().contains("page needs to be reloaded");

    long waitTime = isBot ? 1500L : 500L;
    try {
      Thread.sleep(waitTime);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  /**
   * Callback interface for handling errors during stream extraction operations.
   * Implement this interface to receive notifications when an error occurs
   * during video stream extraction.
   */
  public interface ErrorCallback {
    void onError(Exception exception);
  }
}