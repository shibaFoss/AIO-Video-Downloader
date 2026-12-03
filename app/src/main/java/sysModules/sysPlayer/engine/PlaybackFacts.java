package sysModules.sysPlayer.engine;

import androidx.annotation.NonNull;
import androidx.media3.common.C;

public final class PlaybackFacts {

  public static final long UNKNOWN_DURATION_MS = 0L;
  public static final int MAX_VOLUME = 100;
  public static final int UNKNOWN_VIDEO_HEIGHT = 0;
  public static final int UNKNOWN_VIDEO_WIDTH = 0;
  public static final int UNKNOWN_BITRATE = 0;

  @NonNull private static final PlaybackFacts EMPTY =
      new PlaybackFacts(0L, 0L, UNKNOWN_DURATION_MS, false, 0);

  private final long positionMs;
  private final long bufferedPositionMs;
  private final long durationMs;
  private final boolean playing;
  private final float speed;
  private final int videoHeight;
  private final int videoWidth;
  private final int bitrate;
  private final boolean soundOnly;

  public PlaybackFacts(long positionMs,
                       long bufferedPositionMs,
                       long durationMs,
                       boolean playing) {
    this(positionMs, bufferedPositionMs, durationMs, playing, 1f);
  }

  public PlaybackFacts(long positionMs,
                       long bufferedPositionMs,
                       long durationMs,
                       boolean playing,
                       float speed) {
    this(positionMs, bufferedPositionMs, durationMs, playing, speed,
        UNKNOWN_VIDEO_HEIGHT, UNKNOWN_VIDEO_WIDTH, UNKNOWN_BITRATE);
  }

  public PlaybackFacts(long positionMs,
                       long bufferedPositionMs,
                       long durationMs,
                       boolean playing,
                       float speed,
                       int videoHeight,
                       int videoWidth,
                       int bitrate) {
    this(positionMs, bufferedPositionMs, durationMs, playing, speed,
        videoHeight, videoWidth, bitrate, false);
  }

  public PlaybackFacts(long positionMs,
                       long bufferedPositionMs,
                       long durationMs,
                       boolean playing,
                       float speed,
                       int videoHeight,
                       int videoWidth,
                       int bitrate,
                       boolean soundOnly) {
    this.positionMs = Math.max(positionMs, 0L);
    this.bufferedPositionMs = Math.max(bufferedPositionMs, 0L);
    this.durationMs = Math.max(durationMs, 0L);
    this.playing = playing;
    this.speed = speed > 0f ? speed : 1f;
    this.videoHeight = Math.max(videoHeight, 0);
    this.videoWidth = Math.max(videoWidth, 0);
    this.bitrate = Math.max(bitrate, 0);
    this.soundOnly = soundOnly;
  }

  @NonNull
  public static PlaybackFacts empty() {
    return EMPTY;
  }

  public static long durationOf(long media3DurationMs) {
    if (media3DurationMs == C.TIME_UNSET) return UNKNOWN_DURATION_MS;
    return Math.max(media3DurationMs, 0L);
  }

  public long positionMs() {
    return positionMs;
  }

  public long bufferedPositionMs() {
    return bufferedPositionMs;
  }

  public long durationMs() {
    return durationMs;
  }

  public boolean isPlaying() {
    return playing;
  }

  public float speed() {
    return speed;
  }

  public int videoHeight() {
    return videoHeight;
  }

  public int videoWidth() {
    return videoWidth;
  }
  
  /**
   * Whether the media has no picture of its own.
   *
   * <p>It is known once the player has been ready with this media, and it is
   * held until the player is emptied: a media that is re-buffering after a seek
   * is the same media and it still has the same tracks. Before the player has
   * ever been ready with the media, there is nothing to say.
   */
  public boolean isSoundOnly() {
    return soundOnly;
  }

  public int bitrate() {
    return bitrate;
  }
}
