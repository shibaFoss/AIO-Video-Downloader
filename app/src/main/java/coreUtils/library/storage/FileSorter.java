package coreUtils.library.storage;

import androidx.annotation.NonNull;

import java.util.Comparator;
import java.util.List;

public final class FileSorter {

  @NonNull public static final Comparator<FileNode> BY_NAME =
    (a, b) -> a.name().compareToIgnoreCase(b.name());
  @NonNull public static final Comparator<FileNode> BY_SIZE =
    Comparator.comparingLong(FileNode::size);
  
  @NonNull public static final Comparator<FileNode> BY_MODIFIED =
    Comparator.comparingLong(FileNode::lastModified);

  public void sortDirectoriesFirst(@NonNull List<FileNode> nodes) {
    nodes.sort((a, b) -> {
      int dirCmp = Boolean.compare(b.isDirectory(), a.isDirectory());
      return dirCmp != 0 ? dirCmp : BY_NAME.compare(a, b);
    });
  }

  public void sort(@NonNull List<FileNode> nodes,
                   @NonNull Comparator<FileNode> comparator) {
    nodes.sort(comparator);
  }
}
