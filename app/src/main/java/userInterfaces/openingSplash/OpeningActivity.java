package userInterfaces.openingSplash;

import static userInterface.appUpdater.AppUpdaterUtils.isUpdateAvailable;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.animation.AccelerateDecelerateInterpolator;

import androidx.viewbinding.ViewBinding;

import com.nextgen.R;
import com.nextgen.databinding.ActivityOpening1Binding;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import coreUtils.base.BaseActivity;
import coreUtils.base.BaseApplication;
import coreUtils.library.process.LoggerUtils;
import coreUtils.library.process.ThreadTask;
import coreUtils.library.process.VersionInfo;
import coreUtils.library.strings.StringHelper;
import coreUtils.library.views.ActivityAnimator;
import dataRepo.appConfigs.AppConfigs;
import dataRepo.appConfigs.AppConfigsHelper;
import dataRepo.appConfigs.AppConfigsRepo;
import dataRepo.userDetails.AppUser;
import dataRepo.userDetails.AppUserRepo;
import dataRepo.userDetails.UserAuthCallback;
import dataRepo.userDetails.UserAuthUtils;
import userInterface.appUpdater.AppUpdaterActivity;
import userInterface.appUpdater.AppUpdaterUtils;
import userInterface.appUpdater.AppUpdaterUtils.UpdateInfo;
import userInterface.languagePicker.LanguageActivity;
import userInterface.mainScreen.MainActivity;
import userInterface.termsConsPolicy.TermsPolicyActivity;
import userInterface.userLogin.UserLoginActivity;

/**
 * The initial splash activity shown when the application is launched.
 * It performs several startup tasks in parallel — displaying the app version,
 * syncing the download engine configuration, and checking for remote updates —
 * before routing the user to the appropriate next screen.
 *
 * <p><strong>Startup flow:</strong>
 * <ol>
 *   <li>Display the current version name and code on screen.</li>
 *  <li>Fire off a background sync of the download engine configuration
 *       (5 sec timeout, fire‑and‑forget, lifecycle‑aware).</li>
 *   <li>After 500 ms, fetch the latest update info from the server (background,
 *       5 sec timeout, lifecycle‑aware). On success: navigate to the update
 *       screen or proceed; on failure: proceed without update.</li>
 *   <li>Schedule a 3 seconds fallback that force‑navigates if none of the
 *       above paths have completed yet.</li>
 * </ol>
 *
 * <p>The three navigation paths ({@link #checkUpdatesAndNavigate()} success,
 * its error handler, and the 3 sec fallback) are mutually exclusive — whichever
 * fires first sets {@link #hasNavigated} and the others become no‑ops.
 *
 * @see BaseActivity
 * @see ActivityOpening1Binding
 * @see AppUpdaterUtils
 * @see ThreadTask
 */
public final class OpeningActivity extends BaseActivity<ActivityOpening1Binding> {

  private final LoggerUtils logger = LoggerUtils.from(getClass());

  ThreadTask<Boolean, Boolean> versionSyncTask = new ThreadTask<>();
  ThreadTask<Boolean, Boolean> configSyncTask = new ThreadTask<>();

  /**
   * Main-thread {@link Handler} used to schedule and post delayed tasks that
   * update the splash status message. Bound to
   * {@link Looper#getMainLooper()} so every posted runnable executes on the UI
   * thread, which is required for safely touching views from the rotating
   * status update loop. Kept as a field so pending callbacks can be canceled
   * or reused across the activity's lifetime.
   */
  private final Handler statusHandler = new Handler(Looper.getMainLooper());

  /**
   * Main-thread handlers for the one-shot version-check delay and the fallback
   * navigation timeout. Kept as fields (instead of anonymous {@code new Handler}
   * instances) so pending runnable — which capture this activity — can be
   * removed in {@link #stopSplashAnimations()} instead of pinning a destroyed
   * activity for up to 3 seconds.
   */
  private final Handler versionCheckHandler = new Handler(Looper.getMainLooper());
  private final Handler fallbackNavHandler = new Handler(Looper.getMainLooper());

  /**
   * Retains the infinite glow {@link ObjectAnimator}s started by
   * {@link #startGlowAnimation()} so they can be canceled in
   * {@link #stopSplashAnimations()}. Without this, the process-lifetime
   * {@code AnimationHandler} keeps each running animator (and through it the
   * target view and this activity) reachable forever — a LeakCanary leak.
   */
  private final List<ObjectAnimator> glowAnimators = new ArrayList<>();
  private boolean splashAnimationsStopped = false;

  /**
   * Zero-based index of the currently displayed status message within the
   * status message resource array. Incremented each time the rotation advances
   * and wrapped back to zero once the end of the array is reached, driving the
   * cycling display of initialization stage labels during the splash sequence.
   */
  private int currentStatusIndex = 0;

  /**
   * Guards against duplicate navigation. Set to {@code true} by whichever
   * path completes first (update check result, update check error, or
   * the 3sec fallback timer). All other paths check this flag and bail.
   */
  private boolean hasNavigated = false;

  /**
   * Holds the most recently fetched {@link UpdateInfo} so it can be passed
   * from the background thread to the main‑thread result callback without
   * making a second network call.
   */
  private UpdateInfo latestUpdateInfo;

  /**
   * Ordered set of string resource IDs describing the initialization stages.
   * Cycled through during the splash sequence to convey ongoing progress.
   */
  private final int[] statusMessages = {
      R.string.label_status_preparing_downloads,
      R.string.label_status_checking_updates,
      R.string.label_status_getting_feed,
      R.string.label_status_optimizing,
      R.string.label_status_syncing_config
  };

  /**
   * Determines whether the activity's screen orientation should be locked.
   * This implementation returns {@code true}, forcing the opening screen
   * to remain in portrait mode regardless of device rotation.
   *
   * <p><strong>Design rationale:</strong>
   * Locking the orientation ensures the version information, loading
   * indicator, and any introductory content maintain a consistent layout
   * without unexpected reconfigurations during the brief display period
   * before navigation.
   *
   * @return {@code true} to lock the activity to portrait orientation.
   * @see BaseActivity#shouldLockOrientation()
   */
  @Override
  protected boolean shouldLockOrientation() {
    return true;
  }

  /**
   * Nothing is asked on the opening screen.
   *
   * <p>The permission dialog and the keep-alive notification belong after the app
   * has been set up, not over the first screen a new user sees.
   *
   * @return {@code false}
   */
  @Override
  protected boolean runsAppWideResumeTasks() {
    return false;
  }

  /**
   * Handles the back button press by moving the current task to the background
   * instead of finishing the activity. This method calls
   * {@link Activity#moveTaskToBack(boolean)} with {@code true},
   * which moves the entire task containing this activity to the back of the
   * activity stack. This behavior is typically used on main or home screens
   * where pressing back should return to the device home screen rather than
   * closing the app entirely.
   */
  @Override
  protected void onBackButtonPress() {
    moveTaskToBack(true);
  }

  /**
   * Inflates the activity's layout using view binding and returns the generated
   * binding instance for {@code activity_opening_0.xml}. This method is called
   * during the base activity's {@code setContentView()} phase to create the
   * binding object that provides type-safe access to all views in the layout,
   * including the version TextView and any loading animations.
   *
   * @param inflater The layout inflater service used to create the view hierarchy.
   *                 Must not be {@code null}.
   * @return The {@link ActivityOpening1Binding} instance containing references
   * to all views defined in the opening screen layout.
   * @see BaseActivity#inflateBinding(LayoutInflater)
   */
  @Override
  protected ActivityOpening1Binding inflateBinding(LayoutInflater inflater) {
    return ActivityOpening1Binding.inflate(inflater);
  }

  /**
   * Performs post-layout initialization after the content view has been inflated.
   * This method is invoked by the base activity at the end of {@code onCreate()}
   * and kicks off all startup tasks in parallel.
   *
   * <p><strong>Initialization order:</strong>
   * <ol>
   * <li>Loads and displays the current app version via {@link #loadVersionInfo()}.</li>
   * <li>Syncs download engine configuration via {@link #syncDownloadEngineConfig()}
   *     (background, 2 sec timeout, fire‑and‑forget).</li>
   * <li>Checks for remote updates via {@link #checkUpdatesAndNavigate()}
   *     (background, 2 sec timeout, navigates on result/error).</li>
   * <li>Schedules a 3 second fallback via {@link #scheduleFallbackNavigation()}
   *     that force‑navigates if nothing else has completed.</li>
   * </ol>
   *
   * @see BaseActivity#onLoadedLayout()
   * @see #loadVersionInfo()
   * @see #syncDownloadEngineConfig()
   * @see #checkUpdatesAndNavigate()
   * @see #scheduleFallbackNavigation()
   */
  @Override
  protected void onLoadedLayout() {
    loadVersionInfo();
    syncDownloadEngineConfig();
    startGlowAnimation();
    startStatusRotation();
    checkUpdatesAndNavigate();
    scheduleFallbackNavigation();
  }

  /**
   * Begins the recurring status message rotation on the splash screen. Posts a
   * delayed runnable to {@link #statusHandler} that, after an initial 1.5-second
   * delay, advances the displayed message via {@link #rotateStatusMessage()} and
   * reschedules itself every 2.5 seconds. The loop self-terminates without
   * rescheduling if the activity has already navigated away
   * ({@code hasNavigated}) or is finishing, preventing updates to a dead UI and
   * avoiding leaked callbacks.
   */
  private void startStatusRotation() {
    statusHandler.postDelayed(new Runnable() {
      @Override
      public void run() {
        if (hasNavigated || isFinishing()) return;

        rotateStatusMessage();
        statusHandler.postDelayed(this, 2500);
      }
    }, 1500);
  }

  /**
   * Advances the splash status text with a cross-fade. Fades the tagline view
   * out over 400ms, then on animation end swaps its text to the next entry in
   * {@link #statusMessages}, cycles {@link #currentStatusIndex} forward with
   * wraparound, and fades the view back in over 400ms. The animation listener
   * is cleared before the fade-in to avoid re-triggering the callback. Aborts
   * silently if the activity has already navigated away or is finishing, so no
   * text is written to a stale view.
   */
  private void rotateStatusMessage() {
    binding.tvTagline.animate()
        .alpha(0f)
        .setDuration(400)
        .setListener(new AnimatorListenerAdapter() {
          @Override
          public void onAnimationEnd(Animator animation) {
            if (hasNavigated || isFinishing()) return;

            binding.tvTagline.setText(statusMessages[currentStatusIndex]);
            currentStatusIndex = (currentStatusIndex + 1) % statusMessages.length;

            binding.tvTagline.animate()
                .alpha(1f)
                .setDuration(400)
                .setListener(null)
                .start();
          }
        }).start();
  }

  /**
   * Starts a continuous, ambient glow animation on the logo. First fades the
   * glow view to 60% alpha over 1.5 seconds, then launches four infinite,
   * auto-reversing {@link ObjectAnimator}s that drift the view along X and Y
   * and pulse its scale. Each animator uses an
   * {@link AccelerateDecelerateInterpolator} for smooth easing and runs with
   * different durations (4s, 5s, 6s, 6s) so the motions desynchronize and
   * produce an organic, non-repetitive effect.
   */
  private void startGlowAnimation() {
    binding.logoGlow.animate()
        .alpha(0.6f)
        .setDuration(1500)
        .start();

    glowAnimators.clear();
    ObjectAnimator translationX = ObjectAnimator.ofFloat(
        binding.logoGlow, "translationX", -20f, 20f);
    translationX.setDuration(4000);
    translationX.setRepeatMode(ValueAnimator.REVERSE);
    translationX.setRepeatCount(ValueAnimator.INFINITE);
    translationX.setInterpolator(new AccelerateDecelerateInterpolator());

    ObjectAnimator translationY = ObjectAnimator.ofFloat(
        binding.logoGlow, "translationY", -20f, 20f);
    translationY.setDuration(5000);
    translationY.setRepeatMode(ValueAnimator.REVERSE);
    translationY.setRepeatCount(ValueAnimator.INFINITE);
    translationY.setInterpolator(new AccelerateDecelerateInterpolator());

    ObjectAnimator scaleX = ObjectAnimator.ofFloat(
        binding.logoGlow, "scaleX", 0.9f, 1.1f);
    scaleX.setDuration(6000);
    scaleX.setRepeatMode(ValueAnimator.REVERSE);
    scaleX.setRepeatCount(ValueAnimator.INFINITE);
    scaleX.setInterpolator(new AccelerateDecelerateInterpolator());

    ObjectAnimator scaleY = ObjectAnimator.ofFloat(
        binding.logoGlow, "scaleY", 0.9f, 1.1f);
    scaleY.setDuration(6000);
    scaleY.setRepeatMode(ValueAnimator.REVERSE);
    scaleY.setRepeatCount(ValueAnimator.INFINITE);
    scaleY.setInterpolator(new AccelerateDecelerateInterpolator());

    translationX.start();
    translationY.start();
    scaleX.start();
    scaleY.start();

    glowAnimators.add(translationX);
    glowAnimators.add(translationY);
    glowAnimators.add(scaleX);
    glowAnimators.add(scaleY);
  }

  /**
   * Cancels every splash animation and handler callback so nothing pins this
   * activity after it is gone. Each infinite glow animator is registered in the
   * main-thread {@code AnimationHandler} (a process-lifetime {@code ThreadLocal});
   * until {@code cancel()} unregisters it, the chain animator → target view →
   * activity context keeps the destroyed activity reachable. Also cancels the
   * finite {@code logoGlow}/{@code tvTagline} fades, clears the view animations,
   *   and drops all pending handler runnable ({@link #statusHandler},
   *   {@link #versionCheckHandler}, {@link #fallbackNavHandler}). Idempotent.
   */
  private void stopSplashAnimations() {
    if (splashAnimationsStopped) return;
    splashAnimationsStopped = true;

    for (ObjectAnimator animator : glowAnimators) {
      try {
        animator.cancel();
      } catch (Exception error) {
        logger.warning("Error cancelling animator: ", error);
      }
    }
    glowAnimators.clear();

    try {
      if (binding != null) {
        binding.logoGlow.animate().cancel();
        binding.logoGlow.clearAnimation();
        binding.tvTagline.animate().cancel();
        binding.tvTagline.clearAnimation();
      }
    } catch (Exception error) {
      logger.warning("Error clearing glow animation: ", error);
    }
    statusHandler.removeCallbacksAndMessages(null);
    versionCheckHandler.removeCallbacksAndMessages(null);
    fallbackNavHandler.removeCallbacksAndMessages(null);
  }

  /**
   * Called when the activity is no longer visible to the user. Halts all
   * running splash animations before delegating to the superclass, ensuring
   * animators do not continue consuming resources or mutating views while the
   * activity is in the background.
   */
  @Override
  protected void onStop() {
    stopSplashAnimations();
    super.onStop();
  }

  /**
   * Called before the activity is destroyed. Halts all running splash
   * animations as a final safeguard against leaked animators holding view or
   * context references, then delegates to the superclass for standard teardown.
   */
  @Override
  protected void onDestroy() {
    stopSplashAnimations();
    super.onDestroy();
  }

  /**
   * Synchronizes the local download engine configuration with the remote server.
   * This method retrieves the local application configuration from {@link AppConfigsRepo},
   * then
   * delegates to {@link AppConfigsHelper#syncDownloadEngineConfig(AppConfigs)}
   * to perform the actual sync operation asynchronously on a background thread.
   *
   * <p>Configuration data synced typically includes download concurrency limits,
   * speed restrictions, Wi-Fi-only preferences, and auto-resume settings.
   *
   * @see AppConfigsRepo#getConfig()
   * @see AppConfigsHelper#syncDownloadEngineConfig(AppConfigs)
   */
  private void syncDownloadEngineConfig() {
    if (!configSyncTask.isCancelled()) configSyncTask.cancel();
    configSyncTask.setMaxExecutionTimeMs(5000);
    configSyncTask.observeLifecycle(this);
    configSyncTask.setBackgroundTask(callback -> {
      try {
        AppConfigs appConfigs = AppConfigsRepo.getConfig();
        AppConfigsHelper.syncDownloadEngineConfig(appConfigs);
        logger.debug("Download engine config synced successfully");
        return true;
      } catch (Exception error) {
        logger.error("Error syncing download engine: ", error);
        return false;
      }
    });
    configSyncTask.start();
  }

  /**
   * Loads and displays the current application version information on the screen.
   * This method retrieves both the version name (e.g., "1.2.3") and version code
   * (e.g., "4") from {@link VersionInfo}, formats them as a combined string,
   * logs the result for debugging, and sets the text on the version TextView.
   *
   * <p><strong>Format example:</strong> "1.2.3 (4)"
   *
   * @see VersionInfo#getVersionCode(Context)
   * @see VersionInfo#getVersionName(Context)
   */
  private void loadVersionInfo() {
    BaseApplication app = BaseApplication.globalInstance;
    String versionCode = String.valueOf(VersionInfo.getVersionCode(app));
    String versionName = String.valueOf(VersionInfo.getVersionName(app));

    Locale locale = getResources().getConfiguration().getLocales().get(0);
    versionName = StringHelper.formatLocaleDigits(versionName, locale);
    versionCode = StringHelper.formatLocaleDigits(versionCode, locale);

    String versionInfo = versionName + " (" + versionCode + ")";
    logger.debug("Version result: " + versionInfo);
    binding.tvVersion.setText(versionInfo);
  }

  /**
   * Checks for application updates after a 500ms delay, then navigates either
   * to the app updater screen or the next screen based on update availability.
   * This method uses a {@link ThreadTask} to perform the network request
   * asynchronously on a background thread with a 5-second timeout.
   *
   * <p><strong>Execution flow:</strong>
   * <ol>
   * <li>Delays execution by 500ms to allow the opening screen to be visible.</li>
   * <li>If navigation has already occurred, returns early.</li>
   * <li>Configures a ThreadTask with 5 second max execution time.</li>
   * <li>Executes {@link #getLatestUpdateInfo()} and
   * {@link AppUpdaterUtils#isUpdateAvailable(Context, UpdateInfo)} in background thread.</li>
   * <li>On success, calls {@link #onUpdateAvailable(UpdateInfo)} or
   *     {@link #continueWithoutUpdate()} based on availability.</li>
   * <li>On error, logs a warning and proceeds without update.</li>
   * </ul>
   *
   * <p>The {@code hasNavigated} flag prevents duplicate navigation if multiple
   * callbacks are triggered or if the fallback timeout also fires.
   *
   * @see #getLatestUpdateInfo()
   * @see AppUpdaterUtils#isUpdateAvailable(Context, UpdateInfo)
   * @see #onUpdateAvailable(UpdateInfo)
   * @see #continueWithoutUpdate()
   * @see #scheduleFallbackNavigation()
   */
  private void checkUpdatesAndNavigate() {
    versionCheckHandler.postDelayed(() -> {
      if (hasNavigated) return;
      if (!versionSyncTask.isCancelled()) versionSyncTask.cancel();

      versionSyncTask.setMaxExecutionTimeMs(5000);
      versionSyncTask.observeLifecycle(this);
      versionSyncTask.setBackgroundTask(callback -> {
        latestUpdateInfo = getLatestUpdateInfo();
        Context context = getApplicationContext();
        return isUpdateAvailable(context, latestUpdateInfo);
      });

      versionSyncTask.setResultTask(updateAvailable -> {
        if (hasNavigated) return;
        hasNavigated = true;

        if (updateAvailable) onUpdateAvailable(latestUpdateInfo);
        else continueWithoutUpdate();
      });
      versionSyncTask.setErrorTask(error -> {
        if (hasNavigated) return;
        hasNavigated = true;
        logger.warning("Version check failed, proceeding without update");
        continueWithoutUpdate();
      });

      versionSyncTask.start();
    }, 500);
  }

  /**
   * Schedules a fallback navigation task that triggers after a 3-second timeout.
   * This method ensures the opening screen does not hang indefinitely if the
   * update check or configuration sync tasks take too long to complete.
   *
   * <p><strong>Behavior:</strong>
   * <ul>
   * <li>Posts a delayed runnable to the main thread with a 3000ms delay.</li>
   * <li>If navigation has already occurred or the activity is finishing, returns early.</li>
   * <li>Sets the {@code hasNavigated} flag to {@code true} to prevent duplicate navigation.</li>
   * <li>Logs a warning indicating that timeout has been reached.</li>
   * <li>Cancels both configuration and version sync tasks if they are still running.</li>
   * <li>Forces navigation to the next screen via {@link #proceedToNextScreen()}.</li>
   * </ul>
   *
   * <p>This is a defensive mechanism to prevent the user from being stuck on the
   * opening screen due to network failures or slow API responses.
   *
   * @see #proceedToNextScreen()
   * @see #hasNavigated
   * @see Handler#postDelayed(Runnable, long)
   */
  private void scheduleFallbackNavigation() {
    fallbackNavHandler.postDelayed(() -> {
      if (hasNavigated || isFinishing()) return;
      hasNavigated = true;

      logger.warning("3s timeout reached, forcing navigation");
      if (!configSyncTask.isCancelled()) configSyncTask.cancel();
      if (!versionSyncTask.isCancelled()) versionSyncTask.cancel();
      ThreadTask.executeInBackground(this::proceedToNextScreen);
    }, 3000);
  }

  /**
   * Handles the scenario where a newer version of the application is available.
   * This method logs the update availability, launches the app updater screen
   * via {@link #launchAppUpdater(UpdateInfo)} with the latest update information,
   * and finishes the current opening activity to prevent returning to it via
   * the back button after the update flow.
   *
   * @param latestUpdateInfo The {@link UpdateInfo} object containing version
   *                         details, changelog, and download URL. Must not be
   *                         {@code null} when an update is available.
   * @see #launchAppUpdater(UpdateInfo)
   * @see #continueWithoutUpdate()
   */
  private void onUpdateAvailable(UpdateInfo latestUpdateInfo) {
    logger.debug("Update available, launching app updater");
    launchAppUpdater(latestUpdateInfo);
    finish();
  }

  /**
   * Handles the scenario where no application update is available or the user
   * has chosen to skip the update. This method logs the continuation, then
   * proceeds to the next screen based on the application's configuration state
   * (terms acceptance and locale configuration) via {@link #proceedToNextScreen()}.
   *
   * <p>The next screen may be {@link TermsPolicyActivity}, {@link LanguageActivity},
   * or {@link MainActivity} depending on the current configuration state.
   *
   * @see #proceedToNextScreen()
   * @see #onUpdateAvailable(UpdateInfo)
   */
  private void continueWithoutUpdate() {
    logger.debug("No update available, proceeding to next screen");
    proceedToNextScreen();
  }

  /**
   * Launches the application updater screen with the latest update information.
   * This method constructs an intent targeting {@link AppUpdaterActivity},
   * attaches the {@link UpdateInfo} object as an extra using the key
   * {@link AppUpdaterActivity#KEY_INTENT_RECEIVED_KEY}, triggers a short
   * haptic vibration via {@link #vibrate()}, starts the activity with a
   * fade animation, and finishes the current opening activity.
   *
   * @param latestUpdateInfo The {@link UpdateInfo} object containing version
   *                         details, changelog, and download URL. Must not be
   *                         {@code null} when an update is available.
   * @see AppUpdaterActivity
   * @see UpdateInfo
   * @see #vibrate()
   * @see ActivityAnimator#animActivityFade(BaseActivity)
   */
  private void launchAppUpdater(UpdateInfo latestUpdateInfo) {
    Intent intent = new Intent(OpeningActivity.this, AppUpdaterActivity.class);
    intent.putExtra(AppUpdaterActivity.KEY_INTENT_RECEIVED_KEY, latestUpdateInfo);
    vibrate();
    startActivity(intent);
    ActivityAnimator.animActivityFade(OpeningActivity.this);
  }

  /**
   * Navigates to the appropriate next screen based on the application's
   * configuration state. This method constructs an intent using
   * {@link #getDestinationIntent()}, adds flags to clear the activity stack,
   * attaches launch origin extras for the destination activities, starts the
   * target activity with a fade transition animation, and finishes the current
   * opening screen.
   *
   * <p><strong>Intent flags:</strong>
   * <ul>
   * <li>{@link Intent#FLAG_ACTIVITY_NEW_TASK} - Starts the activity as a new task.</li>
   * <li>{@link Intent#FLAG_ACTIVITY_CLEAR_TASK} - Clears any existing activities
   *     from the task stack before launching.</li>
   * </ul>
   *
   * <p>The launch origin extras are added to both {@link TermsPolicyActivity}
   * and {@link LanguageActivity} using their respective keys, allowing these
   * activities to identify that they were launched from the opening screen.
   * The method logs whether the locale is already configured for debugging.
   *
   * @see #getDestinationIntent()
   * @see ActivityAnimator#animActivityFade(BaseActivity)
   * @see TermsPolicyActivity#KEY_ACTIVITY_LAUNCHED_LOCATION
   * @see LanguageActivity#KEY_ACTIVITY_LAUNCHED_LOCATION
   */
  private void proceedToNextScreen() {
    Intent destinationIntent = getDestinationIntent();
    destinationIntent.addFlags(
        Intent.FLAG_ACTIVITY_NEW_TASK |
            Intent.FLAG_ACTIVITY_CLEAR_TASK);

    destinationIntent.putExtra(
        TermsPolicyActivity.KEY_ACTIVITY_LAUNCHED_LOCATION,
        TermsPolicyActivity.LAUNCHED_FROM_OPENING_SCREEN);

    destinationIntent.putExtra(
        LanguageActivity.KEY_ACTIVITY_LAUNCHED_LOCATION,
        LanguageActivity.LAUNCHED_FROM_OPENING_SCREEN);

    if (AppConfigsRepo.getConfig().isLocaleConfigured)
      logger.debug("Locale is already configured, opening main activity");
    else logger.debug("Locale is not configured, opening language activity.");

    ThreadTask.executeOnMainThread(() -> {
      startActivity(destinationIntent);
      ActivityAnimator.animActivityFade(OpeningActivity.this);
      finish();
    });
  }

  /**
   * Determines the appropriate destination activity based on the current
   * application configuration state and user authentication status. The
   * decision logic evaluates the following conditions in priority order:
   *
   * <ol>
   * <li>If terms and conditions have not been accepted, opens
   *     {@link TermsPolicyActivity}.</li>
   * <li>If terms are accepted but locale is not configured, opens
   *     {@link LanguageActivity}.</li>
   * <li>If the user is in guest mode, opens {@link MainActivity}.</li>
   * <li>If the user is authenticated (logged in with verified email),
   *     opens {@link UserLoginActivity} for full login flow.</li>
   * <li>Otherwise, opens {@link MainActivity}.</li>
   * </ol>
   *
   * <p>Debug logging is provided for each configuration and user state
   * parameter to assist with troubleshooting navigation issues.
   *
   * @return A non-null {@link Intent} targeting the determined destination
   * {@link BaseActivity} subclass.
   * @see AppConfigsRepo#getConfig()
   * @see AppUserRepo#getUser()
   * @see UserAuthUtils#isAuthenticated(AppUser)
   */
  @NotNull
  private Intent getDestinationIntent() {
    AppConfigs appConfig = AppConfigsRepo.getConfig();
    AppUser appUser = AppUserRepo.getUser();

    boolean isUserLoggedIn = appUser.isUserLoggedIn;
    String sessionToken = appUser.sessionToken;
    boolean isEmailVerified = appUser.isEmailVerified;
    boolean userWantedInGuestMode = appUser.userWantedInGuestMode;

    boolean isTermsAccepted = appConfig.isTermsConditionsAgreed;
    boolean isLocaleConfigured = appConfig.isLocaleConfigured;

    logger.debug("Terms accepted: " + isTermsAccepted);
    logger.debug("Locale configured: " + isLocaleConfigured);
    logger.debug("User logged in: " + isUserLoggedIn);
    logger.debug("Email verified: " + isEmailVerified);
    logger.debug("Guest mode: " + userWantedInGuestMode);

    Class<? extends BaseActivity<? extends ViewBinding>> nextActivity;
    if (!isTermsAccepted) {
      nextActivity = TermsPolicyActivity.class;
    } else if (!isLocaleConfigured) {
      nextActivity = LanguageActivity.class;
    } else if (UserAuthUtils.isAuthenticated(appUser)) {
      nextActivity = MainActivity.class;
      validateStoredSession();
    } else if (userWantedInGuestMode) {
      nextActivity = MainActivity.class;
    } else {
      nextActivity = UserLoginActivity.class;
    }
    return new Intent(this, nextActivity);
  }

  /**
   * Validates the locally stored session token against the PocketBase server in
   * the background. Called only when the user appears authenticated locally and
   * the destination is {@link MainActivity}. On a valid response the refreshed
   * token is persisted by {@link UserAuthUtils#validateSession}; on an invalid
   * or expired session the local auth flags are cleared and the user is routed
   * back to {@link UserLoginActivity}. A transient network failure keeps the
   * stored session unchanged and does not force a re-login.
   *
   * @see UserAuthUtils#validateSession(String, UserAuthCallback)
   */
  private void validateStoredSession() {
    AppUser appUser = AppUserRepo.getUser();
    if (appUser == null) return;
    new UserAuthUtils().validateSession(
        appUser.sessionToken, new UserAuthCallback() {

          @Override
          public void onValid(AppUser user) {
            logger.debug("Stored session refreshed");
          }

          @Override
          public void onInvalid() {
            logger.debug("Stored session invalid; forcing re-login");
            AppUser current = AppUserRepo.getUser();
            if (current == null) return;
            current.isUserLoggedIn = false;
            current.sessionToken = "";
            current.isEmailVerified = false;
            current.userWantedInGuestMode = false;
            AppUserRepo.save(current, false);

            ThreadTask.executeOnMainThread(() -> {
              Intent intent = new Intent(OpeningActivity.this, UserLoginActivity.class);
              intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
              startActivity(intent);
              ActivityAnimator.animActivityFade(OpeningActivity.this);
              finish();
            });
          }

          @Override
          public void onNetworkError() {
            logger.debug("Session could not be validated (network); keeping stored session");
          }
        });
  }

  /**
   * Fetches the latest application update information from the remote server.
   * This method creates an {@link AppUpdaterUtils} instance and retrieves update
   * details such as version code, changelog, and download URL.
   *
   * <p>The fetched {@link UpdateInfo} can be used to check for available updates
   * and prompt the user to install a newer version of the application.
   *
   * @return An {@link UpdateInfo} object containing the latest version details,
   * or {@code null} if the fetch operation fails or no update is available.
   * @see AppUpdaterUtils#fetchLatestUpdateInfo()
   */
  private UpdateInfo getLatestUpdateInfo() {
    AppUpdaterUtils appUpdaterUtils = new AppUpdaterUtils();
    return appUpdaterUtils.fetchLatestUpdateInfo();
  }
}
