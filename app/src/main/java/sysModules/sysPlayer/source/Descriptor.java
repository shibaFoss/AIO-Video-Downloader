package sysModules.sysPlayer.source;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * An immutable description of something that can be played.
 *
 * <p>The descriptor is what the user asked for, not what was resolved. It carries the
 * canonical identity of the item and the coordinates needed to resolve it again later.
 * For sources whose links expire, nothing signed is ever stored here: only the
 * coordinates are, so a stale link can never be persisted and replayed.
 */
public final class Descriptor {

  @NonNull private final MediaSourceType type;
  @NonNull private final String trackId;
  @NonNull private final String title;
  @NonNull private final String artwork;
  @NonNull private final String uploader;
  private final long durationMs;
  @NonNull private final Payload payload;
  @NonNull private final List<MediaSubtitle> attachedSubtitles;

  private Descriptor(@NonNull MediaSourceType type,
                     @NonNull String trackId,
                     @NonNull String title,
                     @NonNull String artwork,
                     @NonNull String uploader,
                     long durationMs,
                     @NonNull Payload payload,
                     @NonNull List<MediaSubtitle> attachedSubtitles) {
    this.type = type;
    this.trackId = trackId;
    this.title = title;
    this.artwork = artwork;
    this.uploader = uploader;
    this.durationMs = Math.max(durationMs, 0L);
    this.payload = payload;
    this.attachedSubtitles = attachedSubtitles == null
        ? List.of() : List.copyOf(attachedSubtitles);
  }

  @NonNull
  public static Builder builder(@NonNull MediaSourceType type,
                                @NonNull String trackId) {
    return new Builder(type, trackId);
  }

  @NonNull
  public MediaSourceType type() {
    return type;
  }

  @NonNull
  public String trackId() {
    return trackId;
  }

  @NonNull
  public String title() {
    return title;
  }

  @NonNull
  public String artwork() {
    return artwork;
  }

  @NonNull
  public String uploader() {
    return uploader;
  }

  public long durationMs() {
    return durationMs;
  }

  @NonNull
  public Payload payload() {
    return payload;
  }

  /**
   * The subtitle files the user attached to this item.
   *
   * <p>They are attached to the track and are played alongside the subtitles that
   * came with the source. They are not part of the identity of the item: the same
   * film with a different subtitle attached is still the same film.
   */
  @NonNull
  public List<MediaSubtitle> attachedSubtitles() {
    return attachedSubtitles;
  }

  /**
   * The identity of this item within its type. Two descriptors with the same key refer
   * to the same thing.
   */
  @NonNull
  public String identityKey() {
    return type.code() + ":" + trackId;
  }

  @Override
  public boolean equals(Object other) {
    if (this == other) return true;
    if (!(other instanceof Descriptor descriptor)) return false;
    return type == descriptor.type
        && trackId.equals(descriptor.trackId)
        && payload.equals(descriptor.payload);
  }

  @Override
  public int hashCode() {
    return Objects.hash(type, trackId, payload);
  }

  @NonNull
  @Override
  public String toString() {
    return "Descriptor(" + identityKey() + ")";
  }

  public static final class Builder {

    @NonNull private final MediaSourceType type;
    @NonNull private final String trackId;
    @NonNull private String title = "";
    @NonNull private String artwork = "";
    @NonNull private String uploader = "";
    private long durationMs;
    @NonNull private Payload payload = Payload.empty();
    @NonNull private List<MediaSubtitle> attachedSubtitles = List.of();

    private Builder(@NonNull MediaSourceType type, @NonNull String trackId) {
      this.type = type;
      this.trackId = trackId;
    }

    @NonNull
    public Builder title(@Nullable String value) {
      this.title = value == null ? "" : value.trim();
      return this;
    }

    @NonNull
    public Builder artwork(@Nullable String value) {
      this.artwork = value == null ? "" : value.trim();
      return this;
    }

    @NonNull
    public Builder uploader(@Nullable String value) {
      this.uploader = value == null ? "" : value.trim();
      return this;
    }

    @NonNull
    public Builder durationMs(long value) {
      this.durationMs = Math.max(value, 0L);
      return this;
    }

    @NonNull
    public Builder payload(@NonNull Payload value) {
      this.payload = value;
      return this;
    }

    /**
     * The subtitle files attached to this item.
     */
    @NonNull
    public Builder attachedSubtitles(@Nullable List<MediaSubtitle> value) {
      this.attachedSubtitles = value == null ? List.of() : List.copyOf(value);
      return this;
    }

    @NonNull
    public Descriptor build() {
      return new Descriptor(type, trackId, title, artwork, uploader,
          durationMs, payload, attachedSubtitles);
    }
  }
}
