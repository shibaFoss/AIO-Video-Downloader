package sysModules.movieboxAPI;

import androidx.annotation.NonNull;

import java.util.concurrent.TimeUnit;

import coreUtils.base.BaseApplication;
import coreUtils.library.process.LoggerUtils;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import sysModules.movieboxAPI.models.SearchResponse;

/**
 * Demo/test helper that exercises the local MovieBox API emulator end-to-end.
 *
 * <p>It performs two complementary kinds of call, so a debug screen can verify
 * the whole integration loop works:
 *
 * <ol>
 * <li><strong>Raw JSON fetch</strong> (via {@link #fetchRaw(String)}): a plain
 *     OkHttp GET against {@code http://127.0.0.1:3000/...} that returns the
 *     exact JSON the {@link LocalApiEmulator} produces. Good for showing the
 *     on-the-wire response verbatim.</li>
 * <li><strong>Typed Retrofit fetch</strong> (via the other {@code *Json} methods
 *     using {@link #fetchSearchRaw(String)} etc.): rides the same interceptor
 *     stack the production client uses ({@link MovieBoxRetrofitClient} +
 *     {@link MovieBoxApiInterceptor}), returning the parsed DTO ({@code toString}
 *     of models like {@link SearchResponse}).</li>
 * </ol>
 *
 * <p>All methods are blocking and MUST be called from a background thread
 * (use {@link coreUtils.library.process.ThreadTask}).
 *
 * @see LocalApiEmulator
 * @see MovieBoxRetrofitClient
 * @see MediaApiService
 */
public final class MovieBoxDemoHelper {

  private final LoggerUtils logger = LoggerUtils.from(getClass());
  private final String baseUrl;
  private final OkHttpClient httpClient;
  private final MediaApiService apiService;

  /**
   * Constructs a demo helper bound to the running local server.
   *
   * @param application The application context (used to read preferences via
   *                    {@link PreferencesManager} for the Retrofit client).
   * @param baseUrl     The local server base URL (e.g. {@code http://127.0.0.1:3000}).
   */
  public MovieBoxDemoHelper(BaseApplication application, String baseUrl) {
    this.baseUrl = baseUrl.endsWith("/") ? baseUrl : baseUrl + "/";
    this.httpClient = new OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build();
    this.apiService = MovieBoxRetrofitClient.getApi(new PreferencesManager(application));
  }

  /**
   * Fetches the raw JSON body at the given local-server path (e.g. {@code search?q=avengers}).
   * This call verifies the {@link LocalApiEmulator} output directly and is
   * intended for display in a debug/test screen.
   *
   * @param pathAndQuery The path and optional query, without a leading slash.
   * @return The raw JSON string, or an error message prefixed with {@code ERROR:}.
   */
  @NonNull
  public String fetchRaw(String pathAndQuery) {
    try {
      Request request = new Request.Builder()
          .url(this.baseUrl + pathAndQuery)
          .header("Accept", "application/json")
          .build();
      try (Response response = httpClient.newCall(request).execute()) {
        String body = response.body() != null ? response.body().string() : "";
        if (!response.isSuccessful()) {
          return "HTTP " + response.code() + ": " + body;
        }
        return body;
      }
    } catch (Exception error) {
      logger.error("fetchRaw failed for " + pathAndQuery, error);
      return "ERROR: " + error.getMessage();
    }
  }

  /**
   * Runs a search through the production Retrofit/interceptor stack and returns
   * the parsed {@link SearchResponse} as a string.
   *
   * @param query The search keyword.
   * @return A string form of the parsed response, or an error message prefixed
   * with {@code ERROR:}.
   */
  @NonNull
  public String searchJson(String query) {
    try {
      retrofit2.Response<SearchResponse> response =
          apiService.search(query, 1, 20).execute();
      if (response.isSuccessful() && response.body() != null) {
        return response.body().toString();
      }
      return "HTTP " + response.code() + ": " +
          (response.errorBody() != null ? response.errorBody().string() : "");
    } catch (Exception error) {
      logger.error("searchJson failed", error);
      return "ERROR: " + error.getMessage();
    }
  }

  /**
   * Returns the local server base URL (with trailing slash) this helper targets.
   *
   * @return The base URL string.
   */
  @NonNull
  public String getBaseUrl() {
    return baseUrl;
  }
}
