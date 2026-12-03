package sysModules.sysPlayer.director;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import sysModules.sysPlayer.source.MediaSourceType;

/**
 * What is known about where the thing being played came from.
 *
 * <p>The screen draws one line out of this: where it came from, how good it is,
 * what language it is in, and where it lives. The facts are here and the wording is
 * not, because the wording belongs to the screen and these belong to the module.
 *
 * <p>Every part of it can be empty. A thing that has not resolved yet has no
 * provider, a stream that does not say what language its audio is has no language,
 * and a file that has not been opened has no size.
 */
public final class SourceSummary {

  @NonNull private static final SourceSummary EMPTY =
      new SourceSummary(null, "", "", "", "", 0, 0, "", 0, "", "", "", 0, false, "", 0);

  @Nullable private final MediaSourceType type;
  @NonNull private final String provider;
  @NonNull private final String artwork;
  @NonNull private final String blurredArtwork;
  @NonNull private final String qualityLabel;
  private final int videoHeight;
  private final int videoWidth;
  @NonNull private final String audioTag;
  private final int audioChannels;
  @NonNull private final String subtitleLanguage;
  @NonNull private final String subtitleLabel;
  @NonNull private final String subtitleMimeType;
  private final int subtitleTracks;
  private final boolean subtitleSelected;
  @NonNull private final String address;
  private final int bitrate;

  private SourceSummary(@Nullable MediaSourceType type,
                        @NonNull String provider,
                        @NonNull String artwork,
                        @NonNull String blurredArtwork,
                        @NonNull String qualityLabel,
                        int videoHeight,
                        int videoWidth,
                        @NonNull String audioTag,
                        int audioChannels,
                        @NonNull String subtitleLanguage,
                        @NonNull String subtitleLabel,
                        @NonNull String subtitleMimeType,
                        int subtitleTracks,
                        boolean subtitleSelected,
                        @NonNull String address,
                        int bitrate) {
    this.type = type;
    this.provider = provider;
    this.artwork = artwork;
    this.blurredArtwork = blurredArtwork;
    this.qualityLabel = qualityLabel;
    this.videoHeight = Math.max(videoHeight, 0);
    this.videoWidth = Math.max(videoWidth, 0);
    this.audioTag = audioTag;
    this.audioChannels = Math.max(audioChannels, 0);
    this.subtitleLanguage = subtitleLanguage;
    this.subtitleLabel = subtitleLabel;
    this.subtitleMimeType = subtitleMimeType;
    this.subtitleTracks = Math.max(subtitleTracks, 0);
    this.subtitleSelected = subtitleSelected;
    this.address = address;
    this.bitrate = Math.max(bitrate, 0);
  }

  /**
   * The summary of nothing at all.
   */
  @NonNull
  public static SourceSummary empty() {
    return EMPTY;
  }

  @NonNull
  public static Builder builder() {
    return new Builder();
  }

  /**
   * A builder that starts from this summary.
   *
   * <p>Used for the parts of a summary that change without the track changing: the
   * size and bitrate of the picture, and which audio and subtitle track the player
   * chose. The parts that need the store to be read are copied rather than read
   * again.
   */
  @NonNull
  public Builder toBuilder() {
    return new Builder(this);
  }

  /**
   * The kind of thing being played.
   */
  @Nullable
  public MediaSourceType type() {
    return type;
  }

  /**
   * Whether playing it needs the network.
   */
  public boolean isRemote() {
    return type != null && type.isRemote();
  }

  /**
   * The name of the place it came from, when the place has a name.
   *
   * <p>A provider says who it is - "vidstream" - and that is more use than any
   * word the app could make up about it.
   */
  @NonNull
  public String provider() {
    return provider;
  }

  /**
   * The picture of it, when it has one.
   *
   * <p>For a local file there is no poster anywhere, so the picture is made
   * from the media itself: a frame of a video, the album art of an audio file.
   */
  @NonNull
  public String artwork() {
    return artwork;
  }

  /**
   * The blurred picture of it, when it has one.
   *
   * <p>It is the same picture, softened, and it is a file like any other: the
   * blur is made once, so every device shows the same thing and nothing has to
   * be done at play time.
   */
  @NonNull
  public String blurredArtwork() {
    return blurredArtwork;
  }

  /**
   * The quality the source offers, as it names it, when the size of the picture is
   * not known yet.
   */
  @NonNull
  public String qualityLabel() {
    return qualityLabel;
  }

  /**
   * How tall the picture is, in pixels, or zero when there is no picture or its
   * size is not known yet.
   */
  public int videoHeight() {
    return videoHeight;
  }

  /**
   * How wide the picture is, in pixels, or zero when there is no picture or its
   * size is not known yet.
   */
  public int videoWidth() {
    return videoWidth;
  }

  /**
   * The language of the audio, as the player reports it, or an empty string when
   * the stream does not say.
   */
  @NonNull
  public String audioTag() {
    return audioTag;
  }

  /**
   * How many channels the audio is using, or zero when that is not known.
   */
  public int audioChannels() {
    return audioChannels;
  }

  /**
   * The language of the subtitle that is on, or an empty string when it does not say.
   */
  @NonNull
  public String subtitleLanguage() {
    return subtitleLanguage;
  }

  /**
   * The name the subtitle track gives itself, or an empty string when it has none.
   */
  @NonNull
  public String subtitleLabel() {
    return subtitleLabel;
  }

  /**
   * The format of the subtitle that is on, or an empty string when it is unknown.
   */
  @NonNull
  public String subtitleMimeType() {
    return subtitleMimeType;
  }

  /**
   * How many subtitle tracks the stream has, whether one is on or not.
   */
  public int subtitleTracks() {
    return subtitleTracks;
  }

  /**
   * Whether a subtitle track is on.
   *
   * <p>It is not the same question as {@link #subtitleTracks()}: a stream can have
   * subtitles and none of them on.
   */
  public boolean subtitleSelected() {
    return subtitleSelected;
  }

  /**
   * Where the thing lives.
   */
  @NonNull
  public String address() {
    return address;
  }

  /**
   * How many bits per second the picture is using, or zero when that is not known.
   */
  public int bitrate() {
    return bitrate;
  }

  public static final class Builder {

    @Nullable private MediaSourceType type;
    @NonNull private String provider = "";
    @NonNull private String artwork = "";
    @NonNull private String blurredArtwork = "";
    @NonNull private String qualityLabel = "";
    private int videoHeight;
    private int videoWidth;
    @NonNull private String audioTag = "";
    private int audioChannels;
    @NonNull private String subtitleLanguage = "";
    @NonNull private String subtitleLabel = "";
    @NonNull private String subtitleMimeType = "";
    private int subtitleTracks;
    private boolean subtitleSelected;
    @NonNull private String address = "";
    private int bitrate;

    public Builder() {
    }

    private Builder(@NonNull SourceSummary source) {
      this.type = source.type;
      this.provider = source.provider;
      this.artwork = source.artwork;
      this.blurredArtwork = source.blurredArtwork;
      this.qualityLabel = source.qualityLabel;
      this.videoHeight = source.videoHeight;
      this.videoWidth = source.videoWidth;
      this.audioTag = source.audioTag;
      this.audioChannels = source.audioChannels;
      this.subtitleLanguage = source.subtitleLanguage;
      this.subtitleLabel = source.subtitleLabel;
      this.subtitleMimeType = source.subtitleMimeType;
      this.subtitleTracks = source.subtitleTracks;
      this.subtitleSelected = source.subtitleSelected;
      this.address = source.address;
      this.bitrate = source.bitrate;
    }

    @NonNull
    public Builder type(@Nullable MediaSourceType value) {
      this.type = value;
      return this;
    }

    @NonNull
    public Builder provider(@Nullable String value) {
      this.provider = trim(value);
      return this;
    }

    @NonNull
    public Builder artwork(@Nullable String value) {
      this.artwork = value == null ? "" : value.trim();
      return this;
    }

    @NonNull
    public Builder blurredArtwork(@Nullable String value) {
      this.blurredArtwork = value == null ? "" : value.trim();
      return this;
    }

    @NonNull
    public Builder qualityLabel(@Nullable String value) {
      this.qualityLabel = trim(value);
      return this;
    }

    @NonNull
    public Builder videoHeight(int value) {
      this.videoHeight = value;
      return this;
    }

    @NonNull
    public Builder videoWidth(int value) {
      this.videoWidth = value;
      return this;
    }

    @NonNull
    public Builder audioTag(@Nullable String value) {
      this.audioTag = trim(value);
      return this;
    }

    @NonNull
    public Builder audioChannels(int value) {
      this.audioChannels = value;
      return this;
    }

    @NonNull
    public Builder subtitleLanguage(@Nullable String value) {
      this.subtitleLanguage = trim(value);
      return this;
    }

    @NonNull
    public Builder subtitleLabel(@Nullable String value) {
      this.subtitleLabel = trim(value);
      return this;
    }

    @NonNull
    public Builder subtitleMimeType(@Nullable String value) {
      this.subtitleMimeType = trim(value);
      return this;
    }

    @NonNull
    public Builder subtitleTracks(int value) {
      this.subtitleTracks = value;
      return this;
    }

    @NonNull
    public Builder subtitleSelected(boolean value) {
      this.subtitleSelected = value;
      return this;
    }

    @NonNull
    public Builder address(@Nullable String value) {
      this.address = trim(value);
      return this;
    }

    @NonNull
    public Builder bitrate(int value) {
      this.bitrate = value;
      return this;
    }

    @NonNull
    public SourceSummary build() {
      if (type == null && provider.isEmpty() && artwork.isEmpty() && blurredArtwork.isEmpty()
          && qualityLabel.isEmpty()
          && videoHeight <= 0 && videoWidth <= 0 && audioTag.isEmpty()
          && audioChannels <= 0 && subtitleLanguage.isEmpty() && subtitleLabel.isEmpty()
          && subtitleMimeType.isEmpty() && subtitleTracks <= 0 && !subtitleSelected
          && address.isEmpty() && bitrate <= 0) {
        return EMPTY;
      }
      return new SourceSummary(type, provider, artwork, blurredArtwork, qualityLabel,
          videoHeight, videoWidth, audioTag, audioChannels, subtitleLanguage,
          subtitleLabel, subtitleMimeType, subtitleTracks, subtitleSelected, address,
          bitrate);
    }

    @NonNull
    private static String trim(@Nullable String value) {
      if (value == null) return "";
      final String trimmed = value.trim();
      return trimmed;
    }
  }
}
