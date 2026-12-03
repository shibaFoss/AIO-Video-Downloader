package coreUtils.base;

import static java.lang.Thread.setDefaultUncaughtExceptionHandler;

import android.app.Application;
import android.content.Context;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.lifecycle.LifecycleObserver;

import com.nextgen.BuildConfig;
import com.nextgen.movieplugin.ContextHelper_androidKt;

import coreUtils.library.process.CrashLogWriter;
import coreUtils.library.process.LoggerUtils;
import coreUtils.library.process.ThreadTask;
import dataRepo.appConfigs.AppConfigsRepo;
import dataRepo.dbManager.ObjectBoxHelper;
import dataRepo.userDetails.AppUserRepo;
import io.objectbox.Box;
import sysModules.movieboxAPI.LocalApiEmulator;
import sysModules.moviesPlugin.MoviePluginLoader;
import sysModules.moviesPlugin.MoviePluginManager;
import sysModules.moviesPlugin.ported.NetworkConfigKt;

import sysModules.crashedHandler.GlobalCrashedHandler;
import sysModules.interCaches.AppRawFiles;
import sysModules.newPipeLib.cache.YtStreamInfoRepo;
import sysModules.newPipeLib.libs.NewPipeLibraryManager;
import sysModules.sysPlayer.PlaybackRuntime;
import sysModules.ytdlpWrapper.YtDlpLibraryManager;

import java.io.File;
import java.util.List;

/**
 * Base application class that serves as the entry point for the entire app process.
 * This class provides global application context, crash handling, repository
 * initialization, animation loading, and media extraction library setup. It also
 * offers static utility methods for build type detection and instance access.
 *
 * <p><strong>Core responsibilities:</strong>
 * <ul>
 * <li>Stores a static reference to the application instance for global context access.</li>
 * <li>Registers a global uncaught exception handler for crash logging and reporting.</li>
 * <li>Initializes ObjectBox database and all application repositories.</li>
 * <li>Pre-loads Lottie animation compositions from raw resources.</li>
 * <li>Initializes yt-dlp native library and NewPipe Extractor services.</li>
 * <li>Configures the app's default night mode (currently fixed to light theme).</li>
 * <li>Provides {@link #isDebugBuild()} for build-type detection.</li>
 * </ul>
 *
* <p><strong>Lifecycle order:</strong>
   * {@link #onCreate()} → configure theme → super call → store instance → crash handler
   * → repositories → animations → yt-dlp → NewPipe Extractor → CloudStream context →
   * movie plugins (background).
   *
   * <p><strong>Cleanup:</strong>
   * {@link #onTerminate()} flushes crash logs and releases repository resources,
   * though this method is not guaranteed to be called in production environments.
   *
   * @see Application
   * @see #getInstance()
   * @see #isDebugBuild()
   * @see #onCreate()
   * @see #onTerminate()
   */
public class BaseApplication extends Application {

  private final LoggerUtils logger = LoggerUtils.from(getClass());
  private LocalApiEmulator movieBoxServer;

  public static BaseApplication globalInstance;

  /**
   * Returns the singleton instance of the application class. This static method
   * provides global access to the application context, which is stored in the
   * static field {@code AppContext} during {@link #onCreate()}. The returned
   * instance can be used for context-sensitive operations where an activity
   * context is not available.
   *
   * <p><strong>Usage considerations:</strong>
   * The application instance is safe to use as a singleton because only one
   * instance exists per process. However, avoid holding long-lived references
   * to activities or views from this context. Use {@link Context#getApplicationContext()}
   * when possible instead of storing a static reference, though this method
   * provides convenience for dependency injection in non-Android classes.
   *
   * @return The singleton {@link BaseApplication} instance. Never {@code null}
   * after {@link #onCreate()} has completed.
   * @see #onCreate()
   * @see Application
   */
  public static BaseApplication getInstance() {
    return globalInstance;
  }

  /**
   * Determines whether the current application build is a debug variant.
   * This method returns the value of the {@code IS_DEBUG_MODE_ON} flag from
   * the generated {@code BuildConfig} class, which is typically set based on
   * the build type (debug vs. release) in the Gradle configuration.
   *
   * <p><strong>Typical usage patterns:</strong>
   * <ul>
   * <li>Enable verbose logging or crash reporting only in debug builds.</li>
   * <li>Show developer options or debug overlays in the UI.</li>
   * <li>Use mock data sources or test endpoints instead of production APIs.</li>
   * <li>Conditionally bypass certain security checks or rate limits.</li>
   * </ul>
   *
   * <p><strong>Security note:</strong>
   * Do not rely on this flag for security enforcement, as the value is
   * compiled into the APK and can be bypassed in repackaged applications.
   *
   * @return {@code true} if the app is running a debug build,
   * {@code false} for release builds.
   * @see BuildConfig
   */
  public static boolean isDebugBuild() {
    return BuildConfig.IS_DEBUG_MODE_ON;
  }

  /**
   * Configures the application's default night mode to follow the system setting.
   * This method sets the {@link AppCompatDelegate} night mode
   * to {@link AppCompatDelegate#MODE_NIGHT_NO}, which forces
   * the app to use light theme regardless of system setting.
   *
   * <p><strong>Current behavior:</strong>
   * The implementation currently uses {@code MODE_NIGHT_NO} (value {@code 1}), which
   * disables dark mode. To follow the system setting dynamically, replace the value
   * with {@link AppCompatDelegate#MODE_NIGHT_FOLLOW_SYSTEM}
   * (typically {@code -1} or {@code 0}) or {@code MODE_NIGHT_YES} (value {@code 2}).
   *
   * <p>This configuration is applied before {@code super.onCreate()} in
   * {@link #onCreate()} to ensure all activities inherit the correct theme.
   *
   * @see AppCompatDelegate#setDefaultNightMode(int)
   * @see AppCompatDelegate#MODE_NIGHT_NO
   * @see #onCreate()
   */
  private static void configureThemeBySystem() {
    int modeNightFollowSystem = AppCompatDelegate.MODE_NIGHT_NO;
    AppCompatDelegate.setDefaultNightMode(modeNightFollowSystem);
  }

  /**
   * Performs application-level initialization when the app process is created.
   * This method configures the theme based on system settings, stores the
   * application context for global access, registers a crash handler, and
   * initializes all core dependencies including repositories, animation
   * compositions, and media extraction libraries.
   *
   * <p><strong>Initialization order:</strong>
   * Theme configuration occurs first to ensure consistent styling before any UI
   * components are created. The static {@code AppContext} reference is set to
   * enable context access in non-Android classes. Each dependency is initialized
   * sequentially; failures in one component are isolated via internal error
   * handling where available.
   *
   * <p><strong>Note:</strong>
   * This method runs on the main thread. Consider moving heavy initialization to
   * background threads if performance becomes a concern.
   *
   * @see #configureThemeBySystem()
   * @see #registerGlobalCrashHandler()
   * @see #initObjectBoxRepositories()
   * @see #initLottieComposition()
   */
  @Override
  public void onCreate() {
    configureThemeBySystem();
    super.onCreate();
    globalInstance = this;
    // Before anything can log. The writer needs a context to reach app-private
    // storage, and without this the first log call would be dropped rather than
    // falling back to the public folder it used to use.
    CrashLogWriter.init(this);
    initObjectBoxRepositories();
    registerGlobalCrashHandler();
    initLottieComposition();
    initYtDlpLibrary();
    initNewPipeExtractorLibrary();
    setupContextForMoviePlugins();
    configureNetworkClientForMoviePlugins();
    loadCachedMoviePlugins();
    startMovieBoxServer();
  }

  /**
   * Performs cleanup operations when the application process is being terminated.
   * This method shuts down the crash log writer to ensure all pending log entries
   * are flushed to disk, releases resources held by {@link AppUserRepo} to prevent
   * memory leaks, and then delegates to the superclass for final cleanup.
   *
   * <p><strong>Important:</strong>
   * The {@code onTerminate()} method is not guaranteed to be called on production
   * devices (e.g., when the system kills the app to reclaim resources). Do not
   * rely on this for critical data persistence. Use {@link LifecycleObserver}
   * for user-session critical cleanup.
   *
   * @see CrashLogWriter#shutdown()
   * @see AppUserRepo#release()
   * @see Application#onTerminate()
   */
  @Override
  public void onTerminate() {
    CrashLogWriter.shutdown();
    AppConfigsRepo.release();
    AppUserRepo.release();
    stopMovieBoxServer();
    super.onTerminate();
  }

  /**
   * Registers a global uncaught exception handler for all threads in the application.
   * This method delegates to
   * {@link Thread#setDefaultUncaughtExceptionHandler(Thread.UncaughtExceptionHandler)}
   * using a custom {@link GlobalCrashedHandler} instance. Any uncaught exception
   * thrown by any thread will be routed to the handler's {@code uncaughtException()}
   * method for logging, reporting, and graceful termination.
   *
   * <p><strong>Important:</strong>
   * This replaces the platform's default handler. The custom handler should perform
   * crash logging, optionally upload diagnostics, and terminate the app process.
   *
   * @see GlobalCrashedHandler
   * @see Thread#setDefaultUncaughtExceptionHandler(Thread.UncaughtExceptionHandler)
   */
  private void registerGlobalCrashHandler() {
    setDefaultUncaughtExceptionHandler(new GlobalCrashedHandler());
  }

  /**
   * Initializes Lottie animation compositions by loading all animation resources
   * from the app's raw directory. This method delegates to
   * {@link AppRawFiles#loadAllCompositions()}, which typically parses JSON animation
   * files and prepares them for playback via Lottie animation views.
   *
   * <p><strong>Performance note:</strong>
   * Loading compositions may perform disk I/O. Consider calling this method on a
   * background thread if multiple large compositions exist. Early initialization
   * ensures animations are ready when UI components request them.
   *
   * @see AppRawFiles#loadAllCompositions()
   * @see com.airbnb.lottie.LottieAnimationView
   */
  private void initLottieComposition() {
    AppRawFiles.loadAllCompositions();
  }

  /**
   * Initializes all repository layer dependencies for the application. This method
   * sets up ObjectBox database access, then initializes each repository with its
   * corresponding object box instance. The repositories managed include:
   * {@link AppConfigsRepo}, {@link AppUserRepo}, and {@link YtStreamInfoRepo}.
   *
   * <p><strong>Initialization order:</strong>
   * {@link ObjectBoxHelper#initialize(BaseApplication)} must be called first to establish
   * the database connection. Each repository's {@code initialize()} method is then
   * called with its respective box. The total initialization time is measured and
   * logged at debug level for performance monitoring.
   *
   * <p><strong>Logging output:</strong>
   * Example log: {@code initRepositories took: 47 ms}
   *
   * @see ObjectBoxHelper#initialize(BaseApplication)
   * @see AppConfigsRepo#initialize(Box)
   * @see AppUserRepo#initialize(Box)
   * @see YtStreamInfoRepo#initialize(Box)
   */
  private void initObjectBoxRepositories() {
    long startTime = System.currentTimeMillis();
    try {
      ObjectBoxHelper.initialize(this);
      AppConfigsRepo.initialize(ObjectBoxHelper.getAppConfigBox());
      AppUserRepo.initialize(ObjectBoxHelper.getAppUserBox());
      YtStreamInfoRepo.initialize(ObjectBoxHelper.getYtStreamInfoBox());
      long endTime = System.currentTimeMillis();
      logger.debug("initRepositories took: " + (endTime - startTime) + " ms");
    } catch (Exception error) {
      logger.error("ObjectBox init failed; continuing without database", error);
    }
    initPlaybackRuntime();
  }

  /**
   * Creates the player the whole process shares. It has to happen after the database
   * is open, because the player reads the queue from it.
   */
  private void initPlaybackRuntime() {
    try {
      PlaybackRuntime.initialize(this);
    } catch (Exception error) {
      logger.error("Player could not be started", error);
    }
  }

  /**
   * Initializes the yt-dlp native library service. This method delegates to
   * {@link YtDlpLibraryManager#initialize(BaseApplication)} to load the native binary,
   * set up the execution environment, and prepare the service for video
   * information extraction and download operations.
   *
   * <p><strong>Requirements:</strong>
   * The yt-dlp binary and its dependencies must be packaged appropriately in the
   * app's assets or native libraries folder. Initialization may involve extracting
   * binaries to accessible storage and setting execute permissions. Failure to
   * initialize will cause subsequent video download operations to fail.
   *
   * @see YtDlpLibraryManager#initialize(BaseApplication)
   * @see #initNewPipeExtractorLibrary()
   */
  private void initYtDlpLibrary() {
    YtDlpLibraryManager.initialize(this);
  }

  /**
   * Initializes the NewPipe Extractor library for parsing video metadata from
   * streaming platforms. This method delegates to
   * {@link NewPipeLibraryManager#initializeNewPipeLibrary()}, which configures
   * the extractor with necessary HTTP client settings, cache policies, and
   * platform-specific parser implementations.
   *
   * <p><strong>Usage context:</strong>
   * NewPipe Extractor is used alongside yt-dlp to provide fallback or supplementary
   * metadata extraction capabilities. Initialization is idempotent and typically
   * performs no blocking I/O after the first call. Call this early in application
   * startup to avoid delays during first extraction request.
   *
   * @see NewPipeLibraryManager#initializeNewPipeLibrary()
   * @see #initYtDlpLibrary()
   */
  private void initNewPipeExtractorLibrary() {
    NewPipeLibraryManager.initializeNewPipeLibrary();
  }

  /**
   * Provides the application context to the movie plugin module via the
   * {@code ContextHelper} utility. This method delegates to the Kotlin
   * function {@code ContextHelper_androidKt.setContext} to store a weak
   * reference to the application context for use by movie plugins.
   *
   * <p>Calling this method during application initialization ensures that
   * plugins can access the context for resource loading, intent launching,
   * and other Android operations without holding a strong reference that
   * could cause memory leaks.
   *
   * <p>The context is stored using a {@link java.lang.ref.WeakReference},
   * allowing it to be garbage collected when the application is destroyed.
   * Plugins should check for null before using the context.
   *
   * @see ContextHelper_androidKt#setContext(Object)
   */
  private void setupContextForMoviePlugins() {
    ContextHelper_androidKt
        .setContext(getApplicationContext());
  }

  /**
   * Configures the network client for cloud-based streaming by initializing
   * the application's HTTP client with appropriate settings for cloud streaming
   * operations. This method delegates to {@link NetworkConfigKt#configureAppClient(Context)}
   * to set up connection timeouts, interceptors, and other network parameters
   * required for streaming media from cloud services.
   *
   * <p>The configuration is typically called during application initialization
   * to ensure the network client is ready for cloud streaming requests.
   *
   * @see NetworkConfigKt#configureAppClient(Context)
   */
  private void configureNetworkClientForMoviePlugins() {
    NetworkConfigKt.configureAppClient(getApplicationContext());
  }

  /**
   * Cold-start load of previously downloaded movie plugins. Without this,
   * cached {@code .cs3} files would sit unloaded until the next successful
   * sync download, because {@code BaseActivity} only calls the loader when
   * {@link MoviePluginManager#hasNewDownloads()} is true.
   *
   * <p>Runs on a background thread since plugin loading does disk I/O and
   * dex classloading. Safe against races with the sync-triggered load in
   * {@code BaseActivity}: {@code MoviePluginLoader} load/unload are
   * synchronized, and both paths converge on the same file set.
   *
   * @see MoviePluginManager#getLocalPlugins()
   * @see MoviePluginLoader#loadAllPlugins(Context, List)
   */
  private void loadCachedMoviePlugins() {
    final Context context = getApplicationContext();
    ThreadTask.executeInBackground(() -> {
      try {
        MoviePluginManager manager = new MoviePluginManager(context);
        List<File> cached = manager.getLocalPlugins();
        if (cached.isEmpty()) return;
        MoviePluginLoader moviePluginLoader = MoviePluginLoader.INSTANCE;
        if (moviePluginLoader.loadAllPlugins(context, cached)) {
          logger.debug("Movie plugins loaded from cache at startup");
        }
      } catch (Exception error) {
        logger.error("Failed to load cached movie plugins", error);
      }
    });
  }


  /**
   * Starts the local MovieBox API emulator server on a background thread.
   * This server exposes mock/proxied MovieBox endpoints on 127.0.0.1:3000,
   * allowing the rest of the app (and the movie API interceptor stack) to
   * query it locally instead of hitting the remote API directly.
   *
   * <p>Called once from {@link #onCreate()}. The server is intentionally
   * started after all other initializers so that repositories and libraries
   * are ready before the socket begins accepting connections.
   *
   * @see #stopMovieBoxServer()
   * @see #getMovieBoxServer()
   * @see LocalApiEmulator
   */
  public void startMovieBoxServer() {
    try {
      if (movieBoxServer != null && movieBoxServer.isRunning()) return;
      movieBoxServer = new LocalApiEmulator(this, 3000);
      movieBoxServer.start();
      logger.info("MovieBox local server starting on port " + movieBoxServer.getPort());
    } catch (Exception error) {
      logger.error("Failed to start MovieBox local server", error);
    }
  }

  /**
   * Stops the local MovieBox API emulator server if it is running.
   * This method is invoked from {@link #onTerminate()} so the socket is
   * released and the background accept-loops are canceled. Safe to call
   * multiple times; does nothing when the server is not running.
   *
   * @see #startMovieBoxServer()
   * @see LocalApiEmulator#stop()
   */
  public void stopMovieBoxServer() {
    try {
      if (movieBoxServer != null) {
        movieBoxServer.stop();
        movieBoxServer = null;
      }
    } catch (Exception error) {
      logger.error("Failed to stop MovieBox local server", error);
    }
  }

  /**
   * Returns the currently running {@link LocalApiEmulator} instance, or
   * {@code null} if the server has not been started (or was stopped).
   * Callers should guard on {@code null} and on {@link LocalApiEmulator#isRunning()}.
   *
   * @return The local MovieBox server instance, or {@code null}.
   * @see #startMovieBoxServer()
   */
  @Nullable
  public LocalApiEmulator getMovieBoxServer() {
    return movieBoxServer;
  }
}
