package sysModules.sysPlayer.director;

/**
 * What a command to the player did.
 *
 * <p>A command that had nothing to do says so, so that a screen can tell the viewer
 * why the button they pressed did not move anything, instead of leaving them
 * guessing.
 */
public enum PlaybackOutcome {

  /** The command did what it was asked to do. */
  OK,

  /** There is nothing before the current track. */
  NO_PREVIOUS,

  /** There is nothing after the current track. */
  NO_NEXT,

  /** There is no track at the position that was asked for. */
  NO_MEDIA,

  /** The item is not something the player can play, so it was not put in the queue. */
  NOT_PLAYABLE,

  /** The track is being looked up. It is on its way, not missing. */
  RESOLVING,

  /** The command could not be carried out. */
  FAILED;

  /**
   * Whether the command did what it was asked to do.
   */
  public boolean isOk() {
    return this == OK;
  }
}
