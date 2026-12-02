package coreUtils.library.storage;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public final class FileClipboard {

  @NonNull private final ClipboardManager clipboard;

  public FileClipboard(@NonNull Context context) {
    Context app = context.getApplicationContext();
    Context safe = app != null ? app : context;
    this.clipboard = (ClipboardManager)
      safe.getSystemService(Context.CLIPBOARD_SERVICE);
  }

  public void copyPath(@NonNull String label, @NonNull String path) {
    clipboard.setPrimaryClip(ClipData.newPlainText(label, path));
  }

  public void copyUri(@NonNull String label, @NonNull Uri uri) {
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
