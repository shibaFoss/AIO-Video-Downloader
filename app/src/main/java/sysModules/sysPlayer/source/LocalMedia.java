package sysModules.sysPlayer.source;

/**
 * What is known about a local file after it has been looked at.
 *
 * <p>The file being there and the file holding a picture are two different
 * things: a file that is not there cannot be played, and a file that is there
 * may hold no picture at all.
 */
final class LocalMedia {

  final boolean present;
  final String artwork;

  private LocalMedia(boolean present, String artwork) {
    this.present = present;
    this.artwork = artwork == null ? "" : artwork;
  }

  static LocalMedia absent() {
    return new LocalMedia(false, "");
  }

  static LocalMedia of(String artwork) {
    return new LocalMedia(true, artwork);
  }
}
