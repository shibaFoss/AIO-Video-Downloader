package sysModules.sysPlayer.source;

import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import java.util.Locale;

import com.tubeaio.R;

import coreUtils.library.storage.FileStorageUtility;

/**
 * Whether a thing can be played, and why not when it cannot.
 *
 * <p>The app is a player, and a player says no to the things it cannot play. A
 * document is not a video and not an audio file, and putting one in the queue
 * only leads to a failure later.
 *
 * <p>The question is answered by what the system says the file is, and by the
 * name of the file when the system does not know. The file itself is never
 * read: that is slow, and on a large video it is very slow indeed.
 */
public final class MediaKinds {

  private MediaKinds() {
  }

  /**
   * The answer, and the reason when the answer is no.
   */
  public static final class Result {

    private final boolean playable;
    private final int reasonRes;

    private Result(boolean playable, int reasonRes) {
      this.playable = playable;
      this.reasonRes = reasonRes;
    }

    /**
     * Whether it can be played.
     */
    public boolean isPlayable() {
      return playable;
    }

    /**
     * The message that says why it cannot, or nothing when it can.
     */
    @StringRes
    public int reasonRes() {
      return reasonRes;
    }
  }

  /**
   * Whether an item can be played.
   */
  @NonNull
  public static Result check(@NonNull Context context, @NonNull Descriptor descriptor) {
    final MediaSourceType type = descriptor.type();
    if (type == MediaSourceType.NEW_PIPE || type == MediaSourceType.CINE_STREAM) {
      // The provider decides. There is no file here to look at.
      return playable();
    }
    final String uri = addressOf(descriptor);
    if (uri.isEmpty()) return playable();
    if (MediaUris.isHttp(uri)) return playable();
    if (!MediaUris.isLocal(uri)) return playable();
    if (isMedia(context, uri)) return playable();
    return notPlayable();
  }

  /**
   * Whether an address holds something the player can play.
   */
  @NonNull
  public static Result check(@NonNull Context context, @NonNull String uri) {
    if (uri == null || uri.trim().isEmpty()) return notPlayable();
    final String trimmed = uri.trim();
    if (MediaUris.isHttp(trimmed)) return playable();
    if (!MediaUris.isLocal(trimmed)) return playable();
    if (isMedia(context, trimmed)) return playable();
    return notPlayable();
  }

  /**
   * The address the item is at, whichever kind of item it is.
   */
  @NonNull
  static String addressOf(@NonNull Descriptor descriptor) {
    final Payload payload = descriptor.payload();
    switch (descriptor.type()) {
      case LOCAL_FILE:
        return payload.get(Payload.KEY_URI);
      case DOWNLOADED: {
        final String content = payload.get(Payload.KEY_CONTENT_URI);
        if (!content.isEmpty()) return content;
        return payload.get(Payload.KEY_FILE_PATH);
      }
      case DIRECT_URL:
        return payload.get(Payload.KEY_URL);
      default:
        return "";
    }
  }

  /**
   * Whether the system says the file is a video or an audio file.
   */
  private static boolean isMedia(@NonNull Context context, @NonNull String uri) {
    final String mime = mimeOf(context, uri);
    if (!mime.isEmpty()) {
      return mime.startsWith("video/") || mime.startsWith("audio/");
    }
    // The system does not know, so the name of the file is what is left.
    final String name = MediaUris.fileNameOf(uri);
    if (name.isEmpty()) return false;
    return FileStorageUtility.isVideoByName(name) || FileStorageUtility.isAudioByName(name);
  }

  /**
   * What the system says the file is.
   */
  @NonNull
  private static String mimeOf(@NonNull Context context, @NonNull String uri) {
    try {
      final String type = context.getContentResolver().getType(Uri.parse(uri));
      if (type != null && !type.trim().isEmpty()) {
        return type.trim().toLowerCase(Locale.ROOT);
      }
    } catch (RuntimeException unavailable) {
      // The system does not know, or cannot be asked.
    }
    return "";
  }

  @NonNull
  private static Result playable() {
    return new Result(true, 0);
  }

  @NonNull
  private static Result notPlayable() {
    return new Result(false, R.string.player_file_unsupported);
  }
}
