package coreUtils.library.storage;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import coreUtils.library.process.LoggerUtils;

public final class FileSearch {

  private static final LoggerUtils logger = LoggerUtils.from(FileSearch.class);

  @NonNull
  public static List<FileNode> find(@NonNull File root,
                                    @NonNull String query,
                                    boolean recursive) {
    logger.debug("find", "Searching files in root: " +
    root.getAbsolutePath() + ", query: " + query);
    List<FileNode> out = new ArrayList<>();
    if (!root.isDirectory()) return out;
    String needle = query.toLowerCase(Locale.ROOT);
    search(root, needle, recursive, out);
    return out;
  }

  private static void search(@NonNull File dir,
                             @NonNull String needle,
                             boolean recursive,
                             @NonNull List<FileNode> out) {
    File[] children = dir.listFiles();
    if (children == null) return;
    for (File child : children) {
      if (child.getName().toLowerCase(Locale.ROOT).contains(needle)) {
        out.add(new FileNode(child));
      }
      if (recursive && child.isDirectory()) {
	      search(child, needle, recursive, out);
      }
    }
  }

  @Nullable
  public static FileNode firstMatch(@NonNull File root,
                                    @NonNull String name) {
    logger.debug("firstMatch", "Finding first match for: " + name);
    List<FileNode> found = find(root, name, true);
    return found.isEmpty() ? null : found.get(0);
  }
}
