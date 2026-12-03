package sysModules.movieboxAPI;

import java.util.Map;

import retrofit2.Call;
import retrofit2.Retrofit;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Query;
import sysModules.movieboxAPI.models.AuthResponse;
import sysModules.movieboxAPI.models.CommonResponse;
import sysModules.movieboxAPI.models.GetListRequest;
import sysModules.movieboxAPI.models.HomeListResponse;
import sysModules.movieboxAPI.models.LoginApiRequest;
import sysModules.movieboxAPI.models.MediaDetailResponse;
import sysModules.movieboxAPI.models.OtpApiRequest;
import sysModules.movieboxAPI.models.PlayInfo;
import sysModules.movieboxAPI.models.RegisterApiRequest;
import sysModules.movieboxAPI.models.SearchResponse;
import sysModules.movieboxAPI.models.SuggestionResult;
import sysModules.movieboxAPI.models.UserInfoResponse;
import sysModules.movieboxAPI.models.WantToSeeRequest;
import sysModules.movieboxAPI.models.WatchlistResponse;

/**
 * Retrofit API interface for communicating with the MovieBox backend server.
 * This interface defines all network endpoints for movie/TV show discovery,
 * search, playback, user authentication, profile management, and watchlist
 * functionality.
 *
 * <p><strong>Endpoint Categories:</strong>
 * <ul>
 * <li><strong>Content Discovery:</strong> Search, trending, list retrieval,
 *     and subject detail endpoints for browsing movies and TV shows.</li>
 * <li><strong>Playback:</strong> Play-info endpoint for retrieving stream
 *     and subtitle URLs with season/episode parameters.</li>
 * <li><strong>Authentication:</strong> Login, registration, OTP request,
 *     logout, and user-info endpoints.</li>
 * <li><strong>User Profile:</strong> Modify profile and STS token endpoints.</li>
 * <li><strong>Watchlist:</strong> Toggle watchlist and retrieve watchlist
 *     with pagination and type filtering.</li>
 * <li><strong>Search Suggestions:</strong> Autocomplete search query
 *     suggestions.</li>
 * </ul>
 *
 * <p>The base URL for all endpoints is configured in the Retrofit client
 * instance. All calls are asynchronous via Retrofit's {@link Call} interface.
 *
 * @see Retrofit
 * @see Call
 * @see SearchResponse
 * @see MediaDetailResponse
 * @see PlayInfo
 * @see HomeListResponse
 */
public interface MediaApiService {

  @GET("wefeed-mobile-bff/subject-api/search")
  Call<SearchResponse> search(
      @Query("q") String query,
      @Query("page") int page,
      @Query("pageSize") int pageSize
  );

  @GET("wefeed-mobile-bff/subject-api/get")
  Call<MediaDetailResponse> getDetail(
      @Query("subjectId") String subjectId,
      @Query("host") String host
  );

  @GET("wefeed-mobile-bff/subject-api/get")
  Call<MediaDetailResponse> getDetail(
      @Query("subjectId") String subjectId
  );

  @GET("wefeed-mobile-bff/subject-api/play-info")
  Call<PlayInfo> playInfo(
      @Query("subjectId") String subjectId,
      @Query("se") int season,
      @Query("ep") int episode,
      @Query("quality") String quality,
      @Query("resourceId") String resourceId
  );

  @GET("wefeed-mobile-bff/subject-api/play-info")
  Call<PlayInfo> playInfo(
      @Query("subjectId") String subjectId,
      @Query("se") int season,
      @Query("ep") int episode
  );

  @GET("wefeed-mobile-bff/subject-api/trending/v2")
  Call<HomeListResponse> getTrending(
      @Query("page") int page,
      @Query("pageSize") int pageSize
  );

  @POST("home/v2/get-list")
  Call<HomeListResponse> getList(
      @Body GetListRequest request
  );

  @POST("login")
  Call<AuthResponse> login(
      @Body LoginApiRequest request
  );

  @POST("register")
  Call<AuthResponse> register(
      @Body RegisterApiRequest request
  );

  @POST("request-otp")
  Call<AuthResponse> requestOtp(
      @Body OtpApiRequest request
  );

  @POST("logout")
  Call<AuthResponse> logout();

  @POST("modify")
  Call<CommonResponse> modifyProfile(
      @Body Map<String, String> request
  );

  @GET("sts-token")
  Call<Map<String, Object>> getStsToken();

  @GET("user-info")
  Call<UserInfoResponse> getUserInfo();

  @POST("wefeed-mobile-bff/subject-api/want-to-see")
  Call<CommonResponse> toggleWatchlist(
      @Body WantToSeeRequest request
  );

  @GET("wefeed-mobile-bff/subject-api/see-list-v2")
  Call<WatchlistResponse> getWatchlist(
      @Query("page") int page,
      @Query("pageSize") int pageSize,
      @Query("seeType") int seeType
  );

  @GET("wefeed-mobile-bff/subject-api/see-list-v2")
  Call<WatchlistResponse> getWatchlist(
      @Query("page") int page,
      @Query("pageSize") int pageSize
  );

  @GET("search-suggestions")
  Call<SuggestionResult> getSearchSuggestions(
      @Query("q") String query
  );

  @GET("search-suggestions")
  Call<SuggestionResult> getSearchSuggestions();
}
