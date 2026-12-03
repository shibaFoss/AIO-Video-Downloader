package coreUtils.base;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.IBinder;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.tubeaio.R;

import coreUtils.library.process.LoggerUtils;

/**
 * The service that keeps the application's process alive while the user is away.
 *
 * <p>Swiping the app out of the recents list destroys the task and, with it, every
 * screen. It does not stop a foreground service: the process stays warm, so the
 * next launch finds {@link sysModules.sysPlayer.PlaybackRuntime}, the ObjectBox
 * store, the movie plugins and the shared libraries already built instead of
 * starting from nothing. The player has its own service for as long as media is
 * playing; this one covers the rest of the time.
 *
 * <p><strong>What it is not:</strong> it does not play anything and it does not
 * decide anything. It has no binder and no client. Its whole job is to hold the
 * process up and show a way back into the app.
 *
 * <p><strong>Lifecycle:</strong> {@link #ensureRunning(Context)} is called from
 * {@link BaseActivity#onResume()} on the screens that take part in the app-wide
 * resume work. The notification stays until the user taps Stop on it, force-stops
 * the application, or the device restarts. {@code START_STICKY} asks the system
 * to bring the service back if it kills the process for memory.
 */
public final class KeepAliveService extends Service {

  /** The channel the persistent notification is posted on. */
  public static final String CHANNEL_ID = "app_keep_alive";

  /**
   * The notification's number. The player's notification uses 1001, so the two
   * do not replace each other.
   */
  public static final int NOTIFICATION_ID = 1002;

  /** Stops the service, from the notification's Stop action. */
  private static final String ACTION_STOP = "coreUtils.base.KeepAliveService.STOP";

  private static final LoggerUtils logger = LoggerUtils.from(KeepAliveService.class);

  /**
   * Whether the service is up. It is written on the main thread only.
   *
   * <p>It is here rather than in the activity so that every screen's resume does
   * not send another start command to a service that is already running.
   */
  private static volatile boolean running;

  /**
   * Starts the service if it is not running.
   *
   * <p>Only call this while the app is in front of the user: starting a foreground
   * service from the background is refused on Android 12 and later.
   */
  public static void ensureRunning(@NonNull Context context) {
    if (running) return;
    try {
      ContextCompat.startForegroundService(context,
          new Intent(context, KeepAliveService.class));
    } catch (RuntimeException notAllowed) {
      // The app is not allowed to start a foreground service right now. The next
      // resume from a visible screen tries again.
      logger.debug("The keep-alive service was not allowed to start");
    }
  }

  /**
   * Stops the service, if it is running.
   */
  public static void stop(@NonNull Context context) {
    context.stopService(new Intent(context, KeepAliveService.class));
  }

  @Override
  public void onCreate() {
    super.onCreate();
    createChannel();
    startForeground(NOTIFICATION_ID, buildNotification());
    running = true;
  }

  @Override
  public int onStartCommand(@Nullable Intent intent, int flags, int startId) {
    if (intent != null && ACTION_STOP.equals(intent.getAction())) {
      stopSelf();
      return START_NOT_STICKY;
    }
    // The process going away is the one thing this service exists to make less
    // likely, so it asks to be brought back when the system kills it anyway.
    return START_STICKY;
  }

  @Override
  public void onDestroy() {
    running = false;
    super.onDestroy();
  }

  @Nullable
  @Override
  public IBinder onBind(@NonNull Intent intent) {
    return null;
  }

  /**
   * The notification is quiet and cannot be dismissed while the service runs:
   * it is the service's foreground notification, and it is the way back into the
   * app.
   */
  @NonNull
  private Notification buildNotification() {
    final NotificationCompat.Builder builder =
        new NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_search_file)
            .setContentTitle(getString(R.string.brand))
            .setContentText(getString(R.string.keep_alive_notification_text))
            .setContentIntent(openAppIntent())
            .setOngoing(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE);

    final PendingIntent stop = stopIntent();
    if (stop != null) {
      builder.addAction(0, getString(R.string.keep_alive_notification_stop), stop);
    }
    return builder.build();
  }

  /**
   * Tapping the notification opens the app the way its icon does, so the opening
   * screen still decides where the user belongs.
   */
  @Nullable
  private PendingIntent openAppIntent() {
    final Intent launch = getPackageManager().getLaunchIntentForPackage(getPackageName());
    if (launch == null) return null;
    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
    return PendingIntent.getActivity(this, 0, launch,
        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
  }

  @Nullable
  private PendingIntent stopIntent() {
    final Intent stop = new Intent(this, KeepAliveService.class).setAction(ACTION_STOP);
    return PendingIntent.getService(this, 1, stop,
        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
  }

  /**
   * Creates the channel once. A low importance channel has no sound, no vibration
   * and no badge, which is what a service that only says "the app is here" should
   * have.
   */
  private void createChannel() {
    final NotificationManager manager =
        (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
    if (manager == null) return;
    final NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
        getString(R.string.keep_alive_notification_channel_name),
        NotificationManager.IMPORTANCE_LOW);
    channel.setDescription(getString(R.string.keep_alive_notification_channel_desc));
    channel.setShowBadge(false);
    channel.setSound(null, null);
    manager.createNotificationChannel(channel);
  }
}
