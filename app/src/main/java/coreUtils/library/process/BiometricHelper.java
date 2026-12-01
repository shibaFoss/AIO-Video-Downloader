package coreUtils.library.process;

import static androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG;
import static coreUtils.library.strings.StringHelper.getText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;

import com.nextgen.R;

import java.util.concurrent.Executor;

import coreUtils.base.BaseActivity;

/**
 * Utility class for handling biometric authentication (fingerprint, face, iris)
 * on Android devices. This class provides a simplified API for checking biometric
 * availability and initiating authentication prompts with strong biometric
 * sensors and device credential fallback support.
 *
 * <p><strong>Core features:</strong>
 * <ul>
 * <li>Checks if biometric authentication is available on the device.</li>
 * <li>Initiates biometric authentication with strong biometric + device credential
 *     (PIN/pattern/password) fallback.</li>
 * <li>Handles authentication callbacks via {@link AuthResultCallback}.</li>
 * <li>Automatically handles user cancellation and error states.</li>
 * </ul>
 *
 * <p>Requires {@link android.Manifest.permission#USE_BIOMETRIC} permission.
 *
 * @see BiometricPrompt
 * @see BiometricManager
 * @see AuthResultCallback
 */
public final class BiometricHelper {

  private static final LoggerUtils logger = LoggerUtils.from(BiometricHelper.class);

  private BiometricHelper() {}

  /**
   * Initiates biometric authentication using the device's available biometric sensors
   * (fingerprint, face, or iris) with device credential fallback. This method first
   * checks if biometric authentication is available on the device using
   * {@link BiometricManager#canAuthenticate(int)} with strong biometric + device
   * credential authenticators. If available, it prompts the user for authentication;
   * otherwise, the callback is notified immediately with a failure result.
   *
   * <p><strong>Authentication flow:</strong>
   * <ol>
   * <li>Validates that the activity reference is not null; returns failure if null.</li>
   * <li>Checks if the device supports strong biometric authentication or device
   *     credential (PIN/pattern/password).</li>
   * <li>If available, executes the biometric prompt via
   * {@link #executePrompt(BaseActivity, int, AuthResultCallback)}.</li>
   * <li>If not available, logs the error and calls the callback with {@code false}.</li>
   * </ol>
   *
   * @param activity The activity context for the biometric prompt. May be null.
   * @param callback Callback to receive the authentication result.
   * @see BiometricManager
   * @see #executePrompt(BaseActivity, int, AuthResultCallback)
   */
  public static void authenticate(@Nullable BaseActivity<?> activity,
                                  @NonNull AuthResultCallback callback) {
    if (activity == null) {
      logger.error("Activity is null, cannot authenticate");
      callback.onResult(false);
      return;
    }

    BiometricManager biometricManager = BiometricManager.from(activity);
    int authenticators;

    authenticators = BIOMETRIC_STRONG | BiometricManager.Authenticators.DEVICE_CREDENTIAL;
    int authResult = biometricManager.canAuthenticate(authenticators);
    if (authResult == BiometricManager.BIOMETRIC_SUCCESS) {
      logger.info("Biometric authentication available");
      executePrompt(activity, authenticators, callback);
    } else {
      logger.error("Biometric authentication not available");
      callback.onResult(false);
    }
  }

  /**
   * Executes the biometric authentication prompt with the specified authenticators.
   * This method constructs a {@link BiometricPrompt} with the appropriate title,
   * allowed authenticators, and negative button configuration based on the
   * authenticator flags provided. The authentication result is delivered via
   * the provided callback.
   *
   * <p><strong>Authenticator behavior:</strong>
   * <ul>
   * <li>If {@link BiometricManager.Authenticators#DEVICE_CREDENTIAL} is not included,
   * a negative button with "Cancel" text is shown, allowing users to dismiss the prompt.</li>
   * <li>Authentication success calls {@link AuthResultCallback#onResult(boolean)}
   *     with {@code true}.</li>
   * <li>Authentication errors call the callback with {@code false}, except for
   *     user-canceled errors (which are logged but do not trigger the callback).</li>
   * </ul>
   *
   * @param activity       The activity context for the biometric prompt.
   * @param authenticators Bitmask of allowed authenticators (e.g.,
   *                       {@link BiometricManager.Authenticators#BIOMETRIC_WEAK},
   *                       {@link BiometricManager.Authenticators#DEVICE_CREDENTIAL}).
   * @param callback       Callback to receive the authentication result.
   * @see BiometricPrompt
   * @see BiometricPrompt.PromptInfo
   */
  private static void executePrompt(@NonNull BaseActivity<?> activity, int authenticators,
                                    @NonNull AuthResultCallback callback) {
    Executor executor = ContextCompat.getMainExecutor(activity);
    BiometricPrompt.PromptInfo.Builder builder =
        new BiometricPrompt.PromptInfo.Builder()
            .setTitle(getText(R.string.label_unlock_requires))
            .setAllowedAuthenticators(authenticators);

    if ((authenticators & BiometricManager.Authenticators.DEVICE_CREDENTIAL) == 0) {
      builder.setNegativeButtonText(getText(R.string.label_cancel));
    }

    BiometricPrompt.PromptInfo promptInfo = builder.build();
    BiometricPrompt biometricPrompt =
        new BiometricPrompt(activity, executor,
            new BiometricPrompt.AuthenticationCallback() {
              @Override
              public void onAuthenticationSucceeded(
                  @NonNull BiometricPrompt.AuthenticationResult result) {
                super.onAuthenticationSucceeded(result);
                callback.onResult(true);
              }

              @Override
              public void onAuthenticationError(
                  int errorCode, @NonNull CharSequence errString) {
                super.onAuthenticationError(errorCode, errString);
                if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                    errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                  logger.error("Biometric authentication failed");
                }

                callback.onResult(false);
              }
            });

    biometricPrompt.authenticate(promptInfo);
  }

  /**
   * Callback interface for receiving the result of a biometric authentication attempt.
   * Implement this interface to handle the success or failure of the authentication
   * process. The callback is invoked after the user either successfully authenticates,
   * cancels the prompt, or encounters an authentication error.
   *
   * <p><strong>Usage example:</strong>
   * <pre>
   * BiometricAuthenticator.authenticate(activity, new AuthResultCallback() {
   *     {@literal @}Override
   *     public void onResult(boolean success) {
   *         if (success) {
   *             // Proceed with protected action
   *         } else {
   *             // Show error or fallback
   *         }
   *     }
   * });
   * </pre>
   *
   */
  public interface AuthResultCallback {
    /**
     * Called when the biometric authentication attempt completes.
     *
     * @param success {@code true} if authentication was successful,
     *                {@code false} if it failed or was canceled.
     */
    void onResult(boolean success);
  }
}