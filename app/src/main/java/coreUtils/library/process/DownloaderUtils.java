package coreUtils.library.process;

import android.media.MediaMetadataRetriever;
import android.util.Pair;

import androidx.documentfile.provider.DocumentFile;

import java.io.File;
import java.text.DecimalFormat;
import java.util.HashMap;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import coreUtils.base.BaseApplication;
import coreUtils.library.storage.FileStorageUtility;
import coreUtils.library.strings.StringHelper;
import dataRepo.downloads.DownloadInfo;
import dataRepo.userDetails.AppUserRepo;
import okhttp3.OkHttpClient;

/**
 * Utility class providing common helper methods for download operations,
 * including file size formatting, filename conflict resolution, catalog
 * directory management, media duration extraction, and download part
 * optimization.
 *
 * <p>This class contains static methods that support the download process:
 * formatting progress and speed values, generating unique filenames,
 * applying smart catalog organization, resolving naming conflicts,
 * extracting media metadata, and determining optimal parallel part counts
 * based on file size and user premium status.
 *
 * @see #getHumanReadableFormat(long)
 * @see #getHumanReadableSpeed(double)
 * @see #generateUniqueDownloadFileName(String)
 * @see #applySmartCatalogDirectory(DownloadInfo)
 * @see #resolveFileNameConflict(DownloadInfo)
 * @see #fetchMediaDuration(DownloadInfo)
 * @see #getOptimalNumberOfDownloadParts(long)
 */
public final class DownloaderUtils {

  private static final LoggerUtils logger = LoggerUtils.from(DownloaderUtils.class);
  private static final DecimalFormat decimalFormat = new DecimalFormat("##.##");

  private DownloaderUtils() {}

  /**
   * Returns the download progress percentage formatted with one decimal place.
   * This method delegates to {@link #decimalFormat} for consistent formatting
   * of progress values across the application.
   *
   * @param downloadInfo The DownloadInfo object containing the progress percentage.
   * @return A formatted progress string (e.g., "45.6").
   */
  public static String getFormattedPercentage(DownloadInfo downloadInfo) {
    return decimalFormat.format(downloadInfo.progressPercentage);
  }

  /**
   * Formats a double value using the application's decimal formatter with one
   * decimal place. This is a convenience method for consistent numeric formatting.
   *
   * @param input The double value to format.
   * @return A formatted string with one decimal place.
   */
  public static String getFormatted(double input) {
    return decimalFormat.format(input);
  }

  /**
   * Formats a float value using the application's decimal formatter with one
   * decimal place. This is a convenience method for consistent numeric formatting.
   *
   * @param input The float value to format.
   * @return A formatted string with one decimal place.
   */
  public static String getFormatted(float input) {
    return decimalFormat.format(input);
  }

  /**
   * Determines the optimal number of parallel download parts for a file based on
   * its total size and the user's premium status. Premium users receive more
   * parallel parts for faster downloads, while free users have more limited
   * concurrency. The number of parts increases with file size to maximize
   * throughput for larger files.
   *
   * <p>For premium users, the part count scales from 1 part for files under 1MB
   * to 18 parts for files over 400MB. For free users, the part count scales from
   * 1 part for files under 1MB to a maximum of 5 parts for files over 400MB.
   *
   * @param totalFileLength The total file size in bytes.
   * @return The optimal number of parallel download parts.
   * @see AppUserRepo#getUser()
   */
  public static int getOptimalNumberOfDownloadParts(long totalFileLength) {
    long mb1 = 1_000_000L;
    long mb5 = 5_000_000L;
    long mb10 = 10_000_000L;
    long mb50 = 50_000_000L;
    long mb100 = 100_000_000L;
    long mb200 = 200_000_000L;
    long mb400 = 400_000_000L;

    if (AppUserRepo.getUser() == null) return 1;
    if (AppUserRepo.getUser().isPremiumUser) {
      if (totalFileLength < mb1) return 1;
      if (totalFileLength < mb5) return 1;
      if (totalFileLength < mb10) return 2;
      if (totalFileLength < mb50) return 3;
      if (totalFileLength < mb100) return 5;
      if (totalFileLength < mb200) return 10;
      if (totalFileLength < mb400) return 12;
      return 18;
    } else {
      if (totalFileLength < mb1) return 1;
      if (totalFileLength < mb5) return 2;
      if (totalFileLength < mb10) return 2;
      if (totalFileLength < mb50) return 3;
      if (totalFileLength < mb100) return 3;
      if (totalFileLength < mb200) return 4;
      if (totalFileLength < mb400) return 5;
      return 5;
    }
  }

  /**
   * Retrieves and formats the duration of a downloaded media file (audio or video)
   * using {@link MediaMetadataRetriever}. The method checks if the downloaded file
   * is an audio or video file, then extracts the duration metadata and formats it
   * using {@link TimeFormats#formatVideoDuration(Long)}.
   *
   * <p>The duration is returned as a formatted string in parentheses, suitable for
   * display in download lists or file details. If the file is not a media file or
   * the duration cannot be extracted, an empty string is returned.
   *
   * <p>The method uses the application context to open the file via its URI for
   * reliable access across Android versions. The retriever is properly released
   * after use to free native resources.
   *
   * @param downloadInfo The DownloadInfo object containing the file to analyze.
   * @return A formatted duration string like "(2:30)" or an empty string if the
   * duration cannot be determined or the file is not a media file.
   * @see FileStorageUtility#isAudio(DocumentFile)
   * @see FileStorageUtility#isVideo(DocumentFile)
   */
  public static String fetchMediaDuration(DownloadInfo downloadInfo) {
    File downloadedFile = downloadInfo.getDestinationFile();
    DocumentFile documentFile = DocumentFile.fromFile(downloadedFile);
    if (FileStorageUtility.isAudio(documentFile) || FileStorageUtility.isVideo(documentFile)) {
      try (MediaMetadataRetriever retriever = new MediaMetadataRetriever()) {
        if (!FileStorageUtility.isWritableFile(documentFile)) return "";

        BaseApplication appContext = BaseApplication.getInstance();
        retriever.setDataSource(appContext, documentFile.getUri());
        int metadataKeyDuration = MediaMetadataRetriever.METADATA_KEY_DURATION;
        String durationStr = retriever.extractMetadata(metadataKeyDuration);
        retriever.release();

        if (durationStr != null) {
          long durationMs = Long.parseLong(durationStr);
          String formatted = TimeFormats.formatVideoDuration(durationMs);
          return "(" + formatted + ")";
        }
      } catch (Exception error) {
        logger.error("Error fetching media duration", error);
      }
    }
    return "";
  }

  /**
   * Converts a file size in bytes to a human-readable format with appropriate
   * units (B, KB, MB, GB, TB, PB, EB). The method uses logarithmic calculation
   * to determine the appropriate unit prefix and rounds the result to one decimal
   * place using US locale for consistent formatting.
   *
   * <p>Examples:
   * <ul>
   * <li>500 → "500 B"</li>
   * <li>1536 → "1.5 KB"</li>
   * <li>1048576 → "1.0 MB"</li>
   * <li>1073741824 → "1.0 GB"</li>
   * </ul>
   *
   * @param fileSizeInByte The file size in bytes.
   * @return A formatted string with the appropriate unit (e.g., "1.5 MB").
   */
  public static String getHumanReadableFormat(long fileSizeInByte) {
    if (fileSizeInByte < 1024) return fileSizeInByte + " B";
    int exp = (int) (Math.log(fileSizeInByte) / Math.log(1024));
    char pre = "KMGTPE".charAt(exp - 1);
    return String.format(Locale.US, "%.1f %sB",
        fileSizeInByte / Math.pow(1024, exp), pre);
  }

  /**
   * Converts a download speed in bytes per second to a human-readable format
   * with appropriate units (B/s, KB/s, MB/s, GB/s, TB/s). The method checks the
   * speed value against each unit threshold in descending order and formats the
   * result with the appropriate unit symbol.
   *
   * <p>Examples:
   * <ul>
   * <li>500 → "500.0 B/s"</li>
   * <li>15360 → "15.0 KB/s"</li>
   * <li>10485760 → "10.0 MB/s"</li>
   * <li>10737418240 → "10.0 GB/s"</li>
   * </ul>
   *
   * @param speedBytesPerSecond The download speed in bytes per second.
   * @return A formatted string with the appropriate speed unit.
   */
  public static String getHumanReadableSpeed(double speedBytesPerSecond) {
    long oneKB = 1024L;
    long oneMB = oneKB * 1024;
    long oneGB = oneMB * 1024;
    long oneTB = oneGB * 1024;

    if (speedBytesPerSecond >= oneTB) return decimalFormat.format(speedBytesPerSecond / oneTB) + "TB/s";
    if (speedBytesPerSecond >= oneGB) return decimalFormat.format(speedBytesPerSecond / oneGB) + "GB/s";
    if (speedBytesPerSecond >= oneMB) return decimalFormat.format(speedBytesPerSecond / oneMB) + "MB/s";
    if (speedBytesPerSecond >= oneKB) return decimalFormat.format(speedBytesPerSecond / oneKB) + "KB/s";
    return decimalFormat.format(speedBytesPerSecond) + "B/s";
  }

  /**
   * Generates a unique filename by appending a timestamp before the file extension.
   * This method prevents filename conflicts by adding the current system time in
   * milliseconds to the filename. The timestamp is inserted before the file extension
   * or at the end if no extension is present.
   *
   * <p>Examples:
   * <ul>
   * <li>"video.mp4" → "video_1734567890123.mp4"</li>
   * <li>"document.pdf" → "document_1734567890123.pdf"</li>
   * <li>"archive" → "archive_1734567890123"</li>
   * </ul>
   *
   * <p>This method is useful when a download destination already exists and a
   * simple conflict resolution is needed without checking for existing files.
   *
   * @param baseFileName The original filename with or without extension.
   * @return A unique filename with a timestamp inserted before the extension.
   */
  public static String generateUniqueDownloadFileName(String baseFileName) {
    long timestamp = System.currentTimeMillis();
    int extensionIndex = baseFileName.lastIndexOf('.');
    if (extensionIndex != -1) {
      return baseFileName.substring(0, extensionIndex) +
          "_" + timestamp + baseFileName.substring(extensionIndex);
    } else {
      return baseFileName + "_" + timestamp;
    }
  }

  /**
   * Applies a smart catalog directory structure to a download. If smart directory
   * is enabled for the download, this method creates a category subfolder within
   * the download's target directory based on the file's category name. The category
   * name is derived from the file's MIME type or extension. The final directory
   * path is normalized by removing duplicate slashes.
   *
   * <p>The catalog structure helps organize downloaded files by type (e.g., videos,
   * audio, images, documents) for easier file management. The category folder is
   * created within the download directory and the download's fileDirectory is
   * updated to include the category subfolder path.
   *
   * @param downloadInfo The DownloadInfo object containing the file details
   *                     and directory configuration.
   * @see DownloadInfo#isSmartDirEnabled
   * @see DownloadInfo#getFileCategoryName()
   */
  public static void applySmartCatalogDirectory(DownloadInfo downloadInfo) {
    if (downloadInfo.isSmartDirEnabled) {
      String fileCategoryName = downloadInfo.getFileCategoryName();
      File downloadDir = new File(downloadInfo.fileDirectory);
      DocumentFile categoryFolder = DocumentFile.fromFile(downloadDir)
          .createDirectory(fileCategoryName);
      if (categoryFolder != null && categoryFolder.canWrite()) {
        downloadInfo.fileCategoryName = fileCategoryName;
      }
    } else downloadInfo.fileCategoryName = "";

    boolean isCategoryValid = !downloadInfo.fileCategoryName.isEmpty();
    String categoryPart = isCategoryValid ? downloadInfo.fileCategoryName + "/" : "";
    String fullPath = downloadInfo.fileDirectory + "/" + categoryPart;
    downloadInfo.fileDirectory = StringHelper.removeDuplicateSlashes(fullPath);
  }

  /**
   * Resolves filename conflicts by appending an incrementing number prefix to the
   * filename when a file with the same name already exists. The method checks if
   * the destination file already exists using {@link DownloadInfo#getDestinationFile()}.
   * If it does, the method extracts any existing numeric prefix, increments it,
   * and prepends it to the filename. If no existing prefix is found, the counter
   * starts at 1. This prevents accidental file overwrites during downloads.
   *
   * <p>Example: If "video.mp4" exists, the next download becomes "1_video.mp4".
   * If "3_video.mp4" exists, the next becomes "4_video.mp4".
   *
   * @param downloadInfo The DownloadInfo object containing the filename to resolve.
   * @see DownloadInfo#getDestinationFile()
   * @see DownloadInfo#fileName
   */
  public static void resolveFileNameConflict(DownloadInfo downloadInfo) {
    Pattern pattern = Pattern.compile("^(\\d+)_");
    while (downloadInfo.getDestinationFile().exists()) {
      Matcher matcher = pattern.matcher(downloadInfo.fileName);
      int index;
      if (matcher.find()) {
        String fileIndex = Objects.requireNonNull(matcher.group(1));
        int currentIndex = Integer.parseInt(fileIndex);
        downloadInfo.fileName = downloadInfo.fileName.replaceFirst("^(\\d+)_", "");
        index = currentIndex + 1;
      } else {
        index = 1;
      }
      downloadInfo.fileName = index + "_" + downloadInfo.fileName;
    }
  }

  /**
   * Converts a cookie string (typically from an HTTP header or browser storage)
   * into the Netscape cookie file format. This format is commonly used by curl,
   * wget, and other HTTP clients for cookie storage. The generated file can be
   * used with {@link OkHttpClient} or other network libraries that support
   * Netscape-format cookie files.
   *
   * <p>The method parses each cookie from the input string, splitting by semicolon
   * and then by equals sign to extract name-value pairs. Each cookie is formatted
   * with default values: empty domain, root path ("/"), no secure flag, and a
   * long expiration timestamp (2147483647, equivalent to 2038). The output begins
   * with the standard Netscape cookie file header comments.
   *
   * <p>Note: The default domain, path, and secure values may not be accurate for
   * all cookies. This method is intended for quick conversion of simple cookie
   * strings and should not be relied upon for security-critical cookie handling.
   *
   * @param cookieString A semicolon-separated cookie string (e.g., "name1=value1; name2=value2")
   * @return A formatted string in Netscape cookie file format.
   */
  public static String convertToNetscapeCookies(String cookieString) {
    String[] cookies = cookieString.split(";");
    String domain = "";
    String path = "/";
    String secure = "FALSE";
    String expiry = "2147483647";

    StringBuilder sb = new StringBuilder();
    sb.append("# Netscape HTTP Cookie File\n");
    sb.append("# This file was generated by the app.\n\n");

    for (String cookie : cookies) {
      String[] parts = cookie.trim().split("=", 2);
      if (parts.length == 2) {
        String name = parts[0].trim();
        String value = parts[1].trim();
        sb.append(domain).append("\tFALSE\t")
            .append(path).append("\t")
            .append(secure).append("\t")
            .append(expiry).append("\t")
            .append(name).append("\t")
            .append(value).append("\n");
      }
    }
    return sb.toString();
  }

  /**
   * Retrieves the video resolution (width and height) from a video file URL.
   * This method uses {@link MediaMetadataRetriever} to extract the video dimensions
   * metadata from the video file at the specified URL. The resolution is returned
   * as a {@link Pair} containing width and height in pixels.
   *
   * <p>If the video file cannot be accessed or the metadata cannot be extracted,
   * the method returns {@code null}. The retriever is properly released after use
   * to free native resources.
   *
   * @param videoUrl The URL or file path of the video to analyze.
   * @return A {@link Pair} containing (width, height) in pixels, or {@code null}
   * if the resolution cannot be determined.
   * @see MediaMetadataRetriever#extractMetadata(int)
   * @see MediaMetadataRetriever#METADATA_KEY_VIDEO_WIDTH
   * @see MediaMetadataRetriever#METADATA_KEY_VIDEO_HEIGHT
   */
  public static Pair<Integer, Integer> getVideoResolutionFromUrl(String videoUrl) {
    try (MediaMetadataRetriever retriever = new MediaMetadataRetriever()) {
      retriever.setDataSource(videoUrl, new HashMap<>());
      int metadataKeyVideoWidth = MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH;
      int metadataKeyVideoHeight = MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT;

      String widthStr = retriever.extractMetadata(metadataKeyVideoWidth);
      String heightStr = retriever.extractMetadata(metadataKeyVideoHeight);
      try {retriever.release();} catch (Exception ignored) {}

      if (widthStr != null && heightStr != null) {
        int width = Integer.parseInt(widthStr);
        int height = Integer.parseInt(heightStr);
        logger.debug("Video resolution for " + videoUrl +
            ": " + width + "x" + height);
        return new Pair<>(width, height);
      }
    } catch (Exception error) {
      logger.error("Error extracting video resolution: " + error.getMessage(), error);
    }
    return null;
  }

  /**
   * Retrieves the duration of a video file in milliseconds from the specified URL.
   * This method uses {@link MediaMetadataRetriever} to extract the duration metadata
   * from the video file. The duration is returned in milliseconds, or 0L if the
   * duration cannot be determined.
   *
   * <p>The retriever is properly released after use to free native resources.
   *
   * @param videoUrl The URL or file path of the video to analyze.
   * @return The video duration in milliseconds, or 0L if the duration cannot
   * be determined.
   * @see MediaMetadataRetriever#extractMetadata(int)
   * @see MediaMetadataRetriever#METADATA_KEY_DURATION
   */
  public static long getVideoDurationFromUrl(String videoUrl) {
    try (MediaMetadataRetriever retriever = new MediaMetadataRetriever()) {
      retriever.setDataSource(videoUrl, new HashMap<>());
      int metadataKeyDuration = MediaMetadataRetriever.METADATA_KEY_DURATION;
      String durationStr = retriever.extractMetadata(metadataKeyDuration);
      long durationMs = (durationStr != null) ? Long.parseLong(durationStr) : 0L;
      logger.debug("Video duration extracted: " + durationMs + "ms");
      try {retriever.release();} catch (Exception ignored) {}
      return durationMs;
    } catch (Exception e) {
      logger.error("Error extracting video duration: " + e.getMessage(), e);
      return 0L;
    }
  }
}
