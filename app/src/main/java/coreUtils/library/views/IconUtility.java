package coreUtils.library.views;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.drawable.Drawable;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.tubeaio.R;

public final class IconUtility {

  private IconUtility() {}

  @Nullable
  public static Drawable icon(@NonNull Context context,
                              @DrawableRes int resId) {
    return ContextCompat.getDrawable(context, resId);
  }

  @Nullable
  public static Drawable appIcon(@NonNull Context context) {
    try {
      return context.getPackageManager()
        .getApplicationIcon(context.getPackageName());
    } catch (Exception error) {
      return null;
    }
  }

  @DrawableRes
  public static int resId(@NonNull String name, @NonNull Context context) {
    @SuppressLint("DiscouragedApi") int id = context.getResources()
      .getIdentifier(name, "drawable", context.getPackageName());
    return id == 0 ? R.drawable.ic_rd_primary : id;
  }
}
