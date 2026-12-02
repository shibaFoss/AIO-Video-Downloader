package coreUtils.library.encoding;

import androidx.annotation.NonNull;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

import coreUtils.library.process.LoggerUtils;

public final class UrlEncoding {

  private static final LoggerUtils logger = LoggerUtils.from(UrlEncoding.class);

  private UrlEncoding() {}

  @NonNull
  public static String encode(@NonNull String value) {
    return encode(value, StandardCharsets.UTF_8);
  }

  @NonNull
  public static String encode(@NonNull String value, @NonNull Charset charset) {
    logger.debug("encode", "Encoding URL value with charset " + charset.name());
    try {
      return URLEncoder.encode(value, charset.name());
    } catch (UnsupportedEncodingException e) {
      logger.error("Failed to encode URL value", e);
      return value;
    }
  }

  @NonNull
  public static String decode(@NonNull String value) {
    return decode(value, StandardCharsets.UTF_8);
  }

  @NonNull
  public static String decode(@NonNull String value, @NonNull Charset charset) {
    logger.debug("decode", "Decoding URL value with charset " + charset.name());
    try {
      return URLDecoder.decode(value.replace("+", "%20"), charset.name());
    } catch (UnsupportedEncodingException | IllegalArgumentException e) {
      logger.error("Failed to decode URL value", e);
      return value;
    }
  }
}
