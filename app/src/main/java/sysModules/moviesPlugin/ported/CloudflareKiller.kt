package sysModules.moviesPlugin.ported

import android.webkit.CookieManager
import androidx.annotation.AnyThread
import com.lagradost.nicehttp.Requests.Companion.await
import com.lagradost.nicehttp.cookies
import com.nextgen.movieplugin.app
import com.nextgen.movieplugin.mvvm.debugWarning
import com.nextgen.movieplugin.mvvm.safe
import com.nextgen.movieplugin.network.WebViewResolver
import coreUtils.library.process.LoggerUtils
import kotlinx.coroutines.runBlocking
import okhttp3.Headers
import okhttp3.Headers.Companion.toHeaders
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import java.net.URI

/**
 * An OkHttp interceptor that automatically handles Cloudflare protection
 * challenges by solving them using a WebView. This interceptor detects
 * Cloudflare challenge responses (identified by server headers and status
 * codes), spawns a WebView to solve the challenge, and extracts the
 * resulting cookies for subsequent requests.
 *
 * <p><strong>Core features:</strong>
 * <ul>
 * <li>Detects Cloudflare challenge responses (Server: cloudflare, 403/503).</li>
 * <li>Uses a WebView to solve the challenge interactively.</li>
 * <li>Parses and saves cookies from the WebView for future requests.</li>
 * <li>Retries requests with saved cookies after successful challenge solving.</li>
 * <li>Thread-safe with {@code @AnyThread} annotation.</li>
 * </ul>
 *
 * <p>The interceptor is designed to be thread-safe and can be used in any
 * threading context. It clears all cookies on initialization to ensure a
 * clean state for challenge solving.
 *
 * <p><strong>Usage:</strong>
 * <pre>
 * val client = OkHttpClient.Builder()
 *     .addInterceptor(CloudflareKiller())
 *     .build()
 * </pre>
 *
 * @see Interceptor
 * @see WebViewResolver
 */
@AnyThread
class CloudflareKiller : Interceptor {

  companion object {
    val logger = LoggerUtils.from(CloudflareKiller::class.java)
    private val ERROR_CODES = listOf(403, 503)
    private val CLOUDFLARE_SERVERS = listOf("cloudflare-nginx", "cloudflare")

    /**
     * Parses a cookie string into a map of name-value pairs. The cookie string
     * is typically obtained from a CookieManager or a "Set-Cookie" header, and
     * contains semicolon-separated key-value pairs with optional attributes.
     *
     * <p>This method splits the cookie string on semicolons, extracts key-value
     * pairs from each part (ignoring attributes like "Secure", "HttpOnly", and
     * "Path"), and returns a map of trimmed, non-empty key-value pairs.
     *
     * @param cookie The cookie string to parse.
     * @return A map of cookie name-value pairs with non-empty keys and values.
     */
    fun parseCookieMap(cookie: String): Map<String, String> {
      return cookie.split(";").associate {
        val split = it.split("=")
        (split.getOrNull(0)?.trim() ?: "") to (split.getOrNull(1)?.trim() ?: "")
      }.filter { it.key.isNotBlank() && it.value.isNotBlank() }
    }

    /**
     * Builds HTTP headers by combining a base header map with cookie headers.
     * If cookies are provided, they are formatted as a single "Cookie" header
     * string with semicolon-separated name-value pairs, then merged with the
     * base headers. The result is returned as an OkHttp Headers object.
     *
     * @param headers The base headers to include.
     * @param cookie  The cookie name-value pairs to format as a cookie header.
     * @return A Headers object containing all headers with the cookie header
     *         included if cookies were provided.
     */
    private fun buildHeaders(
      headers: Map<String, String>,
      cookie: Map<String, String>
    ): Headers {
      val cookieMap =
        if (cookie.isNotEmpty()) mapOf(
          "Cookie" to cookie.entries.joinToString(" ") {
            "${it.key}=${it.value};"
          }) else mapOf()
      val tempHeaders = (headers + cookieMap)
      return tempHeaders.toHeaders()
    }
  }

  /**
   * Initializes the Cloudflare interceptor by clearing all cookies from the
   * system's CookieManager. This ensures that no stale cookies interfere
   * with the Cloudflare challenge-solving process and that fresh cookies
   * are obtained when needed.
   */
  init {
    safe {
      CookieManager.getInstance().removeAllCookies(null)
    }
  }

  /**
   * A mutable map that stores parsed cookies for each host. This map is used
   * to persist cookies obtained from WebView during Cloudflare challenge
   * solving, allowing subsequent requests to the same host to use the saved
   * cookies without re-solving the challenge.
   *
   * <p>Keys are host names (e.g., "example.com"), and values are maps of
   * cookie name-value pairs parsed from the cookie string.
   */
  val savedCookies: MutableMap<String, Map<String, String>> = mutableMapOf()

  /**
   * Builds and returns headers containing cookies for the specified URL.
   * This method combines user-agent headers with the saved cookies for the
   * host extracted from the URL. The resulting headers can be used directly
   * in network requests to maintain session state.
   *
   * @param url The URL to get cookie headers for.
   * @return Headers containing user-agent and cookie headers for the URL's host.
   */
  fun getCookieHeaders(url: String): Headers {
    val userAgentHeaders = WebViewResolver.webViewUserAgent?.let {
      mapOf("user-agent" to it)
    } ?: emptyMap()

    return buildHeaders(
      userAgentHeaders,
      savedCookies[URI(url).host] ?: emptyMap()
    )
  }

  /**
   * Intercepts HTTP requests to bypass Cloudflare protection when present.
   * This method checks if the request host has saved cookies from a previous
   * Cloudflare challenge solution. If not, it makes the request and checks
   * for Cloudflare challenge indicators in the response.
   *
   * <p><strong>Flow:</strong>
   * <ol>
   * <li>If saved cookies exist for the host, proceed with them.</li>
   * <li>If no cookies exist, proceed with the request normally.</li>
   * <li>If the response indicates a Cloudflare challenge (specific server
   *     header and error code), close the response and attempt to bypass
   *     using a WebView.</li>
   * <li>If bypass succeeds, return the new response.</li>
   * <li>If all attempts fail, log a warning and proceed with the original request.</li>
   * </ol>
   *
   * @param chain The OkHttp interceptor chain.
   * @return The HTTP response after attempting to bypass Cloudflare.
   */
  override fun intercept(chain: Interceptor.Chain): Response = runBlocking {
    val request = chain.request()

    when (val cookies = savedCookies[request.url.host]) {
      null -> {
        val response = chain.proceed(request)
        if (!(response.header("Server") in
              CLOUDFLARE_SERVERS && response.code in ERROR_CODES)
        ) {
          return@runBlocking response
        } else {
          response.close()
          bypassCloudflare(request)?.let {
            logger.debug("Succeeded bypassing cloudflare: ${request.url}")
            return@runBlocking it
          }
        }
      }

      else -> {
        return@runBlocking proceed(request, cookies)
      }
    }

    debugWarning({ true }) { "Failed cloudflare at: ${request.url}" }
    return@runBlocking chain.proceed(request)
  }

  /**
   * Retrieves cookies for a given URL from the system's CookieManager.
   * This method safely accesses the cookie manager and returns the cookie
   * string for the specified URL, or null if no cookies are available.
   *
   * <p>This is used to extract cookies set by WebView during Cloudflare
   * challenge solving, which are then stored for subsequent requests.
   *
   * @param url The URL to retrieve cookies for.
   * @return The cookie string for the URL, or null if no cookies exist or
   *         the cookie manager is unavailable.
   */
  private fun getWebViewCookie(url: String): String? {
    return safe {
      CookieManager.getInstance()?.getCookie(url)
    }
  }

  /**
   * Attempts to solve the Cloudflare challenge using saved cookies from
   * the WebView. This method retrieves cookies for the request URL and
   * checks if they contain the Cloudflare clearance cookie.
   *
   * <p>If the clearance cookie is present, the cookies are parsed and
   * saved for future requests to the same host. This allows subsequent
   * requests to bypass Cloudflare without re-solving the challenge.
   *
   * @param request The network request to check cookies for.
   * @return {@code true} if the Cloudflare challenge was solved and
   *         cookies were saved, {@code false} otherwise.
   */
  private fun trySolveWithSavedCookies(request: Request): Boolean {
    return getWebViewCookie(request.url.toString())?.let { cookie ->
      cookie.contains("cf_clearance").also { solved ->
        if (solved) savedCookies[request.url.host] = parseCookieMap(cookie)
      }
    } ?: false
  }

  /**
   * Performs a network request with the provided cookies and headers.
   * This method builds the request headers by combining the original request
   * headers with user agent information and cookies, then executes the request
   * asynchronously using the application's HTTP client.
   *
   * @param request The original network request.
   * @param cookies The cookies to include in the request headers.
   * @return The network response from the server.
   */
  private suspend fun proceed(
    request: Request, cookies: Map<String, String>
  ): Response {
    val userAgentMap = WebViewResolver.getWebViewUserAgent()?.let {
      mapOf("user-agent" to it)
    } ?: emptyMap()

    val headers =
      buildHeaders(request.headers.toMap() +
          userAgentMap, cookies + request.cookies)
    return app.baseClient.newCall(
      request.newBuilder()
        .headers(headers)
        .build()
    ).await()
  }

  /**
   * Attempts to bypass Cloudflare protection by solving the challenge using
   * a WebView. This method first tries to use saved cookies for the request
   * host. If that fails, it launches a WebView to solve the Cloudflare
   * challenge and captures the resulting cookies.
   *
   * <p>The WebViewResolver is configured with broad patterns to intercept
   * all requests during the challenge-solving process. After the challenge
   * is solved, the saved cookies are retrieved and used for the actual request.
   *
   * @param request The original network request.
   * @return The network response after bypassing Cloudflare, or null if the
   *         bypass fails.
   */
  private suspend fun bypassCloudflare(request: Request): Response? {
    val url = request.url.toString()

    if (!trySolveWithSavedCookies(request)) {
      logger.debug("Loading webview to solve cloudflare for ${request.url}")
      WebViewResolver(
        Regex(".^"),
        userAgent = null,
        useOkhttp = false,
        additionalUrls = listOf(Regex("."))
      ).resolveUsingWebView(url) {
        trySolveWithSavedCookies(request)
      }
    }

    val cookies = savedCookies[request.url.host] ?: return null
    return proceed(request, cookies)
  }
}
