package sysModules.sysPlayer.service;

import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.media3.session.SessionCommand;

/**
 * The commands the notification and the system controls can send.
 *
 * <p>Repeat and shuffle are not part of the standard set of playback commands, so
 * they are carried as commands of their own and handled by the director.
 */
public final class SessionActions {

  @NonNull public static final String ACTION_REPEAT = "sysModules.sysPlayer.REPEAT";
  @NonNull public static final String ACTION_SHUFFLE = "sysModules.sysPlayer.SHUFFLE";
  @NonNull public static final String ACTION_STOP = "sysModules.sysPlayer.STOP";
  @NonNull public static final String ACTION_NEXT = "sysModules.sysPlayer.NEXT";
  @NonNull public static final String ACTION_PREVIOUS = "sysModules.sysPlayer.PREVIOUS";

  @NonNull public static final SessionCommand REPEAT =
      new SessionCommand(ACTION_REPEAT, Bundle.EMPTY);
  @NonNull public static final SessionCommand SHUFFLE =
      new SessionCommand(ACTION_SHUFFLE, Bundle.EMPTY);
  @NonNull public static final SessionCommand STOP =
      new SessionCommand(ACTION_STOP, Bundle.EMPTY);
  @NonNull public static final SessionCommand NEXT =
      new SessionCommand(ACTION_NEXT, Bundle.EMPTY);
  @NonNull public static final SessionCommand PREVIOUS =
      new SessionCommand(ACTION_PREVIOUS, Bundle.EMPTY);

  private SessionActions() {
  }
}
