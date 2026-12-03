package sysModules.sysPlayer.data;

import io.objectbox.annotation.Entity;
import io.objectbox.annotation.Id;

@Entity
public final class PlayerSessionRow {

  public static final int REPEAT_MODE_NONE = 0;
  public static final int REPEAT_MODE_ONE = 1;
  public static final int REPEAT_MODE_ALL = 2;

  public static final String PLAY_MODE_AUTO = "AUTO";
  public static final String PLAY_MODE_AUDIO = "AUDIO";
  public static final String PLAY_MODE_VIDEO = "VIDEO";

  @Id public long id = 0;

  public long queueId;
  public long trackId;
  public long positionMs;
  public boolean shuffled;
  public int ordinal;

  public int repeatMode = REPEAT_MODE_NONE;
  public String playMode = PLAY_MODE_AUTO;
  public long updatedAt;

  public PlayerSessionRow() {}
}
