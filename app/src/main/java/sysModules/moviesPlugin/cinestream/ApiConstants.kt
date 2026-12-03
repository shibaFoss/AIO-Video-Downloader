package sysModules.moviesPlugin.cinestream

import android.content.Context
import android.util.Log
import com.nextgen.movieplugin.app
import com.nextgen.movieplugin.getContext
import org.json.JSONObject

// ── 1. Static APIs ──────────────────────────────────────────
const val tokyoInsiderAPI = "https://www.tokyoinsider.com"
const val WYZIESubsAPI = "https://sub.wyzie.io"
const val allmovielandAPI = "https://allmovieland.one"
const val anizoneAPI = "https://anizone.to"
const val PrimeSrcApi = "https://primesrc.me"
const val asiaflixAPI = "https://asiaflix.net"
const val hexaAPI = "https://theemoviedb.hexa.su"
const val videasyAPI = "https://api.speedracelight.com"
const val vidlinkAPI = "https://vidlink.pro"
const val multiDecryptAPI = "https://enc-dec.app/api"
const val animetoshoAPI = "https://feed.animetosho.xyz"
const val animetoshoBaseAPI = "https://animetosho.xyz"
const val anizipAPI = "https://api.ani.zip"
const val vidzeeApi = "https://player.vidzee.wtf"
const val kissKhAPI = "https://kisskh.nl"
const val vidupAPI = "https://vidup.to"
const val bollywoodAPI = "https://tga-hd.api.hashhackers.com"
const val bollywoodBaseAPI = "https://bollywood.eu.org"
const val akwamAPI = "https://akwam.it"
const val levidiaAPI = "https://www.levidia.ch"
const val showboxAPI = "https://showbox.media"
const val febboxAPI  = "https://www.febbox.com"
const val anikotoAPI = "https://anikototv.to"
const val projectfreetvAPI = "https://projectfreetv.sx"
const val ctgMoviesBaseAPI = "https://ctgmovies.com"
const val vidrockAPI = "https://vidrock.ru"
const val animekizzAPI = "https://animekizz.live"
const val vidfastProApi = "https://vidfast.vc"
const val onetouchtvAPI = "https://api3.devcorp.me"
const val av1encodesAPI = "https://av1encodes.com"
const val peachifyAPI = "https://x.eat-peach.sbs"
const val peachifyBaseAPI = "https://peachify.top"
const val reanimeAPI = "https://reanime.to"
const val animesaltAPI = "https://animesalt.ac"
const val anidbAPI = "https://anidb.app"
const val vaPlayerAPI = "https://streamdata.vaplayer.ru"
const val fshareAPI = "https://fsharetv.cc"
const val vidcoreAPI = "https://vidcore.io"
const val anikageAPI = "https://anikage.cc"
const val meowtvBaseAPI = "https://meowtv.ru"
const val meowtvAPI = "https://api.meowtv.ru"
const val hdGharTvAPI = "https://hdghartv.cc"
const val aninekoAPI = "https://anineko.to"
const val cinejoyAPI = "https://api.shegu.st"
const val cinejoyBaseAPI = "https://cinejoy.to"
const val just4animeAPI = "https://api.just4anime.online/api/v1"
const val just4animeBaseAPI = "https://just4anime.online"
const val torrentioAPI = "https://torrentio.strem.fun/limit=4"
const val torrentsdbAPI = "https://torrentsdb.com/eyJsaW1pdCI6IjMiLCJkZWJyaWRvcHRpb25zIjpbIm5vZG93bmxvYWRsaW5rcyJdfQ=="

// ── 2. Dynamic API Config ────────────────────────────────────
// Loaded once via init() called from CineStream.load()
private var _apiConfig: JSONObject? = null

private const val URLS_SOURCE =
    "https://raw.githubusercontent.com/SaurabhKaperwan/Utils/refs/heads/main/urls.json"

/**
 * Snapshot of [URLS_SOURCE] bundled with the APK.
 *
 * <p>Twenty-one of the twenty-two [api] keys below come from one third-party
 * file on someone else's `main` branch. That branch is a single point of
 * failure for most of this provider set: rename the repo, move the file, or
 * simply be offline and every affected provider returns nothing, silently,
 * because an empty base URL produces an empty result rather than an error.
 *
 * <p>This snapshot is only consulted when the fetch fails, so upstream URL
 * fixes still propagate the moment the file is reachable. Refresh it with
 * `curl -sL <URLS_SOURCE> | jq . > app/src/main/assets/cinestream_urls.json`
 * when providers start failing across the board.
 */
private const val URLS_FALLBACK_ASSET = "cinestream_urls.json"

/** Reads the bundled snapshot, or null when it is missing or unreadable. */
private fun readFallbackUrls(): JSONObject? = runCatching {
    val context = getContext() as? Context ?: return null
    JSONObject(context.assets.open(URLS_FALLBACK_ASSET).bufferedReader().use { it.readText() })
}.getOrNull()

/**
 * True once a fetch has succeeded, so concurrent callers do not all hit the
 * network. Guarded by [_initLock] because several extraction entry points can
 * race on a cold start.
 */
@Volatile
private var _apiConfigLoaded = false

private val _initLock = Any()

/**
 * Fetches the dynamic provider URLs. Upstream called this once from the plugin's
 * own `load()`, but this port has no plugin lifecycle, so
 * [CineStreamResolver] calls it before the first extraction instead.
 *
 * <p><strong>Why failure is retryable:</strong> upstream assigned an empty
 * [JSONObject] on failure while still marking the field non-null, so the
 * `if (_apiConfig != null) return` guard made a single failed request disable
 * every dynamic provider for the rest of the process. A user who opened the app
 * on a train would get no results from roughly 55 of the 63 providers until they
 * force-stopped the app. Here the field stays null on failure, so the next call
 * tries again.
 *
 * <p><strong>Fallback:</strong> when the fetch fails, the bundled
 * [URLS_FALLBACK_ASSET] snapshot is used instead so the providers stay
 * reachable offline. Only when both fail does the field stay null and the next
 * extraction retry. Never throws.
 */
suspend fun init() {
    if (_apiConfigLoaded) return
    // The fetch happens outside the lock: holding a monitor across a suspension
    // point is illegal, and every other caller would block on the network
    // instead of on a parse. A duplicate request is harmless here because the
    // result is idempotent.
    val fetched = runCatching {
        JSONObject(app.get(URLS_SOURCE).text)
    }.getOrElse {
        Log.w("CineStream", "Dynamic URL fetch failed (${it.message}); using bundled snapshot")
        null
    } ?: readFallbackUrls() ?: run {
        Log.e("CineStream", "No dynamic API URLs available; will retry on next extraction")
        return
    }
    synchronized(_initLock) {
        _apiConfig = fetched
        _apiConfigLoaded = true
    }
}

private fun api(key: String) = _apiConfig?.optString(key).orEmpty()

// ── 3. Dynamic APIs ──────────────────────────────────────────
val fourkhdhubAPI get() = api("4khdhub")
val multimoviesAPI get() = api("multimovies")
val bollyflixAPI get() = api("bollyflix")
val movies4uAPI get() = api("movies4u")
val skymoviesAPI get() = api("skymovies")
val hindMoviezAPI get() = api("hindmoviez")
val hdmovie2API get() = api("hdmovie2")
val nfmirrorAPI get() = api("nfmirror")
val moviesdriveAPI get() = api("moviesdrive")
val vegamoviesAPI get() = api("vegamovies")
val rogmoviesAPI get() = api("rogmovies")
val uhdmoviesAPI get() = api("uhdmovies")
val moviesmodAPI get() = api("moviesmod")
val topmoviesAPI get() = api("topmovies")
val toonStreamAPI get() = api("toonstream")
val rtallyAPI get() = api("rtally")
val dudefilmsAPI get() = api("dudefilms")
val m4ufreeAPI get() = api("m4ufree")
val zinkmoviesAPI get() = api("zinkmovies")
val animedaoAPI get() = api("animedao")
val mlsbdAPI get() = api("mlsbd")
val fibwatchBaseUrl get() = api("fibwatch")
