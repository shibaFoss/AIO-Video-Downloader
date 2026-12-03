package sysModules.sysPlayer.source.yt;

import androidx.annotation.NonNull;

public interface DecoderCapabilityProvider {

  /**
   * The maximum height (resolution) supported by hardware-accelerated video decoders
   * for the given MIME type (e.g. video/x-vnd.on2.vp9, video/avc, video/av01, video/hevc).
   * Returns 0 if unknown or unsupported.
   */
  int maxSupportedHeight(@NonNull String mimeType);

  /**
   * Whether the device has a hardware-accelerated decoder for the given MIME type.
   */
  boolean isSupported(@NonNull String mimeType);
}
