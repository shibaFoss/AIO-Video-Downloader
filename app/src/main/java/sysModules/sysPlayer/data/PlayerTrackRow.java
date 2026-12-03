package sysModules.sysPlayer.data;

import io.objectbox.annotation.Entity;
import io.objectbox.annotation.Id;
import io.objectbox.annotation.Index;

@Entity
public final class PlayerTrackRow {

  public static final String TYPE_NEW_PIPE = "npipe";
  public static final String TYPE_CINE_STREAM = "cine";
  public static final String TYPE_DIRECT_URL = "dir";
  public static final String TYPE_LOCAL_FILE = "loc";
  public static final String TYPE_DOWNLOADED = "dl";

  @Id public long id;
  @Index public long queueId;

  @Index public String type;
  @Index public String trackId;

  public int ordinal;
  public String title;
  public String artwork;
  public String uploader;

  public String payloadJson;
  public String builtInSubtitlesJson;
  public String attachedSubtitlesJson;
  public String overridesJson;
  public long durationMs;
  public long positionMs;

  public long playedAt;
  public boolean completed;
  public boolean missing;

  public PlayerTrackRow() {}
}
