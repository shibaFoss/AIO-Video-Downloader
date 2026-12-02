package coreUtils.library.storage;

import android.content.Context;
import android.os.Build;
import android.os.Environment;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public final class StorageVolumeManager {

  @NonNull private final StorageManager manager;
	
	public StorageVolumeManager(@NonNull Context context) {
    Context app = context.getApplicationContext();
		Context appContext = app != null ? app : context;
    this.manager = (StorageManager)
      appContext.getSystemService(Context.STORAGE_SERVICE);
  }

  @NonNull
  public List<StorageVolume> volumes() {
    return manager.getStorageVolumes();
  }

  @Nullable
  public File directoryFor(@NonNull StorageVolume volume) {
	  return volume.getDirectory();
  }

  @Nullable
  public File primaryDirectory() {
    return Environment.getExternalStorageDirectory();
  }

  public boolean isPrimaryStorageRemovable() {
    return Environment.isExternalStorageRemovable();
  }

  @NonNull
  public List<File> writableRoots() {
    List<File> roots = new ArrayList<>();
    File primary = primaryDirectory();
    if (primary != null) roots.add(primary);
    for (StorageVolume volume : volumes()) {
      File dir = directoryFor(volume);
      if (dir != null) roots.add(dir);
    }
    return roots;
  }
}
