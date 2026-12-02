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
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

public final class ClipboardHelper {
  
  private static final Map<OnPrimaryClipChangedListener,
    OnPrimaryClipChangedListener> activeListeners =
    Collections.synchronizedMap(new WeakHashMap<>());
  
  private ClipboardHelper() {}
  
  @Nullable
  public static ClipboardManager clearClipboard(@NonNull Context context) {
    ClipboardManager clipboard = getClipboard(context);
    if (clipboard != null) {
      try {
        clipboard.setPrimaryClip(newPlainText("", ""));
      } catch (RuntimeException ignored) {
      }
    }
    return clipboard;
  }
  
  public static boolean hasTextInClipboard(@NonNull Context context) {
    ClipboardManager clipboard = getClipboard(context);
    ClipData clip = clipboard == null ? null : getPrimaryClipSafely(clipboard);
    if (clip == null || clip.getItemCount() <= 0) {
      return false;
    }
    
    CharSequence text = clip.getItemAt(0).getText();
    return text != null && text.length() > 0;
  }
  
  @NonNull
  public static String getHtmlFromClipboard(@NonNull Context context) {
    ClipboardManager clipboard = getClipboard(context);
    ClipData clip = clipboard == null ? null : getPrimaryClipSafely(clipboard);
    if (clip != null && clip.getItemCount() > 0) {
      String html = clip.getItemAt(0).getHtmlText();
      return html != null ? html : "";
    }
    
    return "";
  }
  
  @Nullable
  public static ClipboardManager copyHtmlToClipboard(@NonNull Context context,
                                                     @NonNull String html) {
    if (html == null || html.isEmpty()) return null;
    ClipboardManager clipboard = getClipboard(context);
    if (clipboard != null) {
      try {
        ClipData htmlClipData = newHtmlText("html_clip", html, html);
        clipboard.setPrimaryClip(htmlClipData);
      } catch (RuntimeException ignored) {
      }
    }
    return clipboard;
  }
  
  @Nullable
  public static ClipboardManager appendTextToClipboard(@NonNull Context context,
                                                       @NonNull String text) {
    if (text == null || text.isEmpty()) return null;
    String currentText = getTextFromClipboard(context);
    return copyTextToClipboard(context, currentText + text);
  }
  
  @NonNull
  public static String getTextFromClipboard(@NonNull Context context) {
    ClipboardManager clipboard = getClipboard(context);
    ClipData clip = clipboard == null ? null : getPrimaryClipSafely(clipboard);
    
    if (clip != null && clip.getItemCount() > 0) {
      CharSequence text = clip.getItemAt(0).getText();
      return text != null ? text.toString() : "";
    }
    
    return "";
  }
  
  @Nullable
  public static ClipboardManager copyTextToClipboard(@NonNull Context context,
                                                     @NonNull String text) {
    if (text == null || text.isEmpty()) return null;
    ClipboardManager clipboard = getClipboard(context);
    if (clipboard != null) {
      try {
        clipboard.setPrimaryClip(newPlainText("text_clip", text));
      } catch (RuntimeException ignored) {
      }
    }
    return clipboard;
  }
  
  public static void setClipboardListener(@NonNull Context context,
                                          @NonNull OnPrimaryClipChangedListener listener) {
    ClipboardManager clipboard = getClipboard(context);
    if (clipboard == null) return;
    ListenerProxy proxy = new ListenerProxy(listener);
    OnPrimaryClipChangedListener previous = activeListeners.put(listener, proxy);
    if (previous != null) clipboard.removePrimaryClipChangedListener(previous);
    clipboard.addPrimaryClipChangedListener(proxy);
  }
  
  public static void removeClipboardListener(@NonNull Context context,
                                             @NonNull OnPrimaryClipChangedListener listener) {
    ClipboardManager clipboard = getClipboard(context);
    if (clipboard == null) return;
    OnPrimaryClipChangedListener proxy = activeListeners.remove(listener);
    if (proxy != null) clipboard.removePrimaryClipChangedListener(proxy);
  }
  
  @Nullable
  private static ClipData getPrimaryClipSafely(@NonNull ClipboardManager clipboard) {
    try {
      return clipboard.getPrimaryClip();
    } catch (RuntimeException error) {
      return null;
    }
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
