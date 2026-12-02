package coreUtils.library.io;

import androidx.annotation.NonNull;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;

import coreUtils.library.process.LoggerUtils;

public final class StreamUtility {

  private static final LoggerUtils logger = LoggerUtils.from(StreamUtility.class);

  private StreamUtility() {}

  @NonNull
  public static byte[] drain(@NonNull InputStream in,
                             int maxBytes) throws IOException {
    logger.debug("drain", "Draining stream, maxBytes=" + maxBytes);
    return IoUtility.readAllBytes(in, maxBytes);
  }

  public static int readFully(@NonNull InputStream in,
                              @NonNull byte[] buf) throws IOException {
    return readFully(in, buf, 0, buf.length);
  }

  public static int readFully(@NonNull InputStream in,
                              @NonNull byte[] buf,
                              int off,
                              int len) throws IOException {
    logger.debug("readFully", "Reading fully, len=" + len);
    int total = 0;
    while (total < len) {
      int read = in.read(buf, off + total, len - total);
      if (read == -1) break;
      total += read;
    }
    return total;
  }

  public static void readFullyOrThrow(@NonNull InputStream in,
                                      @NonNull byte[] buf,
                                      int off,
                                      int len) throws IOException {
    logger.debug("readFullyOrThrow", "Reading fully or throwing, len=" + len);
    int total = readFully(in, buf, off, len);
    if (total < len) throw new EOFException("Expected " + len + " bytes, got " + total);
  }

  public static void skipFully(@NonNull InputStream in,
                               long bytesToSkip) throws IOException {
    logger.debug("skipFully", "Skipping bytes, count=" + bytesToSkip);
    long remaining = bytesToSkip;
    while (remaining > 0) {
      long skipped = in.skip(remaining);
      if (skipped <= 0) {
        if (in.read() == -1) break;
        skipped = 1;
      }
      remaining -= skipped;
    }
  }
}
