package sysModules.newPipeLib.libs;

import org.schabi.newpipe.extractor.NewPipe;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.localization.Localization;

import coreUtils.library.networks.HttpClientProvider;
import coreUtils.library.process.LoggerUtils;
import coreUtils.library.process.ThreadTask;
import dataRepo.appConfigs.AppConfigs;
import dataRepo.appConfigs.AppConfigsRepo;
import okhttp3.OkHttpClient;

/**
 * Manager class for initializing and configuring the NewPipe Extractor library.
 * This class provides a static method to initialize the NewPipe framework
 * with a custom downloader implementation and localization settings.
 *
 * <p>The NewPipe Extractor library is used for extracting video and audio stream
 * information from various platforms including YouTube, SoundCloud, and others.
 * It provides the underlying metadata extraction capabilities used by the
 * application for media playback and download features.
 *
 * <p>Initialization is performed asynchronously on a background thread to avoid
 * blocking the UI thread. The library requires:
 * <ul>
 * <li>A {@link Downloader} implementation for network requests.</li>
 * <li>A {@link Localization} object with the user's selected region code.</li>
 * </ul>
 *
 * <p><strong>Usage example:</strong>
 * <pre>
 * NewPipeLibraryManager.initializeNewPipeLibrary();
 * </pre>
 *
 * @see NewPipe
 * @see DefaultYTDownloaderImpl
 * @see Localization
 * @see AppConfigsRepo
 */
public final class NewPipeLibraryManager {
  private static final LoggerUtils logger = LoggerUtils.from(NewPipeLibraryManager.class);

  private NewPipeLibraryManager() {}

  /**
   * Initializes the NewPipe Extractor library in a background thread.
   * This method sets up the NewPipe framework with a custom downloader
   * implementation and localization configuration for content extraction.
   *
   * <p>The initialization process:
   * <ul>
   * <li>Retrieves the application configuration to obtain the selected region code.</li>
   * <li>Creates an OkHttpClient with 5-second connect and 10-second read timeouts.</li>
   * <li>Initializes NewPipe with a {@link DefaultYTDownloaderImpl} and
   *     {@link Localization} using the selected region code.</li>
   * <li>Logs success or failure status for debugging.</li>
   * </ul>
   *
   * <p>This method runs asynchronously on a background thread via {@link ThreadTask}
   * to avoid blocking the UI thread during library initialization. The NewPipe
   * library is used for extracting video and audio stream information from
   * various platforms.
   *
   * @see NewPipe#init(Downloader, Localization)
   * @see DefaultYTDownloaderImpl
   * @see Localization
   * @see AppConfigsRepo#getConfig()
   */
  public static void initializeNewPipeLibrary() {
    ThreadTask<Boolean, Boolean> newPipeInitTask = new ThreadTask<>();
    newPipeInitTask.setBackgroundTask(callback -> {
      try {
        logger.debug("NewPipeExtractor library is initializing");
        AppConfigs appConfig = AppConfigsRepo.getConfig();
        String contentRegion = appConfig.selectedRegionCode;
        OkHttpClient okHttpClient = HttpClientProvider.getOkHttpClient(5, 10);
        NewPipe.init(new DefaultYTDownloaderImpl(okHttpClient), new Localization(contentRegion));
        logger.debug("NewPipeExtractor library has been initialized");
        return true;
      } catch (Exception error) {
        logger.error("NewPipeExtractor library initialization failed.");
        return false;
      }
    });
    newPipeInitTask.start();
  }
}