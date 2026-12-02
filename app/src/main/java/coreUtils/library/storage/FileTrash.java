package coreUtils.library.storage;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;
import java.io.IOException;

import coreUtils.library.io.IoUtility;
import coreUtils.library.process.LoggerUtils;

public final class FileTrash {

  private static final LoggerUtils logger = LoggerUtils.from(FileTrash.class);

  @NonNull private final File trashDir;

  public FileTrash(@NonNull File trashDir) {
    this.trashDir = trashDir;
    if (!trashDir.exists()) trashDir.mkdirs();
  }

  @Nullable
  public File moveToTrash(@NonNull File file) {
    if (!file.exists()) return null;
    try {
      File target = FileConflictResolver.uniqueFile(trashDir, file.getName());
      if (file.renameTo(target)) return target;
      IoUtility.copyFile(file, target);
      if (IoUtility.deleteRecursively(file)) return target;
    } catch (IOException | RuntimeException error) {
      logger.error("moveToTrash failed", error);
    }
    return null;
  }

  public boolean restore(@NonNull File trashed,
                         @NonNull File originalTarget) {
    try {
      if (trashed.renameTo(originalTarget)) return true;
      IoUtility.copyFile(trashed, originalTarget);
      return IoUtility.deleteRecursively(trashed);
    } catch (IOException error) {
      logger.error("restore failed", error);
      return false;
    }
  }

  public boolean empty() {
    return IoUtility.deleteRecursively(trashDir) && trashDir.mkdirs();
  }
}
