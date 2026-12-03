package sysModules.sysPlayer.director;

import android.content.Context;
import android.media.AudioManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import sysModules.sysPlayer.data.MediaRows;
import sysModules.sysPlayer.data.PlayerSessionRow;
import sysModules.sysPlayer.data.PlayerTrackRow;
import sysModules.sysPlayer.data.TrackerCodec;
import sysModules.sysPlayer.engine.PlaybackFacts;
import sysModules.sysPlayer.engine.PlayerGateway;
import sysModules.sysPlayer.engine.PlayerStatus;
import sysModules.sysPlayer.engine.SelectedTracks;
import sysModules.sysPlayer.library.BookmarkSaver;
import sysModules.sysPlayer.library.Library;
import sysModules.sysPlayer.source.Capability;
import sysModules.sysPlayer.source.Descriptor;
import sysModules.sysPlayer.source.MaterializedSource;
import sysModules.sysPlayer.source.MediaArtwork;
import sysModules.sysPlayer.source.MediaKinds;
import sysModules.sysPlayer.source.MediaSourceType;
import sysModules.sysPlayer.source.MediaSubtitle;
import sysModules.sysPlayer.source.MediaUris;
import sysModules.sysPlayer.source.Options;
import sysModules.sysPlayer.source.Overrides;
import sysModules.sysPlayer.source.Payload;
import sysModules.sysPlayer.source.QualityContext;
import sysModules.sysPlayer.source.SourceAddress;
import sysModules.sysPlayer.source.SourceError;
import sysModules.sysPlayer.source.SourceResolver;
import sysModules.sysPlayer.source.SubtitleProbe;

/**
 * The queue manager.
 *
 * <p>This is the only thing that decides what plays next. It knows about the queue,
 * the order the user sees, the repeat mode and the choices made for a track, and it
 * asks the player to play one track at a time.
 *
 * <p>It is also the only thing a screen talks to. Everything a screen needs to know
 * is either a command it can give or a fact it can read, and the facts come from
 * here.
 */
public final class PlaybackDirector {

  /** A previous press restarts the track when it is already this far in. */
  public static final long PREVIOUS_RESTART_THRESHOLD_MS = 5_000L;

  /** How many times a track that failed for a temporary reason is tried again. */
  public static final int MAX_TRANSIENT_RETRIES = 3;

  /** The wait between those attempts, multiplied by the attempt number. */
  public static final long RETRY_DELAY_MS = 1_500L;

  /** How often the position is written down while something is playing. */
  public static final long HEARTBEAT_MS = 2_000L;

  public interface Listener {
    void onStateChanged(@NonNull DirectorState state);

    void onTrackChanged(@Nullable PlayerTrackRow track);

    /**
     * Called once the track is actually handed to the player. This is the moment
     * the service has to be running, because a foreground service that has nothing
     * to show is taken down by the system.
     */
    void onPlaybackStarted(@NonNull PlayerTrackRow track);

    void onTrackError(@NonNull PlayerTrackRow track, @NonNull SourceError error);

    /**
     * The picture of a track has arrived.
     */
    void onArtworkChanged(long trackId);
  }

  @NonNull private final Context context;
  @NonNull private final Library library;
  @NonNull private final BookmarkSaver bookmarks;
  @NonNull private final PlayerGateway player;
  @NonNull private final SourceResolver resolver;
  @NonNull private final Scheduler scheduler;
  @NonNull private final Supplier<QualityContext> quality;
  @NonNull private final OrderEngine order = new OrderEngine();
  @NonNull private final List<Listener> listeners = new ArrayList<>();

  private long queueId = -1L;
  private long trackId = -1L;
  @NonNull private PlayerStatus status = PlayerStatus.IDLE;
  @NonNull private RepeatMode repeat = RepeatMode.NONE;
  private boolean shuffled;
  @NonNull private PlayMode playMode = PlayMode.AUTO;

  private int transientRetries;
  private boolean reresolveAttempted;
  private boolean playerHasTrack;
  private long playerTrackId = -1L;
  private boolean failed;
  private boolean resolving;
  private boolean volatilePayload;
  private long gaveUpTrackId = -1L;
  /**
   * The tracks that have been given up on in this pass.
   *
   * <p>They are skipped when the queue moves on, so a queue where every track
   * fails does not go round for ever.
   */
  @NonNull private final Set<Long> gaveUpTracks = new HashSet<>();
  private int resolveGeneration;
  @Nullable private SourceError lastError;
  @Nullable private Scheduler.Cancellable heartbeat;

  /**
   * The name of the place the current track came from, when it has one.
   *
   * <p>A provider says who it is - "vidstream" - and only the resolved source
   * knows that, so it is read out of the media metadata once the source is ready.
   */
  @NonNull private String providerName = "";

  /**
   * The parts of the summary that need the store, kept until the track or one of
   * them changes.
   *
   * <p>The line on screen also carries facts only the player knows - the size and
   * bitrate of the picture, and which audio and subtitle track is on - and those
   * change without the track changing. Keeping the stored parts here means those
   * facts can be refreshed as often as the player reports them without reading
   * ObjectBox on every pause and buffer.
   */
  @Nullable private SourceSummary summaryBase;
  private long summaryBaseTrackId = -1L;

  public PlaybackDirector(@NonNull Context context,
                           @NonNull Library library,
                           @NonNull BookmarkSaver bookmarks,
                           @NonNull PlayerGateway player,
                           @NonNull SourceResolver resolver,
                           @NonNull Scheduler scheduler,
                           @NonNull Supplier<QualityContext> quality) {
    final Context application = context.getApplicationContext();
    this.context = application != null ? application : context;
    this.library = library;
    this.bookmarks = bookmarks;
    this.player = player;
    this.resolver = resolver;
    this.scheduler = scheduler;
    this.quality = quality;
    this.player.setListener(new EngineListener());
  }

  public void addListener(@NonNull Listener listener) {
    if (!listeners.contains(listener)) listeners.add(listener);
  }

  public void removeListener(@NonNull Listener listener) {
    listeners.remove(listener);
  }

  /**
   * What the player is doing, as one snapshot.
   */
  @NonNull
  public DirectorState state() {
    return DirectorState.builder()
        .queueId(queueId)
        .trackId(trackId)
        .ordinal(order.indexOf(trackId))
        .size(order.size())
        .status(status)
        .repeat(repeat)
        .shuffled(shuffled)
        .playMode(playMode)
        .hasTrack(playerHasTrack)
        .resolving(resolving)
        .lastError(lastError)
        .build();
  }

  /**
   * What is true about the stream right now.
   */
  @NonNull
  public PlaybackFacts facts() {
    return player.facts();
  }

  /**
   * Where the thing being played came from, as far as that is known.
   *
   * <p>One snapshot of the facts a screen draws its source line from: the kind of
   * thing it is, the place it came from, how good it is, what language it is in, what
   * subtitle is on and where it lives. Every part of it can be empty, because every
   * part of it depends on something that may not be known yet.
   *
   * <p>The parts that have to be read out of the store are kept until the track
   * changes, so asking again after the player learns something is cheap.
   */
  @NonNull
  public SourceSummary summary() {
    if (trackId < 0L) return SourceSummary.empty();
    if (summaryBase == null || summaryBaseTrackId != trackId) {
      final PlayerTrackRow row = trackOfCurrent();
      if (row == null) return SourceSummary.empty();
      summaryBase = buildSummaryBase(row);
      summaryBaseTrackId = row.id;
    }
    final SelectedTracks selected = player.selectedTracks();
    final PlaybackFacts facts = player.facts();
    final String audioLanguage = selected.audioLanguage().trim().isEmpty()
        ? summaryBase.audioTag()
        : selected.audioLanguage();
    return summaryBase.toBuilder()
        .videoHeight(facts.videoHeight())
        .videoWidth(facts.videoWidth())
        .bitrate(facts.bitrate())
        .audioTag(audioLanguage)
        .audioChannels(selected.audioChannelCount())
        .subtitleLanguage(selected.subtitleLanguage())
        .subtitleLabel(selected.subtitleLabel())
        .subtitleMimeType(selected.subtitleMimeType())
        .subtitleTracks(selected.subtitleTrackCount())
        .subtitleSelected(selected.subtitleSelected())
        .build();
  }

  /**
   * The parts of the summary that come from the store.
   */
  @NonNull
  private SourceSummary buildSummaryBase(@NonNull PlayerTrackRow row) {
    final MediaSourceType type = MediaSourceType.fromStored(row.type);
    final Overrides overrides = library.overridesOf(row.id);
    final Payload payload = TrackerCodec.decodePayload(row.payloadJson);
    return SourceSummary.builder()
        .type(type)
        .provider(providerName)
        .artwork(row.artwork == null ? "" : row.artwork)
      .blurredArtwork(MediaArtwork.existingBlurred(row.artwork == null ? "" : row.artwork))
        .qualityLabel(qualityLabelOf(overrides))
        .audioTag(overrides.audioTrackPreference())
        .address(SourceAddress.of(type, payload))
        .build();
  }

  /**
   * Forgets the stored parts of the summary, so the next read builds them again.
   */
  private void invalidateSummaryBase() {
    summaryBase = null;
    summaryBaseTrackId = -1L;
  }

  /**
   * The quality the current track offers, as the source names it.
   *
   * <p>The size of the picture is the truth, but it is only known once the media is
   * prepared, so until then this is what the source calls the quality it is
   * playing.
   */
  @NonNull
  private String qualityLabelOf(@NonNull Overrides overrides) {
    final Options options = options();
    final String chosen = overrides.pinnedResolution();
    if (chosen != null && !chosen.trim().isEmpty()) {
      for (final Options.Choice choice : options.choices()) {
        if (choice.value().equals(chosen)) return choice.label();
      }
      return chosen.trim();
    }
    if (options.choices().isEmpty()) return "";
    return options.choices().get(0).label();
  }

  /**
   * The choices the current track offers.
   *
   * <p>They are the choices of the track that is playing, not of whichever track was
   * resolved last.
   */
  @NonNull
  public Options options() {
    final PlayerTrackRow row = trackOfCurrent();
    if (row == null) return Options.empty();
    return resolver.optionsOf(TrackerCodec.toDescriptor(row),
        library.overridesOf(row.id));
  }

  /**
   * The subtitles of a track: the ones that came with it and the ones attached to
   * it.
   */
  @NonNull
  public List<MediaSubtitle> subtitlesOf(long trackId) {
    final List<MediaSubtitle> subtitles = new ArrayList<>();
    subtitles.addAll(library.builtInSubtitlesOf(trackId));
    subtitles.addAll(library.attachedSubtitlesOf(trackId));
    return subtitles;
  }

  /**
   * Attaches a subtitle file to a track.
   *
   * <p>The file is looked at before it is attached, so a file whose format cannot
   * worked out is refused rather than offered to the player as something it is
   * not. The attachment is kept apart from the subtitles that came with the
   * source, so it can be taken off again.
   *
   * @return whether the file was attached
   */
  @NonNull
  public PlaybackOutcome attachSubtitle(long trackId, @NonNull String uri) {
    final MediaSubtitle subtitle = probeSubtitle(uri);
    if (subtitle == null) return PlaybackOutcome.FAILED;
    final List<MediaSubtitle> attached =
        new ArrayList<>(library.attachedSubtitlesOf(trackId));
    if (!containsUrl(attached, subtitle.url())) attached.add(subtitle);
    library.setAttachedSubtitles(trackId, attached);
    // A subtitle that is attached to the track that is playing has to be played,
    // so the track is loaded again with the new subtitle on it.
    if (trackId == this.trackId) loadCurrent(bookmarkOf(trackId));
    return PlaybackOutcome.OK;
  }

  /**
   * Takes a subtitle file off a track.
   *
   * @return whether a subtitle was taken off
   */
  @NonNull
  public PlaybackOutcome detachSubtitle(long trackId, @NonNull String uri) {
    final List<MediaSubtitle> attached =
        new ArrayList<>(library.attachedSubtitlesOf(trackId));
    final boolean removed = attached.removeIf(subtitle -> subtitle.url().equals(uri));
    if (!removed) return PlaybackOutcome.FAILED;
    library.setAttachedSubtitles(trackId, attached);
    if (trackId == this.trackId) loadCurrent(bookmarkOf(trackId));
    return PlaybackOutcome.OK;
  }

  /**
   * Works out what a subtitle file is, and turns it into a subtitle.
   *
   * <p>A file that cannot be read, or whose format cannot be worked out, is not a
   * subtitle as far as the player is concerned, so it is refused.
   */
  @Nullable
  private MediaSubtitle probeSubtitle(@NonNull String uri) {
    try {
      final SubtitleProbe.Resolved resolved = SubtitleProbe.resolve(context, uri);
      if (resolved.mimeType.isEmpty()) return null;
      return new MediaSubtitle(MediaUris.normalizeLocal(uri), "", resolved.labelFor(uri),
          resolved.mimeType);
    } catch (IOException | RuntimeException unreadable) {
      return null;
    }
  }

  private static boolean containsUrl(@NonNull List<MediaSubtitle> subtitles,
                                     @NonNull String url) {
    for (final MediaSubtitle subtitle : subtitles) {
      if (subtitle != null && subtitle.url().equals(url)) return true;
    }
    return false;
  }

  /**
   * The audio languages the stream turned out to have.
   */
  @NonNull
  public List<String> audioLanguages() {
    return player.audioLanguages();
  }

  /**
   * The audio languages a track is offered in.
   *
   * <p>They are what the source found the last time it was looked up, so they are
   * the same thing the language menu shows. The languages of the stream that is
   * playing right now are {@link #audioLanguages()}.
   */
  @NonNull
  public List<String> availableAudioLanguages(long trackId) {
    final PlayerTrackRow row = library.track(trackId);
    if (row == null) return List.of();
    return resolver.audioLanguagesOf(TrackerCodec.toDescriptor(row));
  }

  /**
   * The kinds of choice the current track can make.
   */
  @NonNull
  public Set<Capability> capabilities() {
    final PlayerTrackRow row = trackOfCurrent();
    if (row == null) return Set.of();
    return resolver.capabilitiesOf(TrackerCodec.toDescriptor(row).type());
  }

  // ---------------------------------------------------------------- playing

  /**
   * Plays a queue.
   *
   * @param startTrackId the track to start on, or {@code 0} to pick up where the last
   *     session left off
   */
  public PlaybackOutcome playQueue(long queueId, long startTrackId) {
    this.queueId = queueId;
    gaveUpTracks.clear();
    // The order is ids only: the rows of a large queue are not needed to decide
    // what plays next, and reading them all is what made starting a queue slow.
    final List<Long> ids = library.trackIds(queueId);
    if (ids.isEmpty()) {
      order.reset(new ArrayList<>(), -1L);
      trackId = -1L;
      setStatus(PlayerStatus.IDLE);
      return PlaybackOutcome.NO_MEDIA;
    }

    long start = startTrackId;
    long resumeMs = 0L;
    if (start <= 0L) {
      final PlayerSessionRow session = library.loadSession();
      if (session != null && session.queueId == queueId && session.trackId > 0L) {
        start = session.trackId;
        // The position belongs to the track. The session only says which track.
        resumeMs = positionToResume(session.trackId);
      }
    } else {
      // The track was asked for by name, so it is picked up where it was left.
      resumeMs = positionToResume(start);
    }
    if (!ids.contains(start)) {
      // The track that was asked for is not in the queue any more. The nearest one
      // in the order the user sees takes its place.
      start = ids.get(0);
      resumeMs = 0L;
    }

    order.reset(ids, start);
    order.setCurrent(start);
    loadCurrent(resumeMs);
    return PlaybackOutcome.OK;
  }

  /**
   * Plays an item.
   *
   * <p>If the item has been played before it is picked up where it was left, with
   * the choices the user made for it, rather than being added a second time.
   */
  @NonNull
  public PlaybackOutcome play(@NonNull Descriptor descriptor) {
    final PlayerTrackRow existing = library.trackOf(descriptor);
    if (existing != null) {
      // The track is played from the row that is already there, so the row's
      // description is brought up to date with what the caller knows now. A file
      // opened from a file manager has a better name than the one that was
      // guessed the first time, and the notification is built from the row.
      library.refreshDescription(existing.id, descriptor);
      // Opening the track the player is already holding is not a reason to load
      // it again. Doing so empties the player and prepares the media afresh,
      // which the viewer sees as a freeze or a jump back and which changes
      // nothing: it is the same track, already playing. The screen is brought to
      // the front by the activity, which runs before this. A track that failed is
      // the exception: opening it again is the viewer asking for another try.
      if (existing.id == trackId && playerHasTrack && playerTrackId == existing.id
          && status != PlayerStatus.ERROR) {
        if (!player.facts().isPlaying()) {
          player.resume();
          notifyState();
        }
        return PlaybackOutcome.OK;
      }
      return playQueue(existing.queueId, existing.id);
    }
    return playNow(descriptor);
  }

  /**
   * Adds an item to what is playing now and starts it.
   *
   * <p>An item the player cannot play is not put in the queue at all. A document
   * is not a video and not an audio file, and putting one in the queue only
   * leads to a failure later.
   */
  @NonNull
  public PlaybackOutcome playNow(@NonNull Descriptor descriptor) {
    if (!MediaKinds.check(context, descriptor).isPlayable()) {
      return PlaybackOutcome.NOT_PLAYABLE;
    }
    final long target = library.nowPlayingQueueId();
    if (target != queueId) {
      this.queueId = target;
      order.reset(library.trackIds(target), -1L);
    }
    final long id = library.addTrack(target, descriptor);
    order.add(id);
    order.setCurrent(id);
    loadCurrent(0L);
    return PlaybackOutcome.OK;
  }

  /**
   * Moves on to the next track.
   *
   * <p>Pauses the current media before loading the next track, so the old
   * playback does not continue while the new track loads.
   *
   * <p>At the end of the queue there is nowhere to move to, so the command answers
   * that and changes nothing. It does not stop what is playing: a command that
   * cannot move must not take the media away as well.
   */
  @NonNull
  public PlaybackOutcome next() {
    if (!ensureQueueHasTracks()) return PlaybackOutcome.NO_MEDIA;
    final int index = nextIndexSkippingGaveUp();
    if (index < 0) return PlaybackOutcome.NO_NEXT;
    final Long id = order.idAt(index);
    if (id == null) return PlaybackOutcome.NO_NEXT;
    // No pause here: loadCurrent() empties the player a line later, so pausing
    // first only writes a bookmark per press.
    order.setCurrent(id);
    loadCurrent(0L);
    return PlaybackOutcome.OK;
  }

  /**
   * The index of the track that plays next, skipping the ones that have already
   * been given up on.
   *
   * <p>Under repeat-all the queue goes round. A track that failed is skipped for
   * the rest of the round and comes back when the round starts again, because
   * repeat-all means the whole queue plays again. A round where every track
   * failed is the queue failing, and it stops rather than going round for ever.
   */
  private int nextIndexSkippingGaveUp() {
    return nextIndexSkippingGaveUp(true);
  }

  /**
   * The index of the track that plays next, skipping the ones that have been given
   * up on.
   *
   * @param startNewRound whether reaching the end under repeat-all clears what was
   *     given up on, which is what actually moving on does. Asking the question
   *     ({@link #hasNext()}) leaves the round alone.
   */
  private int nextIndexSkippingGaveUp(boolean startNewRound) {
    int index = order.nextIndex(repeat);
    final int current = order.indexOf(order.currentId());
    final boolean wraps = index >= 0 && order.wrapsAfter(current, repeat);
    if (wraps) {
      // Every track in the queue gave up: nothing to move on to.
      if (gaveUpTracks.size() >= order.size()) return -1;
      if (startNewRound) gaveUpTracks.clear();
      index = order.nextIndex(repeat);
    }
    int guard = 0;
    while (index >= 0 && guard++ <= order.size()) {
      final Long id = order.idAt(index);
      if (id == null) break;
      // After a wrap a new round starts, so the tracks that failed in the last
      // round are worth trying again.
      if (wraps || !gaveUpTracks.contains(id)) return index;
      index = order.nextIndexAfter(index, repeat);
    }
    return -1;
  }

  /**
   * Restarts the track when it is already playing, and goes back otherwise.
   *
   * <p>Pauses the current media before seeking or loading a new track, so the old
   * playback does not continue while navigating.
   */
  @NonNull
  public PlaybackOutcome previous() {
    if (!ensureQueueHasTracks()) return PlaybackOutcome.NO_MEDIA;
    if (player.facts().positionMs() > PREVIOUS_RESTART_THRESHOLD_MS) {
      player.seekTo(0L);
      return PlaybackOutcome.OK;
    }
    final int index = order.previousIndex(repeat);
    if (index < 0) return PlaybackOutcome.NO_PREVIOUS;
    final Long id = order.idAt(index);
    if (id == null) return PlaybackOutcome.NO_PREVIOUS;
    // No pause here, for the same reason as next(): loadCurrent() empties the
    // player, and pausing first writes a bookmark nobody reads.
    order.setCurrent(id);
    loadCurrent(0L);
    return PlaybackOutcome.OK;
  }

  /**
   * Plays the track at a position in the order the user sees.
   */
  @NonNull
  public PlaybackOutcome select(int presentationOrdinal) {
    if (!ensureQueueHasTracks()) return PlaybackOutcome.NO_MEDIA;
    final Long id = order.idAt(presentationOrdinal);
    if (id == null) return PlaybackOutcome.NO_MEDIA;
    // The track was asked for by name, so it is worth another try even if it was
    // given up on before.
    gaveUpTracks.remove(id);
    order.setCurrent(id);
    loadCurrent(0L);
    return PlaybackOutcome.OK;
  }

  private boolean ensureHasTrack() {
    if (playerHasTrack) return true;
    if (player.status() != PlayerStatus.IDLE) {
      playerHasTrack = true;
      if (playerTrackId == -1L) {
        final PlayerSessionRow session = library.loadSession();
        if (session != null) {
          playerTrackId = session.trackId;
        }
      }
      return true;
    }
    return false;
  }

  /**
   * Holds the media where it is.
   */
  @NonNull
  public PlaybackOutcome pause() {
    if (!ensureHasTrack()) return PlaybackOutcome.NO_MEDIA;
    player.pause();
    // The position the viewer reached is the one they will come back to, so it
    // is written down now rather than in a few seconds.
    bookmarks.update(player.facts().positionMs());
    bookmarks.flushPosition();
    notifyState();
    return PlaybackOutcome.OK;
  }

  /**
   * Starts the media moving again.
   */
  @NonNull
  public PlaybackOutcome resume() {
    if (!ensureHasTrack()) return PlaybackOutcome.NO_MEDIA;
    player.resume();
    notifyState();
    return PlaybackOutcome.OK;
  }

  /**
   * Pauses the media if it is moving, and starts it moving if it is not.
   *
   * <p>Which one it is comes from the engine's facts and not from the playback
   * state, because a paused media is still ready.
   *
   * <p>A track that is still being looked up is not missing: it is on its way. The
   * outcome says so, rather than telling the viewer there is nothing to play.
   */
  @NonNull
  public PlaybackOutcome togglePlayPause() {
    if (resolving) return PlaybackOutcome.RESOLVING;
    if (!ensureHasTrack()) return PlaybackOutcome.NO_MEDIA;
    if (player.facts().isPlaying()) {
      player.pause();
    } else {
      player.resume();
    }
    notifyState();
    return PlaybackOutcome.OK;
  }

  /**
   * Moves the position.
   */
  @NonNull
  public PlaybackOutcome seekTo(long positionMs) {
    if (!ensureHasTrack()) return PlaybackOutcome.NO_MEDIA;
    player.seekTo(Math.max(positionMs, 0L));
    // The position the viewer seeked to is the one they will come back to, so it
    // is remembered now. It is not written down here: a live seek happens on every
    // frame of a drag, and a write for each of them would be a write a second
    // the whole time the finger is down. The heartbeat writes it, and a drag that
    // has finished writes it at once.
    bookmarks.update(player.facts().positionMs());
    return PlaybackOutcome.OK;
  }

  /**
   * Asks the source for the artwork of a track, if it has any to make.
   *
   * <p>A local file has no poster, and the only picture of it is a frame of it.
   * That takes a moment to make, and the media must not wait for it, so the
   * picture is made away from the player and arrives when it is ready.
   */
  private void askForArtwork(@NonNull PlayerTrackRow row, int generation) {
    final long id = row.id;
    resolver.artworkOf(context, TrackerCodec.toDescriptor(row), artwork -> {
      if (generation != resolveGeneration || id != trackId) return;
      if (artwork == null || artwork.trim().isEmpty()) return;
      library.refreshArtwork(id, artwork);
      invalidateSummaryBase();
      // The notification is built from the item the player is holding, not from
      // the row. A track that has already been left behind keeps its old item;
      // only the track that is playing is given the picture.
      if (playerHasTrack && id == playerTrackId) player.updateArtwork(artwork);
      notifyArtworkChanged(id);
    });
  }

  /**
   * Writes down where the media is now.
   *
   * <p>Used when a drag over the media has finished: the position the viewer
   * chose is the one they will come back to, and it is written down now rather
   * than in a few seconds.
   */
  public void rememberPosition() {
    bookmarks.update(player.facts().positionMs());
    bookmarks.flushPosition();
  }

  /**
   * Sets how loud it is, from 0 to 100.
   */
  @NonNull
  public PlaybackOutcome setVolume(int volume) {
    setDeviceVolume(volume);
    return PlaybackOutcome.OK;
  }

  /**
   * The volume, as the device hears it, from 0 to 100.
   *
   * <p>The app plays at unity and lets the device's own media volume do the
   * work, so this is the device's media volume and not the player's. It is the
   * volume the viewer hears, and it is the volume the gesture and the slider
   * move.
   */
  public int volume() {
    final AudioManager manager = audioManager();
    if (manager == null) return PlaybackFacts.MAX_VOLUME;
    final int max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
    if (max <= 0) return PlaybackFacts.MAX_VOLUME;
    return DeviceVolume.percentFor(manager.getStreamVolume(AudioManager.STREAM_MUSIC), max);
  }

  /**
   * Sets the device's own media volume, from 0 to 100.
   */
  private void setDeviceVolume(int volume) {
    final AudioManager manager = audioManager();
    if (manager == null) return;
    final int max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
    if (max <= 0) return;
    final int steps = DeviceVolume.stepsFor(volume, max);
    // A drag is dozens of moves and the device only has a handful of steps, so
    // most of them are the same step. Writing the same step again is a call into
    // the audio service on the frame the finger is moving; it is skipped.
    if (manager.getStreamVolume(AudioManager.STREAM_MUSIC) == steps) return;
    // The last argument is the flags, and zero means the system volume panel is
    // not put up over the player.
    manager.setStreamVolume(AudioManager.STREAM_MUSIC, steps, 0);
  }

  @Nullable
  private AudioManager audioManager() {
    final Object service = context.getSystemService(Context.AUDIO_SERVICE);
    return service instanceof AudioManager manager ? manager : null;
  }

  /**
   * Sets how fast it plays, as a multiple of the normal speed.
   */
  @NonNull
  public PlaybackOutcome setPlaybackSpeed(float speed) {
    player.setPlaybackSpeed(speed);
    return PlaybackOutcome.OK;
  }

  /**
   * Stops playing and remembers where the user was.
   *
   * <p>The resolve that is in flight is abandoned, so a track that was still being
   * looked up does not start playing after the user pressed stop. The player is
   * emptied, so nothing of the track that was playing is left behind.
   */
  @NonNull
  public PlaybackOutcome stop() {    resolveGeneration++;
    writePosition();
    bookmarks.flush();
    stopHeartbeat();
    emptyPlayer();
    resolving = false;
    failed = false;
    setStatus(PlayerStatus.IDLE);
    return PlaybackOutcome.OK;
  }

  /**
   * Tries the track that is playing again.
   *
   * <p>It is a new attempt at the same track, so the counters of how many attempts
   * it has had start again. A track that cannot be played is not tried for ever:
   * the attempt counter is what stops it.
   */
  @NonNull
  public PlaybackOutcome retry() {
    if (!ensureQueueHasTracks()) return PlaybackOutcome.NO_MEDIA;
    final PlayerTrackRow row = trackOfCurrent();
    if (row == null) return PlaybackOutcome.NO_MEDIA;
    // The track was asked for by name, so it is worth another try even if it was
    // given up on before.
    gaveUpTracks.remove(row.id);
    loadCurrent(bookmarkOf(row.id), true);
    return PlaybackOutcome.OK;
  }

  /**
   * Called by the engine when a track reaches its end.
   */
  public void onTrackEnded() {
    // When the mode is one the player repeats the track on its own, so the end
    // is not ours to act on, and the track is not finished: the viewer is still
    // on it.
    if (repeat == RepeatMode.ONE) return;
    // The track that ended is the one the player was holding, not the one the
    // director has moved on to. An end that belongs to a media that was replaced
    // is ignored altogether: the player holds nothing, so no track finished.
    final long ended = playerTrackId;
    if (ended < 0L) return;
    library.markCompleted(ended, true);
    library.setPlayedAt(ended, System.currentTimeMillis());
    next();
  }

  /**
   * Called regularly while something is playing, to remember where the user is.
   */
  private void writePosition() {
    // The position is only read while the track is the one the player is holding.
    // While a track is being looked up the player still has the last one, and its
    // position would be written to the wrong row.
    if (!playerHasTrack) return;
    if (status != PlayerStatus.READY && status != PlayerStatus.BUFFERING) return;
    if (!player.facts().isPlaying()) return;
    bookmarks.update(player.facts().positionMs());
  }

  /**
   * Starts remembering where the user is, if it is not already.
   */
  private void startHeartbeat() {
    if (heartbeat != null) return;
    heartbeat = scheduler.every(this::writePosition, HEARTBEAT_MS);
  }

  /**
   * Stops remembering where the user is.
   */
  private void stopHeartbeat() {
    if (heartbeat == null) return;
    heartbeat.cancel();
    heartbeat = null;
  }

  // ---------------------------------------------------------------- choices

  public void setRepeat(@NonNull RepeatMode mode) {
    repeat = mode;
    player.setRepeatOne(mode == RepeatMode.ONE);
    bookmarks.setModes(repeat, shuffled, playMode);
    notifyState();
  }

  /**
   * Turns shuffling on or off.
   *
   * @return whether shuffling is now on
   */
  public boolean toggleShuffle() {
    shuffled = order.toggleShuffle();
    bookmarks.setModes(repeat, shuffled, playMode);
    notifyState();
    return shuffled;
  }

  /**
   * Changes between playing video, playing audio only and leaving it to the source.
   */
  public void setPlayMode(@NonNull PlayMode mode) {
    playMode = mode;
    bookmarks.setModes(repeat, shuffled, playMode);
    notifyState();
    if (trackId >= 0L) loadCurrent(0L);
  }

  @NonNull
  public Overrides overridesOf(long trackId) {
    return library.overridesOf(trackId);
  }

  /**
   * Stores new choices for a track. When the track is the one playing it is loaded
   * again so the change takes effect straight away, from where it was.
   */
  public void updateOverrides(long trackId, @NonNull Overrides overrides) {
    library.updateOverrides(trackId, overrides);
    if (trackId == this.trackId) loadCurrent(bookmarkOf(trackId));
  }

  /**
   * The tracks in the order the user sees them.
   *
   * <p>A track that cannot be played any more is left out, so that it is not
   * offered as something that can be watched.
   */
  @NonNull
  public List<PlayerTrackRow> playOrder() {
    ensureQueueHasTracks();
    final List<PlayerTrackRow> ordered = new ArrayList<>();
    for (final Long id : order.presentationOrder()) {
      final PlayerTrackRow row = library.track(id);
      if (row == null) continue;
      if (!MediaRows.isPlayable(row)) continue;
      ordered.add(row);
    }
    return ordered;
  }

  // ---------------------------------------------------------------- restoring

  /**
   * Reads the stored session and points the player at it without playing anything.
   */
  public void restoreSavedSession() {
    final PlayerSessionRow session = library.loadSession();
    if (session == null) return;

    final List<Long> ids = library.trackIds(session.queueId);
    if (ids.isEmpty()) return;

    this.queueId = session.queueId;
    this.repeat = RepeatMode.fromPersisted(session.repeatMode);
    this.playMode = PlayMode.fromPersisted(session.playMode);
    bookmarks.setModes(repeat, session.shuffled, playMode);

    long start = session.trackId;
    if (!ids.contains(start)) {
      // The track that was playing is gone. The one that took its place in the
      // queue is the nearest thing to it.
      final int nearest = Math.max(0, Math.min(session.ordinal, ids.size() - 1));
      start = ids.get(nearest);
    }
    order.reset(ids, start);
    if (session.shuffled) order.shuffle();
    this.shuffled = order.isShuffled();
    order.setCurrent(start);
    trackId = start;
    setStatus(PlayerStatus.IDLE);
  }

  // ---------------------------------------------------------------- the engine

  /**
   * What the engine tells the director.
   *
   * <p>It is a private class on purpose. The engine's callbacks are the engine's
   * business, and nothing outside the director should be able to pretend that a
   * track failed.
   */
  private final class EngineListener implements PlayerGateway.Listener {

    @Override
    public void onStatus(@NonNull PlayerStatus value) {
      // A failure is followed by the player going idle, because that is what the
      // player does when it cannot play. The failure is the more useful of the two,
      // so it is not thrown away.
      if (value == PlayerStatus.IDLE && failed) return;
      status = value;
      notifyState();
    }

    @Override
    public void onIsPlayingChanged(boolean isPlaying) {
      notifyState();
    }

    @Override
    public void onEnded() {
      onTrackEnded();
    }

    @Override
    public void onError(@NonNull SourceError error) {
      final PlayerTrackRow row = trackOfCurrent();
      if (row == null) {
        setStatus(PlayerStatus.ERROR);
        return;
      }
      handleFailure(row, TrackerCodec.toDescriptor(row), library.overridesOf(row.id), error,
          bookmarkOf(row.id));
    }
  }

  // ---------------------------------------------------------------- internals

  private void loadCurrent(long resumeMs) {
    loadCurrent(resumeMs, true);
  }

  private void loadCurrent(long resumeMs, boolean freshAttempt) {
    loadCurrent(resumeMs, freshAttempt, true);
  }

  /**
   * Gets the player ready for the track that is current, without starting it.
   *
   * <p>This is what a cold start needs. The session says what was playing, but
   * the player holds nothing: the media was never re-loaded, so there is nothing
   * to press play on. The track is put in the player and left there, and the
   * viewer starts it when they are ready.
   *
   * <p>It does not start the media. A cold start binds the session, it does not
   * autoplay.
   */
  @NonNull
  public PlaybackOutcome prepareCurrent() {
    if (!ensureQueueHasTracks()) return PlaybackOutcome.NO_MEDIA;
    final PlayerTrackRow row = trackOfCurrent();
    if (row == null) return PlaybackOutcome.NO_MEDIA;
    // The player may already be holding it, playing in the background. Then
    // there is nothing to prepare, and it must not be started again.
    if (playerHasTrack && playerTrackId == row.id) return PlaybackOutcome.OK;
    loadCurrent(bookmarkOf(row.id), true, false);
    return PlaybackOutcome.OK;
  }

  /**
   * Prepares the current track and starts playing it immediately.
   *
   * <p>If the player is already holding the track, it resumes playback.
   * Otherwise, it loads the track and starts playing once ready.
   */
  @NonNull
  public PlaybackOutcome playCurrent() {
    if (!ensureQueueHasTracks()) return PlaybackOutcome.NO_MEDIA;
    final PlayerTrackRow row = trackOfCurrent();
    if (row == null) return PlaybackOutcome.NO_MEDIA;
    if (playerHasTrack && playerTrackId == row.id) {
      player.resume();
      notifyState();
      return PlaybackOutcome.OK;
    }
    loadCurrent(bookmarkOf(row.id), true, true);
    return PlaybackOutcome.OK;
  }

  /**
   * The track that is playing, or that is being played.
   */
  @Nullable
  public PlayerTrackRow currentTrack() {
    return trackOfCurrent();
  }

  /**
   * Loads the current track.
   *
   * @param freshAttempt whether this is a new attempt at the track. A retry or a
   *     second look at the same track is not a new attempt, and must not have the
   *     attempt counters reset, or a track that cannot be played would be tried
   *     for ever.
   * @param startPlaying whether the media starts moving at once. A track that is
   *     being made ready sits in the player without moving, so the viewer can
   *     start it when they are ready.
   */
  private void loadCurrent(long resumeMs, boolean freshAttempt, boolean startPlaying) {
    final PlayerTrackRow row = trackOfCurrent();
    if (row == null) {
      setStatus(PlayerStatus.IDLE);
      return;
    }
    if (freshAttempt) {
      transientRetries = 0;
      reresolveAttempted = false;
      gaveUpTrackId = -1L;
    }
    trackId = row.id;
    failed = false;
    resolving = true;
    volatilePayload = false;
    lastError = null;
    providerName = "";
    invalidateSummaryBase();
    // The position lives in the player, so it is written down before the player is
    // emptied. Otherwise the point the viewer reached is thrown away.
    writePosition();
    bookmarks.setCurrent(queueId, row.id, row.ordinal);
    emptyPlayer();
    notifyTrackChanged(row);
    setStatus(PlayerStatus.BUFFERING);

    final Descriptor descriptor = TrackerCodec.toDescriptor(row);
    final Overrides overrides = library.overridesOf(row.id);
    final int generation = ++resolveGeneration;
    resolver.resolve(context, descriptor, overrides, playMode, quality.get(),
        new SourceResolver.Callback() {
          @Override
          public void onReady(@NonNull MaterializedSource source) {
            if (generation != resolveGeneration) return;
            // The place the item came from names itself in the media metadata, and
            // only the resolved source knows it.
            final CharSequence artist = source.metadata().artist;
            providerName = artist == null ? "" : artist.toString().trim();
            invalidateSummaryBase();
            // A local file has no poster anywhere, so the source makes one from
            // the media itself. It is written down, so the notification and the
            // player screen both have it from then on.
            final android.net.Uri picture = source.metadata().artworkUri;
            if (picture != null && !picture.toString().trim().isEmpty()) {
              library.refreshArtwork(row.id, picture.toString());
              invalidateSummaryBase();
            }
            // The lookup also found what the item is called, and for a link shared
            // from another app it is the only thing that knows. The row is what the
            // title bar is built from, so the name is written there; a track that
            // already has one keeps it.
            PlayerTrackRow described = row;
            final CharSequence foundTitle = source.metadata().title;
            if (foundTitle != null
                && library.refreshTitleIfEmpty(row.id, foundTitle.toString())) {
              invalidateSummaryBase();
              final PlayerTrackRow refreshed = library.track(row.id);
              if (refreshed != null) {
                described = refreshed;
                // The screen is already up and showing no name at all.
                notifyTrackChanged(described);
              }
            }
            // Whether the links in this source can go stale. A source whose links
            // cannot go stale is not worth asking for a second time.
            volatilePayload = source.isVolatilePayload();
            // The subtitles the source found are written down, so they can be
            // offered again and chosen from after a restart.
            rememberSubtitles(row.id, source.subtitles());
            player.applyTrackSelection(overrides.audioTrackPreference(),
                playMode.isAudioOnly());
            player.setRepeatOne(repeat == RepeatMode.ONE);
            player.load(source, resumeMs, startPlaying);
            // The player is holding the track from this moment. A picture that
            // arrives while this method is still running belongs to the item the
            // player holds, and is put on it so the notification has it on the
            // first play rather than only on the second.
            playerHasTrack = true;
            playerTrackId = row.id;
            askForArtwork(row, generation);
            gaveUpTracks.remove(row.id);
            resolving = false;
            startHeartbeat();
            notifyPlaybackStarted(described);
          }

          @Override
          public void onFailed(@NonNull SourceError error) {
            if (generation != resolveGeneration) return;
            resolving = false;
            handleFailure(row, descriptor, overrides, error, resumeMs);
          }
        });
  }

  /**
   * Empties the player of whatever it is playing.
   *
   * <p>The media that was playing stops at once and the player holds nothing: no
   * picture, no audio, no position and no length. Everything the screen reads comes
   * from the engine, so a player that still holds the old media would put the old
   * track's numbers under the new track's title.
   */
  private void emptyPlayer() {
    playerHasTrack = false;
    playerTrackId = -1L;
    player.clear();
  }

  /**
   * Writes down the subtitles a source found, if they are not the ones already
   * written down.
   *
   * <p>Without this the subtitles play but cannot be chosen, because the list the
   * choices are read from is always empty.
   */
  private void rememberSubtitles(long trackId, @NonNull List<MediaSubtitle> found) {
    if (library.builtInSubtitlesOf(trackId).equals(found)) return;
    library.setBuiltInSubtitles(trackId, found);
  }

  private void handleFailure(@NonNull PlayerTrackRow row,
                             @NonNull Descriptor descriptor,
                             @NonNull Overrides overrides,
                             @NonNull SourceError error,
                             long resumeMs) {
    // A track that has already been given up on is not reported again. The player
    // keeps complaining about it for a moment after it has been left behind.
    if (gaveUpTrackId == row.id) return;
    if (error.needsReresolve() && volatilePayload && !reresolveAttempted) {
      // The links in this source go stale, so they are worth asking for once more.
      // Once is enough: if the fresh link fails the same way, the source is gone.
      reresolveAttempted = true;
      resolver.invalidate(descriptor);
      loadCurrent(resumeMs, false);
      return;
    }
    if (error.isRetryable() && transientRetries < MAX_TRANSIENT_RETRIES) {
      transientRetries++;
      final int attempt = transientRetries;
      final int generation = resolveGeneration;
      final long failedTrackId = row.id;
      scheduler.executeDelayed(() -> {
        // Only try again if the same track is still the one that failed. A track
        // that has been left behind must not be brought back.
        if (generation != resolveGeneration) return;
        if (failedTrackId != trackId) return;
        loadCurrent(resumeMs, false);
      }, RETRY_DELAY_MS * attempt);
      return;
    }
    failed = true;
    gaveUpTrackId = row.id;
    gaveUpTracks.add(row.id);
    lastError = error;
    setStatus(PlayerStatus.ERROR);
    notifyTrackError(row, error);
    // The queue does NOT move on by itself. A viewer who was watching something
    // and has it fail under them should be told what happened and given the
    // choice, not have a different track start on them. Next, previous and retry
    // are still one press away, and the screen offers them.
  }

  /**
   * Whether the queue has a track to move on to.
   *
   * <p>Asked by the screen before it offers a countdown to the next track: a
   * countdown that ends in nothing is worse than no countdown. It changes
   * nothing, so asking is free.
   */
  public boolean hasNext() {
    if (order.isEmpty()) return false;
    return nextIndexSkippingGaveUp(false) >= 0;
  }

  /**
   * Where the current track was left, so that a reload picks up from there.
   */
  private long bookmarkOf(long id) {
    return bookmarks.positionOf(id);
  }

  /**
   * Where a track should pick up from.
   *
   * <p>The player knows where the track is right now; the bookmark is written
   * every few seconds, so for the track the player is holding it can be seconds
   * behind. A reopen that lands behind where the viewer left loses their place.
   * A track the player does not hold has no live position, and its bookmark is
   * the only answer there is.
   */
  private long positionToResume(long id) {
    if (playerHasTrack && playerTrackId == id) return player.facts().positionMs();
    return bookmarks.positionOf(id);
  }

  @Nullable
  private PlayerTrackRow trackOfCurrent() {
    final long id = order.currentId();
    if (id < 0L) return null;
    return library.track(id);
  }

  /**
   * Brings the order back in line with the queue, which may have changed while it was
   * playing.
   *
   * @return whether there is still anything to play
   */
  private boolean ensureQueueHasTracks() {
    if (queueId < 0L) return false;
    final List<Long> ids = library.trackIds(queueId);
    order.resync(ids);
    if (order.isEmpty()) {
      stop();
      return false;
    }
    return true;
  }

  private void setStatus(@NonNull PlayerStatus value) {
    status = value;
    notifyState();
  }

  private void notifyState() {
    final DirectorState state = state();
    for (final Listener listener : new ArrayList<>(listeners)) {
      listener.onStateChanged(state);
    }
  }

  private void notifyTrackChanged(@Nullable PlayerTrackRow row) {
    for (final Listener listener : new ArrayList<>(listeners)) {
      listener.onTrackChanged(row);
    }
  }

  private void notifyPlaybackStarted(@NonNull PlayerTrackRow row) {
    for (final Listener listener : new ArrayList<>(listeners)) {
      listener.onPlaybackStarted(row);
    }
  }

  private void notifyArtworkChanged(long trackId) {
    for (final Listener listener : new ArrayList<>(listeners)) {
      listener.onArtworkChanged(trackId);
    }
  }

  private void notifyTrackError(@NonNull PlayerTrackRow row,
                                @NonNull SourceError error) {
    for (final Listener listener : new ArrayList<>(listeners)) {
      listener.onTrackError(row, error);
    }
  }
}
