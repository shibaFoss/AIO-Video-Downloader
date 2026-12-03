package sysModules.moviesPlugin.cinestream

import android.util.Log
import org.json.JSONArray
import sysModules.moviesPlugin.metadata.MovieAnimeIds
import sysModules.moviesPlugin.metadata.MovieDetail

/**
 * Builds the [AllLoadLinksData] that CineStream's extractors are written against
 * from this app's own metadata types.
 *
 * <p>CineStream normally fills this object in its TMDB and Simkl providers. Both
 * of those are gone from the port — this app already resolves every identifier
 * it needs, and duplicating that lookup here would only add a second, staler
 * copy of the same data. This adapter is the replacement seam: it maps
 * [MovieDetail] and [MovieAnimeIds] onto the extractors' expectations, and is the
 * only place that knows how the two models line up.
 *
 * <p>Every provider is dispatched through [ProviderRegistry], so the identifiers
 * that matter most are [AllLoadLinksData.imdbId] and, for anime,
 * [AllLoadLinksData.kitsuId] and [AllLoadLinksData.malId]. Most providers key off
 * the IMDb number; the remainder fall back to title and year.
 */
object CineStreamAdapter {

    private const val TAG = "CineStreamAdapter"

    /**
     * ISO 3166-1 codes whose film industries the app treats as "Asian" for
     * provider gating. TMDB splits Asia across many codes with no region tag, so
     * the list is enumerated rather than inferred.
     *
     * <p>This drives one provider ([Kisskh](ProviderRegistry.kt)), which only
     * makes sense for Asian releases. A missing country therefore costs that
     * provider rather than breaking anything else.
     */
    private val ASIAN_COUNTRIES = setOf(
        "AE", "AF", "BD", "BH", "BN", "BT", "CN", "GE", "HK", "ID", "IL", "IN",
        "IQ", "IR", "JO", "JP", "KG", "KH", "KP", "KR", "KW", "LA", "LB", "LK",
        "MM", "MN", "MO", "MV", "MY", "NP", "OM", "PH", "PK", "PS", "QA", "SA",
        "SG", "SY", "TH", "TJ", "TL", "TM", "TR", "TW", "UZ", "VN", "YE",
    )

    /**
     * Languages that imply an Asian release when TMDB reports no origin country.
     *
     * <p>Series payloads carry `origin_country` but films often carry only
     * `production_countries`; either can be empty, while `original_language` is
     * present on both. Treating a known language as a weak signal keeps
     * [isAsianFor] from defaulting to false for titles with a sparse payload.
     */
    private val ASIAN_LANGUAGES = setOf(
        "ar", "bn", "fa", "he", "hi", "id", "ja", "ka", "kk", "km", "ko", "lo",
        "ml", "mn", "mr", "ms", "my", "ne", "pa", "ru", "si", "ta", "te", "th",
        "tr", "ur", "uz", "vi", "zh",
    )

    /**
     * Converts a metadata detail plus its anime crosswalk into the extractors'
     * input object.
     *
     * <p>Season and episode are passed separately because they describe the
     * viewer's position in a series rather than the title itself. Both must be
     * null for a film; the registry's series providers are only reached when the
     * caller asks for them.
     *
     * @param detail The title's detail. Must not be null.
     * @param anime The title's anime IDs, or null when it is not an anime. Pass
     *     null rather than an empty crosswalk so the anime providers are skipped
     *     by identity rather than by a failed lookup.
     * @param season Season number for series, or null for a film.
     * @param episode Episode number for series, or null for a film.
     * @param extras Raw TMDB fields from
     *     [sysModules.moviesPlugin.metadata.MovieMetadata.extractionExtras], or
     *     null when unavailable. Used only for market and genre gating.
     * @return A populated [AllLoadLinksData]. Never null and never throws.
     */
    fun toLoadLinksData(
        detail: MovieDetail,
        anime: MovieAnimeIds?,
        season: Int?,
        episode: Int?,
        extras: org.json.JSONObject? = null,
    ): AllLoadLinksData {
        val originalTitle = extras?.optString("originalTitle", "")?.trim().orEmpty()
        val language = extras?.optString("originalLanguage", "")?.trim()?.lowercase().orEmpty()
        val countries = extras?.optJSONArray("originCountries")

        return AllLoadLinksData(
            title = detail.title.ifBlank { null },
            imdbId = detail.imdbId.ifBlank { null },
            tmdbId = detail.tmdbId.takeIf { it > 0 },
            anilistId = anime?.anilistId?.takeIf { it > 0 },
            malId = anime?.malId?.takeIf { it > 0 },
            kitsuId = anime?.kitsuId?.ifBlank { null },
            year = detail.year.takeIf { it > 0 },
            // TMDB reports a film's release year and a series' first-air year in
            // the same field, so the one number covers both meanings here.
            airedYear = detail.year.takeIf { it > 0 },
            season = season,
            episode = episode,
            isAnime = detail.isAnime,
            isBollywood = isBollywoodFor(countries),
            isAsian = isAsianFor(countries, language),
            isCartoon = isCartoonFor(detail),
            // Several anime providers match on the native title, which TMDB
            // carries separately from the English one. Falling back to the
            // display title keeps them searchable either way.
            originalTitle = originalTitle.ifBlank { null },
            imdbTitle = detail.title.ifBlank { null },
            imdbSeason = season,
            imdbEpisode = episode,
            imdbYear = detail.year.takeIf { it > 0 },
        )
    }

    /**
     * Whether the title is an Indian production.
     *
     * <p>Gates four providers positively (RogMovies, TopMovies) and four
     * negatively (VegaMovies, MoviesMod, UHDMovies, Hindmoviez), so an incorrect
     * value both hides working providers and invokes providers with the wrong
     * catalogue.
     */
    private fun isBollywoodFor(countries: JSONArray?): Boolean {
        if (countries == null) return false
        for (i in 0 until countries.length()) {
            if (countries.optString(i, "").equals("IN", ignoreCase = true)) return true
        }
        return false
    }

    /**
     * Whether the title is an Asian production.
     *
     * <p>An origin country is authoritative. A recognised original language is
     * accepted as a fallback for the sparse-payload case documented on
     * [ASIAN_LANGUAGES].
     */
    private fun isAsianFor(countries: JSONArray?, language: String): Boolean {
        if (countries != null) {
            for (i in 0 until countries.length()) {
                val code = countries.optString(i, "").uppercase()
                if (code in ASIAN_COUNTRIES) return true
            }
        }
        return language.isNotEmpty() && language in ASIAN_LANGUAGES
    }

    /**
     * Whether the title is animation, regardless of country.
     *
     * <p>Separate from [MovieDetail.isAnime], which requires animation *and* an
     * East Asian language. Animesalt and Toonstream serve Western and Indian
     * animation too, so widening the gate to animation alone reaches more
     * titles without pulling in live-action results.
     */
    private fun isCartoonFor(detail: MovieDetail): Boolean =
        detail.genres.any { it.isAnimation() }
}
