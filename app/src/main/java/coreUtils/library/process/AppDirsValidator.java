package coreUtils.library.process;

import static coreUtils.library.strings.StringHelper.removeDuplicateSlashes;

import com.nextgen.R;

import java.io.File;

import javax.annotation.Nullable;

import coreUtils.library.storage.FileStorageUtility;
import coreUtils.library.strings.StringHelper;

/**
 * Utility class for validating and creating the application's directory structure
 * within the public download folder. This class ensures that the app's root
 * directory and all required subfolders exist before any file operations are
 * performed.
 *
 * <p>The directory structure is organized as:
 * {@code /storage/emulated/0/Download/AppFolderName/}
 * with subfolders for archives, sounds, videos, images, programs, documents,
 * and others. Validation runs asynchronously on a background thread via
 * ThreadTask to avoid blocking the UI thread during directory creation.
 *
 * <p>All directory paths are normalized by removing duplicate slashes. The
 * method logs all validation steps and errors for debugging purposes.
 *
 * @see #performValidation()
 * @see #getApplicationDirectory()
 * @see FileStorageUtility
 */
public final class AppDirsValidator {
  private static final LoggerUtils logger = LoggerUtils.from(AppDirsValidator.class);
  private static final ThreadTask<Boolean, Boolean> validatorTask = new ThreadTask<>();

  private AppDirsValidator() {}

  /**
   * Validates and creates the application's complete directory structure asynchronously.
   * This method ensures that the app's root folder and all required subfolders exist
   * within the public download directory. If any folder is missing, it is created
   * automatically. The validation runs on a background thread via {@link ThreadTask}
   * to avoid blocking the UI thread.
   *
   * <p>The directory structure includes:
   * {@code /storage/emulated/0/Download/AppFolderName/}
   * with subfolders for archives, sounds, videos, images, programs, documents, and others.
   *
   * <p>Validation steps: retrieve the public download folder path and construct the
   * root app directory path while removing duplicate slashes. Check if the root
   * directory exists; if not, create it. Then iterate through all required subfolders
   * and create any that are missing. Log each step and return true only if all
   * directories are successfully validated or created.
   *
   * @see FileStorageUtility#getPublicDownloadFolder()
   * @see ThreadTask
   */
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
      String rootAppDirPath = removeDuplicateSlashes(storageRoot + "/" + subfolderName);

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

  /**
   * Returns the public download directory of the device.
   * This method delegates to {@link FileStorageUtility#getPublicDownloadFolder()}
   * to obtain the standard system download folder.
   *
   * @return The public download directory as a {@link File}.
   * @see FileStorageUtility#getPublicDownloadFolder()
   */
  public static File getPublicDownloadDir() {
    return FileStorageUtility.getPublicDownloadFolder();
  }

  /**
   * Retrieves the application's main directory within the public download folder.
   * This method constructs a subdirectory path using the app's folder name from
   * string resources and ensures the path does not contain duplicate slashes.
   *
   * <p>The directory path is formatted as:
   * {@code /storage/emulated/0/Download/AppFolderName}
   *
   * <p>If the storage root path is empty or cannot be determined, this method
   * returns {@code null}.
   *
   * @return The application directory {@link File}, or {@code null} if the
   * storage root cannot be resolved.
   * @see FileStorageUtility#getPublicDownloadFolder()
   * @see StringHelper#getText(int)
   */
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
    String rootAppDirPath = removeDuplicateSlashes(storageRoot + "/" + subfolderName);
    return new File(rootAppDirPath);
  }
}
