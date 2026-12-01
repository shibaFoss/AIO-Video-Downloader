package coreUtils.library.process;

import android.util.Log;

import androidx.annotation.NonNull;

import java.io.PrintWriter;
import java.io.Serializable;
import java.io.StringWriter;

import coreUtils.base.BaseApplication;

/**
 * A lightweight logging utility class that provides consistent logging methods
 * for debugging purposes across the application. This class wraps Android's
 * {@link Log} system and integrates with {@link CrashLogWriter} for persistent
 * log storage. Logging is only active when the application is in debug mode,
 * as determined by {@link BaseApplication#isDebugBuild()}.
 *
 * <p><strong>Supported log levels:</strong>
 * <ul>
 * <li><b>Verbose</b> – Detailed debug information (lowest priority).</li>
 * <li><b>Debug</b> – Diagnostic information for development.</li>
 * <li><b>Info</b> – General application flow information.</li>
 * <li><b>Warning</b> – Recoverable issues that may need attention.</li>
 * <li><b>Error</b> – Serious issues affecting functionality (highest priority).</li>
 * </ul>
 *
 * <p><strong>Usage example:</strong>
 * <pre>
 * private static final LoggerUtils logger = LoggerUtils.from(MyActivity.class);
 * logger.debug("Application started");
 * logger.error("Network request failed", exception);
 * </pre>
 *
 * <p>This class implements {@link Serializable} to allow logger instances to be
 * passed through intents or saved in bundles if needed, though this is rarely used.
 *
 * @see Log
 * @see CrashLogWriter
 * @see BaseApplication#isDebugBuild()
 */
public final class LoggerUtils implements Serializable {

  private final Class<?> class_;
  private final boolean isDebuggingMode;

  /**
   * Private constructor for LoggerUtils. Creates a new logger instance
   * associated with the specified class. The debugging mode flag is determined
   * by the application's build type via {@link BaseApplication#isDebugBuild()}.
   *
   * @param class_ The class to associate with this logger instance.
   * @see #from(Class)
   * @see BaseApplication#isDebugBuild()
   */
  private LoggerUtils(Class<?> class_) {
    this.class_ = class_;
    this.isDebuggingMode = BaseApplication.isDebugBuild();
  }

  /**
   * Creates and returns a LoggerUtils instance associated with the given class.
   * This factory method is the recommended way to obtain a logger instance.
   *
   * <p><strong>Usage example:</strong>
   * <pre>
   * private static final LoggerUtils logger = LoggerUtils.from(MyClass.class);
   * </pre>
   *
   * @param class_ The class to associate with this logger instance.
   * @return A new LoggerUtils instance for the specified class.
   * @see #LoggerUtils(Class)
   */
  @NonNull
  public static LoggerUtils from(@NonNull Class<?> class_) {
    return new LoggerUtils(class_);
  }

  /**
   * Converts a throwable to a full string representation including its stack
   * trace. This method captures the entire stack trace into a string for logging
   * purposes, making it suitable for recording exceptions in log files.
   *
   * @param throwable The throwable to convert to a string.
   * @return A string containing the throwable's message and complete stack trace.
   * @see Throwable#printStackTrace(PrintWriter)
   */
  @NonNull
  public static String toString(@NonNull Throwable throwable) {
    StringWriter sw = new StringWriter();
    PrintWriter pw = new PrintWriter(sw, true);
    throwable.printStackTrace(pw);
    return sw.toString();
  }

  /**
   * Logs an error message to the system log and the crash log writer.
   * Error logs are used for serious issues that may affect application
   * functionality, such as network failures, database errors, or unexpected
   * exceptions. Always active, including release builds, so production
   * failures stay diagnosable.
   *
   * <p>Error level is the highest priority log level and should be used for
   * conditions that require developer attention.
   *
   * @param message The error message to log.
   * @see Log#e(String, String)
   * @see CrashLogWriter#record(String, String)
   */
  public void error(@NonNull String message) {
    String msg = toMessage(message);
    Log.e(class_.getSimpleName(), msg);
    CrashLogWriter.record(class_.getSimpleName(), msg);
  }

  /**
   * Logs an error message from an exception. This method converts the throwable
   * to a string and logs it at the error level. Useful for logging critical
   * exceptions that need immediate investigation.
   *
   * @param error The throwable to log as error.
   * @see #toString(Throwable)
   */
  public void error(@NonNull Throwable error) {
    String msg = toString(error);
    Log.e(class_.getSimpleName(), msg);
    CrashLogWriter.record(class_.getSimpleName(), msg);
  }

  /**
   * Logs an error message with an associated throwable to the system log
   * and the crash log writer. The throwable's stack trace is included in
   * the log entry for detailed debugging.
   *
   * <p>This is the preferred method for logging exceptions that occur during
   * critical operations, as it provides both the message context and the
   * full exception stack trace.
   *
   * @param message   The error message to log.
   * @param throwable The throwable to log along with the message.
   * @see Log#e(String, String, Throwable)
   * @see CrashLogWriter#record(String, String)
   */
  public void error(@NonNull String message,
                    @NonNull Throwable throwable) {
    String msg = toMessage(message);
    Log.e(class_.getSimpleName(), msg, throwable);
    CrashLogWriter.record(class_.getSimpleName(), msg);
  }

  /**
   * Logs a debug message to the system log and the crash log writer.
   * Debug logs are used for detailed diagnostic information during development
   * and are typically stripped from production builds. This method is only
   * active when debugging mode is enabled.
   *
   * <p>Debug level is higher than verbose but lower than info, suitable for
   * variable values, method flow, and state tracking during development.
   *
   * @param message The debug message to log.
   * @see Log#d(String, String)
   * @see CrashLogWriter#record(String, String)
   */
  public void debug(@NonNull String message) {
    if (!isDebuggingMode) return;
    String msg = toMessage(message);
    Log.d(class_.getSimpleName(), msg);
    CrashLogWriter.record(class_.getSimpleName(), msg);
  }

  /**
   * Logs a debug message from an exception. This method converts the throwable
   * to a string and logs it at the debug level. Useful for logging caught
   * exceptions during development for investigation without error-level severity.
   *
   * @param err The throwable to log as debug.
   * @see #toString(Throwable)
   */
  public void debug(@NonNull Throwable err) {
    if (!isDebuggingMode) return;
    String msg = toString(err);
    Log.d(class_.getSimpleName(), msg);
    CrashLogWriter.record(class_.getSimpleName(), msg);
  }

  /**
   * Logs a combined debug message consisting of a method name and a message.
   * This is a convenience method for logging method entry/exit points or
   * method-specific debugging information.
   *
   * @param methodName The name of the method being logged.
   * @param message    The debug message to log.
   * @see #debug(String)
   */
  public void debug(@NonNull String methodName,
                    @NonNull String message) {
    debug(methodName + message);
  }

  /**
   * Logs an informational message to the system log and the crash log writer.
   * Info logs are used for general application flow and state changes that
   * are useful for monitoring normal operation. This method is only active
   * when debugging mode is enabled.
   *
   * <p>Info level is higher than debug and is typically used for significant
   * application events (e.g., service started, user action completed).
   *
   * @param message The informational message to log.
   * @see Log#i(String, String)
   * @see CrashLogWriter#record(String, String)
   */
  public void info(@NonNull String message) {
    if (!isDebuggingMode) return;
    String msg = toMessage(message);
    Log.i(class_.getSimpleName(), msg);
    CrashLogWriter.record(class_.getSimpleName(), msg);
  }

  /**
   * Logs an informational message from an exception. This method converts the
   * throwable to a string and logs it at the info level. Useful for logging
   * recoverable errors that do not require error-level severity.
   *
   * @param err The throwable to log as information.
   * @see #toString(Throwable)
   */
  public void info(@NonNull Throwable err) {
    if (!isDebuggingMode) return;
    String msg = toString(err);
    Log.i(class_.getSimpleName(), msg);
    CrashLogWriter.record(class_.getSimpleName(), msg);
  }

  /**
   * Logs a combined informational message consisting of a method name and a message.
   * This is a convenience method for logging method entry/exit points or
   * method-specific state information.
   *
   * @param methodName The name of the method being logged.
   * @param message    The informational message to log.
   * @see #info(String)
   */
  public void info(@NonNull String methodName,
                   @NonNull String message) {
    info(methodName + message);
  }

  /**
   * Logs a verbose message to the system log and the crash log writer.
   * Verbose logs are typically used for detailed debugging information
   * that is only relevant during development. This method is only active
   * when debugging mode is enabled.
   *
   * <p>Verbose level is the lowest priority log level and is usually not
   * included in production builds.
   *
   * @param message The verbose message to log.
   * @see Log#v(String, String)
   * @see CrashLogWriter#record(String, String)
   */
  public void verbose(@NonNull String message) {
    if (!isDebuggingMode) return;
    String msg = toMessage(message);
    Log.v(class_.getSimpleName(), msg);
    CrashLogWriter.record(class_.getSimpleName(), msg);
  }

  /**
   * Logs a verbose message from an exception. This method converts the
   * throwable to a string using {@link #toString(Throwable)} and logs it
   * at the verbose level. Only active when debugging mode is enabled.
   *
   * @param err The throwable to log as verbose.
   * @see #toString(Throwable)
   */
  public void verbose(@NonNull Throwable err) {
    if (!isDebuggingMode) return;
    String msg = toString(err);
    Log.v(class_.getSimpleName(), msg);
    CrashLogWriter.record(class_.getSimpleName(), msg);
  }

  /**
   * Logs a combined verbose message consisting of a method name and a message.
   * This is a convenience method for logging function entry/exit points or
   * method-specific debug information.
   *
   * @param methodName The name of the method being logged.
   * @param message    The verbose message to log.
   * @see #verbose(String)
   */
  public void verbose(@NonNull String methodName,
                      @NonNull String message) {
    verbose(methodName + message);
  }

  /**
   * Logs a warning message to the system log and the crash log writer.
   * Always active, including release builds, so recoverable failures
   * (rate limits, fallbacks) stay visible.
   *
   * <p>Log entries are tagged with the class name for easy identification.
   * The message is formatted via {@link #toMessage(String)} to handle null values.
   *
   * @param message The warning message to log. May contain formatting placeholders.
   * @see Log#w(String, String)
   * @see CrashLogWriter#record(String, String)
   */
  public void warning(@NonNull String message) {
    String msg = toMessage(message);
    Log.w(class_.getSimpleName(), msg);
    CrashLogWriter.record(class_.getSimpleName(), msg);
  }

  /**
   * Logs a warning message with an associated throwable to the system log
   * and the crash log writer. This method is only active when debugging mode
   * is enabled. The throwable's stack trace is included in the log entry.
   *
   * <p>This is useful for logging recoverable errors or warnings that include
   * exception details for debugging purposes without stopping the application.
   *
   * @param message   The warning message to log. May contain formatting placeholders.
   * @param throwable The throwable to log along with the message.
   * @see Log#w(String, String, Throwable)
   * @see CrashLogWriter#record(String, String)
   */
  public void warning(@NonNull String message,
                      @NonNull Throwable throwable) {
    String msg = toMessage(message);
    Log.w(class_.getSimpleName(), msg, throwable);
    CrashLogWriter.record(class_.getSimpleName(), msg);
  }

  /**
   * Converts a message to a non-null string. If the provided message is null,
   * this method returns a default error message.
   *
   * @param message The message to format.
   * @return The original message if non-null, otherwise a default placeholder.
   */
  private String toMessage(String message) {
    return message == null ? "Error Message = NULL!!" : message;
  }
}