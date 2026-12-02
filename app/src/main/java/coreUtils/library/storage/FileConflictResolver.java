package coreUtils.library.storage;

import androidx.annotation.NonNull;

import java.io.File;

import coreUtils.library.process.LoggerUtils;

public final class FileConflictResolver {

  private static final LoggerUtils logger = LoggerUtils.from(FileConflictResolver.class);

  @NonNull
  public static File uniqueFile(@NonNull File directory,
                                @NonNull String fileName) {
    logger.debug("uniqueFile", "Resolving unique file for: " + fileName);
    String sanitized = FileStorageUtility.sanitizeFileNameNormal(fileName);
    File candidate = new File(directory, sanitized);
    if (!candidate.exists()) return candidate;
    String base = FileStorageUtility.getFileNameWithoutExtension(sanitized);
    String ext = FileStorageUtility.getFileExtension(sanitized);
    int index = 1;
    while (candidate.exists()) {
      String name = base + "_" + index + (ext == null ? "" : "." + ext);
      candidate = new File(directory, name);
      index++;
    }
    return candidate;
  }

  @NonNull
  public static String uniqueName(@NonNull File directory,
                                  @NonNull String fileName) {
    return uniqueFile(directory, fileName).getName();
  }
}
