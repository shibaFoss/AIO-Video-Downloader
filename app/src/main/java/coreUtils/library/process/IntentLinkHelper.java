package coreUtils.library.process;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import coreUtils.library.networks.URLUtility;

/**
 * Utility class providing helper methods for launching intents, opening URLs
 * in browsers, and extracting data from incoming intents. This class simplifies
 * common intent operations with built-in error handling and context validation.
 *
 * <p><strong>Core features:</strong>
 * <ul>
 * <li>Open URLs in the system default browser with validation.</li>
 * <li>Open URLs with optional error callbacks for fallback handling.</li>
 * <li>Extract text or URI data from ACTION_SEND and ACTION_VIEW intents.</li>
 * <li>Support for ClipData extraction when EXTRA_TEXT is not present.</li>
 * <li>Automatic flag handling for non-activity contexts.</li>
 * </ul>
 *
 * <p><strong>Usage examples:</strong>
 * <pre>
 * // Open a URL in the browser
 * IntentLinkHelper.openLinkInSystemBrowser(context, "<a href="https://example.com">...</a>");
 *
 * // Extract shared text from an incoming share intent
 * String sharedText = IntentLinkHelper.getIntentDataURI(getIntent());
 * </pre>
 *
 * @see Intent
 * @see Intent#ACTION_VIEW
 * @see Intent#ACTION_SEND
 * @see URLUtility
 */
public final class IntentLinkHelper {

  private static final LoggerUtils logger = LoggerUtils.from(IntentLinkHelper.class);

  private IntentLinkHelper() {}

  /**
   * Opens a URL in the system's default browser. This method validates the input,
   * constructs an ACTION_VIEW intent, and handles non-activity contexts by adding
   * the NEW_TASK flag. If the browser is not available or an error occurs, the
   * error is logged but no callback is invoked.
   *
   * <p>This is a simplified version of
   * {@link #openLinkInSystemBrowser(Context, String, Runnable)} without error
   * handling callbacks.
   *
   * @param context The context used to start the browser intent.
   * @param url     The URL to open in the browser.
   * @see Intent#ACTION_VIEW
   */
  public static void openUrlInBrowser(Context context, String url) {
    if (context == null || url == null || url.trim().isEmpty()) return;

    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
    if (!(context instanceof Activity)) {
      intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    try {
      context.startActivity(intent);
    } catch (Exception error) {
      logger.error("Activity not found", error);
    }
  }

  /**
   * Extracts data from an intent based on its action type. This method handles
   * both ACTION_SEND (shared text from EXTRA_TEXT or ClipData) and ACTION_VIEW
   * (data URI string) intents.
   *
   * <p>For ACTION_SEND intents, it first checks {@link Intent#EXTRA_TEXT}. If
   * not found, it attempts to read from {@link Intent#getClipData()} to support
   * sharing via drag-and-drop or other clipboard sources.
   *
   * @param intent The intent to extract data from.
   * @return The text or URI string, or {@code null} if no data is available.
   */
  public static String getIntentDataURI(Intent intent) {
    if (intent == null) return null;
    String action = intent.getAction();

    if (Intent.ACTION_SEND.equals(action)) {
      String extraText = intent.getStringExtra(Intent.EXTRA_TEXT);
      if (extraText != null) return extraText;

      if (intent.getClipData() != null
          && intent.getClipData().getItemCount() > 0) {

        CharSequence text = intent.getClipData()
            .getItemAt(0)
            .getText();

        return text != null ? text.toString() : null;
      }

      return null;
    }

    if (Intent.ACTION_VIEW.equals(action)) {
      return intent.getDataString();
    }
    return null;
  }

  /**
   * Opens a web address in the system's default browser. This is a convenience
   * method that delegates to {@link #openLinkInSystemBrowser(Context, String, Runnable)}
   * with a null error callback.
   *
   * @param context    The context used to start the browser intent.
   * @param webAddress The URL to open in the browser.
   * @see #openLinkInSystemBrowser(Context, String, Runnable)
   */
  public static void openLinkInSystemBrowser(Context context, String webAddress) {
    openLinkInSystemBrowser(context, webAddress, null);
  }

  /**
   * Opens a web address in the system's default browser with a fallback error
   * handler. This method validates the URL, constructs an ACTION_VIEW intent,
   * and handles edge cases such as non-activity contexts (adding NEW_TASK flag
   * for services) and missing browser apps.
   *
   * <p>If the URL is invalid, the context is null, or the URL is empty, the
   * onFailed callback (if provided) is executed. The same callback is invoked
   * if the browser app is not available or an exception occurs during start.
   *
   * @param context    The context used to start the browser intent.
   * @param webAddress The URL to open in the browser.
   * @param onFailed   Optional callback to run if the URL cannot be opened.
   * @see Intent#ACTION_VIEW
   * @see URLUtility#isValidURL(String)
   */
  public static void openLinkInSystemBrowser(Context context,
                                             String webAddress,
                                             Runnable onFailed) {
    if (context == null
        || webAddress == null
        || webAddress.trim().isEmpty()
        || !URLUtility.isValidURL(webAddress)) {
      if (onFailed != null) onFailed.run();
      return;
    }

    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(webAddress));
    if (!(context instanceof Activity)) {
      intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    try {
      context.startActivity(intent);
    } catch (Exception error) {
      logger.error("Activity not found", error);
      if (onFailed != null) {
        onFailed.run();
      }
    }
  }
}