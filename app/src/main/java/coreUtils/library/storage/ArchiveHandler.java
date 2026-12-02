package coreUtils.library.storage;

import androidx.annotation.NonNull;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import coreUtils.library.io.IoUtility;
import coreUtils.library.process.LoggerUtils;

public final class ArchiveHandler {

  private static final LoggerUtils logger = LoggerUtils.from(ArchiveHandler.class);

  private ArchiveHandler() {}

  public static boolean zip(@NonNull File source,
                            @NonNull File targetZip) {
    try (ZipOutputStream zos =
           new ZipOutputStream(new FileOutputStream(targetZip))) {
      addToZip(zos, source, source.isDirectory()
        ? source.getName() + "/" : source.getName());
      return true;
    } catch (IOException error) {
      logger.error("zip failed", error);
      return false;
    }
  }

  private static void addToZip(@NonNull ZipOutputStream zos,
                               @NonNull File file,
                               @NonNull String entryName) throws IOException {
    if (file.isDirectory()) {
      zos.putNextEntry(new ZipEntry(entryName.endsWith("/")
        ? entryName : entryName + "/"));
      zos.closeEntry();
      File[] children = file.listFiles();
      if (children != null) {
        for (File child : children) addToZip(zos, child,
          entryName + (entryName.endsWith("/") ? "" : "/") + child.getName());
      }
    } else {
      zos.putNextEntry(new ZipEntry(entryName));
      try (InputStream in = new FileInputStream(file)) {
        IoUtility.copy(in, zos);
      }
      zos.closeEntry();
    }
  }

  public static boolean unzip(@NonNull File zipFile,
                              @NonNull File targetDir) {
    try (ZipInputStream zis = new ZipInputStream(new FileInputStream(zipFile))) {
      ZipEntry entry;
      while ((entry = zis.getNextEntry()) != null) {
        File out = new File(targetDir, entry.getName());
        if (!out.getCanonicalPath()
          .startsWith(targetDir.getCanonicalPath() + File.separator)) {
          throw new IOException("Bad zip entry: " + entry.getName());
        }
        if (entry.isDirectory()) {
          out.mkdirs();
        } else {
          File parent = out.getParentFile();
          if (parent != null) parent.mkdirs();
          try (OutputStream os = new FileOutputStream(out)) {
            IoUtility.copy(zis, os);
          }
        }
        zis.closeEntry();
      }
      return true;
    } catch (IOException error) {
      logger.error("unzip failed", error);
      return false;
    }
  }
}
