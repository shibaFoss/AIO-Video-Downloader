package coreUtils.library.process;

import static androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG;
import static coreUtils.library.strings.StringHelper.getText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;

import com.tubeaio.R;

import java.util.concurrent.Executor;

import coreUtils.base.BaseActivity;

public final class BiometricHelper {

  private static final LoggerUtils logger = LoggerUtils.from(BiometricHelper.class);

  private BiometricHelper() {}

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

  private static void executePrompt(@NonNull BaseActivity<?> activity, int authenticators,
                                    @NonNull AuthResultCallback callback) {
    Executor executor = ContextCompat.getMainExecutor(activity);
    BiometricPrompt.PromptInfo.Builder builder =
        new BiometricPrompt.PromptInfo.Builder()
            .setTitle(getText(R.string.unlock_requires))
            .setAllowedAuthenticators(authenticators);

    if ((authenticators & BiometricManager.Authenticators.DEVICE_CREDENTIAL) == 0) {
      builder.setNegativeButtonText(getText(R.string.cancel));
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

  public interface AuthResultCallback {
    void onResult(boolean success);
  }
}
