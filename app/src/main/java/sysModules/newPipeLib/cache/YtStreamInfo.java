package sysModules.newPipeLib.cache;

import org.schabi.newpipe.extractor.Image;
import org.schabi.newpipe.extractor.stream.Description;
import org.schabi.newpipe.extractor.stream.StreamInfo;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import java.io.Serializable;
import java.util.List;

import coreUtils.library.process.LoggerUtils;
import io.objectbox.annotation.Entity;
import io.objectbox.annotation.Id;
import io.objectbox.annotation.Index;
import io.objectbox.annotation.Transient;
import sysModules.newPipeLib.parsers.YtSteamExtractor;

/**
 * Entity class representing cached YouTube stream information stored in the
 * ObjectBox database. This class provides persistent storage for video metadata
 * including stream details, uploader information, thumbnails, and content
 * statistics.
 *
 * <p><strong>Fields stored:</strong>
 * <ul>
 * <li>Stream URL and ID (video ID from YouTube).</li>
 * <li>Title, description, and duration.</li>
 * <li>Uploader name, URL, and avatar URL.</li>
 * <li>View counts, upload date, and service ID.</li>
 * <li>Category, age limit, and stream type.</li>
 * <li>Thumbnail URL ( the best quality selected).</li>
 * <li>Tags (comma-separated string).</li>
 * <li>Subtitle availability and short-form content flag.</li>
 * <li>Cache timestamps for expiration management.</li>
 * </ul>
 *
 * <p>The cache has a 14-day expiry time. Short-form content (duration ≤ 60 seconds)
 * is automatically detected and flagged. This entity is serializable for passing
 * between components or saving in bundles.
 *
 * <p>Instances can be constructed from {@link StreamInfo} or
 * {@link StreamInfoItem} objects, or created empty and populated later.
 *
 * @see StreamInfo
 * @see StreamInfoItem
 * @see #populateFromStreamInfo(StreamInfo)
 * @see #populateFromStreamInfoItem(StreamInfoItem)
 */
@Entity public final class YtStreamInfo implements Serializable {

  @Transient
  private final static LoggerUtils logger = LoggerUtils.from(YtStreamInfo.class);

  @Id public long objectBoxId = 0L;
  @Index public String url;
  @Index public String streamId;
  @Index public String customCategory;
  public String name;
  public String description;
  public long uploadDate;
  public long duration;
  public long viewCounts;
  public long cacheCreatedAt;
  public long cacheExpiryTime;
  public String uploaderName;
  public String uploaderUrl;
  public String uploaderAvatarUrl;
  public String thumbnailUrl;
  public String category;
  public String tags;
  @Index public String streamType;
  public int serviceId;
  public int ageLimit;
  @Index public boolean isShortFormContent;
  @Index public boolean hasSubtitles;
  @Index public long lastWatchedAt;
  public int watchCount;
  public int recommendationReasonOrdinal = -1;
  public int contentSourceOrdinal = 0;

  /**
   * Default constructor for creating an empty YtStreamInfo instance.
   * Fields are initialized with default values and can be populated later
   * via {@link #populateFromStreamInfo(StreamInfo)} or
   * {@link #populateFromStreamInfoItem(StreamInfoItem)}.
   */
  public YtStreamInfo() {}

  /**
   * Constructs a YtStreamInfo instance populated from a full {@link StreamInfo} object.
   * This constructor delegates to {@link #populateFromStreamInfo(StreamInfo)}
   * to extract comprehensive metadata including description, uploader avatar,
   * category, age limit, subtitles, and tags.
   *
   * @param streamInfo The source stream info. If null, the instance remains empty.
   */
  public YtStreamInfo(StreamInfo streamInfo) {
    populateFromStreamInfo(streamInfo);
  }

  /**
   * Constructs a YtStreamInfo instance populated from a {@link StreamInfoItem} object.
   * This constructor delegates to {@link #populateFromStreamInfoItem(StreamInfoItem)}
   * to extract basic metadata including URL, name, description, view counts,
   * duration, and uploader details.
   *
   * @param streamInfoItem The source stream info item. If null, the instance remains empty.
   */
  public YtStreamInfo(StreamInfoItem streamInfoItem) {
    populateFromStreamInfoItem(streamInfoItem);
  }

  /**
   * Extracts the 11-character YouTube video ID from a URL. This method supports
   * multiple YouTube URL formats including:
   * <ul>
   * <li>{@code youtu.be/VIDEO_ID}</li>
   * <li>{@code youtube.com/shorts/VIDEO_ID}</li>
   * <li>{@code youtube.com/watch?v=VIDEO_ID}</li>
   * <li>{@code youtube.com/embed/VIDEO_ID}</li>
   * </ul>
   *
   * <p>The method returns the first 11 characters of the extracted ID, which is
   * the standard length for YouTube video identifiers. If the URL is null,
   * empty, or does not match any known format, the method returns null.
   *
   * @param url The YouTube URL to extract the video ID from.
   * @return The 11-character video ID, or {@code null} if extraction fails.
   */
  public static String extractVideoId(String url) {
    if (url == null || url.trim().isEmpty()) return null;

    String id = null;
    try {
      if (url.contains("youtu.be/")) {
        id = url.substring(url.indexOf("youtu.be/") + 9);
      } else if (url.contains("youtube.com/shorts/")) {
        id = url.substring(url.indexOf("shorts/") + 7);
      } else if (url.contains("v=")) {
        int start = url.indexOf("v=") + 2;
        id = url.substring(start);
      } else if (url.contains("embed/")) {
        id = url.substring(url.indexOf("embed/") + 6);
      }

      if (id != null && id.length() >= 11) {
        return id.substring(0, 11);
      }
    } catch (Exception error) {
      logger.error("Failed extracting video id: ", error);
      return null;
    }
    return null;
  }

  /**
   * Populates the current object's fields from a {@link StreamInfoItem} object.
   * This method extracts metadata from a stream info item and stores it in the
   * local cache fields, including URL, stream ID, name, description, upload date,
   * view counts, duration, uploader details, thumbnail URL, and stream type.
   *
   * <p>Cache timestamps are set to the current time with a 14-day expiry.
   * Short-form content is detected based on duration (≤ 60 seconds).
   *
   * @param streamInfoItem The source stream info item. If null, the method returns.
   */
  private void populateFromStreamInfoItem(StreamInfoItem streamInfoItem) {
    if (streamInfoItem == null) return;

    this.cacheCreatedAt = System.currentTimeMillis();
    this.cacheExpiryTime = cacheCreatedAt + (14 * 24 * 60 * 60 * 1000L);

    this.url = streamInfoItem.getUrl();
    this.streamId = extractVideoId(url);
    this.name = streamInfoItem.getName();
    this.description = streamInfoItem.getShortDescription();
    if (streamInfoItem.getUploadDate() != null) {
      try {
        this.uploadDate = streamInfoItem.getUploadDate().offsetDateTime()
            .toInstant().toEpochMilli();
      } catch (Exception ignored) {
        this.uploadDate = 0;
      }
    }

    this.viewCounts = streamInfoItem.getViewCount();
    this.serviceId = streamInfoItem.getServiceId();
    this.duration = streamInfoItem.getDuration();
    this.uploaderName = streamInfoItem.getUploaderName();
    this.uploaderUrl = streamInfoItem.getUploaderUrl();
    this.thumbnailUrl = getBestImageQuality(streamInfoItem.getThumbnails());
    if (streamInfoItem.getStreamType() != null) {
      this.streamType = streamInfoItem.getStreamType().toString();
    }

    this.isShortFormContent = (duration > 0 && duration <= 60);
  }

  /**
   * Populates the current object's fields from a full {@link StreamInfo} object.
   * This method extracts comprehensive metadata from a complete stream info,
   * including additional fields such as uploader avatar URL, category, age limit,
   * subtitle availability, and tags.
   *
   * <p>Cache timestamps are set to the current time with a 14-day expiry.
   * Short-form content is detected based on duration (≤ 60 seconds).
   * Subtitles are checked safely via {@link #safeGetBoolean(BooleanSupplier)}.
   *
   * @param streamInfo The source stream info. If null, the method returns.
   */
  private void populateFromStreamInfo(StreamInfo streamInfo) {
    if (streamInfo == null) return;

    this.cacheCreatedAt = System.currentTimeMillis();
    this.cacheExpiryTime = cacheCreatedAt + (14 * 24 * 60 * 60 * 1000L);

    this.url = streamInfo.getUrl();
    this.streamId = streamInfo.getId();
    this.name = streamInfo.getName();
    this.serviceId = streamInfo.getServiceId();
    this.duration = streamInfo.getDuration();
    this.viewCounts = streamInfo.getViewCount();

    Description desc = streamInfo.getDescription();
    if (desc != null) {
      this.description = desc.getContent();
    }

    if (streamInfo.getUploadDate() != null) {
      try {
        this.uploadDate =
            streamInfo.getUploadDate().offsetDateTime()
                .toInstant().toEpochMilli();
      } catch (Exception ignored) {
        this.uploadDate = 0;
      }
    }

    this.uploaderName = streamInfo.getUploaderName();
    this.uploaderUrl = streamInfo.getUploaderUrl();
    this.uploaderAvatarUrl = getBestImageQuality(streamInfo.getUploaderAvatars());

    this.category = streamInfo.getCategory();
    this.ageLimit = streamInfo.getAgeLimit();

    if (streamInfo.getStreamType() != null) {
      this.streamType = streamInfo.getStreamType().toString();
    }

    this.isShortFormContent = (duration > 0 && duration <= 60);
    this.hasSubtitles = safeGetBoolean(() -> streamInfo.getSubtitles() != null &&
        !streamInfo.getSubtitles().isEmpty());

    List<String> tagList = streamInfo.getTags();
    if (tagList != null && !tagList.isEmpty()) {
      this.tags = String.join(",", tagList);
    }

    this.thumbnailUrl = getBestImageQuality(streamInfo.getThumbnails());
  }

  /**
   * Safely executes a boolean supplier and returns its value, catching any
   * exceptions that may occur during execution. This method prevents crashes
   * when retrieving boolean properties that may throw exceptions.
   *
   * <p>If an exception is thrown during supplier execution, the error is
   * logged and the method returns {@code false} as a fallback.
   *
   * @param supplier The supplier to execute. Must not be null.
   * @return The boolean value from the supplier, or {@code false} if an exception occurs.
   */
  private boolean safeGetBoolean(BooleanSupplier supplier) {
    try {
      return supplier.getAsBoolean();
    } catch (Exception error) {
      logger.error("Error retrieving boolean property", error);
      return false;
    }
  }

  /**
   * Selects the best quality image from a list of {@link Image} objects
   * based on pixel area (width × height). The image with the largest area
   * is considered the best quality.
   *
   * <p>If the list is null or empty, the method returns null. If multiple
   * images have the same area, the first encountered is returned.
   *
   * @param images The list of images to evaluate. May be null or empty.
   * @return The URL of the best quality image, or {@code null} if no images
   * are available.
   */
  private String getBestImageQuality(List<Image> images) {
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
   * Checks whether the cached stream information has expired.
   * The cache is considered expired when the current system time exceeds
   * the configured cache expiry time.
   *
   * @return {@code true} if the cache entry is expired and should be refreshed,
   * {@code false} otherwise.
   */
  public boolean isExpired() {
    return System.currentTimeMillis() > cacheExpiryTime;
  }

  /**
   * Updates the stream details by fetching fresh information from the source
   * if the URL is valid and the cache has expired. This method calls
   * {@link YtSteamExtractor#getStreamInfo(String)} to retrieve the latest
   * stream metadata and populates the current object with the new data via
   * {@link #populateFromStreamInfo(StreamInfo)}.
   *
   * <p>If the URL is null or empty, or the cache is not expired, the method
   * returns without performing any update. Any exceptions during the update
   * process are caught and logged without crashing.
   *
   * @see #isExpired()
   * @see YtSteamExtractor#getStreamInfo(String)
   * @see #populateFromStreamInfo(StreamInfo)
   */
  public void updateStreamDetails() {
    try {
      if (url != null && !url.isEmpty() && isExpired()) {
        StreamInfo steamInfo = YtSteamExtractor.getStreamInfo(url);
        if (steamInfo != null) {
          populateFromStreamInfo(steamInfo);
        }
      }
    } catch (Exception error) {
      logger.error("Failed updating stream info", error);
    }
  }

  /**
   * Functional interface for providing a boolean value without any arguments.
   * This is used internally for lazy evaluation or conditional checks.
   */
  private interface BooleanSupplier {
    boolean getAsBoolean();
  }
}
