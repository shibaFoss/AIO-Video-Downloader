package coreUtils.library.process;

import static android.content.Intent.ACTION_SEND;
import static android.content.Intent.ACTION_VIEW;
import static android.content.Intent.EXTRA_STREAM;
import static android.content.Intent.EXTRA_TEXT;
import static android.content.Intent.FLAG_ACTIVITY_NEW_TASK;
import static android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.webkit.MimeTypeMap;

import androidx.core.content.FileProvider;
import androidx.documentfile.provider.DocumentFile;

import com.nextgen.R;

import java.io.File;

import coreUtils.base.BaseActivity;
import coreUtils.library.storage.FileStorageUtility;
import coreUtils.library.strings.StringHelper;

/**
 * Utility class providing helper methods for sharing content, files, and URLs
 * with other applications on the device. This class simplifies common sharing
 * operations such as sharing text, media files, document files, and URLs
 * using Android's intent system with proper URI permissions.
 *
 * <p><strong>Core features include:</strong>
 * Sharing plain text via share chooser dialog, sharing media files via
 * FileProvider with automatic MIME type detection, sharing DocumentFile
 * instances with content URIs, sharing URLs as plain text, opening files
 * with their default applications, and automatically granting read
 * permissions for shared content URIs.
 *
 * <p>All sharing methods handle errors gracefully and log exceptions
 * for debugging purposes.
 *
 * @see Intent#ACTION_SEND
 * @see Intent#ACTION_VIEW
 * @see FileProvider
 * @see DocumentFile
 */
public final class ShareDispatcher {

  private static final LoggerUtils logger = LoggerUtils.from(DeviceInfoUtils.class);

  private ShareDispatcher() {}

  /**
   * Returns the MIME type of the specified file.
   *
   * @param context the context used to access the content resolver.
   * @param uri     the URI of the file.
   * @param file    the file used to determine the MIME type if the content
   *                resolver cannot identify it. May be null.
   * @return the detected MIME type, or "*\*" if the content resolver cannot if
   * it cannot be determined.
   */
  private static String getMimeType(Context context, Uri uri, File file) {
    String mimeType = context.getContentResolver().getType(uri);
    if (mimeType != null) return mimeType;
    if (file != null) {
      String extension = FileStorageUtility.getFileExtension(file.getName());
      if (extension != null && !extension.isEmpty()) {
        MimeTypeMap mimeTypeMap = MimeTypeMap.getSingleton();
        String detectedType = mimeTypeMap.getMimeTypeFromExtension(extension);
        if (detectedType != null) return detectedType;
      }
    }

    return "*/*";
  }

  /**
   * Shares a URL using a share chooser with a default title. This is a convenience
   * method that delegates to {@link #shareUrl(Context, String, String)} with
   * a default title "Share".
   *
   * @param context The context used to start the share chooser.
   * @param fileURL The URL to share.
   * @see #shareUrl(Context, String, String)
   */
  public static void shareUrl(Context context, String fileURL) {
    shareUrl(context, fileURL, "Share");
  }

  /**
   * Shares a URL using a share chooser with the specified title. The URL is
   * shared as plain text using an ACTION_SEND intent.
   *
   * @param context The context used to start the share chooser.
   * @param fileURL The URL to share.
   * @param title   The title of the share chooser dialog.
   * @see Intent#ACTION_SEND
   */
  public static void shareUrl(Context context, String fileURL, String title) {
    if (fileURL == null || fileURL.trim().isEmpty()) return;
    Intent intent = new Intent(ACTION_SEND);
    intent.setType("text/plain");
    intent.putExtra(EXTRA_TEXT, fileURL);
    context.startActivity(Intent.createChooser(intent, title));
  }

  /**
   * Shares a DocumentFile using a share chooser with a default title "Share".
   * This is a convenience method that delegates to
   * {@link #shareDocumentFile(Context, DocumentFile, String)}.
   *
   * @param context      The context used to start the share chooser.
   * @param documentFile The DocumentFile to share.
   * @see #shareDocumentFile(Context, DocumentFile, String)
   */
  public static void shareDocumentFile(Context context,
                                       DocumentFile documentFile) {
    shareDocumentFile(context, documentFile, "Share");
  }

  /**
   * Shares a DocumentFile using a content URI with a share chooser. This method
   * uses the DocumentFile's URI directly and sets the MIME type from the file's
   * type, falling back to "application/octet-stream" if unknown.
   *
   * <p>Read permission is granted to the receiving app via
   * {@link Intent#FLAG_GRANT_READ_URI_PERMISSION}.
   *
   * @param context      The context used to start the share chooser.
   * @param documentFile The DocumentFile to share.
   * @param title        The title of the share chooser dialog.
   * @see DocumentFile#getType()
   * @see Intent#ACTION_SEND
   */
  public static void shareDocumentFile(Context context,
                                       DocumentFile documentFile,
                                       String title) {
    Intent intent = new Intent(ACTION_SEND);
    boolean isTypeKnown = documentFile.getType() != null;
    intent.setType(isTypeKnown ? documentFile.getType() : "application/octet-stream");

    intent.putExtra(EXTRA_STREAM, documentFile.getUri());
    intent.addFlags(FLAG_GRANT_READ_URI_PERMISSION);
    context.startActivity(Intent.createChooser(intent, title));
  }

  /**
   * Shares a media file with a default title. This is a convenience method that
   * delegates to {@link #shareMediaFile(Context, File, String)} with a null title.
   *
   * @param context The context used to start the share chooser.
   * @param file    The media file to share.
   * @see #shareMediaFile(Context, File, String)
   */
  public static void shareMediaFile(Context context, File file) {
    shareMediaFile(context, file, null);
  }

  /**
   * Shares a media file using FileProvider with a share chooser. This method
   * obtains a content URI for the file, sets the MIME type based on the file's
   * extension, and launches a share chooser with the provided title.
   *
   * <p>Read permission is granted to the receiving app via
   * {@link Intent#FLAG_GRANT_READ_URI_PERMISSION}. If the title is null,
   * a default string resource is used.
   *
   * @param context The context used to start the share chooser.
   * @param file    The media file to share.
   * @param title   The title of the share chooser dialog, or null for default.
   * @see FileProvider
   * @see #getMimeType(Context, Uri, File)
   */
  public static void shareMediaFile(Context context, File file, String title) {
    try {
      String authority = context.getPackageName() + ".provider";
      Uri fileUri = FileProvider.getUriForFile(context, authority, file);

      Intent intent = new Intent(ACTION_SEND);
      intent.setType(getMimeType(context, fileUri, file));
      intent.putExtra(EXTRA_STREAM, fileUri);
      intent.addFlags(FLAG_GRANT_READ_URI_PERMISSION);

      String chooserTitle = title != null
          ? title
          : StringHelper.getText(R.string.label_sharing_media_file);

      context.startActivity(Intent.createChooser(intent, chooserTitle));

    } catch (Exception error) {
      logger.error("Error sharing media file", error);
    }
  }

  /**
   * Opens a file using the system's default application based on its MIME type.
   * This method uses a FileProvider to obtain a content URI for the file,
   * granting read permission to the receiving activity.
   *
   * <p>The MIME type is determined automatically using
   * {@link #getMimeType(Context, Uri, File)}. If the file cannot be opened,
   * an ActivityNotFoundException is caught and logged.
   *
   * @param context The context used to start the activity.
   * @param file    The file to open.
   * @see FileProvider
   * @see Intent#ACTION_VIEW
   */
  public static void openFile(Context context, File file) {
    try {
      String authority = context.getPackageName() + ".provider";
      Uri fileUri = FileProvider.getUriForFile(context, authority, file);
      String mimeType = getMimeType(context, fileUri, file);

      Intent intent = new Intent(ACTION_VIEW);

      intent.setDataAndType(fileUri, mimeType);
      intent.addFlags(FLAG_GRANT_READ_URI_PERMISSION);

      if (!(context instanceof BaseActivity<?>)) {
        intent.addFlags(FLAG_ACTIVITY_NEW_TASK);
      }

      context.startActivity(intent);
    } catch (ActivityNotFoundException error) {
      logger.error("Activity not found to open file", error);
    }
  }

  /**
   * Creates and launches a share intent to share plain text with other apps.
   * This is a convenience method that delegates to {@link #shareText(Context, String, String)}
   * with a default title "Share".
   *
   * @param context The context used to start the chooser.
   * @param text    The text to share.
   * @see #shareText(Context, String, String)
   */
  public static void shareText(Context context, String text) {
    shareText(context, text, "Share");
  }

  /**
   * Creates and launches a share intent to share plain text with other apps.
   * The share chooser dialog will display the provided title.
   *
   * @param context The context used to start the chooser.
   * @param text    The text to share.
   * @param title   The title of the share chooser dialog.
   * @see Intent#ACTION_SEND
   * @see Intent#createChooser(Intent, CharSequence)
   */
  public static void shareText(Context context, String text, String title) {
    if (text == null || text.trim().isEmpty()) return;
    Intent intent = new Intent(ACTION_SEND);
    intent.setType("text/plain");
    intent.putExtra(EXTRA_TEXT, text);
    context.startActivity(Intent.createChooser(intent, title));
  }
}