package coreUtils.library.math;

import android.content.Context;

import androidx.annotation.NonNull;

import coreUtils.library.process.LoggerUtils;

public final class UnitConverter {

  private static final LoggerUtils logger = LoggerUtils.from(UnitConverter.class);

  private UnitConverter() {}

  public static float dpToPx(@NonNull Context context, float dp) {
    logger.debug("dpToPx", "Converting dp to px: " + dp);
    return dp * context.getResources().getDisplayMetrics().density;
  }

  public static float pxToDp(@NonNull Context context, float px) {
    logger.debug("pxToDp", "Converting px to dp: " + px);
    return px / context.getResources().getDisplayMetrics().density;
  }

  public static float spToPx(@NonNull Context context, float sp) {
    logger.debug("spToPx", "Converting sp to px: " + sp);
    return sp * context.getResources().getDisplayMetrics().scaledDensity;
  }

  public static int dpToPxInt(@NonNull Context context, float dp) {
    logger.debug("dpToPxInt", "Converting dp to px int: " + dp);
    return Math.round(dpToPx(context, dp));
  }
}
