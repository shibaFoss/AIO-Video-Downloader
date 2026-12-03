package coreUtils.base;

import android.Manifest;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;

/**
 * The runtime permissions the app cannot work without, worked out for a given
 * Android version.
 *
 * <p>The rule lives here, apart from the activity that asks for them, so it can be
 * read and tested without an Android device. {@link BaseActivity} does the asking.
 *
 * <p><strong>What is not here:</strong> {@link Manifest.permission#MANAGE_EXTERNAL_STORAGE}
 * and {@link Manifest.permission#REQUEST_INSTALL_PACKAGES} are not runtime
 * permissions. They are granted from a settings screen and are asked for where
 * they are needed, not from every screen's resume.
 *
 * <p><strong>Version rule:</strong>
 * <ul>
 * <li>Android 13 (API 33) and up: {@link Manifest.permission#POST_NOTIFICATIONS}.
 * The player's notification and the keep-alive notification are invisible
 * without it.</li>
 * <li>Android 12 (API 32) and below: {@link Manifest.permission#READ_EXTERNAL_STORAGE}
 * and {@link Manifest.permission#WRITE_EXTERNAL_STORAGE}. From API 33 they are
 * deprecated and always granted for this app's target, so they are not asked
 * for there.</li>
 * </ul>
 */
public final class RequiredPermissions {

  private RequiredPermissions() {
  }

  /**
   * Says which permission is granted, so the rule does not need a context.
   */
  public interface Granted {
    /**
     * @param permission the permission to check
     * @return whether it has been granted
     */
    boolean isGranted(@NonNull String permission);
  }

  /**
   * The permissions that are still missing for this Android version.
   *
   * @param sdkInt  {@link android.os.Build.VERSION#SDK_INT}
   * @param granted how to check whether one is granted
   * @return the missing permissions, in the order they should be asked for; empty
   * when there is nothing to ask
   */
  @NonNull
  public static String[] missing(int sdkInt, @NonNull Granted granted) {
    final List<String> missing = new ArrayList<>(3);
    if (sdkInt >= 33) {
      addIfMissing(missing, granted, Manifest.permission.POST_NOTIFICATIONS);
    } else {
      addIfMissing(missing, granted, Manifest.permission.READ_EXTERNAL_STORAGE);
      addIfMissing(missing, granted, Manifest.permission.WRITE_EXTERNAL_STORAGE);
    }
    return missing.toArray(new String[0]);
  }

  private static void addIfMissing(@NonNull List<String> missing,
                                   @NonNull Granted granted,
                                   @NonNull String permission) {
    if (!granted.isGranted(permission)) missing.add(permission);
  }
}
