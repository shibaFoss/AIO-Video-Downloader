package coreUtils.library.process;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Build;
import android.provider.Settings;

import androidx.annotation.NonNull;

import com.nextgen.R;

import java.security.MessageDigest;

import coreUtils.library.strings.StringHelper;

/**
 * A utility class that generates a unique, persistent device signature identifier
 * based on hardware attributes and application metadata. The signature is computed
 * from a combination of the Android ID, device manufacturer, model, board name,
 * application package name, and a salt value, then hashed using SHA-256.
 *
 * <p><strong>Core features:</strong>
 * <ul>
 * <li>Singleton pattern for consistent device identification across the app.</li>
 * <li>Lazy initialization with thread-safe double-checked locking.</li>
 * <li>SHA-256 hashing for privacy-preserving identifiers.</li>
 * <li>Fallback handling for invalid Android IDs.</li>
 * <li>Caching of the generated signature to avoid recomputation.</li>
 * </ul>
 *
 * <p>The generated signature is stable across app sessions and is suitable for
 * use as a device identifier in analytics, crash reporting, or server-side
 * user tracking without exposing sensitive device information.
 *
 * <p>This class uses {@link Settings.Secure#ANDROID_ID} which may change after
 * a factory reset but remains consistent across app installs on the same device.
 *
 * @see #getInstance(Context)
 * @see #generate()
 */
@SuppressWarnings("ClassCanBeRecord")
public final class DeviceSignature {

  private static final String APP_SALT =
      "com." + StringHelper.getText(R.string.brand) + ".pro";
  private static volatile DeviceSignature instance;
  private static volatile String cachedId;
  private final Context appContext;

  /**
   * Private constructor for the DeviceSignature class, enforcing the singleton
   * pattern by preventing external instantiation. The constructor stores the
   * application context to avoid memory leaks and ensure the context is available
   * for generating device identifiers.
   *
   * <p>The application context is used instead of an activity context to prevent
   * memory leaks, as the singleton instance outlives any individual activity lifecycle.
   *
   * @param context The context used to obtain the application context.
   * @see #getInstance(Context)
   */
  private DeviceSignature(@NonNull Context context) {
    this.appContext = context.getApplicationContext();
  }

  /**
   * Returns the singleton instance of the DeviceSignature class. The instance is
   * created lazily on first access using double-checked locking for thread safety.
   *
   * @param context The application context used for initialization.
   * @return The singleton DeviceSignature instance.
   */
  @NonNull
  public static DeviceSignature getInstance(@NonNull Context context) {
    if (instance == null) {
      synchronized (DeviceSignature.class) {
        if (instance == null) {
          instance = new DeviceSignature(context);
        }
      }
    }
    return instance;
  }

  /**
   * Generates a unique device signature identifier based on a combination of
   * device hardware attributes, app package name, and a salt value. The signature
   * is cached after the first generation to avoid recomputation.
   *
   * <p>The fingerprint is constructed from:
   * <ul>
   * <li>Android ID (hashed internally)</li>
   * <li>Manufacturer</li>
   * <li>Model</li>
   * <li>Board</li>
   * <li>Application package name</li>
   * <li>App salt constant</li>
   * </ul>
   *
   * <p>The resulting SHA-256 hash provides a consistent, unique, and privacy-aware
   * device identifier that remains stable across app sessions.
   *
   * @return AN SHA-256 hash string representing the device signature.
   */
  @NonNull
  public String generate() {
    if (cachedId != null) return cachedId;

    synchronized (DeviceSignature.class) {
      if (cachedId != null) return cachedId;

      String fingerprint =
          androidId() + "|" +
              Build.MANUFACTURER + "|" +
              Build.MODEL + "|" +
              Build.BOARD + "|" +
              appContext.getPackageName() + "|" +
              APP_SALT;

      cachedId = sha256(fingerprint);
      return cachedId;
    }
  }

  /**
   * Retrieves the Android ID from the device's secure settings. This ID is a unique
   * 64-bit hex string that is generated when the device is first set up and remains
   * constant for the lifetime of the user's device, unless a factory reset occurs.
   *
   * <p>The method checks for null, empty, or the known emulator fallback value
   * "9774d56d682e549c" and returns "fallback" in those cases to provide a
   * consistent identifier for edge cases.
   *
   * @return The Android ID string, or "fallback" if the ID is invalid or not available.
   * @see Settings.Secure#ANDROID_ID
   */
  @SuppressLint("HardwareIds")
  @NonNull
  private String androidId() {
    String id = Settings.Secure.getString(
        appContext.getContentResolver(),
        Settings.Secure.ANDROID_ID
    );

    if (id == null || id.isEmpty() ||
        "9774d56d682e549c".equals(id)) {
      return "fallback";
    }

    return id;
  }

  /**
   * Computes the SHA-256 hash of the input string and returns it as a hexadecimal
   * string. This method is used to generate a consistent, unique identifier from
   * the Android ID for privacy-sensitive applications where the raw ID should
   * not be exposed.
   *
   * <p>The resulting hash is 64 characters long (32 bytes, each represented as
   * two hexadecimal characters). If an error occurs during hashing, an empty
   * string is returned.
   *
   * @param input The input string to hash.
   * @return The SHA-256 hash as a hexadecimal string, or an empty string on error.
   * @see MessageDigest
   */
  @NonNull
  private String sha256(@NonNull String input) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      byte[] hash = digest.digest(input.getBytes());
      StringBuilder sb = new StringBuilder();
      for (byte b : hash) {
        sb.append(String.format("%02x", b));
      }

      return sb.toString();
    } catch (Exception ignored) {
      return "";
    }
  }
}