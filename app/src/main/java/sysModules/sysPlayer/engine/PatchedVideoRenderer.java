package sysModules.sysPlayer.engine;

import androidx.annotation.NonNull;
import androidx.annotation.OptIn;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer;
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer.Builder;

@OptIn(markerClass = UnstableApi.class)
public final class PatchedVideoRenderer extends MediaCodecVideoRenderer {

  public PatchedVideoRenderer(@NonNull Builder builder) {
    super(builder);
  }

  @Override
  protected boolean codecNeedsSetOutputSurfaceWorkaround(@NonNull String name) {
    return true;
  }
}
