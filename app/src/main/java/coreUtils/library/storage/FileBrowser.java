package coreUtils.library.storage;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public final class FileBrowser {

  @NonNull private final FileSorter sorter = new FileSorter();

  @NonNull
  public List<FileNode> list(@NonNull File directory) {
    return list(directory, true, null);
  }

  @NonNull
  public List<FileNode> list(@NonNull File directory,
                             boolean includeHidden,
                             @Nullable String[] extensions) {
    List<FileNode> out = new ArrayList<>();
    if (!directory.isDirectory()) return out;
    File[] children = directory.listFiles();
    if (children == null) return out;
    for (File child : children) {
      if (!includeHidden && child.isHidden()) {
	      continue;
      }
      if (extensions != null && child.isFile() &&
        !FileStorageUtility.endsWithExtension(
          child.getName(), extensions)) {
	      continue;
      }
      out.add(new FileNode(child));
    }
    sorter.sortDirectoriesFirst(out);
    return out;
  }
}
