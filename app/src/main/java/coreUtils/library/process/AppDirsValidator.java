package coreUtils.library.process;

import com.tubeaio.R;

import java.io.File;

import javax.annotation.Nullable;

import coreUtils.library.storage.FileStorageUtility;
import coreUtils.library.strings.StringHelper;

public final class AppDirsValidator {
  private static final LoggerUtils logger = LoggerUtils.from(AppDirsValidator.class);
  private static final ThreadTask<Boolean, Boolean> validatorTask = new ThreadTask<>();

  private AppDirsValidator() {}

  public static void performValidation() {
    validatorTask.setBackgroundTask(progressCallback -> {
      logger.debug("Performing app dirs validation");

      File publicDownloadFolder = FileStorageUtility.getPublicDownloadFolder();
      String storageRoot = publicDownloadFolder.getAbsolutePath();
      logger.debug("Getting device public download path: " + storageRoot);

      if (storageRoot.isEmpty()) {
        logger.error("Failed to get device public download path");
        return false;
      }

      String subfolderName = StringHelper.getText(R.string.dl_folder);
      String input = storageRoot + "/" + subfolderName;
      String rootAppDirPath = StringHelper.removeDuplicateSlashes(input);

      File rootAppDir = new File(rootAppDirPath);
      boolean rootValid;

      if (rootAppDir.exists()) {
        rootValid = rootAppDir.isDirectory();
        logger.debug("Root folder already exists");

      } else {
        rootValid = rootAppDir.mkdirs();
        logger.debug("Root folder created: " + rootValid);
      }

      if (!rootValid) {
        logger.error("Failed to create root app directory");
        return false;
      }

      String[] subFolders = {
          StringHelper.getText(R.string.folder_archives),
          StringHelper.getText(R.string.folder_sounds),
          StringHelper.getText(R.string.folder_videos),
          StringHelper.getText(R.string.folder_images),
          StringHelper.getText(R.string.folder_programs),
          StringHelper.getText(R.string.folder_docs),
          StringHelper.getText(R.string.folder_others)
      };

      boolean allSubFoldersValid = true;
      for (String folderName : subFolders) {
        File subDir = new File(rootAppDir, folderName);
        boolean valid;

        if (subDir.exists()) {
          valid = subDir.isDirectory();
          logger.debug("Subfolder already exists: " + folderName);

        } else {
          valid = subDir.mkdirs();
          logger.debug("Created subfolder: " + folderName + " = " + valid);
        }

        if (!valid) {
          logger.error("Failed to validate subfolder: " + folderName);
          allSubFoldersValid = false;
        }
      }

      return allSubFoldersValid;
    });

    validatorTask.setResultTask(result ->
        logger.debug("App dirs validation result: " + result));

    validatorTask.start();
  }

  public static File getPublicDownloadDir() {
    return FileStorageUtility.getPublicDownloadFolder();
  }

  @Nullable
  public static File getApplicationDirectory() {
    File publicDownloadFolder = FileStorageUtility.getPublicDownloadFolder();
    String storageRoot = publicDownloadFolder.getAbsolutePath();
    logger.debug("Getting device public download path: " + storageRoot);

    if (storageRoot.isEmpty()) {
      logger.error("Failed to get device public download path");
      return null;
    }

    String subfolderName = StringHelper.getText(R.string.dl_folder);
    String input = storageRoot + "/" + subfolderName;
    String rootAppDirPath = StringHelper.removeDuplicateSlashes(input);
    return new File(rootAppDirPath);
  }
}
