package sysModules.sysPlayer.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

import sysModules.sysPlayer.source.Overrides;

public final class OverridesCodec {

  private static final String KEY_RESOLUTION = "pinnedResolution";
  private static final String KEY_AUDIO = "audioTrackPref";
  private static final String KEY_SUBTITLE = "subtitleUrl";

  private OverridesCodec() {}

  @NonNull
  public static String encode(@NonNull Overrides overrides) {
    if (overrides.isEmpty()) return "";
    final Map<String, Object> values = new LinkedHashMap<>();
    if (overrides.pinnedResolution() != null) {
      values.put(KEY_RESOLUTION, overrides.pinnedResolution());
    }
    if (overrides.audioTrackPreference() != null) {
      values.put(KEY_AUDIO, overrides.audioTrackPreference());
    }
    if (overrides.subtitleUrl() != null) {
      values.put(KEY_SUBTITLE, overrides.subtitleUrl());
    }
    return JsonMapper.write(values);
  }

  @NonNull
  public static Overrides decode(@Nullable String encoded) {
    if (encoded == null || encoded.trim().isEmpty()) return Overrides.empty();
    final Map<String, Object> values = JsonMapper.read(encoded);
    if (values.isEmpty()) return Overrides.empty();
    final String resolution = JsonMapper.readString(values, KEY_RESOLUTION);
    final String audio = JsonMapper.readString(values, KEY_AUDIO);
    final String subtitle = JsonMapper.readString(values, KEY_SUBTITLE);
    return Overrides.builder()
        .pinnedResolution(resolution.isEmpty() ? null : resolution)
        .audioLanguage(audio.isEmpty() ? null : audio)
        .subtitleUrl(subtitle.isEmpty() ? null : subtitle)
        .build();
  }
}
