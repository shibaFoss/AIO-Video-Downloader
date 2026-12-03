package sysModules.sysPlayer.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

import sysModules.sysPlayer.source.Descriptor;
import sysModules.sysPlayer.source.MediaSourceType;
import sysModules.sysPlayer.source.Payload;

public final class TrackerCodec {

  private static final String HEADERS_KEY = "__headers";

  private TrackerCodec() {}

  @NonNull
  public static String encodePayload(@NonNull Payload payload) {
    final Map<String, Object> values = new LinkedHashMap<>(payload.values());
    if (!payload.headers().isEmpty()) {
      values.put(HEADERS_KEY, new LinkedHashMap<>(payload.headers()));
    }
    return JsonMapper.write(values);
  }

  @NonNull
  public static Payload decodePayload(@Nullable String encoded) {
    final Map<String, Object> values = JsonMapper.read(encoded);
    final Map<String, String> flat = new LinkedHashMap<>();
    for (final Map.Entry<String, Object> entry : values.entrySet()) {
      if (HEADERS_KEY.equals(entry.getKey())) continue;
      if (entry.getValue() == null) continue;
      flat.put(entry.getKey(), String.valueOf(entry.getValue()));
    }
    return Payload.of(flat, JsonMapper.readStrings(values, HEADERS_KEY));
  }

  @NonNull
  public static String encodeType(@NonNull MediaSourceType type) {
    return type.code();
  }

  @Nullable
  public static MediaSourceType decodeType(@Nullable String encoded) {
    return MediaSourceType.fromStored(encoded);
  }

  @NonNull
  public static Descriptor toDescriptor(@NonNull PlayerTrackRow row) {
    final MediaSourceType type = decodeType(row.type);
    return Descriptor
        .builder(type == null ? MediaSourceType.DIRECT_URL : type, row.trackId)
        .title(row.title)
        .artwork(row.artwork)
        .uploader(row.uploader)
        .durationMs(row.durationMs)
        .payload(decodePayload(row.payloadJson))
        .attachedSubtitles(SubtitleCodec.decode(row.attachedSubtitlesJson))
        .build();
  }

  public static void applyDescriptor(@NonNull PlayerTrackRow row,
                                     @NonNull Descriptor descriptor) {
    row.type = encodeType(descriptor.type());
    row.trackId = descriptor.trackId();
    row.title = descriptor.title();
    row.artwork = descriptor.artwork();
    row.uploader = descriptor.uploader();
    row.payloadJson = encodePayload(descriptor.payload());
    if (descriptor.durationMs() > 0L) row.durationMs = descriptor.durationMs();
    row.attachedSubtitlesJson = SubtitleCodec.encode(descriptor.attachedSubtitles());
  }
}
