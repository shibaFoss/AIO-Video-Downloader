package sysModules.sysPlayer.engine;

import android.content.Context;
import android.os.Handler;

import androidx.annotation.NonNull;
import androidx.annotation.OptIn;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.Renderer;
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector;
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer;
import androidx.media3.exoplayer.video.VideoRendererEventListener;

import java.util.ArrayList;

@OptIn(markerClass = UnstableApi.class)
public final class PlayerRenderersFactory extends DefaultRenderersFactory {

  public PlayerRenderersFactory(@NonNull Context context) {
    super(context);
  }

  @Override
  protected void buildVideoRenderers(@NonNull Context context,
                                      @ExtensionRendererMode int extensionRendererMode,
                                      @NonNull MediaCodecSelector mediaCodecSelector,
                                      boolean enableDecoderFallback,
                                      @NonNull Handler eventHandler,
                                      @NonNull VideoRendererEventListener eventListener,
                                      long allowedVideoJoiningTimeMs,
                                      @NonNull ArrayList<Renderer> out) {
    out.add(new PatchedVideoRenderer(
        new MediaCodecVideoRenderer.Builder(context)
            .setCodecAdapterFactory(getCodecAdapterFactory())
            .setMediaCodecSelector(mediaCodecSelector)
            .setAllowedJoiningTimeMs(allowedVideoJoiningTimeMs)
            .setEnableDecoderFallback(enableDecoderFallback)
            .setEventHandler(eventHandler)
            .setEventListener(eventListener)
            .setMaxDroppedFramesToNotify(MAX_DROPPED_VIDEO_FRAME_COUNT_TO_NOTIFY)));
  }
}
