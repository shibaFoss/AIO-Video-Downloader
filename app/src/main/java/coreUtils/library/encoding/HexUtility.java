package coreUtils.library.encoding;

import androidx.annotation.NonNull;

import coreUtils.library.process.LoggerUtils;

public final class HexUtility {

  private static final LoggerUtils logger = LoggerUtils.from(HexUtility.class);
  private static final char[] HEX = "0123456789abcdef".toCharArray();

  private HexUtility() {}

  @NonNull
  public static String toHex(@NonNull byte[] data) {
    logger.debug("toHex", "Converting bytes to hex, size=" + data.length);
    StringBuilder out = new StringBuilder(data.length * 2);
    for (byte b : data) {
      int v = b & 0xFF;
      out.append(HEX[v >>> 4]).append(HEX[v & 0x0F]);
    }
    return out.toString();
  }

  @NonNull
  public static byte[] fromHex(@NonNull String hex) {
    logger.debug("fromHex", "Converting hex to bytes, length=" + hex.length());
    String clean = hex.startsWith("0x") ? hex.substring(2) : hex;
    int len = clean.length();
    if ((len & 1) != 0) {
      IllegalArgumentException err = new IllegalArgumentException("Odd-length hex string");
      logger.error("Odd-length hex string", err);
      throw err;
    }
    byte[] out = new byte[len / 2];
    for (int i = 0; i < len; i += 2) {
      out[i / 2] = (byte) Integer.parseInt(clean.substring(i, i + 2), 16);
    }
    return out;
  }
}
