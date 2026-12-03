package sysModules.sysPlayer.service;

import android.app.PendingIntent;
import android.content.Context;
import android.service.notification.StatusBarNotification;
import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.core.app.NotificationCompat;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.CommandButton;

import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;
import androidx.media3.session.SessionCommand;
import androidx.media3.session.SessionCommands;
import androidx.media3.session.SessionResult;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;

import com.nextgen.R;

import java.util.ArrayList;
import java.util.List;

import sysModules.sysPlayer.PlaybackRuntime;
import sysModules.sysPlayer.data.PlayerTrackRow;
import sysModules.sysPlayer.director.DirectorState;
import sysModules.sysPlayer.director.PlaybackDirector;
import sysModules.sysPlayer.director.RepeatMode;
import sysModules.sysPlayer.source.SourceError;

/**
 * The service that owns the media session.
 *
 * <p>The session lives here rather than in whatever screen started the playback, so
 * it survives the screen going away and the notification keeps working. The service
 * never decides what plays: it hands the commands to the director.
 */
@OptIn(markerClass = UnstableApi.class)
public final class PlaybackService extends MediaSessionService {

  @Nullable private MediaSession session;
  @Nullable private PlayerNotificationProvider notificationProvider;

  @Override
  public void onCreate() {
    super.onCreate();
    PlaybackRuntime.initialize(this);
    final PlaybackRuntime runtime = PlaybackRuntime.get();

    final PlayerNotificationProvider provider = new PlayerNotificationProvider(this,
        PlayerNotificationProvider.CHANNEL_ID,
        R.string.player_notification_channel_name);
    setMediaNotificationProvider(provider);
    this.notificationProvider = provider;

    final DirectorState state = runtime.director().state();
    session = new MediaSession.Builder(this, runtime.player())
        .setId("sysModules.sysPlayer")
        .setSessionActivity(sessionActivity())
        .setCustomLayout(notificationButtons(this, state.repeat(), state.shuffled()))
        .setCallback(new DirectorCallback(runtime))
        .build();
    addSession(session);
    runtime.attachService(this);
    runtime.director().addListener(stateListener);
  }

  /**
   * Keeps the notification showing the mode that is actually on.
   */
  private final PlaybackDirector.Listener stateListener = new PlaybackDirector.Listener() {
    @Override
    public void onStateChanged(@NonNull DirectorState state) {
      final MediaSession current = session;
      if (current == null) return;
      current.setCustomLayout(notificationButtons(PlaybackService.this,
          state.repeat(), state.shuffled()));
    }

    @Override
    public void onTrackChanged(@Nullable PlayerTrackRow track) {
      // The notification names the track that is playing. While a track is being
      // looked up the player holds nothing, so the title of the track that is on
      // its way is used and the notification is replaced at once. Nothing on the
      // notification says that a link is loading: it says the title of the video.
      final PlayerNotificationProvider provider = notificationProvider;
      if (provider == null) return;
      provider.setLoadingTitle(track == null ? null : track.title);
      final MediaSession current = session;
      if (current == null) return;
      onUpdateNotification(current, false);
    }

    @Override
    public void onPlaybackStarted(@NonNull PlayerTrackRow track) {
    }

    @Override
    public void onTrackError(@NonNull PlayerTrackRow track, @NonNull SourceError error) {
    }

    @Override
    public void onArtworkChanged(long trackId) {
      final MediaSession current = session;
      if (current == null) return;
      onUpdateNotification(current, false);
    }
  };

  @Override
  @Nullable
  public MediaSession onGetSession(@NonNull MediaSession.ControllerInfo controllerInfo) {
    return session;
  }

  @Override
  public int onStartCommand(@Nullable Intent intent, int flags, int startId) {
    final int result = super.onStartCommand(intent, flags, startId);
    // The service may have been started as a foreground service before there is
    // anything to play. A service that was started that way has to show something
    // straight away or the system takes the application down.
    if (session != null) showPlaceholder();
    return result;
  }

  /**
   * A notification that says the player is getting ready.
   *
   * <p>It is only shown when the player's own notification is not already up. The
   * player posts its notification with the same number, so showing this one after
   * the player's would replace the real one with a bare message.
   */
  private void showPlaceholder() {
    try {
      if (isNotificationShowing(PlayerNotificationProvider.NOTIFICATION_ID)) return;
      final NotificationCompat.Builder builder =
          new NotificationCompat.Builder(this, PlayerNotificationProvider.CHANNEL_ID)
              .setSmallIcon(R.drawable.ic_play_arrow)
              .setContentTitle(getString(R.string.player_notification_channel_name))
              .setContentText(getString(R.string.player_loading))
              .setOngoing(true)
              .setPriority(NotificationCompat.PRIORITY_LOW);
      startForeground(PlayerNotificationProvider.NOTIFICATION_ID, builder.build());
    } catch (RuntimeException notAllowed) {
      // Posting a notification needs permission on newer systems, and going to the
      // front needs the app to be allowed to. The player's own notification takes
      // over as soon as it can.
    }
  }

  private boolean isNotificationShowing(int id) {
    try {
      final android.app.NotificationManager manager =
          (android.app.NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
      if (manager == null) return false;
      final StatusBarNotification[] active = manager.getActiveNotifications();
      if (active == null) return false;
      for (final StatusBarNotification posted : active) {
        if (posted.getId() == id) return true;
      }
    } catch (RuntimeException unavailable) {
      return false;
    }
    return false;
  }

  /**
   * A swipe out of the recents list is not a stop.
   *
   * <p>The task and its screens are gone; the service is not. media3 keeps the
   * service while a session is playing, so the media carries on with its
   * notification and the process stays warm for the next launch. When nothing is
   * playing the base class takes the service down, which is also the moment
   * {@link #onDestroy()} writes the session down.
   *
   * <p>There is nothing to do here. The player used to be stopped from this method,
   * which emptied it before the base class looked at it, and every swipe was a cold
   * start afterwards.
   */
  @Override
  public void onTaskRemoved(@Nullable Intent rootIntent) {
    super.onTaskRemoved(rootIntent);
  }

  @Override
  public void onDestroy() {
    final PlaybackRuntime runtime = runtimeOrNull();
    if (runtime != null) {
      runtime.director().removeListener(stateListener);
      runtime.detachService(this);
      // The player lives in the runtime, not in the service, so the service has to
      // tell it to stop. Otherwise the audio carries on with no way to reach it.
      runtime.director().stop();
    }
    if (session != null) {
      removeSession(session);
      session.release();
      session = null;
    }
    super.onDestroy();
  }

  /**
   * The runtime, or nothing when it was never built.
   */
  @Nullable
  private static PlaybackRuntime runtimeOrNull() {
    try {
      return PlaybackRuntime.get();
    } catch (IllegalStateException notBuilt) {
      return null;
    }
  }

  /**
   * The buttons the notification shows, in the order they are shown.
   */
  @NonNull
  static List<CommandButton> notificationButtons(@NonNull Context context,
                                                 @NonNull RepeatMode repeat,
                                                 boolean shuffled) {
    final List<CommandButton> buttons = new ArrayList<>();
    buttons.add(new CommandButton.Builder()
        .setIconResId(repeatIcon(repeat))
        .setDisplayName(context.getString(R.string.player_notification_repeat))
        .setSessionCommand(SessionActions.REPEAT)
        .build());
    buttons.add(new CommandButton.Builder()
        .setIconResId(shuffled ? R.drawable.ic_shuffle_active : R.drawable.ic_shuffle)
        .setDisplayName(context.getString(R.string.player_notification_shuffle))
        .setSessionCommand(SessionActions.SHUFFLE)
        .build());
    buttons.add(new CommandButton.Builder()
        .setIconResId(R.drawable.ic_skip_previous)
        .setDisplayName(context.getString(R.string.player_notification_previous))
        .setSessionCommand(SessionActions.PREVIOUS)
        .build());
    buttons.add(new CommandButton.Builder()
        .setIconResId(R.drawable.ic_play_arrow)
        .setDisplayName(context.getString(R.string.player_notification_play))
        .setPlayerCommand(Player.COMMAND_PLAY_PAUSE)
        .build());
    buttons.add(new CommandButton.Builder()
        .setIconResId(R.drawable.ic_skip_next)
        .setDisplayName(context.getString(R.string.player_notification_next))
        .setSessionCommand(SessionActions.NEXT)
        .build());
    buttons.add(new CommandButton.Builder()
        .setIconResId(R.drawable.ic_close_cross)
        .setDisplayName(context.getString(R.string.player_notification_stop))
        .setSessionCommand(SessionActions.STOP)
        .build());
    return buttons;
  }

  /**
   * The icon that shows which repeat mode is on.
   */
  private static int repeatIcon(@NonNull RepeatMode repeat) {
    switch (repeat) {
      case ONE:
        return R.drawable.ic_repeat_one;
      case ALL:
        return R.drawable.ic_repeat_all;
      case NONE:
      default:
        return R.drawable.ic_repeat_disable;
    }
  }

  @NonNull
  private PendingIntent sessionActivity() {
    // The notification is tapped to open the PLAYER, on the track that is
    // playing. An intent with nothing in it resolves to nothing at all.
    //
    // The intent carries nothing: a session level PendingIntent is made once,
    // so it cannot name a track that changes. The player asks the director what
    // is playing, and that is the track it comes up on.
    final Intent intent = new Intent(Intent.ACTION_MAIN);
    intent.setClassName(this, "userInterface.videoPlayer.MediaPlayerActivity");
    intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
    return PendingIntent.getActivity(this, 0, intent,
        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
  }

  /**
   * Turns the notification commands into things the director does.
   */
  private static final class DirectorCallback implements MediaSession.Callback {

    @NonNull private final PlaybackRuntime runtime;

    DirectorCallback(@NonNull PlaybackRuntime runtime) {
      this.runtime = runtime;
    }

    @Override
    public MediaSession.ConnectionResult onConnect(@NonNull MediaSession session,
                                                    @NonNull MediaSession.ControllerInfo controller) {
      // The default result of this callback in this version of the player allows
      // nothing at all, so the commands are spelled out rather than taken from it.
      //
      // The commands that would let a controller put its own items into the player
      // are left out on purpose. The queue belongs to the director, and a
      // controller that could replace it would quietly take the playlist away.
      final SessionCommands commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
          .buildUpon()
          .add(SessionActions.REPEAT)
          .add(SessionActions.SHUFFLE)
          .add(SessionActions.STOP)
          .add(SessionActions.NEXT)
          .add(SessionActions.PREVIOUS)
          .build();
      final Player.Commands playerCommands = new Player.Commands.Builder()
          .addAll(Player.COMMAND_PLAY_PAUSE,
              Player.COMMAND_PREPARE,
              Player.COMMAND_STOP,
              Player.COMMAND_SEEK_TO_DEFAULT_POSITION,
              Player.COMMAND_SEEK_TO_PREVIOUS,
              Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
              Player.COMMAND_SEEK_TO_NEXT,
              Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
              Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
              Player.COMMAND_SET_SPEED_AND_PITCH)
          .build();
      return MediaSession.ConnectionResult.accept(commands, playerCommands);
    }

    @Override
    public ListenableFuture<SessionResult> onCustomCommand(
        @NonNull MediaSession session,
        @NonNull MediaSession.ControllerInfo controller,
        @NonNull SessionCommand command,
        @NonNull Bundle args) {
      final String action = command.customAction;
      if (SessionActions.ACTION_REPEAT.equals(action)) {
        runtime.director().setRepeat(runtime.director().state().repeat().cycleNext());
        return Futures.immediateFuture(new SessionResult(SessionResult.RESULT_SUCCESS));
      }
      if (SessionActions.ACTION_SHUFFLE.equals(action)) {
        runtime.director().toggleShuffle();
        return Futures.immediateFuture(new SessionResult(SessionResult.RESULT_SUCCESS));
      }
      if (SessionActions.ACTION_STOP.equals(action)) {
        runtime.director().stop();
        return Futures.immediateFuture(new SessionResult(SessionResult.RESULT_SUCCESS));
      }
      if (SessionActions.ACTION_NEXT.equals(action)) {
        runtime.director().next();
        return Futures.immediateFuture(new SessionResult(SessionResult.RESULT_SUCCESS));
      }
      if (SessionActions.ACTION_PREVIOUS.equals(action)) {
        runtime.director().previous();
        return Futures.immediateFuture(new SessionResult(SessionResult.RESULT_SUCCESS));
      }
      return MediaSession.Callback.super.onCustomCommand(session, controller, command, args);
    }
  }
}
