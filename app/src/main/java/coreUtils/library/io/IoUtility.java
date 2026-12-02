package coreUtils.library.io;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

import coreUtils.library.process.LoggerUtils;

public final class IoUtility {

  private static final LoggerUtils logger = LoggerUtils.from(IoUtility.class);
  private static final int DEFAULT_BUFFER = 8192;

  private IoUtility() {}

  public static long copy(@NonNull InputStream in,
                          @NonNull OutputStream out) throws IOException {
    return copy(in, out, DEFAULT_BUFFER);
  }

  public static long copy(@NonNull InputStream in,
                          @NonNull OutputStream out,
                          int bufferSize) throws IOException {
    logger.debug("copy", "Copying stream data, bufferSize=" + bufferSize);
    byte[] buffer = new byte[Math.max(1, bufferSize)];
    long total = 0;
    int read;
    while ((read = in.read(buffer)) != -1) {
      out.write(buffer, 0, read);
      total += read;
    }
    return total;
  }

  @NonNull
  public static byte[] readAllBytes(@NonNull InputStream in) throws IOException {
    return readAllBytes(in, Integer.MAX_VALUE);
  }

  @NonNull
  public static byte[] readAllBytes(@NonNull InputStream in,
                                    int maxBytes) throws IOException {
    logger.debug("readAllBytes", "Reading all bytes, maxBytes=" + maxBytes);
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    byte[] buffer = new byte[DEFAULT_BUFFER];
    long total = 0;
    int read;
    while ((read = in.read(buffer)) != -1) {
      total += read;
      if (total > maxBytes) throw new IOException("Stream exceeds maxBytes: " + maxBytes);
      out.write(buffer, 0, read);
    }
    return out.toByteArray();
  }

  @NonNull
  public static String readAllText(@NonNull InputStream in,
                                   @NonNull Charset charset) throws IOException {
    return new String(readAllBytes(in), charset);
  }

  @NonNull
  public static String readAllText(@NonNull InputStream in) throws IOException {
    return readAllText(in, StandardCharsets.UTF_8);
  }

  @NonNull
  public static byte[] readAllBytes(@NonNull File file) throws IOException {
    logger.debug("readAllBytes", "Reading all bytes from file: " + file.getAbsolutePath());
    try (InputStream in = new FileInputStream(file)) {
      return readAllBytes(in);
    }
  }

  public static void writeAllBytes(@NonNull File file,
                                   @NonNull byte[] data) throws IOException {
    logger.debug("writeAllBytes", "Writing bytes to file: " +
      file.getAbsolutePath() + ", size=" + data.length);
    try (OutputStream out = new FileOutputStream(file)) {
      out.write(data);
      out.flush();
    }
  }

  public static void writeAllText(@NonNull File file,
                                  @NonNull String text,
                                  @NonNull Charset charset) throws IOException {
    writeAllBytes(file, text.getBytes(charset));
  }

  public static void writeAtomically(@NonNull File target,
                                     @NonNull byte[] data) throws IOException {
    logger.debug("writeAtomically", "Writing atomically to target: " +
      target.getAbsolutePath() + ", size=" + data.length);
    File dir = target.getAbsoluteFile().getParentFile();
    File tmp = File.createTempFile(".atomic", ".tmp", dir);
    boolean renamed = false;
    try {
      try (OutputStream out = new FileOutputStream(tmp)) {
        out.write(data);
        out.flush();
      }
      if (target.exists() && !target.delete()) {
	      throw new IOException("Could not delete target");
      }
      renamed = tmp.renameTo(target);
      if (!renamed) {
        copyFile(tmp, target);
        renamed = true;
      }
    } finally {
      if (!renamed && tmp.exists()) tmp.delete();
    }
  }

  public static long copyFile(@NonNull File src,
                              @NonNull File dst) throws IOException {
    logger.debug("copyFile", "Copying file from " + src.getAbsolutePath() +
      " to " + dst.getAbsolutePath());
    try (InputStream in = new FileInputStream(src);
         OutputStream out = new FileOutputStream(dst)) {
      return copy(in, out);
    }
  }

  public static void closeQuietly(@Nullable Closeable closeable) {
    if (closeable == null) return;
    try {
      closeable.close();
    } catch (IOException ignored) {
    }
  }

  public static boolean deleteRecursively(@Nullable File file) {
    logger.debug("deleteRecursively", "Deleting file/directory recursively: " +
      (file != null ? file.getAbsolutePath() : "null"));
    if (file == null || !file.exists()) return false;
    boolean ok = true;
    if (file.isDirectory()) {
      File[] children = file.listFiles();
      if (children != null) {
        for (File child : children) ok &= deleteRecursively(child);
      }
    }
    ok &= file.delete();
    return ok;
  }

  @NonNull
  public static InputStream openBuffered(@NonNull File file) throws IOException {
    return new BufferedInputStream(new FileInputStream(file));
  }
}
