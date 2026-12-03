package sysModules.movieboxAPI;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Utility class providing cryptographic hash functions including MD5 and
 * HMAC-MD5 (Hash-based Message Authentication Code) implementations.
 * These utilities are used for data integrity verification, checksum
 * generation, and message authentication within the application.
 *
 * <p><strong>MD5:</strong> Produces a 128-bit hash value (32 hexadecimal
 * characters). While MD5 is no longer considered cryptographically secure
 * for security-sensitive applications, it remains useful for checksums,
 * hash table keys, and non-security-related data verification.
 *
 * <p><strong>HMAC-MD5:</strong> Provides message authentication using a
 * shared secret key. Unlike plain MD5, HMAC ensures both integrity and
 * authenticity of the message, making it suitable for API request signing
 * and secure communication.
 *
 * <p>All methods in this class are static and thread-safe. The class
 * throws RuntimeException wrapping checked exceptions for convenience.
 *
 * @see MessageDigest
 * @see Mac
 * @see SecretKeySpec
 */
public final class DigestProvider {

  private DigestProvider() {}

  /**
   * Computes the MD5 hash of a string input and returns it as a hexadecimal string.
   * This method is commonly used for generating checksums or creating simple
   * message digests for data verification or caching purposes.
   *
   * <p>The MD5 algorithm produces a 128-bit hash value (32 hexadecimal characters).
   * While MD5 is no longer considered cryptographically secure, it remains useful
   * for non-security applications such as checksums and hash table keys.
   *
   * @param input The string to hash. Must not be null.
   * @return A 32-character hexadecimal string representing the MD5 digest.
   * @throws RuntimeException if MD5 algorithm is not available
   * @see MessageDigest#getInstance(String)
   */
  public static String md5(String input) {
    try {
      MessageDigest md = MessageDigest.getInstance("MD5");
      byte[] digest = md.digest(input.getBytes());

      StringBuilder hexString = new StringBuilder();
      for (byte b : digest) {
        String hex = Integer.toHexString(0xff & b);
        if (hex.length() == 1) {
          hexString.append('0');
        }
        hexString.append(hex);
      }
      return hexString.toString();
    } catch (NoSuchAlgorithmException error) {
      throw new RuntimeException("MD5 algorithm not available", error);
    }
  }

  /**
   * Computes an HMAC-MD5 (Hash-based Message Authentication Code) using the
   * provided key and data. This method creates a MAC instance with the HmacMD5
   * algorithm and initializes it with a SecretKeySpec derived from the key bytes.
   *
   * <p>HMAC-MD5 is used for message authentication where both the sender and
   * receiver share a secret key. Unlike plain MD5, HMAC provides integrity
   * and authenticity verification.
   *
   * @param keyBytes  The secret key bytes for HMAC computation.
   * @param dataBytes The data bytes to authenticate.
   * @return A byte array containing the HMAC-MD5 digest.
   * @throws RuntimeException if HmacMD5 algorithm is not available
   * @see Mac#getInstance(String)
   * @see SecretKeySpec
   */
  public static byte[] hmacMd5(byte[] keyBytes, byte[] dataBytes) {
    try {
      Mac mac = Mac.getInstance("HmacMD5");
      SecretKeySpec secretKey = new SecretKeySpec(keyBytes, "HmacMD5");
      mac.init(secretKey);
      return mac.doFinal(dataBytes);
    } catch (Exception e) {
      throw new RuntimeException("HMAC-MD5 algorithm not available", e);
    }
  }

  /**
   * Convenience method to compute HMAC-MD5 and return the result as a hexadecimal string.
   *
   * @param keyBytes  The secret key bytes for HMAC computation.
   * @param dataBytes The data bytes to authenticate.
   * @return A hexadecimal string representing the HMAC-MD5 digest.
   */
  public static String hmacMd5ToHex(byte[] keyBytes, byte[] dataBytes) {
    byte[] result = hmacMd5(keyBytes, dataBytes);
    StringBuilder hexString = new StringBuilder();
    for (byte b : result) {
      String hex = Integer.toHexString(0xff & b);
      if (hex.length() == 1) {
        hexString.append('0');
      }
      hexString.append(hex);
    }
    return hexString.toString();
  }

  /**
   * Computes the MD5 hash of a byte array and returns it as a hexadecimal string.
   * This method is useful for generating hash values from binary data, such as
   * request bodies or file content, for caching keys or integrity verification.
   *
   * <p>The MD5 algorithm produces a 128-bit hash value (32 hexadecimal characters).
   * While MD5 is no longer considered cryptographically secure for security-sensitive
   * applications, it remains useful for non-security tasks such as checksums,
   * cache keys, and data deduplication.
   *
   * @param bytes The byte array to hash. Must not be null.
   * @return A 32-character hexadecimal string representing the MD5 digest,
   * or an empty string if the MD5 algorithm is not available.
   * @see MessageDigest#getInstance(String)
   */
  public static String md5Bytes(byte[] bytes) {
    try {
      MessageDigest md = MessageDigest.getInstance("MD5");
      byte[] digest = md.digest(bytes);
      StringBuilder sb = new StringBuilder();
      for (byte b : digest) {
        sb.append(String.format("%02x", b));
      }
      return sb.toString();
    } catch (NoSuchAlgorithmException ignored) {
      return "";
    }
  }
}
