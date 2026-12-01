package coreUtils.library.strings;

import static android.content.ClipData.newHtmlText;
import static android.content.ClipData.newPlainText;
import static android.content.Context.CLIPBOARD_SERVICE;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ClipboardManager.OnPrimaryClipChangedListener;
import android.content.Context;

import androidx.annotation.Nullable;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ClipboardHelper {
  
  private static final Map<OnPrimaryClipChangedListener,
    OnPrimaryClipChangedListener> activeListeners = new ConcurrentHashMap<>();
  
  private ClipboardHelper() {}
  
  @Nullable
  public static ClipboardManager clearClipboard(Context context) {
    ClipboardManager clipboard = getClipboard(context);
    if (clipboard != null) clipboard.setPrimaryClip(newPlainText("", ""));
    return clipboard;
  }
  
  public static boolean hasTextInClipboard(Context context) {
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
  
  public static String getHtmlFromClipboard(Context context) {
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
  public static ClipboardManager copyHtmlToClipboard(Context context, String html) {
    if (html == null || html.isEmpty()) return null;
    ClipboardManager clipboard = getClipboard(context);
    if (clipboard != null) {
      ClipData htmlClipData = newHtmlText("html_clip", html, html);
      clipboard.setPrimaryClip(htmlClipData);
    }
    return clipboard;
  }
  
  @Nullable
  public static ClipboardManager appendTextToClipboard(Context context, String text) {
    if (text == null || text.isEmpty()) return null;
    String currentText = getTextFromClipboard(context);
    return copyTextToClipboard(context, currentText + text);
  }
  
  public static String getTextFromClipboard(Context context) {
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
  public static ClipboardManager copyTextToClipboard(Context context, String text) {
    if (text == null || text.isEmpty()) return null;
    ClipboardManager clipboard = getClipboard(context);
    if (clipboard != null) clipboard.setPrimaryClip(newPlainText("text_clip", text));
    return clipboard;
  }
  
  public static void setClipboardListener(Context context,
                                          OnPrimaryClipChangedListener listener) {
    if (listener == null) return;
    ClipboardManager clipboard = getClipboard(context);
    
    if (clipboard == null) return;
    ListenerProxy proxy = new ListenerProxy(listener);
    clipboard.addPrimaryClipChangedListener(proxy);
    activeListeners.put(listener, proxy);
  }
  
  public static void removeClipboardListener(Context context,
                                             OnPrimaryClipChangedListener listener) {
    if (listener == null) return;
    ClipboardManager clipboard = getClipboard(context);
    if (clipboard == null) return;
    OnPrimaryClipChangedListener proxy = activeListeners.remove(listener);
    if (proxy != null) clipboard.removePrimaryClipChangedListener(proxy);
  }
  
  @Nullable
  private static ClipboardManager getClipboard(Context context) {
    if (context == null) return null;
    Object service = context.getSystemService(CLIPBOARD_SERVICE);
    if (service instanceof ClipboardManager) return (ClipboardManager) service;
    return null;
  }
  
  private record ListenerProxy(WeakReference<OnPrimaryClipChangedListener> weakListener)
    implements OnPrimaryClipChangedListener {
    
    private ListenerProxy(OnPrimaryClipChangedListener weakListener) {
      this(new WeakReference<>(weakListener));
    }
    
    @Override
    public void onPrimaryClipChanged() {
      OnPrimaryClipChangedListener listener = weakListener.get();
      if (listener != null) listener.onPrimaryClipChanged();
    }
  }
}