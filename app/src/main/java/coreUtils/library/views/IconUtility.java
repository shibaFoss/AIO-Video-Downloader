package coreUtils.library.views;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.drawable.Drawable;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.tubeaio.R;

import coreUtils.library.process.LoggerUtils;

public final class IconUtility {

  private static final LoggerUtils logger = LoggerUtils.from(IconUtility.class);

  private IconUtility() {}

  @Nullable
  public static Drawable icon(@NonNull Context context,
                              @DrawableRes int resId) {
    logger.debug("icon", "Getting icon for resId: " + resId);
    return ContextCompat.getDrawable(context, resId);
  }

  @Nullable
  public static Drawable appIcon(@NonNull Context context) {
    logger.debug("appIcon", "Getting application icon");
    try {
      return context.getPackageManager()
        .getApplicationIcon(context.getPackageName());
    } catch (Exception error) {
      logger.error("Failed to get application icon", error);
      return null;
    }
  }

  @DrawableRes
  public static int resId(@NonNull String name, @NonNull Context context) {
    logger.debug("resId", "Getting resource ID for name: " + name);
    @SuppressLint("DiscouragedApi") int id = context.getResources()
      .getIdentifier(name, "drawable", context.getPackageName());
    return id == 0 ? R.drawable.ic_rd_primary : id;
  }
}
