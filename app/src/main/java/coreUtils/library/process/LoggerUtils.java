package coreUtils.library.process;

import android.util.Log;

import androidx.annotation.NonNull;

import java.io.PrintWriter;
import java.io.Serializable;
import java.io.StringWriter;

import coreUtils.base.BaseApplication;

public final class LoggerUtils implements Serializable {
  
  private final Class<?> class_;
  private final boolean isDebuggingMode;
  
  private LoggerUtils(Class<?> class_) {
    this.class_ = class_;
    this.isDebuggingMode = BaseApplication.isDebugBuild();
  }
  
  @NonNull
  public static LoggerUtils from(@NonNull Class<?> class_) {
    return new LoggerUtils(class_);
  }
  
  @NonNull
  public static String toString(@NonNull Throwable throwable) {
    StringWriter sw = new StringWriter();
    PrintWriter pw = new PrintWriter(sw, true);
    throwable.printStackTrace(pw);
    return sw.toString();
  }
  
  public void error(@NonNull String message) {
    String msg = toMessage(message);
    Log.e(class_.getSimpleName(), msg);
    CrashLogWriter.record(class_.getSimpleName(), msg);
  }
  
  public void error(@NonNull Throwable error) {
    String msg = toString(error);
    Log.e(class_.getSimpleName(), msg);
    CrashLogWriter.record(class_.getSimpleName(), msg);
  }
  
  public void error(@NonNull String message,
                    @NonNull Throwable throwable) {
    String msg = toMessage(message);
    Log.e(class_.getSimpleName(), msg, throwable);
    CrashLogWriter.record(class_.getSimpleName(), msg, throwable);
  }
  
  public void debug(@NonNull String message) {
    if (!isDebuggingMode) return;
    String msg = toMessage(message);
    Log.d(class_.getSimpleName(), msg);
    CrashLogWriter.record(class_.getSimpleName(), msg);
  }
  
  public void debug(@NonNull Throwable err) {
    if (!isDebuggingMode) return;
    String msg = toString(err);
    Log.d(class_.getSimpleName(), msg);
    CrashLogWriter.record(class_.getSimpleName(), msg);
  }
  
  public void debug(@NonNull String methodName,
                    @NonNull String message) {
    debug(methodName + message);
  }
  
  public void info(@NonNull String message) {
    if (!isDebuggingMode) return;
    String msg = toMessage(message);
    Log.i(class_.getSimpleName(), msg);
    CrashLogWriter.record(class_.getSimpleName(), msg);
  }
  
  public void info(@NonNull Throwable err) {
    if (!isDebuggingMode) return;
    String msg = toString(err);
    Log.i(class_.getSimpleName(), msg);
    CrashLogWriter.record(class_.getSimpleName(), msg);
  }
  
  public void info(@NonNull String methodName,
                   @NonNull String message) {
    info(methodName + message);
  }
  
  public void verbose(@NonNull String message) {
    if (!isDebuggingMode) return;
    String msg = toMessage(message);
    Log.v(class_.getSimpleName(), msg);
    CrashLogWriter.record(class_.getSimpleName(), msg);
  }
  
  public void verbose(@NonNull Throwable err) {
    if (!isDebuggingMode) return;
    String msg = toString(err);
    Log.v(class_.getSimpleName(), msg);
    CrashLogWriter.record(class_.getSimpleName(), msg);
  }
  
  public void verbose(@NonNull String methodName,
                      @NonNull String message) {
    verbose(methodName + message);
  }
  
  public void warning(@NonNull String message) {
    String msg = toMessage(message);
    Log.w(class_.getSimpleName(), msg);
    CrashLogWriter.record(class_.getSimpleName(), msg);
  }
  
  public void warning(@NonNull String message,
                      @NonNull Throwable throwable) {
    String msg = toMessage(message);
    Log.w(class_.getSimpleName(), msg, throwable);
    CrashLogWriter.record(class_.getSimpleName(), msg);
  }

  /**
   * Logcat only — does NOT feed {@link CrashLogWriter#record}. For sinks like
   * {@link CrashLogWriter} that must not create a logging feedback loop.
   */
  public void logOnly(@NonNull String message) {
    Log.w(class_.getSimpleName(), toMessage(message));
  }

  public void logOnly(@NonNull String message, @NonNull Throwable throwable) {
    Log.w(class_.getSimpleName(), toMessage(message), throwable);
  }
  
  private String toMessage(String message) {
    return message == null ? "Error Message = NULL!!" : message;
  }
}