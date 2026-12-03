package sysModules.movieboxAPI;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import coreUtils.base.BaseApplication;
import coreUtils.library.process.LoggerUtils;
import retrofit2.Response;
import sysModules.movieboxAPI.models.AuthResponse;
import sysModules.movieboxAPI.models.CommonResponse;
import sysModules.movieboxAPI.models.GetListRequest;
import sysModules.movieboxAPI.models.HomeListResponse;
import sysModules.movieboxAPI.models.LoginApiRequest;
import sysModules.movieboxAPI.models.MediaDetailResponse;
import sysModules.movieboxAPI.models.MovieSubject;
import sysModules.movieboxAPI.models.OtpApiRequest;
import sysModules.movieboxAPI.models.PlayInfo;
import sysModules.movieboxAPI.models.RegisterApiRequest;
import sysModules.movieboxAPI.models.SearchResponse;
import sysModules.movieboxAPI.models.SuggestionResult;
import sysModules.movieboxAPI.models.UserInfoResponse;
import sysModules.movieboxAPI.models.WantToSeeRequest;
import sysModules.movieboxAPI.models.WatchlistResponse;

/**
 * Singleton repository that provides typed, domain-safe access to every MovieBox
 * API endpoint exposed by {@link MediaApiService}.
 *
 * <p>The repository wraps the Retrofit {@link MediaApiService} (built by
 * {@link MovieBoxRetrofitClient}, which routes through {@link MovieBoxApiInterceptor}
 * to the local {@link LocalApiEmulator} when a mock host is configured) and exposes
 * the results as plain Java objects ({@link MovieSubject}, {@link SearchResponse},
 * {@link MediaDetailResponse}, {@link PlayInfo}, ...) rather than raw JSON.
 *
 * <p><strong>Threading:</strong> every method here performs a blocking network call
 * and MUST be invoked from a background thread. UI code should go through
 * {@code MovieBoxViewModel}, which runs these calls off the main thread and posts
 * results into {@link androidx.lifecycle.LiveData}.
 *
 * <p><strong>Singleton usage:</strong>
 * <pre>{@code
 * MovieBoxApiRepository repo = MovieBoxApiRepository.getInstance();
 * List<MovieSubject> results = repo.searchSubjects("matrix", 1, 20); // background only
 * }</pre>
 *
 * @see MediaApiService
 * @see MovieBoxRetrofitClient
 * @see MovieBoxApiInterceptor
 */
public final class MovieBoxApiRepository {

  private static final Object LOCK = new Object();
  private static volatile MovieBoxApiRepository instance;
  private final LoggerUtils logger = LoggerUtils.from(getClass());
  private final MediaApiService apiService;
  private final PreferencesManager prefs;

  /**
   * Constructs the repository bound to the given context. Builds the shared
   * {@link MediaApiService} and its {@link PreferencesManager}.
   *
   * @param context A non-null application or activity context used to read
   *                preferences and mock-host configuration.
   */
  private MovieBoxApiRepository(@NonNull Context context) {
    this.prefs = new PreferencesManager(context);
    this.apiService = MovieBoxRetrofitClient.getApi(prefs);
  }

  /**
   * Returns the process-wide singleton repository, creating it on first use with
   * the application context from {@link BaseApplication}.
   *
   * <p><strong>Note:</strong> this relies on {@code BaseApplication.getInstance()} being
   * non-null (i.e. called after {@code Application#onCreate()}). Callers that hold a
   * context earlier should use {@link #getInstance(Context)}.
   *
   * @return The singleton {@link MovieBoxApiRepository}.
   * @see #getInstance(Context)
   */
  @NonNull
  public static MovieBoxApiRepository getInstance() {
    BaseApplication app = BaseApplication.getInstance();
    if (app == null) {
      throw new IllegalStateException("BaseApplication not initialized");
    }
    return getInstance(app);
  }

  /**
   * Returns the process-wide singleton repository, creating it on first use with the
   * supplied context. Safe to call with any context; the application context is used
   * to avoid leaking an activity.
   *
   * @param context A non-null context used to read preferences.
   * @return The singleton {@link MovieBoxApiRepository}.
   */
  @NonNull
  public static MovieBoxApiRepository getInstance(@NonNull Context context) {
    MovieBoxApiRepository current = instance;
    if (current == null) {
      synchronized (LOCK) {
        current = instance;
        if (current == null) {
          Context appContext = context.getApplicationContext();
          current = new MovieBoxApiRepository(appContext);
          instance = current;
        }
      }
    }
    return instance;
  }

  /**
   * @return The underlying Retrofit service (mainly for callers that need raw
   * {@link retrofit2.Call calls} not covered by the typed helpers).
   */
  @NonNull
  public MediaApiService api() {
    return apiService;
  }

  /**
   * @return The preferences manager driving mock-host/routing and signing config.
   */
  @NonNull
  public PreferencesManager preferences() {
    return prefs;
  }

  // ---------------------------------------------------------------------------
  // Content discovery
  // ---------------------------------------------------------------------------

  /**
   * Searches movies/TV shows by keyword through the typed API stack.
   *
   * @param query    The search keyword (e.g. "matrix").
   * @param page     The 1-based page number.
   * @param pageSize The number of results per page.
   * @return A non-null, possibly empty list of populated {@link MovieSubject}
   * objects drawn from {@code data.items}/{@code data.list}.
   * @throws MovieBoxApiException If the request fails or the response cannot be parsed.
   */
  @NonNull
  public List<MovieSubject> searchSubjects(@NonNull String query, int page, int pageSize)
      throws MovieBoxApiException {
    Response<SearchResponse> response = execute(() ->
        apiService.search(query, page, pageSize).execute());
    SearchResponse body = requireBody(response, "search");
    if (body.getData() == null) {
      return new ArrayList<>();
    }
    List<MovieSubject> items = body.getData().getItems();
    if (items == null || items.isEmpty()) {
      items = body.getData().getList();
    }
    return items != null ? items : new ArrayList<>();
  }

  /**
   * Returns the full parsed {@link SearchResponse} (code + {@code data}) for a search.
   *
   * @param query    The search keyword.
   * @param page     The 1-based page number.
   * @param pageSize The number of results per page.
   * @return The parsed {@link SearchResponse}.
   * @throws MovieBoxApiException If the request fails or the response cannot be parsed.
   */
  @NonNull
  public SearchResponse search(@NonNull String query, int page, int pageSize)
      throws MovieBoxApiException {
    return requireBody(execute(() -> apiService.search(query, page, pageSize).execute()),
        "search");
  }

  /**
   * Fetches the full detail of a single subject (movie or TV show).
   *
   * @param subjectId The subject identifier.
   * @return The parsed {@link MediaDetailResponse}.
   * @throws MovieBoxApiException If the request fails or the response cannot be parsed.
   */
  @NonNull
  public MediaDetailResponse getDetail(@NonNull String subjectId)
      throws MovieBoxApiException {
    return requireBody(execute(() -> apiService.getDetail(subjectId).execute()),
        "detail");
  }

  /**
   * Fetches trending content for the home screen.
   *
   * @param page     The 1-based page number.
   * @param pageSize The number of results per page.
   * @return The parsed {@link HomeListResponse}.
   * @throws MovieBoxApiException If the request fails or the response cannot be parsed.
   */
  @NonNull
  public HomeListResponse getTrending(int page, int pageSize)
      throws MovieBoxApiException {
    return requireBody(execute(() -> apiService.getTrending(page, pageSize).execute()),
        "trending");
  }

  /**
   * Fetches a category list (anime/asian/western/movies) via the home {@code get-list}
   * endpoint.
   *
   * @param request The category/page request body.
   * @return The parsed {@link HomeListResponse}.
   * @throws MovieBoxApiException If the request fails or the response cannot be parsed.
   */
  @NonNull
  public HomeListResponse getList(@NonNull GetListRequest request)
      throws MovieBoxApiException {
    return requireBody(execute(() -> apiService.getList(request).execute()), "get-list");
  }

  /**
   * Fetches playback information (streams + subtitles) for a subject.
   *
   * @param subjectId  The subject identifier.
   * @param season     The season number.
   * @param episode    The episode number.
   * @param quality    The requested quality (e.g. "720p").
   * @param resourceId An optional streaming resource identifier.
   * @return The parsed {@link PlayInfo}.
   * @throws MovieBoxApiException If the request fails or the response cannot be parsed.
   */
  @NonNull
  public PlayInfo playInfo(@NonNull String subjectId, int season, int episode,
                           @NonNull String quality, @Nullable String resourceId)
      throws MovieBoxApiException {
    return requireBody(execute(() ->
            apiService.playInfo(subjectId, season, episode, quality, resourceId).execute()),
        "play-info");
  }

  /**
   * Convenience overload of {@link #playInfo(String, int, int, String, String)} without
   * an explicit resource id or quality (uses the API defaults).
   *
   * @param subjectId The subject identifier.
   * @param season    The season number.
   * @param episode   The episode number.
   * @return The parsed {@link PlayInfo}.
   * @throws MovieBoxApiException If the request fails or the response cannot be parsed.
   */
  @NonNull
  public PlayInfo playInfo(@NonNull String subjectId, int season, int episode)
      throws MovieBoxApiException {
    return requireBody(execute(() ->
        apiService.playInfo(subjectId, season, episode).execute()), "play-info");
  }

  /**
   * Fetches autocomplete search suggestions for a prefix.
   *
   * @param query The partial keyword, or {@code null} to clear/fetch defaults.
   * @return The parsed {@link SuggestionResult}.
   * @throws MovieBoxApiException If the request fails or the response cannot be parsed.
   */
  @NonNull
  public SuggestionResult searchSuggestions(@Nullable String query)
      throws MovieBoxApiException {
    Response<SuggestionResult> response = query != null
        ? execute(() -> apiService.getSearchSuggestions(query).execute())
        : execute(() -> apiService.getSearchSuggestions().execute());
    return requireBody(response, "search-suggestions");
  }

  // ---------------------------------------------------------------------------
  // Authentication & user
  // ---------------------------------------------------------------------------

  /**
   * Logs a user in.
   *
   * @param request The login request body.
   * @return The parsed {@link AuthResponse}.
   * @throws MovieBoxApiException If the request fails or the response cannot be parsed.
   */
  @NonNull
  public AuthResponse login(@NonNull LoginApiRequest request) throws MovieBoxApiException {
    return requireBody(execute(() -> apiService.login(request).execute()), "login");
  }

  /**
   * Registers a new user.
   *
   * @param request The registration request body.
   * @return The parsed {@link AuthResponse}.
   * @throws MovieBoxApiException If the request fails or the response cannot be parsed.
   */
  @NonNull
  public AuthResponse register(@NonNull RegisterApiRequest request)
      throws MovieBoxApiException {
    return requireBody(execute(() -> apiService.register(request).execute()), "register");
  }

  /**
   * Requests a one-time password for login/registration.
   *
   * @param request The OTP request body.
   * @return The parsed {@link AuthResponse}.
   * @throws MovieBoxApiException If the request fails or the response cannot be parsed.
   */
  @NonNull
  public AuthResponse requestOtp(@NonNull OtpApiRequest request)
      throws MovieBoxApiException {
    return requireBody(execute(() -> apiService.requestOtp(request).execute()),
        "request-otp");
  }

  /**
   * Logs the current session out.
   *
   * @return The parsed {@link AuthResponse}.
   * @throws MovieBoxApiException If the request fails or the response cannot be parsed.
   */
  @NonNull
  public AuthResponse logout() throws MovieBoxApiException {
    return requireBody(execute(() -> apiService.logout().execute()), "logout");
  }

  /**
   * Modifies the current user's profile.
   *
   * @param updates The profile field/value pairs to update.
   * @return The parsed {@link CommonResponse}.
   * @throws MovieBoxApiException If the request fails or the response cannot be parsed.
   */
  @NonNull
  public CommonResponse modifyProfile(@NonNull Map<String, String> updates)
      throws MovieBoxApiException {
    return requireBody(execute(() -> apiService.modifyProfile(updates).execute()),
        "modify");
  }

  /**
   * Fetches the current user's information.
   *
   * @return The parsed {@link UserInfoResponse}.
   * @throws MovieBoxApiException If the request fails or the response cannot be parsed.
   */
  @NonNull
  public UserInfoResponse getUserInfo() throws MovieBoxApiException {
    return requireBody(execute(() -> apiService.getUserInfo().execute()), "user-info");
  }

  // ---------------------------------------------------------------------------
  // Watchlist
  // ---------------------------------------------------------------------------

  /**
   * Adds or removes a subject from the user's watchlist.
   *
   * @param request The want-to-see request body.
   * @return The parsed {@link CommonResponse}.
   * @throws MovieBoxApiException If the request fails or the response cannot be parsed.
   */
  @NonNull
  public CommonResponse toggleWatchlist(@NonNull WantToSeeRequest request)
      throws MovieBoxApiException {
    return requireBody(execute(() -> apiService.toggleWatchlist(request).execute()),
        "watchlist");
  }

  /**
   * Fetches the user's watchlist with pagination and type filtering.
   *
   * @param page     The 1-based page number.
   * @param pageSize The number of results per page.
   * @param seeType  The watchlist see-type filter (e.g. {@code 1}).
   * @return The parsed {@link WatchlistResponse}.
   * @throws MovieBoxApiException If the request fails or the response cannot be parsed.
   */
  @NonNull
  public WatchlistResponse getWatchlist(int page, int pageSize, int seeType)
      throws MovieBoxApiException {
    return requireBody(execute(() -> apiService.getWatchlist(page, pageSize, seeType)
        .execute()), "watchlist");
  }

  /**
   * Fetches the user's watchlist with pagination (default see-type).
   *
   * @param page     The 1-based page number.
   * @param pageSize The number of results per page.
   * @return The parsed {@link WatchlistResponse}.
   * @throws MovieBoxApiException If the request fails or the response cannot be parsed.
   */
  @NonNull
  public WatchlistResponse getWatchlist(int page, int pageSize)
      throws MovieBoxApiException {
    return requireBody(execute(() -> apiService.getWatchlist(page, pageSize).execute()),
        "watchlist");
  }

  // ---------------------------------------------------------------------------
  // Internals
  // ---------------------------------------------------------------------------

  /**
   * Executes a blocking Retrofit call, converting low-level I/O failures into the
   * repository's {@link MovieBoxApiException}.
   *
   * @param call A supplier that performs the blocking {@code execute()}.
   * @param <T>  The response body type.
   * @return The raw {@link Response}.
   * @throws MovieBoxApiException If an I/O or network error occurs.
   */
  @NonNull
  private <T> Response<T> execute(@NonNull CallSupplier<T> call)
      throws MovieBoxApiException {
    try {
      return call.execute();
    } catch (IOException error) {
      logger.error("MovieBox API request failed", error);
      throw new MovieBoxApiException("Network error: " + error.getMessage(), error);
    }
  }

  /**
   * Validates a successful HTTP response and returns a non-null, parsed body.
   *
   * @param response The raw Retrofit {@link Response}.
   * @param endpoint A human-readable endpoint label used in error messages.
   * @param <T>      The body type.
   * @return The non-null response body.
   * @throws MovieBoxApiException If the response is not successful or the body is null.
   */
  @NonNull
  private <T> T requireBody(@NonNull Response<T> response, @NonNull String endpoint)
      throws MovieBoxApiException {
    if (!response.isSuccessful()) {
      int code = response.code();
      String error = response.errorBody() != null
          ? safeBody(response.errorBody().toString())
          : "no error body";
      logger.error("MovieBox " + endpoint + " failed: HTTP " + code + " " + error);
      throw new MovieBoxApiException(endpoint + ": HTTP " + code + " " + error);
    }
    T body = response.body();
    if (body == null) {
      throw new MovieBoxApiException(endpoint + ": empty response body");
    }
    return body;
  }

  private String safeBody(String raw) {
    if (raw == null) return "";
    return raw.length() > 500 ? raw.substring(0, 500) : raw;
  }

  private interface CallSupplier<T> {
    Response<T> execute() throws IOException;
  }

  public static final class MovieBoxApiException extends Exception {
    public MovieBoxApiException(String message) {
      super(message);
    }

    public MovieBoxApiException(String message, @NonNull Throwable cause) {
      super(message, cause);
    }
  }
}
