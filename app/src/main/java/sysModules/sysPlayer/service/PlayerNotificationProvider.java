package sysModules.sysPlayer.service;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.CommandButton;
import androidx.media3.session.DefaultMediaNotificationProvider;
import androidx.media3.session.MediaSession;
import androidx.media3.session.SessionCommand;

import com.google.common.collect.ImmutableList;

import com.nextgen.R;

import coreUtils.library.strings.StringHelper;
import coreUtils.library.views.TextViewsUtils;

/**
 * The notification the player shows.
 *
 * <p>The order of the buttons is decided here rather than left to the default, which
 * puts its own previous and next buttons in and reorders the rest. The order is the
 * one the old player used: repeat, previous, play, next, with shuffle and stop
 * after them. The first three are what the collapsed notification shows, so play and
 * pause are always within reach.
 */
@OptIn(markerClass = UnstableApi.class)
public final class PlayerNotificationProvider extends DefaultMediaNotificationProvider {

  public static final String CHANNEL_ID = "player_playback";
  public static final int NOTIFICATION_ID = 1001;

  @NonNull private final Context appContext;
  /**
   * The title of the track that is being looked up.
   *
   * <p>While a track is being looked up the player holds nothing, and the title of
   * the notification comes from the media the player is holding. This is the
   * title of the track that is on its way, so the notification names it straight
   * away rather than when the stream is ready.
   */
  @Nullable private volatile String loadingTitle;

  public PlayerNotificationProvider(@NonNull Context context) {
    super(context);
    this.appContext = context.getApplicationContext();
  }

  public PlayerNotificationProvider(@NonNull Context context,
                                     @NonNull String channelId,
                                     int channelNameResourceId) {
    super(context, notificationId -> NOTIFICATION_ID, channelId, channelNameResourceId);
    this.appContext = context.getApplicationContext();
  }

  /**
   * The title of the track that is being looked up, if there is one.
   */
  public void setLoadingTitle(@Nullable String title) {
    this.loadingTitle = title == null || title.trim().isEmpty() ? null : title.trim();
  }

  @Nullable
  @Override
  protected CharSequence getNotificationContentTitle(@NonNull MediaMetadata metadata) {
    final CharSequence title = super.getNotificationContentTitle(metadata);
    if (title != null && title.length() > 0) {
      return TextViewsUtils.normalizeTallSymbols(title.toString(), 0.85f);
    }
    // The player holds nothing while a track is being looked up, so the title of
    // the track that is on its way is used instead.
    final String loading = loadingTitle;
    return loading == null ? title : TextViewsUtils.normalizeTallSymbols(loading, 0.85f);
  }

  @NonNull
  @Override
  protected ImmutableList<CommandButton> getMediaButtons(
      @NonNull MediaSession session,
      @NonNull Player.Commands playerCommands,
      @NonNull ImmutableList<CommandButton> mediaButtonPreferences,
      boolean showPauseButton) {
    final ImmutableList<CommandButton> custom = session.getCustomLayout();
    if (custom.isEmpty()) {
      return super.getMediaButtons(session, playerCommands, mediaButtonPreferences,
          showPauseButton);
    }

    CommandButton repeat = null;
    CommandButton shuffle = null;
    CommandButton previous = null;
    CommandButton next = null;
    CommandButton stop = null;
    for (final CommandButton button : custom) {
      if (isCommand(button, SessionActions.REPEAT)) {
        repeat = button;
      } else if (isCommand(button, SessionActions.SHUFFLE)) {
        shuffle = button;
      } else if (isCommand(button, SessionActions.PREVIOUS)) {
        previous = button;
      } else if (isCommand(button, SessionActions.NEXT)) {
        next = button;
      } else if (isCommand(button, SessionActions.STOP)) {
        stop = button;
      }
    }
    if (repeat == null && shuffle == null && previous == null && next == null) {
      return super.getMediaButtons(session, playerCommands, mediaButtonPreferences,
          showPauseButton);
    }

    final CommandButton playPause = new CommandButton.Builder(
            showPauseButton ? CommandButton.ICON_PAUSE : CommandButton.ICON_PLAY)
        .setPlayerCommand(Player.COMMAND_PLAY_PAUSE)
        .setDisplayName(StringHelper.getText(showPauseButton
            ? R.string.player_notification_pause
            : R.string.player_notification_play))
        .build();

    final ImmutableList.Builder<CommandButton> buttons = ImmutableList.builder();
    if (repeat != null) buttons.add(repeat);
    if (previous != null) buttons.add(previous);
    buttons.add(playPause);
    if (next != null) buttons.add(next);
    if (shuffle != null) buttons.add(shuffle);
    if (stop != null) buttons.add(stop);
    return buttons.build();
  }

  private static boolean isCommand(@NonNull CommandButton button,
                                   @NonNull SessionCommand command) {
    final SessionCommand sessionCommand = button.sessionCommand;
    if (sessionCommand == null) return false;
    return sessionCommand.customAction.equals(command.customAction);
  }
}
