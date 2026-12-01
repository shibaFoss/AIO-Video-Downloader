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

/**
 * Utility class for managing system clipboard operations. This class provides
 * methods for reading from and writing to the clipboard, including support for
 * both plain text and HTML content. It also includes listener management for
 * clipboard change events with automatic memory leak prevention.
 *
 * <p>Core features include copying and retrieving text and HTML content,
 * appending to existing clipboard text, checking clipboard content availability,
 * clearing the clipboard, and registering/unregistering clipboard change listeners
 * with weak reference support.
 *
 * <p>Clipboard listeners are stored with weak references to prevent memory leaks.
 * The active listener map ensures proper cleanup when listeners are removed.
 *
 * @see ClipboardManager
 * @see OnPrimaryClipChangedListener
 * @see ClipData
 */
public final class ClipboardHelper {

  /**
   * A map that associates user-facing clipboard listeners with their proxy
   * counterparts. This enables proper removal of listeners by tracking the
   * proxy instances that are actually registered with the clipboard manager.
   */
  private static final Map<OnPrimaryClipChangedListener,
      OnPrimaryClipChangedListener> activeListeners = new ConcurrentHashMap<>();

  private ClipboardHelper() {}

  /**
   * Clears the system clipboard by setting an empty text clip. If the clipboard
   * manager is unavailable, this method returns null.
   *
   * @param context The context used to access the clipboard service.
   * @return The ClipboardManager instance, or null if unavailable.
   * @see #copyTextToClipboard(Context, String)
   */
  @Nullable
  public static ClipboardManager clearClipboard(Context context) {
    ClipboardManager clipboard = getClipboard(context);
    if (clipboard != null) clipboard.setPrimaryClip(newPlainText("", ""));
    return clipboard;
  }

  /**
   * Checks whether the system clipboard contains any text content. This method
   * verifies that the clipboard is non-null, contains a primary clip, and that
   * the clip has at least one item with non-empty text.
   *
   * @param context The context used to access the clipboard service.
   * @return {@code true} if text is present in the clipboard, {@code false} otherwise.
   */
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

  /**
   * Retrieves HTML content from the system clipboard. If the clipboard contains
   * HTML-formatted text, it is returned as a string. If no HTML content is present,
   * an empty string is returned.
   *
   * @param context The context used to access the clipboard service.
   * @return The HTML content from the clipboard, or an empty string if unavailable.
   * @see ClipData.Item#getHtmlText()
   */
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

  /**
   * Copies HTML-formatted content to the system clipboard. The HTML text is stored
   * as a new plain text clip with the label "html_clip". The same content is used
   * for both the plain text and HTML representations.
   *
   * @param context The context used to access the clipboard service.
   * @param html    The HTML content to copy to the clipboard.
   * @return The ClipboardManager instance, or null if the operation fails.
   * @see ClipData#newHtmlText(CharSequence, CharSequence, String)
   */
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

  /**
   * Appends text to the current clipboard content and returns the ClipboardManager.
   * This method first retrieves the existing clipboard text, concatenates it with
   * the provided text, and copies the combined text to the clipboard.
   *
   * @param context The context used to access the clipboard service.
   * @param text    The text to append to the current clipboard content.
   * @return The ClipboardManager instance, or null if the operation fails.
   * @see #copyTextToClipboard(Context, String)
   * @see #getTextFromClipboard(Context)
   */
  @Nullable
  public static ClipboardManager appendTextToClipboard(Context context, String text) {
    if (text == null || text.isEmpty()) return null;
    String currentText = getTextFromClipboard(context);
    return copyTextToClipboard(context, currentText + text);
  }

  /**
   * Retrieves the current text content from the system clipboard. If the clipboard
   * is empty or contains non-text content, an empty string is returned.
   *
   * @param context The context used to access the clipboard service.
   * @return The current clipboard text, or an empty string if unavailable.
   * @see ClipboardManager#getPrimaryClip()
   */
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

  /**
   * Copies the provided text to the system clipboard. The text is stored as a
   * plain text clip with the label "text_clip".
   *
   * @param context The context used to access the clipboard service.
   * @param text    The text to copy to the clipboard.
   * @return The ClipboardManager instance, or null if the operation fails.
   * @see ClipData#newPlainText(CharSequence, CharSequence)
   * @see ClipboardManager#setPrimaryClip(ClipData)
   */
  @Nullable
  public static ClipboardManager copyTextToClipboard(Context context, String text) {
    if (text == null || text.isEmpty()) return null;
    ClipboardManager clipboard = getClipboard(context);
    if (clipboard != null) clipboard.setPrimaryClip(newPlainText("text_clip", text));
    return clipboard;
  }

  /**
   * Registers a listener to be notified when the system clipboard content changes.
   * This method wraps the listener in a proxy to enable proper removal later.
   *
   * @param context  The context used to access the clipboard service.
   * @param listener The listener to be notified on clipboard changes.
   */
  public static void setClipboardListener(Context context,
                                          OnPrimaryClipChangedListener listener) {
    if (listener == null) return;
    ClipboardManager clipboard = getClipboard(context);

    if (clipboard == null) return;
    ListenerProxy proxy = new ListenerProxy(listener);
    clipboard.addPrimaryClipChangedListener(proxy);
    activeListeners.put(listener, proxy);
  }

  /**
   * Removes a previously registered clipboard listener. The proxy associated
   * with the listener is looked up and removed from the clipboard manager.
   *
   * @param context  The context used to access the clipboard service.
   * @param listener The listener to remove.
   */
  public static void removeClipboardListener(Context context,
                                             OnPrimaryClipChangedListener listener) {
    if (listener == null) return;
    ClipboardManager clipboard = getClipboard(context);
    if (clipboard == null) return;
    OnPrimaryClipChangedListener proxy = activeListeners.remove(listener);
    if (proxy != null) clipboard.removePrimaryClipChangedListener(proxy);
  }

  /**
   * Retrieves the clipboard service from the system. This helper method safely
   * checks for null context and verifies the service is a ClipboardManager.
   *
   * @param context The context used to access the system service.
   * @return The ClipboardManager instance, or null if unavailable.
   * @see Context#CLIPBOARD_SERVICE
   */
  @Nullable
  private static ClipboardManager getClipboard(Context context) {
    if (context == null) return null;
    Object service = context.getSystemService(CLIPBOARD_SERVICE);
    if (service instanceof ClipboardManager) return (ClipboardManager) service;
    return null;
  }

  /**
   * A proxy implementation of {@link OnPrimaryClipChangedListener} that holds
   * the original listener as a {@link WeakReference}. This prevents memory leaks
   * by allowing the listener to be garbage collected if the client no longer
   * holds a strong reference to it.
   *
   * @param weakListener A weak reference to the original listener.
   */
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