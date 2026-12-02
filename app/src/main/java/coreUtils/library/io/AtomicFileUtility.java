package coreUtils.library.io;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.function.Function;

import coreUtils.library.process.LoggerUtils;

public final class AtomicFileUtility {

  private static final LoggerUtils logger = LoggerUtils.from(AtomicFileUtility.class);

  private AtomicFileUtility() {}

  @Nullable
  public static <T> T read(@NonNull File file,
                           @NonNull Function<byte[], T> parser) {
    if (!file.exists()) return null;
    try {
      logger.debug("read", "Reading atomic file: " + file.getAbsolutePath());
      byte[] data = IoUtility.readAllBytes(file);
      return parser.apply(data);
    } catch (IOException | RuntimeException error) {
      logger.error("Failed to read atomic file", error);
      return null;
    }
  }

  public static void write(@NonNull File file,
                           @NonNull byte[] data) throws IOException {
    logger.debug("write", "Writing atomic file: " + file.getAbsolutePath() + ", size=" + data.length);
    IoUtility.writeAtomically(file, data);
  }
}
