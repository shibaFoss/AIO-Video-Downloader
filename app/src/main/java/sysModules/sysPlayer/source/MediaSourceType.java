package sysModules.sysPlayer.source;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import sysModules.sysPlayer.data.PlayerTrackRow;

/**
 * The kinds of playable item the player understands.
 *
 * <p>The code is what lands in the {@code type} column of a track row, so it must stay
 * stable across releases. The legacy names are kept so old rows can still be read.
 */
public enum MediaSourceType {

  NEW_PIPE(PlayerTrackRow.TYPE_NEW_PIPE),
  CINE_STREAM(PlayerTrackRow.TYPE_CINE_STREAM),
  DIRECT_URL(PlayerTrackRow.TYPE_DIRECT_URL),
  LOCAL_FILE(PlayerTrackRow.TYPE_LOCAL_FILE),
  DOWNLOADED(PlayerTrackRow.TYPE_DOWNLOADED);

  private final String code;

  MediaSourceType(@NonNull String code) {
    this.code = code;
  }

  @NonNull
  public String code() {
    return code;
  }

  /**
   * Whether resolving this kind of item needs the network.
   */
  public boolean isRemote() {
    return this == NEW_PIPE || this == CINE_STREAM || this == DIRECT_URL;
  }

  public boolean isLocal() {
    return this == LOCAL_FILE || this == DOWNLOADED;
  }

  @Nullable
  public static MediaSourceType fromCode(@Nullable String code) {
    if (code == null || code.isEmpty()) return null;
    for (final MediaSourceType type : values()) {
      if (type.code.equals(code)) return type;
    }
    return null;
  }

  /**
   * Reads a stored type, accepting the names written by earlier versions of the module.
   */
  @Nullable
  public static MediaSourceType fromStored(@Nullable String value) {
    if (value == null || value.isEmpty()) return null;
    final MediaSourceType byCode = fromCode(value);
    if (byCode != null) return byCode;
    for (final MediaSourceType type : values()) {
      if (type.name().equals(value)) return type;
    }
    if ("MOVIE".equals(value)) return DIRECT_URL;
    return null;
  }
}
