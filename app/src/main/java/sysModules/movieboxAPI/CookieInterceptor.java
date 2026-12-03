package sysModules.movieboxAPI;

import androidx.annotation.NonNull;

import java.io.IOException;
import java.util.List;

import coreUtils.library.process.LoggerUtils;
import okhttp3.Interceptor;
import okhttp3.OkHttpClient.Builder;
import okhttp3.Request;
import okhttp3.Response;

/**
 * OkHttp interceptor that manages session cookies for the MovieBox API client.
 * This interceptor automatically injects stored session cookies into outgoing
 * requests and extracts session cookies from incoming responses, persisting
 * them for future requests.
 *
 * <p><strong>Request handling:</strong> Adds a "Cookie" header with the stored
 * session ID cookie from SharedPreferences to maintain authenticated sessions
 * across app restarts.
 *
 * <p><strong>Response handling:</strong> Extracts the "Set-Cookie" header from
 * responses, finds the session_id cookie, and stores it in SharedPreferences
 * for use in subsequent requests.
 *
 * <p>This interceptor is essential for maintaining user authentication state
 * and should be included in the OkHttpClient used for all MovieBox API calls.
 *
 * @see Interceptor
 * @see PreferencesManager
 * @see Builder#addInterceptor(Interceptor)
 */
public final class CookieInterceptor implements Interceptor {

  private final LoggerUtils logger = LoggerUtils.from(getClass());
  private final PreferencesManager prefs;

  /**
   * Constructs a new CookieInterceptor with the specified PreferencesManager
   * instance. The interceptor uses the preferences to store and retrieve
   * session ID cookies for maintaining authenticated API sessions.
   *
   * <p>This interceptor is typically added to an OkHttpClient instance via
   * {@link Builder#addInterceptor(Interceptor)} to handle
   * session cookie management for all API requests.
   *
   * <p>Session cookies are automatically injected into outgoing requests and
   * extracted from incoming responses, ensuring seamless authentication across
   * app restarts and API calls.
   *
   * @param prefs The PreferencesManager instance providing session cookie
   *              storage and retrieval. Must not be null.
   * @see PreferencesManager#getSessionIdCookie()
   * @see PreferencesManager#setSessionIdCookie(String)
   */
  public CookieInterceptor(PreferencesManager prefs) {
    this.prefs = prefs;
  }

  /**
   * Intercepts HTTP requests and responses to manage session cookies for the
   * MovieBox API. This method performs two main functions:
   *
   * <ol>
   * <li><strong>Request Cookie Injection:</strong> Adds a stored session ID
   *     cookie from SharedPreferences to outgoing requests, maintaining
   *     authenticated sessions across app restarts.</li>
   * <li><strong>Response Cookie Extraction:</strong> Checks response headers
   *     for a "Set-Cookie" header containing a session_id, extracts the cookie
   *     value, and stores it in SharedPreferences for future requests.</li>
   * </ol>
   *
   * <p>If a session cookie is found in the response, only the session_id portion
   * (up to the first semicolon) is stored. This ensures that session attributes
   * (path, domain, expires) are not persisted, only the actual cookie value.
   *
   * @param chain The interceptor chain for proceeding with the request.
   * @return The response from the next interceptor in the chain.
   * @throws IOException If an I/O error occurs during network operations.
   */
  @NonNull
  @Override
  public Response intercept(Chain chain) throws IOException {
    Request.Builder builder = chain.request().newBuilder();

    String savedCookie = prefs.getSessionIdCookie();
    if (!savedCookie.isEmpty()) {
      builder.header("Cookie", savedCookie);
    }

    Response response = chain.proceed(builder.build());

    List<String> cookies = response.headers("Set-Cookie");
    if (!cookies.isEmpty()) {
      String sessionCookie = null;
      for (String cookie : cookies) {
        if (cookie.contains("session_id")) {
          sessionCookie = cookie;
          break;
        }
      }

      if (sessionCookie != null) {
        String cleanCookie = sessionCookie;
        int semicolonIndex = sessionCookie.indexOf(";");
        if (semicolonIndex != -1) {
          cleanCookie = sessionCookie.substring(0, semicolonIndex);
        }

        prefs.setSessionIdCookie(cleanCookie);
        logger.debug("Updated session cookie: " + cleanCookie);
      }
    }

    return response;
  }
}