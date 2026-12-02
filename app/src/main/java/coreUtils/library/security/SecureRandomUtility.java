package coreUtils.library.security;

import androidx.annotation.NonNull;

import java.security.SecureRandom;
import java.util.UUID;

import coreUtils.library.encoding.Base64Utility;
import coreUtils.library.encoding.HexUtility;
import coreUtils.library.process.LoggerUtils;

public final class SecureRandomUtility {

  private static final LoggerUtils logger = LoggerUtils.from(SecureRandomUtility.class);
  private static final SecureRandom RANDOM = new SecureRandom();
  private static final char[] ALNUM =
    "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz".toCharArray();

  private SecureRandomUtility() {}

  @NonNull
  public static SecureRandom get() {
    return RANDOM;
  }

  @NonNull
  public static byte[] randomBytes(int count) {
    logger.debug("randomBytes", "Generating random bytes, count=" + count);
    byte[] out = new byte[Math.max(0, count)];
    RANDOM.nextBytes(out);
    return out;
  }

  @NonNull
  public static String randomHex(int bytes) {
    logger.debug("randomHex", "Generating random hex, bytes=" + bytes);
    return HexUtility.toHex(randomBytes(bytes));
  }

  @NonNull
  public static String randomBase64Url(int bytes) {
    logger.debug("randomBase64Url", "Generating random Base64 URL, bytes=" + bytes);
    return Base64Utility.encodeUrlSafe(randomBytes(bytes));
  }

  @NonNull
  public static String randomAlphaNumeric(int length) {
    logger.debug("randomAlphaNumeric", "Generating random alphanumeric, length=" + length);
    if (length <= 0) return "";
    StringBuilder out = new StringBuilder(length);
    for (int i = 0; i < length; i++) out.append(ALNUM[RANDOM.nextInt(ALNUM.length)]);
    return out.toString();
  }

  @NonNull
  public static UUID randomUuid() {
    return UUID.randomUUID();
  }
}
