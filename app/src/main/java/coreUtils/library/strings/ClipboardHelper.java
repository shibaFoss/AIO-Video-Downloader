package coreUtils.library.strings;

import static android.content.ClipData.newHtmlText;
import static android.content.ClipData.newPlainText;
import static android.content.Context.CLIPBOARD_SERVICE;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ClipboardManager.OnPrimaryClipChangedListener;
import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ClipboardHelper {
  
  private static final Map<OnPrimaryClipChangedListener,
    OnPrimaryClipChangedListener> activeListeners = new ConcurrentHashMap<>();
  
  private ClipboardHelper() {}
  
  @Nullable
  public static ClipboardManager clearClipboard(@NonNull Context context) {
    ClipboardManager clipboard = getClipboard(context);
    if (clipboard != null) clipboard.setPrimaryClip(newPlainText("", ""));
    return clipboard;
  }
  
  public static boolean hasTextInClipboard(@NonNull Context context) {
    ClipboardManager clipboard = getClipboard(context);
    if (clipboard == null || clipboard.getPrimaryClip() == null) {
      return false;
    }
    
    ClipData clip = clipboard.getPrimaryClip();
    return clip != null
      && clip.getItemCount() > 0
      && clip.getItemAt(0).getText() != null
      && clip.getItemAt(0).getText().length() > 0;
  }
  
  @NonNull
  public static String getHtmlFromClipboard(@NonNull Context context) {
    ClipboardManager clipboard = getClipboard(context);
    if (clipboard == null || clipboard.getPrimaryClip() == null) {
      return "";
    }
    
    ClipData clip = clipboard.getPrimaryClip();
    if (clip != null && clip.getItemCount() > 0) {
      String html = clip.getItemAt(0).getHtmlText();
      return html != null ? html : "";
    }
    
    return "";
  }
  
  @Nullable
  public static ClipboardManager copyHtmlToClipboard(@NonNull Context context,
                                                     @NonNull String html) {
    if (html.isEmpty()) return null;
    ClipboardManager clipboard = getClipboard(context);
    if (clipboard != null) {
      ClipData htmlClipData = newHtmlText("html_clip", html, html);
      clipboard.setPrimaryClip(htmlClipData);
    }
    return clipboard;
  }
  
  @Nullable
  public static ClipboardManager appendTextToClipboard(@NonNull Context context,
                                                       @NonNull String text) {
    if (text.isEmpty()) return null;
    String currentText = getTextFromClipboard(context);
    return copyTextToClipboard(context, currentText + text);
  }
  
  @NonNull
  public static String getTextFromClipboard(@NonNull Context context) {
    ClipboardManager clipboard = getClipboard(context);
    if (clipboard == null || clipboard.getPrimaryClip() == null) return "";
    ClipData clip = clipboard.getPrimaryClip();
    
    if (clip != null && clip.getItemCount() > 0) {
      CharSequence text = clip.getItemAt(0).getText();
      return text != null ? text.toString() : "";
    }
    
    return "";
  }
  
  @Nullable
  public static ClipboardManager copyTextToClipboard(@NonNull Context context,
                                                     @NonNull String text) {
    if (text.isEmpty()) return null;
    ClipboardManager clipboard = getClipboard(context);
    if (clipboard != null) clipboard.setPrimaryClip(newPlainText("text_clip", text));
    return clipboard;
  }
  
  public static void setClipboardListener(@NonNull Context context,
                                          @NonNull OnPrimaryClipChangedListener listener) {
    ClipboardManager clipboard = getClipboard(context);
    if (clipboard == null) return;
    ListenerProxy proxy = new ListenerProxy(listener);
    clipboard.addPrimaryClipChangedListener(proxy);
    activeListeners.put(listener, proxy);
  }
  
  public static void removeClipboardListener(@NonNull Context context,
                                             @NonNull OnPrimaryClipChangedListener listener) {
    ClipboardManager clipboard = getClipboard(context);
    if (clipboard == null) return;
    OnPrimaryClipChangedListener proxy = activeListeners.remove(listener);
    if (proxy != null) clipboard.removePrimaryClipChangedListener(proxy);
  }
  
  @Nullable
  private static ClipboardManager getClipboard(@Nullable Context context) {
    if (context == null) return null;
    Object service = context.getSystemService(CLIPBOARD_SERVICE);
    if (service instanceof ClipboardManager) return (ClipboardManager) service;
    return null;
  }
  
  private record ListenerProxy(WeakReference<OnPrimaryClipChangedListener> weakListener)
    implements OnPrimaryClipChangedListener {
    
    private ListenerProxy(@NonNull OnPrimaryClipChangedListener weakListener) {
      this(new WeakReference<>(weakListener));
    }
    
    @Override
    public void onPrimaryClipChanged() {
      OnPrimaryClipChangedListener listener = weakListener.get();
      if (listener != null) listener.onPrimaryClipChanged();
    }
  }
}
