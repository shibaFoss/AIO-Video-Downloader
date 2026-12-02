package coreUtils.library.storage;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import coreUtils.library.process.LoggerUtils;

public final class FileClipboard {

  private static final LoggerUtils logger = LoggerUtils.from(FileClipboard.class);
  @NonNull private final ClipboardManager clipboard;

  public FileClipboard(@NonNull Context context) {
    logger.debug("FileClipboard", "Initializing FileClipboard");
    Context app = context.getApplicationContext();
    Context safe = app != null ? app : context;
    this.clipboard = (ClipboardManager)
      safe.getSystemService(Context.CLIPBOARD_SERVICE);
  }

  public void copyPath(@NonNull String label, @NonNull String path) {
    logger.debug("copyPath", "Copying path to clipboard: " + path);
    clipboard.setPrimaryClip(ClipData.newPlainText(label, path));
  }

  public void copyUri(@NonNull String label, @NonNull Uri uri) {
    logger.debug("copyUri", "Copying URI to clipboard: " + uri);
    clipboard.setPrimaryClip(ClipData.newUri(null, label, uri));
  }

  @Nullable
  public String pastedPath() {
    ClipData clip = clipboard.getPrimaryClip();
    if (clip == null || clip.getItemCount() == 0) return null;
    CharSequence text = clip.getItemAt(0).getText();
    return text == null ? null : text.toString();
  }

  @Nullable
  public Uri pastedUri() {
    ClipData clip = clipboard.getPrimaryClip();
    if (clip == null || clip.getItemCount() == 0) return null;
    return clip.getItemAt(0).getUri();
  }
}
