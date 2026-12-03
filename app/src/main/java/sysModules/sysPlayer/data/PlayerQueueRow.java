package sysModules.sysPlayer.data;

import io.objectbox.annotation.Entity;
import io.objectbox.annotation.Id;
import io.objectbox.annotation.Index;

@Entity
public final class PlayerQueueRow {

  public static final int KIND_PLAYLIST = 0;
  public static final int KIND_NOW_PLAYING = 1;

  @Id public long id;
  @Index public String name;

  public int kind = KIND_NOW_PLAYING;
  public long createdAt;
  public long updatedAt;

  public PlayerQueueRow() {}

  public PlayerQueueRow(String name, int kind, long now) {
    this.name = name;
    this.kind = kind;
    this.createdAt = now;
    this.updatedAt = now;
  }

  public boolean isNowPlaying() {
    return kind == KIND_NOW_PLAYING;
  }
}
