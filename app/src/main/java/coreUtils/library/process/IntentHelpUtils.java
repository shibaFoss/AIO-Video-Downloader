package coreUtils.library.process;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;

import java.util.Collections;
import java.util.List;

/**
 * Utility class providing helper methods for intent operations, including
 * intent validation, data extraction, activity resolution, and launching
 * specific third-party applications (YouTube, Instagram, WhatsApp, etc.).
 *
 * <p>This class provides methods to check if an intent can be handled,
 * extract data from incoming intents, retrieve package names for matching
 * activities, and safely start activities with fallback error handling.
 *
 * <p>Third-party app launchers include support for YouTube, Instagram,
 * WhatsApp, YouTube Music, SoundCloud, Pinterest, TikTok, Dailymotion,
 * Reddit, X (Twitter), and TED Talks. Each launcher method attempts to
 * open the respective app using its known package name and provides an
 * error callback if the app is not installed.
 *
 * @see #canHandleIntent(Activity, Intent)
 * @see #getIntentData(Activity)
 * @see #getMatchingActivities(Activity, Intent)
 * @see #openYouTubeApp(Context, String, Runnable)
 * @see #openInstagramApp(Context, String, Runnable)
 * @see #openWhatsappApp(Context, Runnable)
 */
public final class IntentHelpUtils {

  private static final LoggerUtils logger = LoggerUtils.from(IntentHelpUtils.class);

  private IntentHelpUtils() {}

  /**
   * Returns a list of activities that can handle the given intent. This method
   * queries the package manager for all activities that match the intent and
   * returns the full list of {@link ResolveInfo} objects. This is useful for
   * displaying a chooser or for inspecting available apps for a specific action.
   *
   * <p>An empty list is returned if the intent is null, the activity is null,
   * or no activities can handle the intent.
   *
   * @param activity The activity context used to access the package manager.
   * @param intent   The intent to resolve. May be null.
   * @return A list of {@link ResolveInfo} objects for activities that can handle
   * the intent, or an empty list if none are found.
   */
  public static List<ResolveInfo> getMatchingActivities(Activity activity, Intent intent) {
    if (intent == null || activity == null) return Collections.emptyList();
    return activity.getPackageManager().queryIntentActivities(intent, 0);
  }

  /**
   * Extracts data from the activity's intent based on its action type.
   * This method handles two common intent actions:
   * <ul>
   * <li>{@link Intent#ACTION_SEND} - Returns the text from {@link Intent#EXTRA_TEXT}.</li>
   * <li>{@link Intent#ACTION_VIEW} - Returns the data URI string from the intent.</li>
   * </ul>
   *
   * <p>This is useful for processing shared content (e.g., URLs, text) from
   * other applications when the activity is launched with an intent.
   *
   * @param activity The activity containing the intent to extract data from.
   * @return The extracted text or URI string, or {@code null} if the activity
   * or intent is null, or the action is not recognized.
   */
  public static String getIntentData(Activity activity) {
    if (activity == null) return null;
    Intent intent = activity.getIntent();
    if (intent == null) return null;

    String action = intent.getAction();
    if (Intent.ACTION_SEND.equals(action)) {
      return intent.getStringExtra(Intent.EXTRA_TEXT);
    } else if (Intent.ACTION_VIEW.equals(action)) {
      return intent.getDataString();
    }
    return null;
  }

  /**
   * Checks whether any activity can handle the given intent. This method queries
   * the package manager to determine if there is at least one activity that can
   * resolve the intent. It is useful for validating intents before attempting to
   * start them.
   *
   * @param activity The activity context used to access the package manager.
   * @param intent   The intent to check. May be null.
   * @return {@code true} if at least one activity can handle the intent,
   * {@code false} otherwise.
   */
  public static boolean canHandleIntent(Activity activity, Intent intent) {
    if (intent == null || activity == null) return false;
    PackageManager packageManager = activity.getPackageManager();
    List<ResolveInfo> activities = packageManager.queryIntentActivities(intent, 0);
    return !activities.isEmpty();
  }

  /**
   * Starts the given intent if there is an activity that can handle it.
   * This method safely attempts to launch an activity by first checking
   * availability via {@link #canHandleIntent(Activity, Intent)} before
   * starting. If the intent cannot be resolved, the method returns false
   * without throwing an exception.
   *
   * @param activity The activity context used to start the intent.
   * @param intent   The intent to start. May be null.
   * @return {@code true} if the intent was successfully started,
   * {@code false} otherwise.
   */
  public static boolean startActivityIfPossible(Activity activity, Intent intent) {
    if (intent == null || activity == null) return false;
    if (canHandleIntent(activity, intent)) {
      activity.startActivity(intent);
      return true;
    }
    return false;
  }

  /**
   * Retrieves the package name of the first activity that can handle the given
   * intent. This method queries the package manager for all activities that
   * match the intent and returns the package name of the first matching activity.
   *
   * <p>This is useful for determining which application will handle a specific
   * intent before launching it, allowing the caller to customize behavior based
   * on the target app.
   *
   * @param activity The activity context used to access the package manager.
   * @param intent   The intent to resolve. May be null.
   * @return The package name of the first matching activity, or an empty string
   * if no activity can handle the intent or the inputs are null.
   */
  public static String getPackageNameForIntent(Activity activity, Intent intent) {
    if (intent == null || activity == null) return "";
    PackageManager packageManager = activity.getPackageManager();
    List<ResolveInfo> activities = packageManager.queryIntentActivities(intent, 0);
    if (!activities.isEmpty()) return activities.get(0).activityInfo.packageName;
    return "";
  }

  /**
   * Opens the Facebook app with a specified target URL. This method attempts to
   * launch the Facebook app using its known package name ("com.facebook.katana").
   * If the app is installed, the URL is opened within the app. If the app is not
   * installed, the fallback error handler is executed.
   *
   * <p>The intent is launched with {@link Intent#FLAG_ACTIVITY_NEW_TASK} to ensure
   * it starts in a new task when called from a non-activity context.
   *
   * @param context   The context used to start the activity.
   * @param targetUrl The URL to open in Facebook (e.g., a profile or page link).
   *                  If null, defaults to "<a href="https://www.facebook.com">...</a>".
   * @param onError   A runnable to execute when the Facebook app is not installed
   *                  or an error occurs. May be null.
   * @return {@code true} if the Facebook app was successfully launched,
   * {@code false} otherwise.
   */
  public static boolean openFacebookApp(Context context, String targetUrl, Runnable onError) {
    try {
      String url = (targetUrl != null) ? targetUrl : "https://www.facebook.com";
      Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
      intent.setPackage("com.facebook.katana");
      intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

      if (intent.resolveActivity(context.getPackageManager()) != null) {
        context.startActivity(intent);
        return true;
      } else {
        if (onError != null) onError.run();
        return false;
      }
    } catch (Exception e) {
      if (onError != null) onError.run();
      return false;
    }
  }

  /**
   * Opens the YouTube app with a specified URL. This method attempts to launch
   * the YouTube app using its known package name ("com.google.android.youtube").
   * If the app is installed, the URL is opened within the app. If the app is not
   * installed, the fallback error handler is executed.
   *
   * <p>The target URL defaults to "<a href="https://www.youtube.com">...</a>" if the provided URL
   * is null. This ensures a valid destination even when no specific URL is given.
   *
   * @param context The context used to start the activity.
   * @param url     The URL to open in YouTube. May be null (defaults to YouTube homepage).
   * @param onError A runnable to execute when the YouTube app is not installed
   *                or an error occurs. May be null.
   * @see #openAppWithUrl(Context, String, String, Runnable)
   */
  public static void openYouTubeApp(Context context, String url, Runnable onError) {
    openAppWithUrl(context, (url != null ? url : "https://www.youtube.com"),
        "com.google.android.youtube", onError);
  }

  /**
   * Opens the Instagram app with a specified URL. This method attempts to launch
   * the Instagram app using its known package name ("com.instagram.android").
   * If the app is installed, the URL is opened within the app. If the app is not
   * installed, the fallback error handler is executed.
   *
   * <p>The target URL defaults to "<a href="http://instagram.com">...</a>" if the provided URL is null.
   *
   * @param context The context used to start the activity.
   * @param url     The URL to open in Instagram. May be null (defaults to Instagram homepage).
   * @param onError A runnable to execute when the Instagram app is not installed
   *                or an error occurs. May be null.
   * @see #openAppWithUrl(Context, String, String, Runnable)
   */
  public static void openInstagramApp(Context context, String url, Runnable onError) {
    openAppWithUrl(context, (url != null ? url : "http://instagram.com"),
        "com.instagram.android", onError);
  }

  /**
   * Opens WhatsApp by launching its main activity. This method attempts to launch
   * the WhatsApp app using its known package name ("com.whatsapp"). If the app is
   * installed, it is opened. If the app is not installed, the fallback error
   * handler is executed.
   *
   * <p>This method uses the "whatsapp" scheme for intent resolution as a fallback
   * for certain device configurations.
   *
   * @param context The context used to start the activity.
   * @param onError A runnable to execute when the WhatsApp app is not installed
   *                or an error occurs. May be null.
   * @see #launchPackage(Context, String, String, Runnable)
   */
  public static void openWhatsappApp(Context context, Runnable onError) {
    launchPackage(context, "com.whatsapp", "whatsapp", onError);
  }

  /**
   * Opens the YouTube Music app by launching its main activity. This method attempts
   * to launch YouTube Music using its known package name
   * ("com.google.android.apps.youtube.music"). If the app is installed, it is opened.
   * If the app is not installed, the fallback error handler is executed.
   *
   * @param context The context used to start the activity.
   * @param onError A runnable to execute when the YouTube Music app is not installed
   *                or an error occurs. May be null.
   * @see #launchPackage(Context, String, String, Runnable)
   */
  public static void openYouTubeMusicApp(Context context, Runnable onError) {
    launchPackage(context, "com.google.android.apps.youtube.music", "youtube music", onError);
  }

  /**
   * Opens the SoundCloud app by launching its main activity. This method attempts
   * to launch SoundCloud using its known package name ("com.soundcloud.android").
   * If the app is installed, it is opened. If the app is not installed, the
   * fallback error handler is executed.
   *
   * @param context The context used to start the activity.
   * @param onError A runnable to execute when the SoundCloud app is not installed
   *                or an error occurs. May be null.
   * @see #launchPackage(Context, String, String, Runnable)
   */
  public static void openSoundCloudApp(Context context, Runnable onError) {
    launchPackage(context, "com.soundcloud.android", "soundcloud", onError);
  }

  /**
   * Opens the Pinterest app by launching its main activity. This method attempts
   * to launch Pinterest using its known package name ("com.pinterest"). If the app
   * is installed, it is opened. If the app is not installed, the fallback error
   * handler is executed.
   *
   * @param context The context used to start the activity.
   * @param onError A runnable to execute when the Pinterest app is not installed
   *                or an error occurs. May be null.
   * @see #launchPackage(Context, String, String, Runnable)
   */
  public static void openPinterestApp(Context context, Runnable onError) {
    launchPackage(context, "com.pinterest", "pinterest", onError);
  }

  /**
   * Opens the TikTok app by launching its main activity. This method attempts
   * to launch TikTok using its known package name ("com.zhiliaoapp.musically").
   * If the app is installed, it is opened. If the app is not installed, the
   * fallback error handler is executed.
   *
   * @param context The context used to start the activity.
   * @param onError A runnable to execute when the TikTok app is not installed
   *                or an error occurs. May be null.
   * @see #launchPackage(Context, String, String, Runnable)
   */
  public static void openTikTokApp(Context context, Runnable onError) {
    launchPackage(context, "com.zhiliaoapp.musically", "tiktok", onError);
  }

  /**
   * Opens the Dailymotion app by launching its main activity. This method attempts
   * to launch Dailymotion using its known package name ("com.dailymotion.dailymotion").
   * If the app is installed, it is opened. If the app is not installed, the
   * fallback error handler is executed.
   *
   * @param context The context used to start the activity.
   * @param onError A runnable to execute when the Dailymotion app is not installed
   *                or an error occurs. May be null.
   * @see #launchPackage(Context, String, String, Runnable)
   */
  public static void openDailymotionApp(Context context, Runnable onError) {
    launchPackage(context, "com.dailymotion.dailymotion", "dailymotion", onError);
  }

  /**
   * Opens the Reddit app by launching its main activity. This method attempts
   * to launch Reddit using its known package name ("com.reddit.frontpage").
   * If the app is installed, it is opened. If the app is not installed, the
   * fallback error handler is executed.
   *
   * @param context The context used to start the activity.
   * @param onError A runnable to execute when the Reddit app is not installed
   *                or an error occurs. May be null.
   * @see #launchPackage(Context, String, String, Runnable)
   */
  public static void openRedditApp(Context context, Runnable onError) {
    launchPackage(context, "com.reddit.frontpage", "reddit", onError);
  }

  /**
   * Opens the X (formerly Twitter) app by launching its main activity. This method
   * attempts to launch X using its known package name ("com.twitter.android").
   * If the app is installed, it is opened. If the app is not installed, the
   * fallback error handler is executed.
   *
   * @param context The context used to start the activity.
   * @param onError A runnable to execute when the X app is not installed
   *                or an error occurs. May be null.
   * @see #launchPackage(Context, String, String, Runnable)
   */
  public static void openXApp(Context context, Runnable onError) {
    launchPackage(context, "com.twitter.android", "twitter", onError);
  }

  /**
   * Opens the TED Talks app by launching its main activity. This method attempts
   * to launch TED Talks using its known package name ("com.ted.android").
   * If the app is installed, it is opened. If the app is not installed, the
   * fallback error handler is executed.
   *
   * @param context The context used to start the activity.
   * @param onError A runnable to execute when the TED Talks app is not installed
   *                or an error occurs. May be null.
   * @see #launchPackage(Context, String, String, Runnable)
   */
  public static void openTedTalksApp(Context context, Runnable onError) {
    launchPackage(context, "com.ted.android", "ted-talk", onError);
  }

  /**
   * Opens a specific URL using a designated application package. This method attempts
   * to launch the given URL with the specified package name (e.g., opening a YouTube
   * URL with the YouTube app). If the target app is not installed, the onError
   * callback is invoked.
   *
   * <p>This is useful for deep linking into specific apps rather than using the
   * generic system browser intent.
   *
   * @param context     The context used to start the activity.
   * @param url         The URL to open (e.g., "<a href="https://www.youtube.com/watch?v=">...</a>...").
   * @param packageName The package name of the app to handle the intent.
   * @param onError     Optional callback to run if the app is not installed or
   *                    an error occurs. May be null.
   * @see Intent#ACTION_VIEW
   */
  private static void openAppWithUrl(Context context, String url,
                                     String packageName, Runnable onError) {
    try {
      Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
      intent.setPackage(packageName);
      intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

      if (intent.resolveActivity(context.getPackageManager()) != null) {
        context.startActivity(intent);
      } else if (onError != null) {
        onError.run();
      }
    } catch (Exception error) {
      if (onError != null) onError.run();
    }
  }

  /**
   * Launches a specific application by its package name using the system's
   * launch intent. This method attempts to open the app's main activity.
   * If the app is not installed, the onError callback is invoked.
   *
   * <p>This is useful for providing "Open App" functionality when the app
   * is already installed on the device.
   *
   * @param context     The context used to start the activity.
   * @param packageName The package name of the app to launch.
   * @param logName     A friendly name for logging purposes (e.g., "YouTube").
   * @param onError     Optional callback to run if the app is not installed or
   *                    an error occurs. May be null.
   * @see PackageManager#getLaunchIntentForPackage(String)
   */
  private static void launchPackage(Context context, String packageName,
                                    String logName, Runnable onError) {
    try {
      PackageManager pm = context.getPackageManager();
      Intent intent = pm.getLaunchIntentForPackage(packageName);
      if (intent != null) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(intent);
      } else if (onError != null) {
        onError.run();
      }
    } catch (Exception error) {
      logger.error("Error in opening " + logName + ":", error);
      if (onError != null) onError.run();
    }
  }
}