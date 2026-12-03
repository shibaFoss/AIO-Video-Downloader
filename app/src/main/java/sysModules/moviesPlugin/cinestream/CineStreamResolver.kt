package sysModules.moviesPlugin.cinestream

import android.util.Log
import com.nextgen.movieplugin.utils.ExtractorLink
import com.nextgen.movieplugin.SubtitleFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import sysModules.moviesPlugin.metadata.MovieAnimeIds
import sysModules.moviesPlugin.metadata.MovieDetail
import sysModules.moviesPlugin.metadata.MovieMediaType
import sysModules.moviesPlugin.metadata.MovieMetadata

/**
 * The app-facing entry point for stream and subtitle extraction.
 *
 * <p>This is the only class the rest of the app needs to know about. It owns the
 * sequence that a plain CloudStream plugin got for free from its lifecycle:
 *
 * <ol>
 *   <li>Resolve the title's detail and anime IDs through the metadata cache, so
 *       extraction reuses the identifiers the UI already fetched instead of
 *       looking them up again.</li>
 *   <li>Load the dynamic provider URLs that most providers are configured from.</li>
 *   <li>Map the result onto [AllLoadLinksData] and dispatch the provider list.</li>
 * </ol>
 *
 * <p>Results are reported through callbacks rather than returned as a list
 * because each provider streams links as it finds them and the caller wants to
 * show them progressively. Both callbacks may be invoked from a background
 * thread; dispatch to the main thread if the UI is involved.
 */
object CineStreamResolver {

    private const val TAG = "CineStreamResolver"

    /**
     * Shared metadata reader.
     *
     * [MovieMetadata] is not a singleton — the app gives each owner its own
     * instance, matching MoviesViewModel. One instance is enough here because
     * every tier it reads (ObjectBox, PocketBase, network) is global, so the
     * instance itself holds only configuration.
     */
    private val metadata = MovieMetadata()

    /**
     * Extracts every enabled standard (film and series) provider.
     *
     * @param tmdbId The TMDB identifier of the title.
     * @param mediaType Whether the title is a film or a series.
     * @param season Season number for a series, or null for a film.
     * @param episode Episode number for a series, or null for a film.
     * @param onLink Called for each discovered stream.
     * @param onSubtitle Called for each discovered subtitle track.
     */
    suspend fun resolve(
        tmdbId: Int,
        mediaType: MovieMediaType,
        season: Int? = null,
        episode: Int? = null,
        onLink: (ExtractorLink) -> Unit = {},
        onSubtitle: (SubtitleFile) -> Unit = {},
        onArtwork: (String?) -> Unit = {},
    ) = withContext(Dispatchers.IO) {
        val prepared = prepare(tmdbId, mediaType, season, episode) ?: return@withContext
        onArtwork(prepared.detail.posterUrl.ifBlank { prepared.detail.backdropUrl })
        init()
        CineStreamExtractors.invokeAllSources(prepared.data, onSubtitle, onLink)
    }

    /**
     * Extracts every enabled anime provider.
     *
     * <p>Kept separate from [resolve] because the anime providers match on
     * native titles and crosswalk IDs. Calling it for a non-anime title is
     * wasteful but harmless; the registry's own gates do the real filtering.
     *
     * @param tmdbId The TMDB identifier of the title.
     * @param mediaType Whether the title is a film or a series.
     * @param season Season number for a series, or null for a film.
     * @param episode Episode number for a series, or null for a film.
     * @param onLink Called for each discovered stream.
     * @param onSubtitle Called for each discovered subtitle track.
     */
    suspend fun resolveAnime(
        tmdbId: Int,
        mediaType: MovieMediaType,
        season: Int? = null,
        episode: Int? = null,
        onLink: (ExtractorLink) -> Unit = {},
        onSubtitle: (SubtitleFile) -> Unit = {},
        onArtwork: (String?) -> Unit = {},
    ) = withContext(Dispatchers.IO) {
        val prepared = prepare(tmdbId, mediaType, season, episode) ?: return@withContext
        onArtwork(prepared.detail.posterUrl.ifBlank { prepared.detail.backdropUrl })
        init()
        CineStreamExtractors.invokeAllAnimeSources(prepared.data, onSubtitle, onLink)
    }

    /**
     * Builds the extractors' input from the metadata cache.
     *
     * <p>Fails closed with a null return when the title has no usable detail,
     * because every standard provider keys off the IMDb identifier and running
     * them all against an empty one produces nothing but wasted requests. The
     * caller treats null as "this title cannot be searched" rather than an
     * error, which matches how the rest of the app treats a missing cache row.
     *
     * @return The populated input and the metadata it came from, or null when
     *     the detail is unusable.
     */
    private suspend fun prepare(
        tmdbId: Int,
        mediaType: MovieMediaType,
        season: Int?,
        episode: Int?,
    ): Prepared? {
        if (tmdbId <= 0) return null
        val detail: MovieDetail = metadata.getDetail(tmdbId, mediaType)
        val anime: MovieAnimeIds? =
            if (detail.isAnime) metadata.resolveAnimeIds(detail) else null
        val extras = metadata.extractionExtras(tmdbId, mediaType)
        Log.d(
            TAG,
            "prepare tmdb=$tmdbId type=${mediaType.tmdbValue()} " +
                "season=$season episode=$episode anime=${anime != null}",
        )
        return Prepared(
            data = CineStreamAdapter.toLoadLinksData(detail, anime, season, episode, extras),
            detail = detail,
        )
    }

    /**
     * A resolved title together with the metadata it came from.
     *
     * <p>Returned as a pair because the detail was loaded anyway, and callers need
     * its poster for the media notification. Handing it back costs nothing, where
     * making a caller fetch it again would be a second lookup for data already in
     * memory.
     *
     * @property data The extractors' input for this title.
     * @property detail The full metadata, for anything outside extraction.
     */
    class Prepared(val data: AllLoadLinksData, val detail: MovieDetail)
}
