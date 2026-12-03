package sysModules.moviesPlugin.cinestream

import android.util.Log
import com.nextgen.movieplugin.SubtitleFile
import com.nextgen.movieplugin.utils.ExtractorLink
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sysModules.moviesPlugin.metadata.MovieMediaType
import sysModules.moviesPlugin.metadata.MovieMetadata

/**
 * Java-callable entry point to [CineStreamResolver].
 *
 * <p>[CineStreamResolver] exposes `suspend` functions, which Java cannot call
 * directly — it would have to build a `Continuation` by hand. Rather than push
 * that ceremony into every call site, or duplicate the resolution sequence in
 * Java, this bridge owns a [CoroutineScope] and reports results through
 * callbacks that run on the main thread.
 *
 * <p><strong>Lifecycle:</strong> callers hold a [Request] and call
 * [Request.cancel] when they go away. The work is otherwise fire-and-forget; the
 * scope is tied to the request rather than to a global so a closed screen cannot
 * be leaked by a slow provider.
 *
 * <p><strong>Ordering:</strong> links and subtitles are delivered on the main
 * thread as they arrive, so a caller can show them progressively. [onComplete]
 * fires exactly once after the last one, whether the run succeeded or not.
 */
object CineStreamBridge {

    private const val TAG = "CineStreamBridge"

    /**
     * Collects sources for one title and hands them back as they arrive.
     *
     * <p>Every method is invoked on the main thread.
     */
    interface Listener {
        /** A playable stream was found. Called zero or more times. */
        fun onLink(link: ExtractorLink)

        /** A subtitle track was found. Called zero or more times. */
        fun onSubtitle(subtitle: SubtitleFile)

        /**
         * The title's artwork, once its metadata is known.
         *
         * <p>Called once per request, before any link, because the metadata is
         * read before the providers run. Raw-URL items carry no NewPipe
         * thumbnails, so without this the media notification has no image to
         * show and falls back to the app icon.
         *
         * @param posterUrl A poster image URL, or null when the title has none.
         */
        fun onArtwork(posterUrl: String?)

        /**
         * Resolution finished.
         *
         * @param links    Every link found, in arrival order.
         * @param failure  Why resolution produced nothing, or null when it
         *   produced at least one link.
         */
        fun onComplete(links: List<ExtractorLink>, failure: String?)
    }

    /**
     * One in-flight resolution.
     *
     * <p>Cancel is idempotent and safe from any thread. Cancelling does not stop
     * a provider that ignores coroutine cancellation — a provider already inside
     * a blocking HTTP call will finish first — but it does stop the remaining
     * providers and suppresses all callbacks, which is what callers actually
     * need when a screen closes mid-search.
     */
    class Request internal constructor(
        private val scope: CoroutineScope,
        private val cancelled: java.util.concurrent.atomic.AtomicBoolean,
    ) {
        /** True once [cancel] has been called. */
        val isCancelled: Boolean get() = cancelled.get()

        /**
         * Abandons this resolution.
         *
         * <p>No further listener callbacks will be delivered after this returns.
         */
        fun cancel() {
            if (cancelled.compareAndSet(false, true)) scope.cancel()
        }
    }

    /**
     * Starts resolving sources for a film.
     *
     * @param tmdbId    TMDB id of the title.
     * @param mediaType Whether it is a film or a series.
     * @param listener  Receives links, subtitles and completion on the main thread.
     * @return A handle to cancel the request.
     */
    @JvmStatic
    fun resolveMovie(
        tmdbId: Int,
        mediaType: MovieMediaType,
        listener: Listener,
    ): Request {
        val cancelled = java.util.concurrent.atomic.AtomicBoolean(false)
        val scope = newScope()
        launchResolve(scope, cancelled, tmdbId, mediaType, null, null, false, listener)
        return Request(scope, cancelled)
    }

    /**
     * Starts resolving sources for one episode of a series.
     *
     * @param tmdbId    TMDB id of the series.
     * @param mediaType The series' type.
     * @param season    Season number, 1-based.
     * @param episode   Episode number, 1-based.
     * @param listener  Receives links, subtitles and completion on the main thread.
     * @return A handle to cancel the request.
     */
    @JvmStatic
    fun resolveEpisode(
        tmdbId: Int,
        mediaType: MovieMediaType,
        season: Int,
        episode: Int,
        listener: Listener,
    ): Request {
        val cancelled = java.util.concurrent.atomic.AtomicBoolean(false)
        val scope = newScope()
        launchResolve(scope, cancelled, tmdbId, mediaType, season, episode, false, listener)
        return Request(scope, cancelled)
    }

    /**
     * Starts resolving sources for an anime.
     *
     * <p>Routes to the anime provider set rather than the standard one, which
     * matches on native titles and the MAL/AniList/Kitsu crosswalk.
     *
     * @param tmdbId    TMDB id of the title.
     * @param mediaType Whether it is a film or a series.
     * @param season    Season number for a series, or null for a film.
     * @param episode   Episode number for a series, or null for a film.
     * @param listener  Receives links, subtitles and completion on the main thread.
     * @return A handle to cancel the request.
     */
    @JvmStatic
    fun resolveAnime(
        tmdbId: Int,
        mediaType: MovieMediaType,
        season: Int?,
        episode: Int?,
        listener: Listener,
    ): Request {
        val cancelled = java.util.concurrent.atomic.AtomicBoolean(false)
        val scope = newScope()
        launchResolve(scope, cancelled, tmdbId, mediaType, season, episode, true, listener)
        return Request(scope, cancelled)
    }

    /**
     * Resolves sources for a film or a single episode, choosing the provider set
     * automatically.
     *
     * <p>Routed to the anime providers when the title is an anime. The caller only
     * knows the TMDB id and cannot cheaply tell, and the two provider sets differ
     * enough that guessing wrong returns nothing useful: the anime providers match
     * on native titles and the MAL/AniList/Kitsu crosswalk.
     *
     * <p>The anime decision costs one cached metadata lookup. [MovieMetadata]
     * memoises detail lookups, so on a repeat visit this reads local state rather
     * than the network.
     *
     * @param tmdbId    TMDB id of the title.
     * @param mediaType Whether it is a film or a series.
     * @param season    Season number, or 0 for a film.
     * @param episode   Episode number, or 0 for a film.
     * @param listener  Receives links, subtitles and completion on the main thread.
     * @return A handle to cancel the request.
     */
    @JvmStatic
    fun resolveEpisodeOrMovie(
        tmdbId: Int,
        mediaType: MovieMediaType,
        season: Int,
        episode: Int,
        listener: Listener,
    ): Request {
        val cancelled = java.util.concurrent.atomic.AtomicBoolean(false)
        val scope = newScope()
        val request = Request(scope, cancelled)
        scope.launch {
            // getDetail is @WorkerThread and blocking, so it must not run on the
            // main thread this scope resumes on.
            val isAnime = try {
                withContext(Dispatchers.IO) {
                    MovieMetadata().getDetail(tmdbId, mediaType).isAnime
                }
            } catch (error: Throwable) {
                Log.w(TAG, "Anime lookup failed for tmdb=$tmdbId; using standard providers")
                false
            }
            // The lookup can outlive the screen, and the caller holds a Request
            // covering the whole operation, so check before doing real work.
            if (cancelled.get()) return@launch
            launchResolve(
                scope, cancelled, tmdbId, mediaType,
                season.takeIf { it > 0 }, episode.takeIf { it > 0 }, isAnime, listener,
            )
        }
        return request
    }

    /**
     * A main-thread scope whose children cannot cancel one another.
     *
     * <p>SupervisorJob is load-bearing: with a plain Job, one provider throwing
     * would cancel every sibling, so a single broken extractor would silently
     * end the whole search. Main dispatcher because every listener callback
     * touches views.
     */
    private fun newScope(): CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /**
     * Runs the providers and reports through [listener], all within [scope].
     *
     * <p>Separate from the public entry points so that a caller which needs work
     * done before dispatching — the anime lookup — can run it in the same scope,
     * keeping one cancel token covering the entire operation.
     */
    private fun launchResolve(
        scope: CoroutineScope,
        cancelled: java.util.concurrent.atomic.AtomicBoolean,
        tmdbId: Int,
        mediaType: MovieMediaType,
        season: Int?,
        episode: Int?,
        anime: Boolean,
        listener: Listener,
    ) {
        scope.launch {
            // invokeAllSources drives providers concurrently, so onLink/onSubtitle
            // arrive from several threads at once. These were plain ArrayLists, so a
            // simultaneous add corrupted the backing array and links could be
            // silently lost from the source list the user sees.
            val links = java.util.Collections.synchronizedList(mutableListOf<ExtractorLink>())
            val subtitles = java.util.Collections.synchronizedList(mutableListOf<SubtitleFile>())

            // The launch body runs on Main.immediate, but that only sets the thread
            // for the body itself. resolve() switches to Dispatchers.IO internally,
            // and every callback below is invoked from inside it - so listener calls
            // were reaching the UI on a background thread. Each one is posted back to
            // Main here. Post order is preserved, so onComplete still arrives after
            // the onLink calls that preceded it.
            fun onMain(block: () -> Unit) = scope.launch { block() }

            fun fail(reason: String) {
                if (cancelled.get()) return
                Log.w(TAG, "No sources for tmdb=$tmdbId s=$season e=$episode: $reason")
                onMain { listener.onComplete(emptyList(), reason) }
            }

            try {
                if (anime) {
                    CineStreamResolver.resolveAnime(
                        tmdbId, mediaType, season, episode,
                        onArtwork = { poster ->
                            if (!cancelled.get()) onMain { listener.onArtwork(poster) }
                        },
                        onLink = { link ->
                            links += link
                            if (!cancelled.get()) onMain { listener.onLink(link) }
                        },
                        onSubtitle = { subtitle ->
                            subtitles += subtitle
                            if (!cancelled.get()) onMain { listener.onSubtitle(subtitle) }
                        },
                    )
                } else {
                    CineStreamResolver.resolve(
                        tmdbId, mediaType, season, episode,
                        onArtwork = { poster ->
                            if (!cancelled.get()) onMain { listener.onArtwork(poster) }
                        },
                        onLink = { link ->
                            links += link
                            if (!cancelled.get()) onMain { listener.onLink(link) }
                        },
                        onSubtitle = { subtitle ->
                            subtitles += subtitle
                            if (!cancelled.get()) onMain { listener.onSubtitle(subtitle) }
                        },
                    )
                }
            } catch (error: Throwable) {
                // CancellationException is control flow, not a failure: the screen
                // closed while providers were still running.
                if (error is CancellationException) throw error
                fail(error.message ?: error.javaClass.simpleName)
                return@launch
            }

            if (cancelled.get()) return@launch
            // Snapshot under the lists' own lock: providers may still be finishing.
            val foundLinks = synchronized(links) { links.toList() }
            val foundSubtitles = synchronized(subtitles) { subtitles.toList() }
            if (foundLinks.isEmpty()) {
                fail("No provider returned a playable link")
            } else {
                Log.d(TAG, "Resolved ${foundLinks.size} link(s), ${foundSubtitles.size} subtitle(s)")
                listener.onComplete(foundLinks, null)
            }
        }
    }

}
