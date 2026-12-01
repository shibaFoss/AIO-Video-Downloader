package coreUtils.library.storage;

import static android.content.Intent.ACTION_VIEW;
import static android.content.Intent.FLAG_ACTIVITY_NEW_TASK;
import static android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION;

import android.Manifest;
import android.app.Activity;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Environment;
import android.os.StatFs;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.webkit.MimeTypeMap;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.documentfile.provider.DocumentFile;

import com.nextgen.R;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.DecimalFormat;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import coreUtils.base.BaseApplication;
import coreUtils.library.process.LoggerUtils;
import coreUtils.library.strings.StringHelper;

/**
 * Utility class providing comprehensive file and storage operations for the
 * application. This class offers methods for file management, storage access,
 * file type detection, URI handling, and system integration with the Storage
 * Access Framework and MediaStore.
 *
 * <p>Core features include file size formatting, storage space queries,
 * file extension and MIME type detection, file type classification,
 * filename sanitization and validation, internal storage read/write operations,
 * URI handling, Content-Disposition header parsing, MediaStore scanning,
 * APK installation, and storage permission checks.
 *
 * <p>All methods are static and thread-safe. File operations should be
 * performed on background threads to avoid blocking the UI.
 *
 * @see File
 * @see DocumentFile
 * @see Environment
 * @see MediaScannerConnection
 */
public final class FileStorageUtility {

  private static final LoggerUtils logger = LoggerUtils.from(FileStorageUtility.class);
  private static final long ONE_KB = 1024;
  private static final long ONE_MB = ONE_KB * 1024;
  private static final long ONE_GB = ONE_MB * 1024;

  private FileStorageUtility() {}

  /**
   * Returns the application's internal data directory. This directory is private
   * to the application and is automatically removed when the app is uninstalled.
   * It is suitable for storing sensitive data that should not be accessible to
   * other applications or the user.
   *
   * <p>The returned directory is located at:
   * {@code /data/data/{package_name}/files/}
   *
   * @return The internal files directory as a {@link File} object.
   * @see Context#getFilesDir()
   */
  public static File getInternalDataFolder() {
    return BaseApplication.getInstance().getFilesDir();
  }

  /**
   * Returns the public download directory for the device. This directory is
   * typically located at /storage/emulated/0/Download/ and is accessible to
   * all applications with storage permissions.
   *
   * @return The {@link File} object representing the public download folder.
   * @see Environment#getExternalStoragePublicDirectory(String)
   */
  public static File getPublicDownloadFolder() {
    String directoryDownloads = Environment.DIRECTORY_DOWNLOADS;
    return Environment.getExternalStoragePublicDirectory(directoryDownloads);
  }

  /**
   * Opens the system settings screen for managing all files access permissions.
   * This method attempts to open the app-specific ALL_FILES_ACCESS permission
   * screen. If that fails, it falls back to the general application details
   * settings screen.
   *
   * <p>This method requires the MANAGE_EXTERNAL_STORAGE permission to be
   * declared in the manifest.
   *
   * @param context The context used to start the settings activity.
   * @see Settings#ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION
   * @see Settings#ACTION_APPLICATION_DETAILS_SETTINGS
   */
  public static void openAllFilesAccessSettings(Context context) {
    try {
      Intent intent;
      intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
      intent.setData(Uri.parse("package:" + context.getPackageName()));
      intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      context.startActivity(intent);

    } catch (Exception error) {
      logger.error("Error opening all files access settings", error);
      try {
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        intent.setData(Uri.parse("package:" + context.getPackageName()));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(intent);
      } catch (Exception exception) {
        logger.error("Error opening application details settings", exception);
      }
    }
  }

  /**
   * Opens an APK file for installation using the system package installer.
   * This method uses a {@link FileProvider} to grant read access to the APK
   * file, allowing the installer to read the file from external storage.
   *
   * <p>The provider authority must be declared in the manifest with a
   * corresponding file_paths.xml configuration.
   *
   * @param context The context used to start the installation intent.
   * @param apkFile The APK file to install.
   * @see FileProvider#getUriForFile(Context, String, File)
   * @see Intent#ACTION_VIEW
   */
  public static void openApkFile(Context context, File apkFile) {
    try {
      String authority = context.getPackageName() + ".provider";
      Uri apkUri = FileProvider.getUriForFile(context, authority, apkFile);
      Intent intent = new Intent(ACTION_VIEW);
      intent.setDataAndType(apkUri, "application/vnd.android.package-archive");
      intent.addFlags(FLAG_GRANT_READ_URI_PERMISSION | FLAG_ACTIVITY_NEW_TASK);
      context.startActivity(intent);
    } catch (Exception error) {
      logger.error("Error opening APK file", error);
    }
  }

  /**
   * Checks whether the application has been granted full file system access
   * via the MANAGE_EXTERNAL_STORAGE permission. On Android 11 (API 30) and
   * above, this permission is required for broad access to files on external
   * storage.
   *
   * @param context The application context.
   * @return {@code true} if full file system access is granted,
   * {@code false} otherwise.
   * @see Environment#isExternalStorageManager()
   */
  public static boolean hasFullFileSystemAccess(Context context) {
    return Environment.isExternalStorageManager();
  }

  /**
   * Adds a file to the Android system media store by scanning it via
   * {@link MediaScannerConnection}. This makes the file visible in system
   * gallery apps, music players, and other media applications.
   *
   * <p>The scan is performed asynchronously, and the provided callback is
   * invoked when the scan completes. If the file is null or does not exist,
   * the method returns without performing the scan.
   *
   * @param file              The file to add to the media store.
   * @param mediaScanCallback Callback to receive the scan result. May be null.
   */
  public static void addToMediaStore(File file, MediaScanCallback mediaScanCallback) {
    try {
      if (file == null || !file.exists()) return;
      MediaScannerConnection.scanFile(
          BaseApplication.getInstance(),
          new String[]{file.getAbsolutePath()},
          null,
          (path, uri) -> {
            if (mediaScanCallback != null) {
              mediaScanCallback.onCompleted(path, uri);
            }
          }
      );
    } catch (Exception error) {
      logger.error("Error adding file to media store", error);
    }
  }

  /**
   * Extracts the filename from a Content-Disposition header string. This method
   * uses a regular expression to find the filename parameter, which may be
   * enclosed in single or double quotes.
   *
   * <p>Example header: "attachment; filename=\"document.pdf\"" → "document.pdf"
   *
   * @param contentDisposition The Content-Disposition header value. May be null.
   * @return The extracted filename, or {@code null} if the header is null,
   * empty, or does not contain a filename parameter.
   */
  @Nullable
  public static String parseHeaderFileName(@Nullable String contentDisposition) {
    try {
      if (contentDisposition == null || contentDisposition.isEmpty()) return null;
      Pattern pattern = Pattern.compile("(?i)filename=[\"']?([^\";]+)");
      Matcher matcher = pattern.matcher(contentDisposition);
      if (matcher.find()) {
        return matcher.group(1);
      } else {
        return null;
      }
    } catch (Exception error) {
      logger.error("Error extracting file name from content disposition", error);
      return null;
    }
  }

  /**
   * Decodes a URL-encoded filename using UTF-8 encoding. This method wraps
   * {@link URLDecoder#decode(String, String)} to decode percent-encoded characters
   * in filenames obtained from URLs or Content-Disposition headers.
   *
   * <p>Example: "file%20name.txt" → "file name.txt"
   *
   * @param encodedString The URL-encoded filename string.
   * @return The decoded filename, or the original encoded string if decoding fails.
   * @see URLDecoder#decode(String, String)
   */
  public static String decodeURLFileName(String encodedString) {
    try {
      return URLDecoder.decode(encodedString, StandardCharsets.UTF_8);
    } catch (Exception error) {
      logger.error("Error decoding URL file name", error);
      return encodedString;
    }
  }

  /**
   * Extracts the display name of a file from a content URI or file URI. For
   * content URIs (e.g., from Storage Access Framework), the method queries the
   * content resolver for the {@link OpenableColumns#DISPLAY_NAME}. For file URIs,
   * it extracts the filename from the path.
   *
   * <p>This method handles both {@code content://} and {@code file://} URI schemes.
   *
   * @param context The application context used to access the content resolver.
   * @param uri     The URI to extract the filename from.
   * @return The filename as a string, or {@code null} if the name cannot be
   * determined or an error occurs.
   * @see ContentResolver#query(Uri, String[], String, String[], String)
   * @see OpenableColumns#DISPLAY_NAME
   */
  @Nullable
  public static String getFileNameFromUri(Context context, Uri uri) {
    try {
      String fileName = null;
      if ("content".equals(uri.getScheme())) {
        Cursor cursor = context.getContentResolver()
            .query(uri, null, null, null, null);

        if (cursor != null) {
          try {
            if (cursor.moveToFirst()) {
              String displayName = OpenableColumns.DISPLAY_NAME;
              int nameIndex = cursor.getColumnIndex(displayName);
              if (nameIndex != -1) fileName = cursor.getString(nameIndex);
            }
          } finally {
            cursor.close();
          }
        }
      } else if ("file".equals(uri.getScheme())) {
        String path = uri.getPath();
        if (path != null) {
          fileName = new File(path).getName();
        }
      }

      return fileName;

    } catch (Exception error) {
      logger.error("Error getting file name from URI", error);
      return null;
    }
  }

  /**
   * Converts a URI to a {@link File} object. This method works for file URIs
   * ({@code file://}) by extracting the path component. For content URIs,
   * this method will not work as expected; use {@link #getFileNameFromUri(Context, Uri)}
   * instead.
   *
   * @param uri The URI to convert to a File.
   * @return The {@link File} object, or {@code null} if the URI path is null
   * or an error occurs.
   */
  @Nullable
  public static File getFileFromUri(Uri uri) {
    try {
      String filePath = uri.getPath();
      if (filePath != null) {
        return new File(filePath);
      } else {
        return null;
      }
    } catch (Exception error) {
      logger.error("Error getting file from URI", error);
      return null;
    }
  }

  /**
   * Saves a string as a UTF-8 encoded file in the application's internal storage
   * directory. This method uses {@link Context#openFileOutput(String, int)} with
   * {@link Context#MODE_PRIVATE} to create a file private to the application.
   *
   * <p>The file will be stored in the app's internal storage and will be removed
   * when the app is uninstalled.
   *
   * @param fileName    The name of the file to create in internal storage.
   * @param fileContent The string content to write to the file.
   * @return {@code true} if the file was successfully written, {@code false} otherwise.
   * @see Context#openFileOutput(String, int)
   */
  public static boolean saveStringToInternalStorage(String fileName, String fileContent) {
    Context context = BaseApplication.getInstance();
    try (FileOutputStream outputStream =
             context.openFileOutput(fileName, Context.MODE_PRIVATE)) {
      outputStream.write(fileContent.getBytes(StandardCharsets.UTF_8));
      outputStream.close();
      return true;
    } catch (Exception error) {
      logger.error("Error saving string to internal storage", error);
      return false;
    }
  }

  /**
   * Saves a string as a UTF-8 encoded file to the specified location in the
   * file system. This overload accepts a {@link File} object, allowing the caller
   * to specify the exact file path, including external storage or cache directories.
   *
   * @param targetFile  The destination file to write to.
   * @param fileContent The string content to write to the file.
   * @return {@code true} if the file was successfully written, {@code false} otherwise.
   * @see FileOutputStream
   */
  public static boolean saveStringToInternalStorage(File targetFile, String fileContent) {
    Context context = BaseApplication.getInstance();
    try (FileOutputStream outputStream = new FileOutputStream(targetFile)) {
      outputStream.write(fileContent.getBytes(StandardCharsets.UTF_8));
      outputStream.close();
      return true;
    } catch (Exception error) {
      logger.error("Error saving string to internal storage", error);
      return false;
    }
  }

  /**
   * Reads the contents of a file from the application's internal storage
   * directory and returns it as a UTF-8 encoded string. This method uses
   * {@link Context#openFileInput(String)} to access the internal file.
   *
   * <p>The file is read in chunks of 4KB to efficiently handle various file sizes.
   * The entire file content is accumulated in a {@link ByteArrayOutputStream}.
   *
   * @param fileName The name of the file to read from internal storage.
   * @return The file content as a UTF-8 string, or {@code null} if the file
   * does not exist or an error occurs.
   * @see Context#openFileInput(String)
   */
  @Nullable
  public static String readStringFromInternalStorage(String fileName) {
    Context context = BaseApplication.getInstance();

    try (FileInputStream inputStream = context.openFileInput(fileName);
         ByteArrayOutputStream result = new ByteArrayOutputStream()) {

      byte[] buffer = new byte[4096];
      int length;

      while ((length = inputStream.read(buffer)) != -1) {
        result.write(buffer, 0, length);
      }

      String charsetName = String.valueOf(StandardCharsets.UTF_8.name());
      return result.toString(charsetName);

    } catch (Exception error) {
      logger.error("Error reading string from internal storage", error);
      return null;
    }
  }

  /**
   * Sanitizes a filename by removing or replacing all characters except
   * alphanumeric characters, parentheses, brackets, underscores, dots, and
   * hyphens. This is a more aggressive sanitization than
   * {@link #sanitizeFileNameNormal(String)} and is suitable for ensuring
   * maximum file system compatibility.
   *
   * <p>Allowed characters: A-Z, a-z, 0-9, (), @, [], ., -, _
   * All other characters are replaced with underscores, and consecutive
   * underscores and spaces are consolidated.
   *
   * @param fileName The raw filename to sanitize.
   * @return A sanitized filename containing only safe characters.
   */
  public static String sanitizeFileNameExtreme(String fileName) {
    return fileName
        .replaceAll("[^a-zA-Z0-9()@\\[\\]_.-]", "_")
        .replace(" ", "_")
        .replace("___", "_")
        .replace("__", "_");
  }

  /**
   * Sanitizes a filename by replacing invalid characters with underscores and
   * cleaning up the resulting string. This method removes or replaces characters
   * that are not allowed in filenames on most file systems, including:
   * <ul>
   * <li>Control characters (0x00-0x1F, 0x7F)</li>
   * <li>Reserved characters: \ / : * ? " < > |</li>
   * <li>Trailing dots</li>
   * <li>Consecutive underscores and spaces</li>
   * </ul>
   *
   * @param fileName The raw filename to sanitize.
   * @return A sanitized filename safe for use in file systems.
   */
  public static String sanitizeFileNameNormal(String fileName) {
    return fileName
        .replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}\\x00-\\x1F\\x7F]", "_")
        .replaceAll("\\.+$", "")
        .trim()
        .replaceAll("_+", "_")
        .replace(" ", "_")
        .replace("___", "_")
        .replace("__", "_");
  }

  /**
   * Determines whether the app is permitted to install packages from unknown sources.
   * This method delegates to {@link PackageManager#canRequestPackageInstalls()}
   * and reflects the user's current grant state for the
   * {@link Manifest.permission#REQUEST_INSTALL_PACKAGES} permission.
   *
   * <p><strong>Usage pattern:</strong>
   * Always invoke this method before attempting an APK installation. If {@code false},
   * call {@link #requestForInstallPackages()} to redirect the user to the system
   * settings screen. The permission state may change when the user returns to the
   * app, so re-check in {@link Activity#onResume()} after the intent.
   *
   * @return {@code true} if the app can request package installs, {@code false} otherwise.
   * @see #requestForInstallPackages()
   * @see Manifest.permission#REQUEST_INSTALL_PACKAGES
   */
  public static boolean isInstallPackagesAllowed(@NonNull Context context) {
    return context.getPackageManager().canRequestPackageInstalls();
  }

  /**
   * Launches the system settings screen that allows the user to grant the
   * {@link Manifest.permission#REQUEST_INSTALL_PACKAGES} permission.
   * The intent is constructed with a {@code package} URI scheme pointing to this
   * app's package name, ensuring the settings UI opens directly on the correct
   * management page rather than showing a generic list of apps.
   *
   * <p><strong>Expected workflow:</strong>
   * Call this method only after {@link #isInstallPackagesAllowed()} returns {@code false}.
   * The user's selection is not delivered via {@code onActivityResult()}. Instead,
   * override {@link Activity#onResume()} and re-check
   * {@link #isInstallPackagesAllowed()} to determine if the permission was granted.
   *
   * @see Settings#ACTION_MANAGE_UNKNOWN_APP_SOURCES
   * @see #isInstallPackagesAllowed()
   */
  public static void requestForInstallPackages(@NonNull Activity activity) {
    Uri packageUri = Uri.parse("package:" + activity.getPackageName());
    Intent intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, packageUri);
    activity.startActivity(intent);
  }

  /**
   * Determines whether the app has been granted full file system access via the
   * {@link Manifest.permission#MANAGE_EXTERNAL_STORAGE} permission. This method
   * delegates to {@link FileStorageUtility#hasFullFileSystemAccess(Context)} for the
   * actual permission verification logic.
   *
   * <p><strong>Use case:</strong>
   * Full file system access (also known as "All Files Access") allows the app to read
   * and write all files on external storage, including those belonging to other apps.
   * This permission is required on Android 11 (API 30) and higher for file management,
   * antivirus, or backup operations that cannot be accomplished using scoped storage.
   *
   * @return {@code true} if the app has full file system access, {@code false} otherwise.
   * @see #requestForAllFilesAccess()
   * @see Environment#isExternalStorageManager()
   * @see FileStorageUtility#hasFullFileSystemAccess(Context)
   */
  public static boolean isAllFilesAccessAllowed() {
    Context applicationContext = BaseApplication.getInstance();
    return FileStorageUtility.hasFullFileSystemAccess(applicationContext);
  }

  /**
   * Requests the MANAGE_EXTERNAL_STORAGE permission, which grants broad access to all
   * files on shared external storage. This method first attempts to launch the
   * platform's settings page for the app-specific "All Files Access" permission using
   * {@link Settings#ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION}.
   *
   * <p><strong>Fallback behavior:</strong>
   * If the specific intent fails (e.g., on older Android versions or custom ROMs),
   * the method catches the exception and falls back to the generic intent
   * {@link Settings#ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION}.
   * The fallback intent does not pre-fill the package name, requiring the user to
   * manually locate this app in the settings UI.
   *
   * @see #isAllFilesAccessAllowed()
   * @see Settings#ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION
   */
  public static void requestForAllFilesAccess(@NonNull Activity activity) {
    try {
      Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
      intent.addCategory("android.intent.category.DEFAULT");
      intent.setData(Uri.parse(String.format("package:%s", activity.getPackageName())));
      activity.startActivity(intent);
    } catch (Exception error) {
      logger.error("Error requesting all file access: ", error);
      Intent intent = new Intent();
      intent.setAction(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION);
      activity.startActivity(intent);
    }
  }

  /**
   * Validates whether a filename is acceptable by attempting to create and
   * delete a temporary file in the internal data directory. This method performs
   * a real file system check to ensure the filename does not contain invalid
   * characters or patterns.
   *
   * @param fileName The filename to validate.
   * @return {@code true} if the filename is valid and can be used to create a file,
   * {@code false} otherwise.
   */
  public static boolean isFileNameValid(String fileName) {
    try {
      File directory = getInternalDataFolder();
      File tempFile = new File(directory, fileName);
      boolean isNewlyCreated = tempFile.createNewFile();

      if (isNewlyCreated) {
        return tempFile.delete();
      } else {
        return false;
      }
    } catch (Exception error) {
      logger.error("Error checking file name validity", error);
      return false;
    }
  }

  /**
   * Checks whether a DocumentFile is writable. This method delegates to
   * {@link DocumentFile#canWrite()} to determine write permissions.
   *
   * @param file The DocumentFile to check.
   * @return {@code true} if the file is writable, {@code false} otherwise.
   */
  public static boolean isWritableFile(@NonNull DocumentFile file) {
    return file.canWrite();
  }

  /**
   * Tests whether the application has write access to a folder by attempting
   * to create, write to, and delete a temporary test file. This method uses
   * the Storage Access Framework to perform the test.
   *
   * @param folder The folder to test write access for. May be null.
   * @return {@code true} if write access is available, {@code false} otherwise.
   */
  public static boolean hasWriteAccess(@Nullable DocumentFile folder) {
    if (folder == null) return false;
    try {
      DocumentFile tempFile = folder.createFile("text/plain", "temp_check_file.txt");
      if (tempFile != null) {
        OutputStream stream = BaseApplication.getInstance()
            .getContentResolver()
            .openOutputStream(tempFile.getUri());
        if (stream != null) {
          try (stream) {
            byte[] bytes = "test".getBytes(StandardCharsets.UTF_8);
            stream.write(bytes);
            stream.flush();
          }
        }
        tempFile.delete();
        return true;
      } else {
        return false;
      }
    } catch (Exception error) {
      logger.error("Error checking write access", error);
      return false;
    }
  }

  /**
   * Writes a placeholder file with the specified size by writing a byte array of
   * zeros to the given DocumentFile. This method is useful for reserving space
   * or creating dummy files for testing purposes.
   *
   * <p>The entire file content is written as a single byte array of zeros,
   * which may be memory-intensive for large files. For large file sizes,
   * consider streaming writes instead.
   *
   * @param context  The application context used to access the content resolver.
   * @param file     The DocumentFile to write to.
   * @param fileSize The desired file size in bytes.
   * @return {@code true} if the file was successfully written, {@code false} otherwise.
   */
  public static boolean writeEmptyFile(Context context, DocumentFile file, long fileSize) {
    try {
      ContentResolver resolver = context.getContentResolver();
      OutputStream outputStream = resolver.openOutputStream(file.getUri());

      if (outputStream != null) {
        try {
          byte[] placeholder = new byte[(int) fileSize];
          outputStream.write(placeholder);
          outputStream.flush();
        } finally {
          outputStream.close();
        }
      }

      return true;
    } catch (Exception error) {
      logger.error("Error writing empty file", error);
      return false;
    }
  }

  /**
   * Generates a unique filename for a file within the specified directory by
   * adding a numeric prefix if a file with the same name already exists. This
   * method first sanitizes the original filename, then checks for existing files
   * and increments the prefix until a unique name is found.
   *
   * <p>Example: If "file.txt" exists, the method returns "1_file.txt", then
   * "2_file.txt", and so on for subsequent calls.
   *
   * @param fileDirectory    The directory to check for existing files.
   * @param originalFileName The desired filename.
   * @return A unique filename that does not conflict with existing files.
   */
  public static String generateUniqueFileName(DocumentFile fileDirectory,
                                              String originalFileName) {
    String sanitizedFileName = sanitizeFileNameExtreme(originalFileName);
    int index = 1;

    Pattern pattern = Pattern.compile("^(\\d+)_");
    while (fileDirectory.findFile(sanitizedFileName) != null) {
      Matcher matcher = pattern.matcher(sanitizedFileName);
      if (matcher.find()) {
        int currentIndex = Integer.parseInt(Objects.requireNonNull(matcher.group(1)));
        sanitizedFileName = sanitizedFileName.replaceFirst("^(\\d+)_", "");
        index = currentIndex + 1;
      }

      sanitizedFileName = index + "_" + sanitizedFileName;
      index++;
    }

    return sanitizedFileName;
  }

  /**
   * Searches for a file within the specified directory whose name starts with the
   * given prefix. This method lists all files in the directory and returns the first
   * matching file that is a regular file (not a directory).
   *
   * <p>The comparison is case-sensitive and uses {@link String#startsWith(String)}.
   *
   * @param internalDir The directory to search. Must not be null.
   * @param namePrefix  The prefix to match against filenames.
   * @return The first matching {@link File}, or {@code null} if no match is found
   * or an error occurs.
   */
  @Nullable
  public static File findFileStartingWith(File internalDir, String namePrefix) {
    try {
      File[] files = internalDir.listFiles();
      if (files != null) {
        for (File file : files) {
          boolean matchesPrefix = file.getName().startsWith(namePrefix);
          if (file.isFile() && matchesPrefix) return file;
        }
      }
    } catch (Exception error) {
      logger.error("Error finding file starting with", error);
      return null;
    }
    return null;
  }

  /**
   * Creates a new subdirectory within the specified parent folder using a
   * {@link DocumentFile} provider. This method is typically used with the
   * Storage Access Framework (SAF) to create directories in external storage.
   *
   * @param parentFolder The parent directory in which to create the new folder.
   *                     May be null, in which case the method returns null.
   * @param folderName   The name of the new directory to create.
   * @return The created {@link DocumentFile} representing the new directory,
   * or {@code null} if creation fails or the parent is null.
   * @see DocumentFile#createDirectory(String)
   */
  @Nullable
  public static DocumentFile makeDirectory(@Nullable DocumentFile parentFolder,
                                           String folderName) {
    if (parentFolder == null) return null;
    try {
      return parentFolder.createDirectory(folderName);
    } catch (Exception error) {
      logger.error("Error making directory", error);
      return null;
    }
  }

  /**
   * Retrieves the MIME type for a given filename by examining its file extension.
   * The method first attempts to get the MIME type from the system's
   * {@link MimeTypeMap} singleton. If that fails, it falls back to querying the
   * content resolver with a content URI based on the extension.
   *
   * <p>The extension is converted to lowercase for case-insensitive matching.
   *
   * @param fileName The filename to evaluate. May be null or empty.
   * @return The MIME type string (e.g., "image/png", "video/mp4"), or {@code null}
   * if the extension is unknown or an error occurs.
   * @see MimeTypeMap#getMimeTypeFromExtension(String)
   * @see ContentResolver#getType(Uri)
   */
  @Nullable
  public static String getMimeType(String fileName) {
    try {
      String extension = getFileExtension(fileName);
      if (extension != null) {
        extension = extension.toLowerCase(Locale.getDefault());

        String mimeType = MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(extension);

        if (mimeType != null) return mimeType;
        Uri uri = Uri.parse("content://" + extension);
        return BaseApplication.getInstance()
            .getContentResolver()
            .getType(uri);
      } else {
        return null;
      }

    } catch (Exception error) {
      logger.error("Error getting mime type", error);
      return null;
    }
  }

  /**
   * Extracts the file extension from a filename. The extension is defined as the
   * substring after the last dot in the filename. This method returns null if the
   * filename is null, empty, contains no dot, or ends with a dot.
   *
   * <p>Examples: "document.pdf" → "pdf", "image.jpg" → "jpg"
   *
   * @param fileName The filename to extract the extension from. May be null or empty.
   * @return The file extension string (without the leading dot), or {@code null}
   * if no extension is found.
   */
  @Nullable
  public static String getFileExtension(String fileName) {
    if (fileName == null || fileName.isEmpty()) return null;
    int lastDotIndex = fileName.lastIndexOf('.');
    if (lastDotIndex == -1 ||
        lastDotIndex == fileName.length() - 1) return null;

    String extension = fileName.substring(lastDotIndex + 1);
    return extension.isEmpty() ? null : extension;
  }

  /**
   * Checks whether a {@link DocumentFile} has an extension matching any of the
   * provided extensions. The check is case-insensitive and uses the file's name.
   *
   * @param file       The DocumentFile to check. May be null.
   * @param extensions An array of extension strings (without the leading dot).
   * @return {@code true} if the file's extension matches one of the specified
   * extensions, {@code false} otherwise.
   * @see #endsWithExtension(String, String[])
   */
  public static boolean isFileType(@Nullable DocumentFile file,
                                   String[] extensions) {
    if (file == null || file.getName() == null) return false;
    return endsWithExtension(file.getName(), extensions);
  }

  /**
   * Checks whether a DocumentFile is an audio file based on its extension.
   *
   * @param file The DocumentFile to check. May be null.
   * @return {@code true} if the file is an audio file, {@code false} otherwise.
   * @see FileExtensions#MUSIC_EXTENSIONS
   */
  public static boolean isAudio(DocumentFile file) {
    return isFileType(file, FileExtensions.MUSIC_EXTENSIONS);
  }

  /**
   * Checks whether a DocumentFile is an archive file based on its extension.
   *
   * @param file The DocumentFile to check. May be null.
   * @return {@code true} if the file is an archive, {@code false} otherwise.
   * @see FileExtensions#ARCHIVE_EXTENSIONS
   */
  public static boolean isArchive(DocumentFile file) {
    return isFileType(file, FileExtensions.ARCHIVE_EXTENSIONS);
  }

  /**
   * Checks whether a DocumentFile is a program/executable file based on its extension.
   *
   * @param file The DocumentFile to check. May be null.
   * @return {@code true} if the file is a program, {@code false} otherwise.
   * @see FileExtensions#PROGRAM_EXTENSIONS
   */
  public static boolean isProgram(DocumentFile file) {
    return isFileType(file, FileExtensions.PROGRAM_EXTENSIONS);
  }

  /**
   * Checks whether a DocumentFile is a video file based on its extension.
   *
   * @param file The DocumentFile to check. May be null.
   * @return {@code true} if the file is a video, {@code false} otherwise.
   * @see FileExtensions#VIDEO_EXTENSIONS
   */
  public static boolean isVideo(DocumentFile file) {
    return isFileType(file, FileExtensions.VIDEO_EXTENSIONS);
  }

  /**
   * Checks whether a DocumentFile is a document file based on its extension.
   *
   * @param file The DocumentFile to check. May be null.
   * @return {@code true} if the file is a document, {@code false} otherwise.
   * @see FileExtensions#DOCUMENT_EXTENSIONS
   */
  public static boolean isDocument(DocumentFile file) {
    return isFileType(file, FileExtensions.DOCUMENT_EXTENSIONS);
  }

  /**
   * Checks whether a DocumentFile is an image file based on its extension.
   *
   * @param file The DocumentFile to check. May be null.
   * @return {@code true} if the file is an image, {@code false} otherwise.
   * @see FileExtensions#IMAGE_EXTENSIONS
   */
  public static boolean isImage(DocumentFile file) {
    return isFileType(file, FileExtensions.IMAGE_EXTENSIONS);
  }

  /**
   * Returns the file type category label for a DocumentFile based on its extension.
   * Delegates to {@link #getFileType(String)} using the file's name.
   *
   * @param file The DocumentFile to evaluate. May be null.
   * @return A localized string representing the file type category.
   * @see #getFileType(String)
   */
  public static String getFileType(DocumentFile file) {
    return getFileType(file != null ? file.getName() : null);
  }

  /**
   * Determines the file type category based on the file extension of the given
   * filename. This method checks the filename against known extension lists and
   * returns a localized category label.
   *
   * <p>The category labels are retrieved from string resources and include:
   * "Sounds", "Archives", "Programs", "Videos", "Documents", "Images", or "Others".
   *
   * @param fileName The filename to evaluate. May be null.
   * @return A localized string representing the file type category.
   * @see #isAudioByName(String)
   * @see #isArchiveByName(String)
   * @see #isProgramByName(String)
   * @see #isVideoByName(String)
   * @see #isDocumentByName(String)
   * @see #isImageByName(String)
   */
  public static String getFileType(@Nullable String fileName) {
    if (isAudioByName(fileName)) return StringHelper.getText(R.string.label_sounds);
    if (isArchiveByName(fileName)) return StringHelper.getText(R.string.label_archives);
    if (isProgramByName(fileName)) return StringHelper.getText(R.string.label_programs);
    if (isVideoByName(fileName)) return StringHelper.getText(R.string.label_videos);
    if (isDocumentByName(fileName)) return StringHelper.getText(R.string.label_documents);
    if (isImageByName(fileName)) return StringHelper.getText(R.string.label_images);
    return StringHelper.getText(R.string.label_others);
  }

  /**
   * Checks whether a filename ends with any of the specified extensions. The
   * comparison is case-insensitive and verifies that the filename is not null.
   *
   * <p>This helper method is used by the various file type detection methods
   * to check extension membership.
   *
   * @param fileName   The filename to check. May be null.
   * @param extensions An array of extension strings (without the leading dot).
   * @return {@code true} if the filename ends with one of the extensions,
   * {@code false} otherwise.
   */
  public static boolean endsWithExtension(@Nullable String fileName,
                                          String[] extensions) {
    if (fileName == null) return false;
    String lowerName = fileName.toLowerCase(Locale.getDefault());
    for (String extension : extensions) {
      String lowerCase = extension.toLowerCase(Locale.getDefault());
      if (lowerName.endsWith("." + lowerCase)) return true;
    }
    return false;
  }

  /**
   * Checks whether the given filename has an extension that indicates it is an
   * audio file. The check is case-insensitive and compares against the list of
   * known audio extensions in {@link FileExtensions#MUSIC_EXTENSIONS}.
   *
   * @param name The filename to check. May be null.
   * @return {@code true} if the file extension matches a known audio format,
   * {@code false} otherwise.
   * @see FileExtensions#MUSIC_EXTENSIONS
   */
  public static boolean isAudioByName(@Nullable String name) {
    return endsWithExtension(name, FileExtensions.MUSIC_EXTENSIONS);
  }

  /**
   * Checks whether the given filename has an extension that indicates it is an
   * archive file (e.g., zip, rar, tar). The check is case-insensitive and
   * compares against the list of known archive extensions in
   * {@link FileExtensions#ARCHIVE_EXTENSIONS}.
   *
   * @param name The filename to check. May be null.
   * @return {@code true} if the file extension matches a known archive format,
   * {@code false} otherwise.
   * @see FileExtensions#ARCHIVE_EXTENSIONS
   */
  public static boolean isArchiveByName(@Nullable String name) {
    return endsWithExtension(name, FileExtensions.ARCHIVE_EXTENSIONS);
  }

  /**
   * Checks whether the given filename has an extension that indicates it is a
   * program/executable file (e.g., apk, exe, jar). The check is case-insensitive
   * and compares against the list of known program extensions in
   * {@link FileExtensions#PROGRAM_EXTENSIONS}.
   *
   * @param name The filename to check. May be null.
   * @return {@code true} if the file extension matches a known program format,
   * {@code false} otherwise.
   * @see FileExtensions#PROGRAM_EXTENSIONS
   */
  public static boolean isProgramByName(@Nullable String name) {
    return endsWithExtension(name, FileExtensions.PROGRAM_EXTENSIONS);
  }

  /**
   * Checks whether the given filename has an extension that indicates it is a
   * video file. The check is case-insensitive and compares against the list of
   * known video extensions in {@link FileExtensions#VIDEO_EXTENSIONS}.
   *
   * @param name The filename to check. May be null.
   * @return {@code true} if the file extension matches a known video format,
   * {@code false} otherwise.
   * @see FileExtensions#VIDEO_EXTENSIONS
   */
  public static boolean isVideoByName(@Nullable String name) {
    return endsWithExtension(name, FileExtensions.VIDEO_EXTENSIONS);
  }

  /**
   * Checks whether the given filename has an extension that indicates it is a
   * document file (e.g., pdf, doc, txt). The check is case-insensitive and
   * compares against the list of known document extensions in
   * {@link FileExtensions#DOCUMENT_EXTENSIONS}.
   *
   * @param name The filename to check. May be null.
   * @return {@code true} if the file extension matches a known document format,
   * {@code false} otherwise.
   * @see FileExtensions#DOCUMENT_EXTENSIONS
   */
  public static boolean isDocumentByName(@Nullable String name) {
    return endsWithExtension(name, FileExtensions.DOCUMENT_EXTENSIONS);
  }

  /**
   * Checks whether the given filename has an extension that indicates it is an
   * image file. The check is case-insensitive and compares against the list of
   * known image extensions in {@link FileExtensions#IMAGE_EXTENSIONS}.
   *
   * @param name The filename to check. May be null.
   * @return {@code true} if the file extension matches a known image format,
   * {@code false} otherwise.
   * @see FileExtensions#IMAGE_EXTENSIONS
   */
  public static boolean isImageByName(@Nullable String name) {
    return endsWithExtension(name, FileExtensions.IMAGE_EXTENSIONS);
  }

  /**
   * Removes the file extension from a filename, returning the base name without
   * the trailing dot and extension. If the filename contains no dot, the original
   * filename is returned unchanged.
   *
   * <p>Example: "document.pdf" → "document", "image.jpg" → "image"
   *
   * @param fileName The full filename including extension.
   * @return The filename without its extension, or the original name if no
   * extension is found.
   */
  public static String getFileNameWithoutExtension(String fileName) {
    try {
      int dotIndex = fileName.lastIndexOf('.');
      if (dotIndex > 0) return fileName.substring(0, dotIndex);
      return fileName;
    } catch (Exception error) {
      logger.error("Error getting file name without extension", error);
      return fileName;
    }
  }

  /**
   * Computes the SHA-256 hash of a file and returns it as a hexadecimal string.
   * This method reads the file in chunks of 8KB to efficiently handle large files
   * without loading the entire content into memory.
   *
   * <p>The resulting hash is 64 characters long and can be used for integrity
   * verification or duplicate detection.
   *
   * @param file The file to hash.
   * @return The SHA-256 hash as a hexadecimal string, or {@code null} if an
   * error occurs during hashing.
   * @see MessageDigest
   * @see FileInputStream
   */
  @Nullable
  public static String getFileSha256(File file) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      try (FileInputStream input = new FileInputStream(file)) {
        byte[] buffer = new byte[8192];
        int bytesRead;

        while ((bytesRead = input.read(buffer)) != -1) {
          digest.update(buffer, 0, bytesRead);
        }
      }

      byte[] hashBytes = digest.digest();
      StringBuilder hexString = new StringBuilder();

      for (byte b : hashBytes) {
        hexString.append(String.format("%02x", b));
      }

      return hexString.toString();
    } catch (Exception error) {
      logger.error("Error getting file sha256", error);
      return null;
    }
  }

  /**
   * Retrieves the total capacity of the internal data partition in bytes. This
   * method uses the data directory as the reference point for internal storage.
   *
   * <p>The returned value represents the total available storage for app data
   * and user content on the device's internal storage.
   *
   * @return The total internal storage capacity in bytes.
   * @see Environment#getDataDirectory()
   * @see StatFs#getBlockCountLong()
   */
  public static long getTotalStorageSpace() {
    File path = Environment.getDataDirectory();
    StatFs stat = new StatFs(path.getPath());
    long blockSize = stat.getBlockSizeLong();
    long totalBlocks = stat.getBlockCountLong();
    return totalBlocks * blockSize;
  }

  /**
   * Retrieves the amount of free storage space on the internal data partition
   * in bytes. This method uses the data directory as the reference point for
   * internal storage capacity.
   *
   * <p>The returned value represents the available space for app data and user
   * content on the device's internal storage.
   *
   * @return The free storage space in bytes.
   * @see Environment#getDataDirectory()
   * @see StatFs#getAvailableBlocksLong()
   */
  public static long getFreeStorageSpace() {
    File path = Environment.getDataDirectory();
    StatFs stat = new StatFs(path.getPath());
    long blockSize = stat.getBlockSizeLong();
    long availableBlocks = stat.getAvailableBlocksLong();
    return availableBlocks * blockSize;
  }

  /**
   * Calculates the percentage of free storage space available on the internal
   * data partition. The percentage is computed as (free space / total space) * 100.
   *
   * <p>If total storage space cannot be determined (<= 0), the method returns 0f.
   *
   * @return The free storage percentage (0-100), or 0f if unavailable.
   * @see #getTotalStorageSpace()
   * @see #getFreeStorageSpace()
   */
  public static float getFreeStoragePercentage() {
    long totalSpace = getTotalStorageSpace();
    if (totalSpace <= 0) return 0f;
    long freeSpace = getFreeStorageSpace();
    return ((float) freeSpace / totalSpace) * 100;
  }

  /**
   * Retrieves the total capacity of the external storage volume in bytes. This
   * method checks that the external storage is mounted before querying the file
   * system stats.
   *
   * <p>If external storage is not available or not mounted, the method returns 0L.
   *
   * @return The total external storage capacity in bytes, or 0L if unavailable.
   * @see Environment#getExternalStorageState()
   * @see StatFs#getBlockCountLong()
   */
  public static long getTotalExternalStorageSpace() {
    String externalStorageState = Environment.getExternalStorageState();
    if (externalStorageState.equals(Environment.MEDIA_MOUNTED)) {
      File path = Environment.getExternalStorageDirectory();
      StatFs stat = new StatFs(path.getPath());
      long blockSize = stat.getBlockSizeLong();
      long totalBlocks = stat.getBlockCountLong();
      return totalBlocks * blockSize;
    } else {
      return 0L;
    }
  }

  /**
   * Retrieves the amount of free storage space on the external storage volume
   * in bytes. This method checks that the external storage is mounted before
   * querying the file system stats.
   *
   * <p>If external storage is not available or not mounted, the method returns 0L.
   *
   * @return The free storage space in bytes, or 0L if external storage is unavailable.
   * @see Environment#getExternalStorageState()
   * @see StatFs#getAvailableBlocksLong()
   */
  public static long getFreeExternalStorageSpace() {
    String externalStorageState = Environment.getExternalStorageState();
    if (externalStorageState.equals(Environment.MEDIA_MOUNTED)) {
      File path = Environment.getExternalStorageDirectory();
      StatFs stat = new StatFs(path.getPath());
      long blockSize = stat.getBlockSizeLong();
      long availableBlocks = stat.getAvailableBlocksLong();
      return availableBlocks * blockSize;
    } else {
      return 0L;
    }
  }

  /**
   * Calculates the percentage of free storage space available on the external
   * storage volume. The percentage is computed as (free space / total space) * 100.
   *
   * <p>If total storage space is zero or unavailable, the method returns 0f.
   *
   * @return The free storage percentage (0-100), or 0f if unavailable.
   * @see #getTotalExternalStorageSpace()
   * @see #getFreeExternalStorageSpace()
   */
  public static float getFreeExternalStoragePercentage() {
    long totalSpace = getTotalExternalStorageSpace();
    if (totalSpace > 0) {
      long freeSpace = getFreeExternalStorageSpace();
      return ((float) freeSpace / totalSpace) * 100;
    } else {
      return 0f;
    }
  }

  /**
   * Convenience method that converts a file size in bytes to a human-readable
   * string by delegating to {@link #humanReadableSizeOf(double)}. This overload
   * accepts a long parameter and validates that the value is non-negative.
   *
   * <p>Examples: 2048 → "2 KB", 1572864 → "1.5 MB"
   *
   * @param fileSize The file size in bytes.
   * @return A formatted string with the appropriate unit.
   * @throws IllegalArgumentException If the file size is negative.
   * @see #humanReadableSizeOf(double)
   */
  public static String humanReadableSizeOf(long fileSize) {
    if (fileSize < 0) {
      String errorMessage = "File size cannot be negative: ";
      throw new IllegalArgumentException(errorMessage + fileSize);
    }
    return humanReadableSizeOf((double) fileSize);
  }

  /**
   * Converts a file size in bytes to a human-readable string with appropriate
   * units (B, KB, MB, GB). The method selects the largest unit that keeps
   * the numeric value greater than or equal to 1 and formats it with two
   * decimal places.
   *
   * <p>Examples:
   * <ul>
   * <li>500 → "500 B"</li>
   * <li>2048 → "2 KB"</li>
   * <li>1572864 → "1.5 MB"</li>
   * <li>2147483648 → "2 GB"</li>
   * </ul>
   *
   * @param size The file size in bytes.
   * @return A formatted string with the appropriate unit.
   * @throws IllegalArgumentException If the size is negative.
   * @see #formatUnit(double, String, DecimalFormat)
   */
  public static String humanReadableSizeOf(double size) {
    if (size < 0) {
      String errorMessage = "File size cannot be negative: ";
      throw new IllegalArgumentException(errorMessage + size);
    }

    DecimalFormat df = new DecimalFormat("##.##");
    if (size >= ONE_GB) {
      return formatUnit(size / ONE_GB, "GB", df);
    } else if (size >= ONE_MB) {
      return formatUnit(size / ONE_MB, "MB", df);
    } else if (size >= ONE_KB) {
      return formatUnit(size / ONE_KB, "KB", df);
    } else {
      return formatUnit(size, "B", df);
    }
  }

  /**
   * Converts a file size in bytes to a formatted string in megabytes (MB).
   * The result is formatted with two decimal places and the "MB" unit suffix.
   *
   * <p>Example: 1572864 → "1.5 MB"
   *
   * @param size The file size in bytes.
   * @return A formatted string in megabytes.
   * @throws IllegalArgumentException If the size is negative.
   */
  public static String toMegabytesString(double size) {
    if (size < 0) {
      String errorMessage = "File size cannot be negative: ";
      throw new IllegalArgumentException(errorMessage + size);
    }

    double sizeInMb = size / (1024.0 * 1024.0);
    DecimalFormat df = new DecimalFormat("##.##");
    return df.format(sizeInMb) + " MB";
  }

  /**
   * Formats a numeric value with the specified unit using the provided
   * DecimalFormat instance. This helper method ensures consistent formatting
   * across different unit conversions.
   *
   * @param value The numeric value to format.
   * @param unit  The unit suffix to append (e.g., "MB", "GB").
   * @param df    The DecimalFormat instance for number formatting.
   * @return A formatted string combining the formatted value and unit.
   */
  private static String formatUnit(double value, String unit, DecimalFormat df) {
    return df.format(value) + " " + unit;
  }

  /**
   * Callback interface for receiving the result of a media store scan operation.
   * Implement this interface to be notified when a file has been scanned and
   * added to the system media store.
   *
   * @see #addToMediaStore(File, MediaScanCallback)
   */
  public interface MediaScanCallback {
    /**
     * Called when the media scan operation completes.
     *
     * @param path The absolute path of the scanned file.
     * @param uri  The content URI of the scanned file in the media store.
     */
    void onCompleted(String path, Uri uri);
  }
}
