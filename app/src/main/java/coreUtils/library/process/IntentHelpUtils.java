package coreUtils.library.process;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;

import java.util.Collections;
import java.util.List;

public final class IntentHelpUtils {
  
  private static final LoggerUtils logger = LoggerUtils.from(IntentHelpUtils.class);
  
  private IntentHelpUtils() {}
  
  public static List<ResolveInfo> getMatchingActivities(Activity activity, Intent intent) {
    if (intent == null || activity == null) return Collections.emptyList();
    return activity.getPackageManager().queryIntentActivities(intent, 0);
  }
  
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
  
  public static boolean canHandleIntent(Activity activity, Intent intent) {
    if (intent == null || activity == null) return false;
    PackageManager packageManager = activity.getPackageManager();
    List<ResolveInfo> activities = packageManager.queryIntentActivities(intent, 0);
    return !activities.isEmpty();
  }
  
  public static boolean startActivityIfPossible(Activity activity, Intent intent) {
    if (intent == null || activity == null) return false;
    if (canHandleIntent(activity, intent)) {
      activity.startActivity(intent);
      return true;
    }
    return false;
  }
  
  public static String getPackageNameForIntent(Activity activity, Intent intent) {
    if (intent == null || activity == null) return "";
    PackageManager packageManager = activity.getPackageManager();
    List<ResolveInfo> activities = packageManager.queryIntentActivities(intent, 0);
    if (!activities.isEmpty()) return activities.get(0).activityInfo.packageName;
    return "";
  }
  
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
  
  public static void openYouTubeApp(Context context, String url, Runnable onError) {
    openAppWithUrl(context, (url != null ? url : "https://www.youtube.com"),
      "com.google.android.youtube", onError);
  }
  
  public static void openInstagramApp(Context context, String url, Runnable onError) {
    openAppWithUrl(context, (url != null ? url : "http://instagram.com"),
      "com.instagram.android", onError);
  }
  
  public static void openWhatsappApp(Context context, Runnable onError) {
    launchPackage(context, "com.whatsapp", "whatsapp", onError);
  }
  
  public static void openYouTubeMusicApp(Context context, Runnable onError) {
    launchPackage(context, "com.google.android.apps.youtube.music", "youtube music", onError);
  }
  
  public static void openSoundCloudApp(Context context, Runnable onError) {
    launchPackage(context, "com.soundcloud.android", "soundcloud", onError);
  }
  
  public static void openPinterestApp(Context context, Runnable onError) {
    launchPackage(context, "com.pinterest", "pinterest", onError);
  }
  
  public static void openTikTokApp(Context context, Runnable onError) {
    launchPackage(context, "com.zhiliaoapp.musically", "tiktok", onError);
  }
  
  public static void openDailymotionApp(Context context, Runnable onError) {
    launchPackage(context, "com.dailymotion.dailymotion", "dailymotion", onError);
  }
  
  public static void openRedditApp(Context context, Runnable onError) {
    launchPackage(context, "com.reddit.frontpage", "reddit", onError);
  }
  
  public static void openXApp(Context context, Runnable onError) {
    launchPackage(context, "com.twitter.android", "twitter", onError);
  }
  
  public static void openTedTalksApp(Context context, Runnable onError) {
    launchPackage(context, "com.ted.android", "ted-talk", onError);
  }
  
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