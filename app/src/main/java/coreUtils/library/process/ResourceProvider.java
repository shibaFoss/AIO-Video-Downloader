package coreUtils.library.process;

import android.content.Context;
import android.content.res.Resources;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

public final class ResourceProvider {

  @NonNull private final Context appContext;

  public ResourceProvider(@NonNull Context context) {
    Context app = context.getApplicationContext();
    this.appContext = app != null ? app : context;
  }

  @NonNull
  public Resources resources() {
    return appContext.getResources();
  }

  @NonNull
  public String getString(int resId) {
    return appContext.getString(resId);
  }

  @NonNull
  public String getString(int resId, Object... formatArgs) {
    return appContext.getString(resId, formatArgs);
  }

  public int getColor(int colorResId) {
    return ContextCompat.getColor(appContext, colorResId);
  }

  public float getDimension(int dimenResId) {
    return resources().getDimension(dimenResId);
  }

  public int getDimensionPixelSize(int dimenResId) {
    return resources().getDimensionPixelSize(dimenResId);
  }
}
