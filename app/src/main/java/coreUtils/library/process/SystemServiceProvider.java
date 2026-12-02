package coreUtils.library.process;

import android.app.NotificationManager;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.os.storage.StorageManager;
import android.view.inputmethod.InputMethodManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public final class SystemServiceProvider {

  @NonNull private final Context appContext;

  public SystemServiceProvider(@NonNull Context context) {
    Context app = context.getApplicationContext();
    this.appContext = app != null ? app : context;
  }

  @Nullable
  public <T> T getSystemService(@NonNull Class<T> serviceClass) {
    return appContext.getSystemService(serviceClass);
  }

  @Nullable
  public Object getSystemService(@NonNull String name) {
    return appContext.getSystemService(name);
  }

  @Nullable
  public ClipboardManager clipboardManager() {
    return getSystemService(ClipboardManager.class);
  }

  @Nullable
  public NotificationManager notificationManager() {
    return getSystemService(NotificationManager.class);
  }

  @Nullable
  public StorageManager storageManager() {
    return getSystemService(StorageManager.class);
  }

  @Nullable
  public ConnectivityManager connectivityManager() {
    return getSystemService(ConnectivityManager.class);
  }

  @Nullable
  public InputMethodManager inputMethodManager() {
    return getSystemService(InputMethodManager.class);
  }

  @Nullable
  public PackageManager packageManager() {
    return appContext.getPackageManager();
  }
}
