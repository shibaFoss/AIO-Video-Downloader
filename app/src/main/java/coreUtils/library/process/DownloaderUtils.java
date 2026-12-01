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

public final class DownloaderUtils {

  private static final LoggerUtils logger = LoggerUtils.from(DownloaderUtils.class);
  private static final DecimalFormat decimalFormat = new DecimalFormat("##.##");

  private DownloaderUtils() {}

  public static String getFormattedPercentage(DownloadInfo downloadInfo) {
    return decimalFormat.format(downloadInfo.progressPercentage);
  }

  public static String getFormatted(double input) {
    return decimalFormat.format(input);
  }

  public static String getFormatted(float input) {
    return decimalFormat.format(input);
  }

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

  public static String getHumanReadableFormat(long fileSizeInByte) {
    if (fileSizeInByte < 1024) return fileSizeInByte + " B";
    int exp = (int) (Math.log(fileSizeInByte) / Math.log(1024));
    char pre = "KMGTPE".charAt(exp - 1);
    return String.format(Locale.US, "%.1f %sB",
        fileSizeInByte / Math.pow(1024, exp), pre);
  }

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
