package dataRepo.dbManager;

import android.content.Context;

import androidx.annotation.NonNull;

import dataRepo.appConfigs.AppConfigs;
import dataRepo.appConfigs.MyObjectBox;
import dataRepo.downloads.DownloadInfo;
import dataRepo.userDetails.AppUser;
import io.objectbox.Box;
import io.objectbox.BoxStore;
import sysModules.crashedHandler.AppCrashedInfo;
import sysModules.moviesPlugin.metadata.MovieFeedCache;
import sysModules.moviesPlugin.metadata.MovieDetailCache;
import sysModules.moviesPlugin.metadata.MovieEpisodeCache;
import sysModules.newPipeLib.cache.YtStreamInfo;
import sysModules.sysPlayer.data.PlayerQueueRow;
import sysModules.sysPlayer.data.PlayerSessionRow;
import sysModules.sysPlayer.data.PlayerTrackRow;

public final class ObjectBoxHelper {

  private static BoxStore objectBoxStore;

  public static void initialize(@NonNull Context context) {
    objectBoxStore = MyObjectBox.builder()
        .androidContext(context)
        .build();
  }

  @NonNull
  public static BoxStore getObjectBoxStore() {
    return objectBoxStore;
  }

  @NonNull
  public static Box<AppConfigs> getAppConfigBox() {
    return objectBoxStore.boxFor(AppConfigs.class);
  }

  @NonNull
  public static Box<AppUser> getAppUserBox() {
    return objectBoxStore.boxFor(AppUser.class);
  }

  @NonNull
  public static Box<YtStreamInfo> getYtStreamInfoBox() {
    return objectBoxStore.boxFor(YtStreamInfo.class);
  }

  @NonNull
  public static Box<AppCrashedInfo> getAppCrashedInfoBox() {
    return objectBoxStore.boxFor(AppCrashedInfo.class);
  }

  public static Box<DownloadInfo> getDownloadInfoBox() {
    return objectBoxStore.boxFor(DownloadInfo.class);
  }

  public static Box<MovieDetailCache> getMovieDetailCacheBox() {
    return objectBoxStore.boxFor(MovieDetailCache.class);
  }

  public static Box<MovieEpisodeCache> getMovieEpisodeCacheBox() {
    return objectBoxStore.boxFor(MovieEpisodeCache.class);
  }

  public static Box<MovieFeedCache> getMovieFeedCacheBox() {
    return objectBoxStore.boxFor(MovieFeedCache.class);
  }

  public static Box<PlayerQueueRow> getQueueBox() {
    return objectBoxStore.boxFor(PlayerQueueRow.class);
  }

  public static Box<PlayerTrackRow> getTrackBox() {
    return objectBoxStore.boxFor(PlayerTrackRow.class);
  }

  public static Box<PlayerSessionRow> getSessionRowBox() {
    return objectBoxStore.boxFor(PlayerSessionRow.class);
  }

}
