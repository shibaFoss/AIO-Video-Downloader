package coreUtils.library.process;

import static java.util.concurrent.Executors.newSingleThreadExecutor;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

public final class CrashLogWriter {

  // Internal diagnostics go through LoggerUtils.logOnly(...), NOT logger.error/warning/etc:
  // those call CrashLogWriter.record(...). Routing this class's own errors back
  // through `record` creates a feedback loop (infinite recursion + unbounded
  // queue growth) whenever the sink itself is failing. logOnly logs to logcat
  // without recording; no android.util.Log.* calls happen in this class.
  private static final LoggerUtils logger = LoggerUtils.from(CrashLogWriter.class);

  private static final ExecutorService EXECUTOR = newSingleThreadExecutor();
  private static final long SHUTDOWN_TIMEOUT_MS = 5_000L;

  private static volatile PrintWriter writer;
  private static volatile Context appContext;
  private static volatile boolean isUnderMaintenance = false;
  private static volatile boolean shuttingDown = false;
  @Nullable
  private static volatile String activeLogFileName;

  private static final int MAX_FILE_COUNT = 20;
  private static final long MAX_DIR_SIZE_BYTES = 5L * 1024 * 1024;

  private CrashLogWriter(){}

  public static void init(@NonNull Context context) {
    // Context.getApplicationContext() may return null; fall back to the given context.
    Context applicationContext = context.getApplicationContext();
    CrashLogWriter.appContext = applicationContext != null ? applicationContext : context;
    cleanLogsIfNeeded();
  }

  private static void cleanLogsIfNeeded() {
    // User choice retained: house async (ThreadTask), not this class's EXECUTOR.
    // Kept off the caller thread so init() never blocks the main thread on I/O.
    ThreadTask.executeInBackground(() -> {
      Context context = appContext;
      if (context == null) return;
      try {
        final File storageRoot = context.getCacheDir();
        if (storageRoot == null) return;
        final File configDirectory = new File(storageRoot, "logs");
        if (!configDirectory.exists() || !configDirectory.isDirectory()) return;

        // Serialize with getWriter()/record output on the class monitor.
        synchronized (CrashLogWriter.class) {
          isUnderMaintenance = true;
          try {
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
              logger.logOnly("Log directory limit exceeded (files: " + fileCount +
                ", size: " + totalSize + "). Clearing logs.");

              // Close + drop the active writer first so we never unlink an open
              // file or write into a deleted inode; it is recreated on next record.
              String activeName = activeLogFileName; // snapshot BEFORE clearing
              closeWriterQuietly();

              for (File file : files) {
                if (file.isFile() && !file.getName().equals(activeName)) {
                  boolean deleted = file.delete();
                  if (!deleted && file.exists()) {
                    logger.logOnly("Failed to delete log file: " + file.getName());
                  }
                }
              }
            }
          } finally {
            isUnderMaintenance = false;
          }
        }
      } catch (Exception error) {
        isUnderMaintenance = false;
        logger.logOnly("Error cleaning log directory", error);
      }
    });
  }

  @Nullable
  private static synchronized PrintWriter getWriter() {
    if (writer != null) return writer;

    Context context = appContext;
    if (context == null) {
      logger.logOnly("No application context available for crash logs");
      return null;
    }
    if (isUnderMaintenance) return null;

    try {
      final File storageRoot = context.getCacheDir();
      if (storageRoot == null) {
        logger.logOnly("No cache directory available for logs");
        return null;
      }

      final File configDirectory = new File(storageRoot, "logs");
      if (!configDirectory.exists() && !configDirectory.mkdirs() && !configDirectory.isDirectory()) {
        logger.logOnly("Failed to create log directory");
        return null;
      }
      if (!configDirectory.isDirectory()) {
        logger.logOnly("Log path is not a directory");
        return null;
      }

      SimpleDateFormat dateFormat = new SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US);
      String timeStamp = dateFormat.format(new Date());
      String fileName = "crash_log_stream_" + timeStamp + "_" + System.nanoTime() + ".txt";
      File crashLogFile = new File(configDirectory, fileName);

      // UTF-8, append; PrintWriter(autoFlush=true); we still checkError() after writes.
	    
	    writer = new PrintWriter(
	      new OutputStreamWriter(new FileOutputStream(crashLogFile, true), StandardCharsets.UTF_8),
	      true);
      activeLogFileName = fileName;
    } catch (IOException | RuntimeException error) {
      logger.logOnly("Failed to open log file", error);
    }
	  return writer;
  }

  /** Never throws; safe to call from anywhere; safe to call after shutdown. */
  public static void record(@Nullable String tag, @Nullable String message) {
    if (shuttingDown || EXECUTOR.isShutdown()) return;
    if (isUnderMaintenance) return;
    try {
      EXECUTOR.execute(() -> writeEntry(tag, message));
    } catch (RejectedExecutionException error) {
      // shut down concurrently; drop the entry, never propagate
      logger.logOnly("Crash log dropped: executor is shut down");
    } catch (RuntimeException error) {
      logger.logOnly("Crash log dropped", error);
    }
  }

  /** Records `message` plus a full stack trace. Never throws. */
  public static void record(@Nullable String tag, @Nullable String message, @Nullable Throwable error) {
    String combined = (message == null ? "" : message);
    if (error != null) {
      String stackTrace = stackTraceToString(error);
      combined = combined.isEmpty() ? stackTrace : combined + "\n" + stackTrace;
    }
    record(tag, combined);
  }

  private static synchronized void writeEntry(@Nullable String tag, @Nullable String message) {
    try {
      if (isUnderMaintenance) return;
      PrintWriter printWriter = getWriter();
      if (printWriter != null) {
        printWriter.println(System.currentTimeMillis() + " [" + tag + "] " + message);
        printWriter.flush();
        if (printWriter.checkError()) {   // PrintWriter swallows I/O; detect it
          logger.logOnly("Failed to write crash log entry");
        }
      }
    } catch (Exception error) {           // never propagate; never recurse via LoggerUtils
      logger.logOnly("Failed to record crash log", error);
    }
  }

  public static void shutdown() {
    synchronized (CrashLogWriter.class) {
      if (shuttingDown) return;
      shuttingDown = true;                 // stop accepting new work
      // Poison pill queued last (single-thread FIFO): drain queued records first,
      // then close the writer *on the executor thread*.
      try {
        EXECUTOR.execute(CrashLogWriter::closeWriterQuietly);
      } catch (RejectedExecutionException ignored) {
        // already shutting down
      }
    }

    EXECUTOR.shutdown();                    // no new tasks; already-queued tasks still run
    try {
      if (!EXECUTOR.awaitTermination(SHUTDOWN_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
        EXECUTOR.shutdownNow();
      }
    } catch (InterruptedException error) {
      Thread.currentThread().interrupt();
      EXECUTOR.shutdownNow();
    }

    closeWriterQuietly();   // idempotent safety net
    appContext = null;
  }

  private static synchronized void closeWriterQuietly() {
    PrintWriter current = writer;
    writer = null;
    activeLogFileName = null;
    if (current != null) {
      try {
        current.flush();
        current.close();
      } catch (Exception error) {
        logger.logOnly("Failed to close log file", error);
      }
    }
  }


  private static String stackTraceToString(Throwable error) {
    StringWriter stringWriter = new StringWriter();
    PrintWriter printWriter = new PrintWriter(stringWriter, true);
    error.printStackTrace(printWriter);
    printWriter.flush();
    return stringWriter.toString();
  }
}
