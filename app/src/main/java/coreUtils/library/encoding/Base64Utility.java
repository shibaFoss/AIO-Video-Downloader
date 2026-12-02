package coreUtils.library.encoding;

import androidx.annotation.NonNull;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import coreUtils.library.process.LoggerUtils;

public final class Base64Utility {

  private static final LoggerUtils logger = LoggerUtils.from(Base64Utility.class);

  private Base64Utility() {}

  @NonNull
  public static String encode(@NonNull byte[] data) {
    logger.debug("encode", "Encoding bytes to base64, size=" + data.length);
    return Base64.getEncoder().encodeToString(data);
  }

  @NonNull
  public static byte[] decode(@NonNull String data) {
    logger.debug("decode", "Decoding base64 string, length=" + data.length());
    return Base64.getDecoder().decode(data);
  }

  @NonNull
  public static String encodeUrlSafe(@NonNull byte[] data) {
    logger.debug("encodeUrlSafe", "Encoding URL-safe base64, size=" + data.length);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(data);
  }

  @NonNull
  public static byte[] decodeUrlSafe(@NonNull String data) {
    logger.debug("decodeUrlSafe", "Decoding URL-safe base64, length=" + data.length());
    return Base64.getUrlDecoder().decode(data);
  }

  @NonNull
  public static String encode(@NonNull String text) {
    logger.debug("encode", "Encoding text to base64, length=" + text.length());
    return encode(text.getBytes(StandardCharsets.UTF_8));
  }
}
