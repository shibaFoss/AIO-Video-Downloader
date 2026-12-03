package sysModules.sysPlayer.source;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Artwork made from the media itself.
 *
 * <p>A local file has no poster and no thumbnail anywhere: the only picture of a
 * video is a frame of it, and the only picture of an audio file is the album art
 * inside it. This makes that picture, writes it to a file, and says where it
 * went, so that everything downstream can point at it the same way it points at
 * a poster that came with the item.
 *
 * <p>The picture is made once and kept. The name of the file is worked out from
 * the address of the media, so the same file always has the same picture and a
 * picture that has been cleared away is made again.
 */
public final class MediaArtwork {

  /** How wide the picture is made. A poster is small and a full frame is a lot of
   *  pixels to decode for nothing. */
  static final int WIDTH = 512;

  /** How far into the video the frame is taken from, in microseconds. The first
   *  moments of a video are often black. */
  static final long FRAME_AT_MICROSECONDS = 5_000_000L;

  private static final String FOLDER = "player_artwork";
  private static final String SUFFIX = ".jpg";
  
  /**
   * The ending of the blurred picture.
   *
   * <p>It carries the version of the blur that made it. The blur before it was
   * made by taking the picture down to a twentieth of its size and making it
   * large again, and that was a smear of colour: the picture in it could not
   * be recognised. A file made that way is left where it is and is not used.
   */
  private static final String BLURRED_SUFFIX = "_blur_v2.jpg";

  private MediaArtwork() {
  }

  /**
   * The artwork for a piece of local media, made from the media itself.
   *
   * @return where the picture was written, or nothing when the media could not be
   *     read or holds no picture
   */
  @Nullable
  public static String generate(@NonNull Context context, @NonNull String uri) {
    final String trimmed = uri == null ? "" : uri.trim();
    if (trimmed.isEmpty()) return null;
    if (!MediaUris.isLocal(trimmed)) return null;

    final File file = cacheFile(context, trimmed);
    if (file.isFile() && file.length() > 0L) {
      return MediaUris.normalizeLocal(file.getAbsolutePath());
    }

    final Bitmap picture = read(context, trimmed);
    if (picture == null) return null;
    final boolean written = write(file, picture);
    picture.recycle();
    if (!written) return null;
    return MediaUris.normalizeLocal(file.getAbsolutePath());
  }

  /**
   * The blurred picture of a piece of local media, made from the media itself.
   *
   * <p>It is a second file beside the sharp one, so the blur is the same on every
   * device and there is nothing to do at play time. The sharp picture is still
   * what the notification shows.
   *
   * <p>The blur is made from the sharp file and not from the media again, so
   * that the two are the same size by construction: the blurred picture is the
   * sharp picture, softened.
   */
  @Nullable
  public static String generateBlurred(@NonNull Context context, @NonNull String uri) {
    final String sharp = generate(context, uri);
    if (sharp == null) return null;
    final String name = blurredOf(sharp);
    if (name.isEmpty()) return null;
    final File file = fileOf(name);
    if (file.isFile() && file.length() > 0L) {
      return name;
    }
    final Bitmap picture = decode(sharp);
    if (picture == null) return null;
    final boolean written = write(file, picture, true);
    picture.recycle();
    if (!written) return null;
    return name;
  }
  
  /**
   * The picture of a piece of local media, with the blurred one beside it.
   *
   * <p>The two are made together, so that the screen never asks for a blurred
   * picture that was never made. The picture that is returned is the sharp one:
   * that is what the row keeps and what the notification shows.
   */
  @Nullable
  public static String generateWithBlur(@NonNull Context context, @NonNull String uri) {
    final String sharp = generate(context, uri);
    if (sharp == null) return null;
    generateBlurred(context, uri);
    return sharp;
  }

  /**
   * The blurred picture that goes with a sharp one.
   *
   * <p>It is the same name with another ending, so the two are always together
   * and one can be found from the other without being told. Only a picture made
   * from a local file has a blurred copy beside it: a picture that came from a
   * service lives on a server, and a name with another ending is not there.
   */
  @NonNull
  public static String blurredOf(@NonNull String sharpUri) {
    final String trimmed = sharpUri == null ? "" : sharpUri.trim();
    if (trimmed.isEmpty()) return "";
    if (!MediaUris.isLocal(trimmed)) return "";
    if (trimmed.endsWith(SUFFIX)) {
      return trimmed.substring(0, trimmed.length() - SUFFIX.length()) + BLURRED_SUFFIX;
    }
    return trimmed + BLURRED_SUFFIX;
  }
  
  /**
   * The blurred picture that goes with a sharp one, if it has been made.
   *
   * <p>A name is not a picture. The file beside the sharp one is only there if
   * it was made, and the screen has to know which it is: a picture that was
   * never made is not a picture, and asking for one is a request that cannot
   * work.
   *
   * @param sharpUri the sharp picture
   * @return where the blurred picture is, or nothing when there is none
   */
  @NonNull
  public static String existingBlurred(@NonNull String sharpUri) {
    final String name = blurredOf(sharpUri);
    if (name.isEmpty()) return "";
    final File file = fileOf(name);
    if (!file.isFile() || file.length() <= 0L) return "";
    return name;
  }

  /**
   * Where the picture for a piece of media is, if it has been made.
   *
   * <p>It is only a look: nothing is made. A picture that has been made before
   * is put on the media item straight away, and only a picture that has not been
   * made is worth waiting for.
   */
  @NonNull
  public static String cached(@NonNull Context context, @NonNull String uri) {
    final String trimmed = uri == null ? "" : uri.trim();
    if (trimmed.isEmpty()) return "";
    if (!MediaUris.isLocal(trimmed)) return "";
    final File file = cacheFile(context, trimmed);
    if (!file.isFile() || file.length() <= 0L) return "";
    return MediaUris.normalizeLocal(file.getAbsolutePath());
  }

  /**
   * Where the picture for a piece of media is kept.
   */
  @NonNull
  static File cacheFile(@NonNull Context context, @NonNull String uri) {
    return new File(new File(context.getCacheDir(), FOLDER), nameFor(uri));
  }

  /**
   * The file a picture uri points at.
   */
  @NonNull
  private static File fileOf(@NonNull String uri) {
    String path = uri.trim();
    if (path.startsWith("file://")) path = path.substring("file://".length());
    return new File(path);
  }

  /**
   * The name of the file the picture is kept in.
   *
   * <p>It is worked out from the address of the media, so the same file always
   * has the same picture and two different files never share one.
   */
  @NonNull
  static String nameFor(@NonNull String uri) {
    try {
      final MessageDigest digest = MessageDigest.getInstance("SHA-256");
      final byte[] bytes = digest.digest(uri.getBytes(StandardCharsets.UTF_8));
      final StringBuilder builder = new StringBuilder(bytes.length * 2);
      for (final byte b : bytes) {
        builder.append(Character.forDigit((b >> 4) & 0xF, 16));
        builder.append(Character.forDigit(b & 0xF, 16));
      }
      return builder.append(SUFFIX).toString();
    } catch (NoSuchAlgorithmException impossible) {
      return Integer.toHexString(uri.hashCode()).concat(SUFFIX);
    }
  }

  /**
   * The picture inside the media: the album art of an audio file, and a frame of
   * a video.
   */
  @Nullable
  private static Bitmap read(@NonNull Context context, @NonNull String uri) {
    try (MediaMetadataRetriever retriever = new MediaMetadataRetriever()) {
      retriever.setDataSource(context, Uri.parse(uri));
      final byte[] embedded = retriever.getEmbeddedPicture();
      if (embedded != null && embedded.length > 0) {
        return BitmapFactory.decodeByteArray(embedded, 0, embedded.length);
      }
      Bitmap frame = retriever.getFrameAtTime(FRAME_AT_MICROSECONDS,
          MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
      if (frame == null) frame = retriever.getFrameAtTime();
      return scaled(frame);
    } catch (RuntimeException | IOException unreadable) {
      return null;
    }
  }
  
  /**
   * A picture that has been written down, read back.
   */
  @Nullable
  private static Bitmap decode(@NonNull String fileUri) {
    try {
      final File file = fileOf(fileUri);
      if (!file.isFile()) return null;
      return BitmapFactory.decodeFile(file.getAbsolutePath());
    } catch (RuntimeException unreadable) {
      return null;
    }
  }

  /**
   * Makes the picture small enough to be worth keeping.
   */
  @Nullable
  private static Bitmap scaled(@Nullable Bitmap picture) {
    if (picture == null) return null;
    final int width = picture.getWidth();
    final int height = picture.getHeight();
    if (width <= 0 || height <= 0) return null;
    if (width <= WIDTH) return picture;
    final int target = Math.max(1, Math.round((float) height * WIDTH / width));
    final Bitmap smaller = Bitmap.createScaledBitmap(picture, WIDTH, target, true);
    if (smaller != picture) picture.recycle();
    return smaller;
  }

  /**
   * Writes the picture down.
   */
  private static boolean write(@NonNull File file, @NonNull Bitmap picture) {
    return write(file, picture, false);
  }

  /**
   * Writes the picture down, blurred when it is the blurred one.
   *
   * <p>The blur is made here, once, so that every device shows the same thing
   * and nothing has to be done at play time.
   */
  private static boolean write(@NonNull File file, @NonNull Bitmap picture, boolean blurred) {
    try {
      final File parent = file.getParentFile();
      if (parent != null && !parent.isDirectory() && !parent.mkdirs()) return false;
      final Bitmap toWrite = blurred ? blurred(picture) : picture;
      try (FileOutputStream out = new FileOutputStream(file)) {
        return toWrite.compress(Bitmap.CompressFormat.JPEG, 90, out);
      } finally {
        if (blurred && toWrite != picture) toWrite.recycle();
      }
    } catch (IOException | RuntimeException failure) {
      return false;
    }
  }

  /**
   * The picture, blurred.
   *
   * <p>The blur is a box blur on the pixels of the picture, so the blurred
   * picture is the same size as the sharp one and the thing in it can still be
   * recognised. A real blur on the device would need an effect the platform
   * only has from version 31, and the app supports 30, so the picture is
   * softened here, once, and the result is a file like any other.
   */
  @NonNull
  private static Bitmap blurred(@NonNull Bitmap picture) {
    final int width = picture.getWidth();
    final int height = picture.getHeight();
    if (width <= 0 || height <= 0) return picture;
    final int[] pixels = new int[width * height];
    picture.getPixels(pixels, 0, width, 0, 0, width, height);
    final int[] softened = ImageBlur.blur(pixels, width, height,
      ImageBlur.radiusFor(width));
    final Bitmap out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
    out.setPixels(softened, 0, width, 0, 0, width, height);
    return out;
  }

  public static void cleanCache(@NonNull Context context, long maxAgeMs) {
    try {
      final File folder = new File(context.getCacheDir(), FOLDER);
      if (!folder.isDirectory()) return;
      final File[] files = folder.listFiles();
      if (files == null) return;
      final long now = System.currentTimeMillis();
      for (final File file : files) {
        if (file.isFile()) {
          final long lastModified = file.lastModified();
          if (now - lastModified > maxAgeMs) {
            file.delete();
          }
        }
      }
    } catch (Exception ignored) {
    }
  }
}
