package sysModules.sysPlayer.source.yt;

import android.media.MediaCodecInfo;
import android.media.MediaCodecList;

import androidx.annotation.NonNull;
import androidx.annotation.OptIn;
import androidx.media3.common.util.UnstableApi;

import java.util.HashMap;
import java.util.Map;

@OptIn(markerClass = UnstableApi.class)
public final class PlatformDecoderCapabilityProvider implements DecoderCapabilityProvider {

  private static final DecoderCapabilityProvider INSTANCE = new PlatformDecoderCapabilityProvider();

  private final Map<String, Integer> maxHeightCache = new HashMap<>();
  private final Map<String, Boolean> supportedCache = new HashMap<>();

  public static DecoderCapabilityProvider getInstance() {
    return INSTANCE;
  }

  @Override
  public synchronized int maxSupportedHeight(@NonNull String mimeType) {
    final String normalized = mimeType.toLowerCase();
    final Integer cached = maxHeightCache.get(normalized);
    if (cached != null) {
      return cached;
    }
    int maxHeight;
    try {
      final MediaCodecList codecList = new MediaCodecList(MediaCodecList.ALL_CODECS);
      int detectedMax = 0;
      for (final MediaCodecInfo info : codecList.getCodecInfos()) {
        if (info.isEncoder()) continue;
        if (!info.isHardwareAccelerated()) continue;
        for (final String type : info.getSupportedTypes()) {
          if (type.equalsIgnoreCase(normalized)) {
            final MediaCodecInfo.VideoCapabilities videoCaps =
                info.getCapabilitiesForType(type).getVideoCapabilities();
            if (videoCaps != null) {
              int supportedHeight = videoCaps.getSupportedHeights().getUpper();
              if (supportedHeight > detectedMax) {
                detectedMax = supportedHeight;
              }
            }
          }
        }
      }
      maxHeight = detectedMax > 0 ? detectedMax : 2160;
    } catch (Throwable ignored) {
      maxHeight = 2160;
    }
    maxHeightCache.put(normalized, maxHeight);
    return maxHeight;
  }

  @Override
  public synchronized boolean isSupported(@NonNull String mimeType) {
    final String normalized = mimeType.toLowerCase();
    final Boolean cached = supportedCache.get(normalized);
    if (cached != null) {
      return cached;
    }
    boolean supported = false;
    try {
      final MediaCodecList codecList = new MediaCodecList(MediaCodecList.ALL_CODECS);
      for (final MediaCodecInfo info : codecList.getCodecInfos()) {
        if (info.isEncoder()) continue;
        if (!info.isHardwareAccelerated()) continue;
        for (final String type : info.getSupportedTypes()) {
          if (type.equalsIgnoreCase(normalized)) {
            supported = true;
            break;
          }
        }
        if (supported) break;
      }
    } catch (Throwable ignored) {
      supported = true;
    }
    supportedCache.put(normalized, supported);
    return supported;
  }
}
