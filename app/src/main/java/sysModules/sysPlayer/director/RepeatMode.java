package sysModules.sysPlayer.director;

import androidx.annotation.NonNull;

import sysModules.sysPlayer.data.PlayerSessionRow;

/**
 * What happens when a track finishes.
 */
public enum RepeatMode {

  NONE(PlayerSessionRow.REPEAT_MODE_NONE),
  ONE(PlayerSessionRow.REPEAT_MODE_ONE),
  ALL(PlayerSessionRow.REPEAT_MODE_ALL);

  private final int persisted;

  RepeatMode(int persisted) {
    this.persisted = persisted;
  }

  /**
   * The value written to the session row.
   */
  public int persistedValue() {
    return persisted;
  }

  /**
   * The next mode in the cycle: none, one, all, none.
   */
  @NonNull
  public RepeatMode cycleNext() {
    return switch (this) {
      case NONE -> ONE;
      case ONE -> ALL;
      case ALL -> NONE;
    };
  }

  @NonNull
  public static RepeatMode fromPersisted(int value) {
    if (value == PlayerSessionRow.REPEAT_MODE_ONE) return ONE;
    if (value == PlayerSessionRow.REPEAT_MODE_ALL) return ALL;
    return NONE;
  }
}
