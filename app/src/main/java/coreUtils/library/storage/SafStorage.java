package coreUtils.library.storage;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import coreUtils.library.process.LoggerUtils;

public final class SafStorage {

  private static final LoggerUtils logger = LoggerUtils.from(SafStorage.class);

  public static final int REQUEST_OPEN_DOCUMENT_TREE = 0x5AF1;
  public static final int REQUEST_OPEN_DOCUMENT = 0x5AF2;
  public static final int REQUEST_CREATE_DOCUMENT = 0x5AF3;

  private SafStorage() {}

  public static void openDocumentTree(@NonNull Activity activity) {
    logger.debug("openDocumentTree", "Opening document tree");
    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
    activity.startActivityForResult(intent, REQUEST_OPEN_DOCUMENT_TREE);
  }

  public static void openDocument(@NonNull Activity activity,
                                  @NonNull String mimeType) {
    logger.debug("openDocument", "Opening document with mimeType: " + mimeType);
    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
    intent.addCategory(Intent.CATEGORY_OPENABLE);
    intent.setType(mimeType);
    activity.startActivityForResult(intent, REQUEST_OPEN_DOCUMENT);
  }

  public static void createDocument(@NonNull Activity activity,
                                    @NonNull String mimeType,
                                    @NonNull String displayName) {
    logger.debug("createDocument", "Creating document with mimeType: " +
      mimeType + ", name: " + displayName);
    Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
    intent.addCategory(Intent.CATEGORY_OPENABLE);
    intent.setType(mimeType);
    intent.putExtra(Intent.EXTRA_TITLE, displayName);
    activity.startActivityForResult(intent, REQUEST_CREATE_DOCUMENT);
  }

  public static void takePersistablePermission(@NonNull Activity activity,
                                               @Nullable Uri uri) {
    if (uri == null) return;
    logger.debug("takePersistablePermission",
      "Taking persistable permission for URI: " + uri);
    int flags = Intent.FLAG_GRANT_READ_URI_PERMISSION |
      Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
    activity.getContentResolver()
      .takePersistableUriPermission(uri, flags);
  }
}
