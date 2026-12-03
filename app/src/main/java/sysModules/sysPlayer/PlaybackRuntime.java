package sysModules.sysPlayer;

import android.content.Context;
import android.content.Intent;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ProcessLifecycleOwner;
import androidx.media3.common.Player;
import androidx.media3.ui.PlayerView;

import java.lang.ref.WeakReference;

import dataRepo.appConfigs.AppConfigs;
import dataRepo.appConfigs.AppConfigsRepo;
import dataRepo.dbManager.ObjectBoxHelper;

import sysModules.sysPlayer.data.PlayerTrackRow;
import sysModules.sysPlayer.director.DirectorState;
import sysModules.sysPlayer.director.PlaybackDirector;
import sysModules.sysPlayer.director.Scheduler;
import sysModules.sysPlayer.engine.PlayerCore;
import sysModules.sysPlayer.library.BookmarkSaver;
import sysModules.sysPlayer.library.Library;
import sysModules.sysPlayer.library.ObjectBoxTrackStore;
import sysModules.sysPlayer.service.PlaybackService;
import sysModules.sysPlayer.source.CineStreamFactory;
import sysModules.sysPlayer.source.DirectUrlFactory;
import sysModules.sysPlayer.source.DownloadedFactory;
import sysModules.sysPlayer.source.LocalFactory;
import sysModules.sysPlayer.source.MediaArtwork;
import sysModules.sysPlayer.source.NewPipeFactory;
import sysModules.sysPlayer.source.QualityContext;
import sysModules.sysPlayer.source.ResolutionCache;
import sysModules.sysPlayer.source.SourceError;
import sysModules.sysPlayer.source.SourceRegistry;
import sysModules.sysPlayer.source.yt.YTNetworkQuality;

/**
 * The one player the whole process shares.
 *
 * <p>It is created once, when the application starts, so that anything can reach the
 * player without having to start a service first. The service comes later and attaches
 * to it: the session and the notification live in the service, the player and the
 * queue live here.
 */
public final class PlaybackRuntime {

  @Nullable private static volatile PlaybackRuntime instance;

  @NonNull private final Context context;
  @NonNull private final Library library;
  @NonNull private final BookmarkSaver bookmarks;
  @NonNull private final PlayerCore player;
  @NonNull private final SourceRegistry sources;
  @NonNull private final PlaybackDirector director;
  @Nullable private PlaybackService service;
  private boolean serviceStarting;
  private boolean foreground = true;

  /**
   * The view the picture is drawn in, while there is one.
   *
   * <p>It is weak on purpose. The player keeps the view it is drawing in, and the
   * view keeps the screen it is on, so a strong reference here would be a leak
   * of the module's own making.
   */
  @NonNull private WeakReference<PlayerView> surface = new WeakReference<>(null);
  /**
   * The view whose screen is being watched.
   */
  @Nullable private WeakReference<PlayerView> watched;

  private PlaybackRuntime(@NonNull Context context) {
    this.context = context.getApplicationContext();
    this.library = new Library(new ObjectBoxTrackStore(ObjectBoxHelper.getObjectBoxStore()));
    this.bookmarks = new BookmarkSaver(library);
    this.player = new PlayerCore(this.context);
    this.sources = new SourceRegistry();
    final ResolutionCache cache = new ResolutionCache();
    this.sources.register(new NewPipeFactory(cache));
    this.sources.register(new LocalFactory());
    this.sources.register(new DownloadedFactory());
    this.sources.register(new DirectUrlFactory());
    this.sources.register(new CineStreamFactory());
    this.director = new PlaybackDirector(this.context, library, bookmarks, player,
        sources, new Scheduler.Main(), this::currentQuality);
    this.director.addListener(new DirectorListener());
    this.director.restoreSavedSession();
    MediaArtwork.cleanCache(this.context, 14L * 24L * 60L * 60L * 1000L);
    observeLifecycle();
  }

  /**
   * Creates the runtime if it does not exist yet.
   */
  public static void initialize(@NonNull Context context) {
    if (instance != null) return;
    synchronized (PlaybackRuntime.class) {
      if (instance != null) return;
      instance = new PlaybackRuntime(context.getApplicationContext());
    }
  }

  /**
   * The runtime.
   *
   * @throws IllegalStateException when the application has not created it yet
   */
  @NonNull
  public static PlaybackRuntime get() {
    final PlaybackRuntime current = instance;
    if (current == null) {
      throw new IllegalStateException(
          "The playback runtime was not created. The application creates it on start.");
    }
    return current;
  }

  @NonNull
  public Library library() {
    return library;
  }

  @NonNull
  public BookmarkSaver bookmarks() {
    return bookmarks;
  }

  /**
   * The media player itself.
   *
   * <p>This is the surface a view attaches to. It is not how a screen drives
   * playback: every command goes through the director.
   */
  @NonNull
  public Player player() {
    return player.player();
  }

  /**
   * Shows the picture in a view.
   *
   * <p>The player is the module's and the view is the screen's, but the player
   * keeps the view it is drawing in and the view keeps the screen it is on. The
   * attachment is here rather than in the screen, so that there is one way to do
   * it and the letting go is the module's business.
   *
   * @param owner the screen, so that the module knows when it has gone
   */
  public void attachSurface(@NonNull PlayerView view, @NonNull LifecycleOwner owner) {
    surface = new WeakReference<>(view);
    watchForTheScreenGoing(view, owner);
    view.setPlayer(player.player());
  }

  /**
   * Lets go of the picture in a view.
   *
   * <p>The screen has to do this when it goes away, or the player keeps its view
   * and the view keeps the screen, and the screen is kept alive for as long as
   * the process lives.
   */
  public void detachSurface(@NonNull PlayerView view) {
    final PlayerView held = surface.get();
    if (held == view) surface = new WeakReference<>(null);
    view.setPlayer(null);
  }

  /**
   * Watches for the screen going away, so that the picture is let go of even if
   * the screen forgets.
   *
   * <p>The watch holds the view weakly, so watching for a screen does not keep
   * it alive. The watch itself is held by the screen's own lifecycle, so it goes
   * when the screen does. Each watch lets go of the view it was made for, and
   * not of whichever view is current.
   */
  private void watchForTheScreenGoing(@NonNull PlayerView view,
                                      @NonNull LifecycleOwner owner) {
    if (watched != null && watched.get() == view) return;
    final WeakReference<PlayerView> mine = new WeakReference<>(view);
    watched = mine;
    final DefaultLifecycleObserver current = new DefaultLifecycleObserver() {
      @Override
      public void onDestroy(@NonNull LifecycleOwner source) {
        final PlayerView held = mine.get();
        if (held == null) return;
        held.setPlayer(null);
      }
    };
    owner.getLifecycle().addObserver(current);
  }

  @NonNull
  public SourceRegistry sources() {
    return sources;
  }

  @NonNull
  public PlaybackDirector director() {
    return director;
  }

  /**
   * Starts the service that owns the session, so that playback carries on when the
   * screen goes away and the notification shows.
   */
  public void ensureServiceRunning() {
    if (service != null || serviceStarting) return;
    serviceStarting = true;
    final Intent intent = new Intent(context, PlaybackService.class);
    try {
      ContextCompat.startForegroundService(context, intent);
    } catch (RuntimeException notAllowed) {
      try {
        context.startService(intent);
      } catch (RuntimeException fallbackFailed) {
        serviceStarting = false;
      }
    }
  }

  public void attachService(@NonNull PlaybackService value) {
    this.service = value;
    this.serviceStarting = false;
  }

  public void detachService(@NonNull PlaybackService value) {
    if (this.service == value) this.service = null;
    this.serviceStarting = false;
  }

  /**
   * Tells the runtime whether the app is in front of the user, which changes how much
   * bandwidth the player is willing to use.
   */
  public void setForeground(boolean value) {
    foreground = value;
    try {
      final boolean audioOnly = director.state().playMode().isAudioOnly();
      player.applyTrackSelection(null, !value && !audioOnly);
    } catch (Exception ignored) {}
  }

  public boolean isForeground() {
    return foreground;
  }

  /**
   * Watches the app going in and out of the foreground.
   */
  private void observeLifecycle() {
    try {
      ProcessLifecycleOwner.get().getLifecycle().addObserver(new DefaultLifecycleObserver() {
        @Override
        public void onStart(@NonNull LifecycleOwner owner) {
          setForeground(true);
        }

        @Override
        public void onStop(@NonNull LifecycleOwner owner) {
          setForeground(false);
        }
      });
    } catch (RuntimeException unavailable) {
      // The lifecycle is not there. The quality rules simply stay as they are.
    }
  }

  /**
   * Reacts to what the director is doing.
   */
  private final class DirectorListener implements PlaybackDirector.Listener {

    @Override
    public void onStateChanged(@NonNull DirectorState state) {
    }

    @Override
    public void onTrackChanged(@Nullable PlayerTrackRow track) {
    }

    @Override
    public void onPlaybackStarted(@NonNull PlayerTrackRow track) {
      // The service is only started once there is something to play. A foreground
      // service with nothing to show is taken down by the system.
      ensureServiceRunning();
    }

    @Override
    public void onTrackError(@NonNull PlayerTrackRow track, @NonNull SourceError error) {
    }

    @Override
    public void onArtworkChanged(long trackId) {
    }
  }

  @NonNull
  private QualityContext currentQuality() {
    return new QualityContext(autoQualityEnabled(), foreground, networkCeiling());
  }

  private int networkCeiling() {
    try {
      return YTNetworkQuality.ceilingFor(context);
    } catch (RuntimeException unavailable) {
      return 0;
    }
  }

  private static boolean autoQualityEnabled() {
    try {
      final AppConfigs configs = AppConfigsRepo.getConfig();
      return configs != null && configs.isAutoYtVideoQualityEnabled;
    } catch (RuntimeException unavailable) {
      return false;
    }
  }
}
