package sysModules.sysPlayer.director;

import androidx.annotation.NonNull;

/**
 * The device's own media volume.
 *
 * <p>The app plays at unity and lets the device's volume do the work, so this is
 * the volume the viewer hears. The device counts it in steps and the app counts
 * it in percentages, and the two have to agree or the slider shows one number
 * and the device does another.
 *
 * <p>These are the two directions of that agreement, on their own, so they can
 * be pinned: a unit test cannot ask the device what its volume is.
 */
public final class DeviceVolume {

  private DeviceVolume() {
  }

  /**
   * How many steps of the device's volume a percentage is.
   *
   * @param percent the volume, from 0 to 100.
   * @param maxSteps how many steps the device's volume has.
   */
  public static int stepsFor(int percent, int maxSteps) {
    if (maxSteps <= 0) return 0;
    final int clamped = Math.max(0, Math.min(100, percent));
    return Math.round(clamped * (float) maxSteps / 100f);
  }

  /**
   * What percentage a number of the device's steps is.
   *
   * @param steps how many steps the volume is at.
   * @param maxSteps how many steps the device's volume has.
   */
  public static int percentFor(int steps, int maxSteps) {
    if (maxSteps <= 0) return 0;
    final int clamped = Math.max(0, Math.min(maxSteps, steps));
    return Math.round(clamped * 100f / maxSteps);
  }

  /**
   * The volume the device is at, from 0 to 100.
   */
  @NonNull
  public static String describe(int percent) {
    return Integer.toString(Math.max(0, Math.min(100, percent))) + "%";
  }
}
