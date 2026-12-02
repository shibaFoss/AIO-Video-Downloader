package coreUtils.library.storage;

import androidx.annotation.NonNull;

import java.io.File;
import java.io.IOException;

import coreUtils.library.io.IoUtility;
import coreUtils.library.process.LoggerUtils;

public final class FileOperations {

  private static final LoggerUtils logger = LoggerUtils.from(FileOperations.class);

  private FileOperations() {}

  public static boolean copy(@NonNull File src,
                             @NonNull File dst) {
    try {
      if (src.isDirectory()) return copyDirectory(src, dst);
      IoUtility.copyFile(src, dst);
      return true;
    } catch (IOException error) {
      logger.error("copy failed", error);
      return false;
    }
  }

  private static boolean copyDirectory(@NonNull File src,
                                       @NonNull File dst) throws IOException {
    if (!dst.exists() && !dst.mkdirs()) return false;
    File[] children = src.listFiles();
    if (children == null) return true;
    for (File child : children) {
      File target = new File(dst, child.getName());
      if (child.isDirectory()) {
        if (!copyDirectory(child, target)) return false;
      } else {
        IoUtility.copyFile(child, target);
      }
    }
    return true;
  }

  public static boolean move(@NonNull File src,
                             @NonNull File dst) {
    if (src.renameTo(dst)) return true;
    if (copy(src, dst)) return IoUtility.deleteRecursively(src);
    return false;
  }

  public static boolean rename(@NonNull File file,
                               @NonNull String newName) {
    File target = new File(file.getParentFile(), newName);
    return file.renameTo(target);
  }

  public static boolean delete(@NonNull File file) {
    return IoUtility.deleteRecursively(file);
  }
}
