package sysModules.sysPlayer.director;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import sysModules.sysPlayer.engine.PlayerStatus;
import sysModules.sysPlayer.source.SourceError;

/**
 * What the player is doing, as one immutable snapshot.
 *
 * <p>Everything a screen needs to know that does not change from one frame to the
 * next is here. The facts that do change from one frame to the next — the position,
 * the buffered position, whether the media is moving — are not: they are read from
 * {@link PlaybackFacts} at the moment they are wanted.
 */
public final class DirectorState {

  private final long queueId;
  private final long trackId;
  private final int ordinal;
  private final int size;
  @NonNull private final PlayerStatus status;
  @NonNull private final RepeatMode repeat;
  private final boolean shuffled;
  @NonNull private final PlayMode playMode;
  private final boolean hasTrack;
  private final boolean resolving;
  @Nullable private final SourceError lastError;

  private DirectorState(@NonNull Builder builder) {
    this.queueId = builder.queueId;
    this.trackId = builder.trackId;
    this.ordinal = builder.ordinal;
    this.size = builder.size;
    this.status = builder.status;
    this.repeat = builder.repeat;
    this.shuffled = builder.shuffled;
    this.playMode = builder.playMode;
    this.hasTrack = builder.hasTrack;
    this.resolving = builder.resolving;
    this.lastError = builder.lastError;
  }

  @NonNull
  public static Builder builder() {
    return new Builder();
  }

  /**
   * The queue that is playing.
   */
  public long queueId() {
    return queueId;
  }

  /**
   * The track that is playing.
   */
  public long trackId() {
    return trackId;
  }

  /**
   * The position of the current track in the order the user sees.
   */
  public int ordinal() {
    return ordinal;
  }

  /**
   * How many tracks the queue holds.
   */
  public int size() {
    return size;
  }

  /**
   * What the player is doing.
   */
  @NonNull
  public PlayerStatus status() {
    return status;
  }

  /**
   * How the queue repeats.
   */
  @NonNull
  public RepeatMode repeat() {
    return repeat;
  }

  /**
   * Whether the order the user sees is shuffled.
   */
  public boolean shuffled() {
    return shuffled;
  }

  /**
   * Whether the video, the audio only, or whatever the source decides.
   */
  @NonNull
  public PlayMode playMode() {
    return playMode;
  }

  /**
   * Whether a track is loaded and the player is holding it.
   *
   * <p>This is not the same as "a track has been recorded". A track that is still
   * being looked up has a track id and is not yet playing.
   */
  public boolean hasTrack() {
    return hasTrack;
  }

  /**
   * Whether a lookup is in flight.
   */
  public boolean resolving() {
    return resolving;
  }

  /**
   * The failure of the current track, if it failed.
   *
   * <p>It stays until something else replaces it, so a screen that attaches late
   * still learns that something went wrong.
   */
  @Nullable
  public SourceError lastError() {
    return lastError;
  }

  /**
   * Builds a snapshot.
   */
  public static final class Builder {

    private long queueId = -1L;
    private long trackId = -1L;
    private int ordinal;
    private int size;
    @NonNull private PlayerStatus status = PlayerStatus.IDLE;
    @NonNull private RepeatMode repeat = RepeatMode.NONE;
    private boolean shuffled;
    @NonNull private PlayMode playMode = PlayMode.AUTO;
    private boolean hasTrack;
    private boolean resolving;
    @Nullable private SourceError lastError;

    @NonNull
    public Builder queueId(long value) {
      this.queueId = value;
      return this;
    }

    @NonNull
    public Builder trackId(long value) {
      this.trackId = value;
      return this;
    }

    @NonNull
    public Builder ordinal(int value) {
      this.ordinal = value;
      return this;
    }

    @NonNull
    public Builder size(int value) {
      this.size = value;
      return this;
    }

    @NonNull
    public Builder status(@NonNull PlayerStatus value) {
      this.status = value;
      return this;
    }

    @NonNull
    public Builder repeat(@NonNull RepeatMode value) {
      this.repeat = value;
      return this;
    }

    @NonNull
    public Builder shuffled(boolean value) {
      this.shuffled = value;
      return this;
    }

    @NonNull
    public Builder playMode(@NonNull PlayMode value) {
      this.playMode = value;
      return this;
    }

    @NonNull
    public Builder hasTrack(boolean value) {
      this.hasTrack = value;
      return this;
    }

    @NonNull
    public Builder resolving(boolean value) {
      this.resolving = value;
      return this;
    }

    @NonNull
    public Builder lastError(@Nullable SourceError value) {
      this.lastError = value;
      return this;
    }

    @NonNull
    public DirectorState build() {
      return new DirectorState(this);
    }
  }
}
