package coreUtils.library.process;

import static java.util.Locale.getDefault;
import static java.util.concurrent.Executors.newSingleThreadExecutor;

import android.content.Context;

import androidx.annotation.NonNull;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;

public final class CrashLogWriter {

  private static final LoggerUtils logger = LoggerUtils.from(CrashLogWriter.class);
  private static final ExecutorService EXECUTOR = newSingleThreadExecutor();
  private static PrintWriter writer;
  private static Context appContext;
  private static volatile boolean isUnderMaintenance = false;

  private static final int MAX_FILE_COUNT = 20;
  private static final long MAX_DIR_SIZE_BYTES = 5L * 1024 * 1024;

  public static void init(@NonNull Context appContext) {
    CrashLogWriter.appContext = appContext.getApplicationContext();
    cleanLogsIfNeeded();
  }

  private static void cleanLogsIfNeeded() {
    ThreadTask.executeInBackground(() -> {
      if (appContext == null) return;
      try {
        isUnderMaintenance = true;
        final File storageRoot = appContext.getCacheDir();
        if (storageRoot == null) return;
        final File configDirectory = new File(storageRoot, "logs");
        if (!configDirectory.exists() || !configDirectory.isDirectory()) return;
        
        File[] files = configDirectory.listFiles();
        if (files == null || files.length == 0) return;
        
        int fileCount = 0;
        long totalSize = 0;
        for (File file : files) {
          if (file.isFile()) {
            fileCount++;
            totalSize += file.length();
          }
        }
        
        if (fileCount > MAX_FILE_COUNT || totalSize > MAX_DIR_SIZE_BYTES) {
          logger.debug("Log directory limit exceeded (files: " + fileCount +
            ", size: " + totalSize + "). Clearing logs.");
          for (File file : files) {
            if (file.isFile()) {
              file.delete();
            }
          }
        }
      } catch (Exception error) {
        logger.error("Error cleaning log directory", error);
      } finally {
	      isUnderMaintenance = false;
      }
    });
  }

  private static synchronized PrintWriter getWriter() {
    if (appContext == null) {
      logger.error("No application context available for crash logs");
      return null;
    }

    if (writer == null) {
      try {
        final File storageRoot = appContext.getCacheDir();
        if (storageRoot == null) {
          logger.error("No cache directory available for logs");
          return null;
        }

        logger.debug("Writing logs to:" + storageRoot.getAbsolutePath());
        final File configDirectory = new File(storageRoot, "logs");
        if (!configDirectory.exists()) {
          boolean hasCreated = configDirectory.mkdirs();
          if (hasCreated) {
            logger.debug("Created log directory");
          } else {
            logger.error("Failed to create log directory");
            return null;
          }
        }

        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyyMMdd_HHmmss", getDefault());
        String timeStamp = dateFormat.format(System.currentTimeMillis());
        String fileName = ".crash_log_stream" + timeStamp + ".txt";
        File crashLogFile = new File(configDirectory, fileName);

        writer = new PrintWriter(new FileWriter(crashLogFile, true), true);
      } catch (IOException error) {
        logger.error("Failed to open log file", error);
      }
    }
    return writer;
  }

  public static void record(String tag, String message) {
    if (EXECUTOR.isShutdown()) {
      logger.warning("Cannot record crash log: CrashLogWriter is shut down");
      return;
    }
    try {
      EXECUTOR.execute(() -> {
        try {
          PrintWriter printWriter = getWriter();
          if (printWriter != null) {
            printWriter.println(System.currentTimeMillis()
                + " [" + tag + "] "
                + message);
          }
        } catch (Exception error) {
          logger.error("Failed to record crash log", error);
        }
      });
    } catch (RejectedExecutionException error) {
      logger.warning("Failed to record crash log: executor is shut down", error);
    }
  }

  public static synchronized void shutdown() {
    EXECUTOR.shutdown();
    if (writer != null) {
      writer.close();
      writer = null;
    }
  }
}
