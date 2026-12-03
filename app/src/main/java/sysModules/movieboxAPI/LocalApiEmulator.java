package sysModules.movieboxAPI;

import static sysModules.movieboxAPI.DigestProvider.hmacMd5;
import static sysModules.movieboxAPI.DigestProvider.md5;
import static sysModules.movieboxAPI.DigestProvider.md5Bytes;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.squareup.moshi.JsonAdapter;
import com.squareup.moshi.Moshi;
import com.squareup.moshi.Types;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import coreUtils.base.BaseApplication;
import coreUtils.library.process.LoggerUtils;
import coreUtils.library.process.ThreadTask;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * A local HTTP server that emulates the MovieBox API for testing, development,
 * and offline use. This server runs on 127.0.0.1 and handles API requests
 * locally, routing them to official endpoints or returning mock responses.
 *
 * <p><strong>Core features:</strong>
 * <ul>
 * <li>HTTP/1.1 server implementation with request routing and response generation.</li>
 * <li>Proxies requests to the official MovieBox API with signature generation.</li>
 * <li>Provides mock responses when the official API is unavailable.</li>
 * <li>Session management via cookie storage and authentication tokens.</li>
 * <li>Guest token bootstrap for unauthenticated access.</li>
 * <li>Response caching for frequently accessed endpoints (5-minute TTL).</li>
 * <li>Supports endpoints: user-info, login, register, request-otp, logout,
 *     modify, sts-token, upload-avatar, trending, discovery, search,
 *     search-suggestions, detail, episodes, stream, and category listings.</li>
 * </ul>
 *
 * <p>The server is designed to be started and stopped programmatically,
 * making it suitable for integration tests, development environments,
 * and scenarios where the real API is not accessible.
 *
 * @see #start()
 * @see #stop()
 * @see #routeRequest(String, String, String, String)
 * @see #makeOfficialRequest(String, String, Map, String)
 */
public final class LocalApiEmulator {

  private static volatile String guestToken = null;
  private final LoggerUtils logger = LoggerUtils.from(getClass());
  private final BaseApplication application;
  private final int port;
  private final Moshi moshi;

  private final ThreadTask<Void, Void> threadTask;
  private final JsonAdapter<Map<String, Object>> mapAdapter;
  private final SharedPreferences diskCachePrefs;
  private final ConcurrentHashMap<String, ResponseCacheEntry>
      responseCache = new ConcurrentHashMap<>();
  private final OkHttpClient okHttpClient = new OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .build();
  private boolean isRunning = false;
  @Nullable
  private ServerSocket serverSocket = null;

  /**
   * Constructs a new LocalMovieBoxServer instance with the specified port.
   * The server will listen on 127.0.0.1 and handle API requests locally.
   *
   * <p>The server validates the port number and falls back to port 3000 if
   * the provided port is outside the valid range (1024-65535). A background
   * thread task is initialized for asynchronous operation, and Moshi is
   * configured with a generic map adapter for JSON parsing.
   *
   * <p>Disk cache preferences are stored in "moviebox_api_cache" for caching
   * API responses across server restarts.
   *
   * @param application The BaseApplication instance providing context and resources.
   * @param port        The port number to bind the server to. Must be between
   *                    1024 and 65535; otherwise, defaults to 3000.
   */
  public LocalApiEmulator(BaseApplication application, int port) {
    this.application = application;
    if (port < 1024 || port > 65535) this.port = 3000;
    else this.port = port;

    threadTask = new ThreadTask<>();
    this.moshi = new Moshi.Builder().build();
    this.mapAdapter = moshi.adapter(Types.newParameterizedType(
        Map.class, String.class, Object.class));

    this.diskCachePrefs = this.application
        .getSharedPreferences("moviebox_api_cache", Context.MODE_PRIVATE);
  }

  /**
   * Resolves a category ID from a URL path. This method maps common category
   * path segments to their corresponding numeric category IDs used in the
   * MovieBox API.
   *
   * <p><strong>Mapping:</strong>
   * <ul>
   * <li>/movies → 2</li>
   * <li>/anime → 8</li>
   * <li>/asian → 18</li>
   * <li>/western → 19</li>
   * <li>/short-tv → 13</li>
   * <li>/kids → 23</li>
   * <li>/education → 3</li>
   * <li>/music → 4</li>
   * <li>/nollywood → 28</li>
   * <li>/game → 11</li>
   * </ul>
   *
   * @param path The URL path segment to resolve (e.g., "/movies", "/anime").
   * @return The numeric category ID, or {@code null} if the path does not match
   * any known category.
   */
  @Nullable
  private static Integer resolveCategoryId(String path) {
    return switch (path) {
      case "/movies" -> 2;
      case "/anime" -> 8;
      case "/asian" -> 18;
      case "/western" -> 19;
      case "/short-tv" -> 13;
      case "/kids" -> 23;
      case "/education" -> 3;
      case "/music" -> 4;
      case "/nollywood" -> 28;
      case "/game" -> 11;
      default -> null;
    };
  }

  /**
   * Builds a mock video stream response map for the specified quality.
   * This method creates a response containing a video URL, quality label,
   * cookie, and a subtitle track for the Big Buck Bunny sample video.
   *
   * <p>The response structure follows the API format:
   * <ul>
   * <li>{@code code} - Always set to 0 (success).</li>
   * <li>{@code url} - The video stream URL (Big Buck Bunny sample).</li>
   * <li>{@code quality} - The requested quality label.</li>
   * <li>{@code cookie} - Empty cookie string.</li>
   * <li>{@code subtitles} - List containing an English subtitle track.</li>
   * </ul>
   *
   * <p>The video source is a public domain Big Buck Bunny sample video from
   * Google's test bucket. The subtitle track is a sample SRT file from GitHub.
   *
   * @param quality The quality label (e.g., "720p", "1080p") to include in the response.
   * @return A non-null map containing the mock video stream response.
   */
  @NonNull
  private static Map<String, Object> buildVideoResponse(String quality) {
    List<Map<String, Object>> subtitles = new ArrayList<>();
    Map<String, Object> subtitle = new HashMap<>();
    subtitle.put("lan", "en");
    subtitle.put("lanName", "English");
    subtitle.put("url", "https://raw.githubusercontent.com/andreyvit/" +
        "subtitle-tools/master/test.srt");
    subtitles.add(subtitle);

    Map<String, Object> responseBody = new HashMap<>();
    responseBody.put("code", 0);
    responseBody.put("url", "https://commondatastorage.googleapis.com/gtv-videos-bucket" +
        "/sample/BigBuckBunny.mp4");
    responseBody.put("quality", quality);
    responseBody.put("cookie", "");
    responseBody.put("subtitles", subtitles);
    return responseBody;
  }

  /**
   * Builds a mock TV series episode response map for a given series ID.
   * This method creates a response containing a single season with a list
   * of episodes generated by {@link #getEpisodes(String)}.
   *
   * <p>The response structure follows the API format:
   * <ul>
   * <li>{@code code} - Always set to 0 (success).</li>
   * <li>{@code data} - Contains the season list.</li>
   * <li>{@code seasons} - List containing the first season with episodes.</li>
   * </ul>
   *
   * @param seriesId The unique identifier for the TV series.
   * @return A non-null map containing the mock series response.
   * @see #getEpisodes(String)
   */
  @NonNull
  private static Map<String, Object> buildSeriesResponse(String seriesId) {
    List<Map<String, Object>> episodes = getEpisodes(seriesId);

    Map<String, Object> season = new HashMap<>();
    season.put("seasonNumber", 1);
    season.put("episodes", episodes);
    List<Map<String, Object>> mappedSeasons = new ArrayList<>();
    mappedSeasons.add(season);

    Map<String, Object> responseBody = new HashMap<>();
    responseBody.put("code", 0);
    Map<String, Object> dataMap = new HashMap<>();
    dataMap.put("seasons", mappedSeasons);
    responseBody.put("data", dataMap);
    return responseBody;
  }

  /**
   * Creates a mock episode list for a TV series. This method returns a list
   * of three sample episodes with episode numbers, titles, and formatted IDs.
   *
   * <p>Each episode map contains:
   * <ul>
   * <li>{@code episodeNumber} - The episode number as a string.</li>
   * <li>{@code title} - The episode title.</li>
   * <li>{@code id} - A formatted ID combining the series ID with season and episode.</li>
   * </ul>
   *
   * @param seriesId The unique identifier for the TV series used to generate episode IDs.
   * @return A non-null list of episode maps.
   */
  @NonNull
  private static List<Map<String, Object>> getEpisodes(String seriesId) {
    List<Map<String, Object>> episodes = new ArrayList<>();
    Map<String, Object> ep1 = new HashMap<>();
    ep1.put("episodeNumber", "1");
    ep1.put("title", "Pilot");
    ep1.put("id", seriesId + "_1_1");
    episodes.add(ep1);
    Map<String, Object> ep2 = new HashMap<>();
    ep2.put("episodeNumber", "2");
    ep2.put("title", "The Beginning");
    ep2.put("id", seriesId + "_1_2");
    episodes.add(ep2);
    Map<String, Object> ep3 = new HashMap<>();
    ep3.put("episodeNumber", "3");
    ep3.put("title", "Into the Dark");
    ep3.put("id", seriesId + "_1_3");
    episodes.add(ep3);
    return episodes;
  }

  /**
   * Builds a mock movie detail response map from a base mock movie map.
   * This method enriches the movie data with additional fields including
   * cast members, languages (dub and resource), and wraps it in a response
   * body with a status code.
   *
   * <p>The response structure follows the API format:
   * <ul>
   * <li>{@code code} - Always set to 0 (success).</li>
   * <li>{@code data} - Contains the enriched movie data with cast and languages.</li>
   * </ul>
   *
   * <p>Languages include:
   * <ul>
   * <li>English Dub (type: dub)</li>
   * <li>Google Resource (1080p) (type: resource)</li>
   * </ul>
   *
   * @param mockMovie The base mock movie data map.
   * @param subjectId The subject ID to associate with the languages.
   * @return A non-null map containing the complete mock movie response.
   */
  @NonNull
  private static Map<String, Object>
  buildMovieResponse(Map<String, Object> mockMovie, String subjectId) {
    Map<String, Object> mutableMapped = new HashMap<>(mockMovie);
    List<Map<String, Object>> cast = getCastMembers();
    mutableMapped.put("cast", cast);

    List<Map<String, Object>> languages = new ArrayList<>();
    Map<String, Object> lang1 = new HashMap<>();
    lang1.put("id", "sub_en");
    lang1.put("subjectId", subjectId);
    lang1.put("name", "English Dub");
    lang1.put("type", "dub");
    languages.add(lang1);
    Map<String, Object> lang2 = new HashMap<>();
    lang2.put("id", "res_hd");
    lang2.put("subjectId", subjectId);
    lang2.put("name", "Google Resource (1080p)");
    lang2.put("type", "resource");
    languages.add(lang2);
    mutableMapped.put("languages", languages);

    Map<String, Object> responseBody = new HashMap<>();
    responseBody.put("code", 0);
    responseBody.put("data", mutableMapped);
    return responseBody;
  }

  /**
   * Creates a mock cast member list for the movie "The Matrix Resurrections".
   * This method returns a list of cast member maps containing name, role, and
   * avatar URL for the primary cast members.
   *
   * @return A non-null list of cast member maps.
   */
  @NonNull
  private static List<Map<String, Object>> getCastMembers() {
    List<Map<String, Object>> cast = new ArrayList<>();
    Map<String, Object> cast1 = new HashMap<>();
    cast1.put("name", "Keanu Reeves");
    cast1.put("role", "Neo");
    cast1.put("avatar", "https://image.tmdb.org/t/p/w500/b9v69EMT2g7uY78MKg6Y67688v6.jpg");
    cast.add(cast1);
    Map<String, Object> cast2 = new HashMap<>();
    cast2.put("name", "Carrie-Anne Moss");
    cast2.put("role", "Trinity");
    cast2.put("avatar", "https://image.tmdb.org/t/p/w500/8gRE3687bcu6797hY0A1vGZ6P6V.jpg");
    cast.add(cast2);
    return cast;
  }

  /**
   * Creates a mock movie data map for a specific movie (ID: 11650 - Interstellar).
   * This method returns a pre-populated map containing movie metadata including
   * title, poster, score, release year, runtime, and description.
   *
   * <p>The mock data is used for testing and development purposes when the
   * real API is unavailable or during mock server operation.
   *
   * @return A non-null map containing mock movie data for "Interstellar".
   */
  @NonNull
  private static Map<String, Object> getMockMovieData5() {
    Map<String, Object> movie5 = new HashMap<>();
    movie5.put("subjectId", "11650");
    movie5.put("id", "11650");
    movie5.put("title", "Interstellar");
    movie5.put("cover", "https://image.tmdb.org/t/p/w500/gEU2Qv6Xg77DJ9v3vG6mI80m2fN.jpg");
    movie5.put("poster", "https://image.tmdb.org/t/p/w500/gEU2Qv6Xg77DJ9v3vG6mI80m2fN.jpg");
    movie5.put("score", "8.7");
    movie5.put("releaseTime", "2014");
    movie5.put("subjectType", 1);
    movie5.put("runtime", "169 mins");
    movie5.put("description", "The adventures of a group of explorers who make use of a newly discovered " +
        "wormhole to surpass the limitations on human space travel and conquer the vast distances involved " +
        "in an interstellar voyage.");
    return movie5;
  }

  /**
   * Creates a mock movie data map for a specific movie (ID: 11500 - Oppenheimer).
   * This method returns a pre-populated map containing movie metadata including
   * title, poster, score, release year, runtime, and description.
   *
   * <p>The mock data is used for testing and development purposes when the
   * real API is unavailable or during mock server operation.
   *
   * @return A non-null map containing mock movie data for "Oppenheimer".
   */
  @NonNull
  private static Map<String, Object> getMockMovieData4() {
    Map<String, Object> movie4 = new HashMap<>();
    movie4.put("subjectId", "11500");
    movie4.put("id", "11500");
    movie4.put("title", "Oppenheimer");
    movie4.put("cover", "https://image.tmdb.org/t/p/w500/8Gxv2gSjdhY7WbgSg1f07st662B.jpg");
    movie4.put("poster", "https://image.tmdb.org/t/p/w500/8Gxv2gSjdhY7WbgSg1f07st662B.jpg");
    movie4.put("score", "8.6");
    movie4.put("releaseTime", "2023");
    movie4.put("subjectType", 1);
    movie4.put("runtime", "180 mins");
    movie4.put("description", "The story of American scientist J. Robert Oppenheimer and his role " +
        "in the development of the atomic bomb.");
    return movie4;
  }

  /**
   * Creates a mock movie data map for a specific movie (ID: 11382 - Dune: Part Two).
   * This method returns a pre-populated map containing movie metadata including
   * title, poster, score, release year, runtime, and description.
   *
   * <p>The mock data is used for testing and development purposes when the
   * real API is unavailable or during mock server operation.
   *
   * @return A non-null map containing mock movie data for "Dune: Part Two".
   */
  @NonNull
  private static Map<String, Object> getMockMovieData3() {
    Map<String, Object> movie3 = new HashMap<>();
    movie3.put("subjectId", "11382");
    movie3.put("id", "11382");
    movie3.put("title", "Dune: Part Two");
    movie3.put("cover", "https://image.tmdb.org/t/p/w500/cz062Sg88Vv6RAsmY8g8b0GgX6n.jpg");
    movie3.put("poster", "https://image.tmdb.org/t/p/w500/cz062Sg88Vv6RAsmY8g8b0GgX6n.jpg");
    movie3.put("score", "8.9");
    movie3.put("releaseTime", "2024");
    movie3.put("subjectType", 1);
    movie3.put("runtime", "166 mins");
    movie3.put("description", "Follow the mythic journey of Paul Atreides as he unites with Chani and " +
        "the Fremen while on a path of revenge against the conspirators who destroyed his family.");
    return movie3;
  }

  /**
   * Creates a mock movie data map for a specific movie (ID: 10543 - Spider-Man: No Way Home).
   * This method returns a pre-populated map containing movie metadata including
   * title, poster, score, release year, runtime, and description.
   *
   * <p>The mock data is used for testing and development purposes when the
   * real API is unavailable or during mock server operation.
   *
   * @return A non-null map containing mock movie data for "Spider-Man: No Way Home".
   */
  @NonNull
  private static Map<String, Object> getMockMovieData2() {
    Map<String, Object> movie2 = new HashMap<>();
    movie2.put("subjectId", "10543");
    movie2.put("id", "10543");
    movie2.put("title", "Spider-Man: No Way Home");
    movie2.put("cover", "https://image.tmdb.org/t/p/w500/1g0dhvJI6H9Ygjr6YvA1vGZ6P6V.jpg");
    movie2.put("poster", "https://image.tmdb.org/t/p/w500/1g0dhvJI6H9Ygjr6YvA1vGZ6P6V.jpg");
    movie2.put("score", "8.7");
    movie2.put("releaseTime", "2021");
    movie2.put("subjectType", 1);
    movie2.put("runtime", "148 mins");
    movie2.put("description", "Peter Parker is unmasked and no longer able to separate his normal " +
        "life from the high-stakes of being a super-hero. When he asks for help from Doctor Strange " +
        "the stakes become even more dangerous, forcing him to discover what it truly means to be " +
        "Spider-Man.");
    return movie2;
  }

  /**
   * Creates a mock movie data map for a specific movie (ID: 11059 - The Matrix Resurrections).
   * This method returns a pre-populated map containing movie metadata including
   * title, poster, score, release year, runtime, and description.
   *
   * <p>The mock data is used for testing and development purposes when the
   * real API is unavailable or during mock server operation.
   *
   * @return A non-null map containing mock movie data for "The Matrix Resurrections".
   */
  @NonNull
  private static Map<String, Object> getMockMovieData1() {
    Map<String, Object> movie1 = new HashMap<>();
    movie1.put("subjectId", "11059");
    movie1.put("id", "11059");
    movie1.put("title", "The Matrix Resurrections");
    movie1.put("cover", "https://image.tmdb.org/t/p/w500/8cZ1777vX6Y1RLuSgEpY66i9d6y.jpg");
    movie1.put("poster", "https://image.tmdb.org/t/p/w500/8cZ1777vX6Y1RLuSgEpY66i9d6y.jpg");
    movie1.put("score", "7.2");
    movie1.put("releaseTime", "2021");
    movie1.put("subjectType", 1);
    movie1.put("runtime", "148 mins");
    movie1.put("description", "Return to a world of two realities: one, everyday life; the other," +
        " what lies behind it. To find out if his reality is a physical or mental construct, to truly " +
        "know himself, Mr. Anderson will have to choose to follow the white rabbit once more.");
    return movie1;
  }

  /**
   * Creates a map containing static client information for API request headers.
   * This includes device details, app version, and region-specific settings
   * used for authentication and analytics purposes.
   *
   * <p>The client info is used in the X-Client-Info header for all API requests.
   * Values are hardcoded to simulate a consistent device and region profile
   * for testing and compatibility purposes.
   *
   * @return A non-null map containing client information key-value pairs.
   */
  @NonNull
  private static Map<String, Object> getClientInfo() {
    Map<String, Object> clientInfoMap = new HashMap<>();
    clientInfoMap.put("package_name", "com.movieboxpro.android");
    clientInfoMap.put("version_name", "16.2.1");
    clientInfoMap.put("version_code", 16210);
    clientInfoMap.put("os", "android");
    clientInfoMap.put("os_version", "12");
    clientInfoMap.put("install_ch", "googleplay");
    clientInfoMap.put("device_id", "8c5da15be6ca34e724a27bc102cd8bcf");
    clientInfoMap.put("install_store", "googleplay");
    clientInfoMap.put("gaid", "");
    clientInfoMap.put("brand", "google");
    clientInfoMap.put("model", "Pixel 6");
    clientInfoMap.put("system_language", "en");
    clientInfoMap.put("net", "wifi");
    clientInfoMap.put("region", "IN");
    clientInfoMap.put("timezone", "Asia/Kolkata");
    clientInfoMap.put("sp_code", "404");
    return clientInfoMap;
  }

  /**
   * Extracts a raw token string from a JSON object response. This method handles
   * both plain token strings and JSON-wrapped tokens containing a "token" field.
   *
   * <p>If the raw token starts with "{", it is assumed to be a JSON object and
   * the method extracts the value associated with the "token" key. Otherwise,
   * the raw token is returned as-is.
   *
   * @param rawToken The raw token string, which may be a plain string or JSON.
   * @return The extracted token string, or the original string if extraction fails.
   */
  @NonNull
  private static String getRawToken(String rawToken) {
    String extractedToken;
    if (rawToken.startsWith("{")) {
      String tokenKey = "\"token\":\"";
      int startIdx = rawToken.indexOf(tokenKey);
      if (startIdx != -1) {
        int start = startIdx + tokenKey.length();
        int end = rawToken.indexOf("\"", start);
        extractedToken = end != -1 ? rawToken.substring(start, end) : rawToken;
      } else {
        extractedToken = rawToken;
      }
    } else {
      extractedToken = rawToken;
    }
    return extractedToken;
  }

  /**
   * Creates a map containing client information for API request headers.
   * This includes device details, app version, region, and service provider
   * code used for authentication and analytics purposes.
   *
   * <p>The client info is used in the X-Client-Info header for API requests.
   * Values are hardcoded for consistency across the application.
   *
   * @param region The ISO country code (e.g., "IN", "US") used to determine
   *               the timezone setting.
   * @param spCode The service provider code (e.g., "40401" for India).
   * @return A non-null map containing client information key-value pairs.
   */
  @NonNull
  private static Map<String, Object> createClientInfo(String region, String spCode) {
    String timezone = region.equals("US") ? "America/New_York" : "Asia/Kolkata";

    Map<String, Object> clientInfoMap = new HashMap<>();
    clientInfoMap.put("package_name", "com.movieboxpro.android");
    clientInfoMap.put("version_name", "16.2.1");
    clientInfoMap.put("version_code", 16210);
    clientInfoMap.put("os", "android");
    clientInfoMap.put("os_version", "12");
    clientInfoMap.put("install_ch", "googleplay");
    clientInfoMap.put("device_id", "8c5da15be6ca34e724a27bc102cd8bcf");
    clientInfoMap.put("install_store", "googleplay");
    clientInfoMap.put("gaid", "");
    clientInfoMap.put("brand", "google");
    clientInfoMap.put("model", "Pixel 6");
    clientInfoMap.put("system_language", "en");
    clientInfoMap.put("net", "wifi");
    clientInfoMap.put("region", region);
    clientInfoMap.put("timezone", timezone);
    clientInfoMap.put("sp_code", spCode);
    return clientInfoMap;
  }

  /**
   * Returns the current guest token used for authentication on the local server.
   * This token allows guest users to access limited API functionality.
   *
   * @return The guest token string, or null if no token is set.
   */
  public static String getGuestToken() {
    return guestToken;
  }

  /**
   * Sets the guest token for the local MovieBox server. This token is used
   * for guest authentication when the user is not logged in, allowing limited
   * access to API endpoints without a full session.
   *
   * @param guestToken The guest token string to set. May be null to clear.
   */
  public static void setGuestToken(String guestToken) {
    LocalApiEmulator.guestToken = guestToken;
  }

  /**
   * Starts the local MovieBox server on the configured port.
   * This method initializes a ServerSocket bound to 127.0.0.1 and begins
   * accepting client connections in a background thread.
   *
   * <p>The server runs as long as the {@code isRunning} flag is true and the
   * thread task is not canceled. Each incoming client connection is handled
   * by {@link #handleClient(Socket)} in a separate thread, allowing concurrent
   * request processing.
   *
   * <p>If the server is already running, this method returns immediately.
   * Any exceptions during socket binding or client handling are caught and logged.
   *
   * @see #stop()
   * @see #handleClient(Socket)
   * @see #isThreadTaskActive()
   */
  public void start() {
    if (isRunning) return;
    isRunning = true;

    threadTask.setBackgroundTask(callback -> {
      try {
        serverSocket = new ServerSocket();
        serverSocket.setReuseAddress(true);
        serverSocket.bind(new InetSocketAddress(port));

        logger.info("Server started on 127.0.0.1:" + port);

        while (isRunning && isThreadTaskActive()) {
          if (serverSocket == null) break;
          Socket socket = serverSocket.accept();
          if (socket == null) break;

          try {
            handleClient(socket);
          } catch (Exception error) {
            logger.error("Error handling client", error);
          }
        }
      } catch (Exception error) {
        if (isRunning) {
          logger.error("Error in server socket loop", error);
        }
      }

      return null;
    });

    threadTask.start();
  }

  /**
   * Stops the local MovieBox server. This method sets the {@code isRunning}
   * flag to false, closes the server socket, and cancels the background thread
   * if it is still active.
   *
   * <p>The server socket is closed to reject new connections, and the background
   * task is canceled to allow the thread to terminate gracefully. This method
   * can be called multiple times safely.
   *
   * @see #start()
   * @see #isThreadTaskActive()
   */
  public void stop() {
    isRunning = false;

    try {
      if (serverSocket != null) serverSocket.close();
    } catch (Exception error) {
      logger.error("Error closing server socket", error);
    }

    if (threadTask != null && isThreadTaskActive()) {
      threadTask.cancel();
    }
  }

  /**
   * Handles an incoming client connection on the local server socket. This method
   * reads the HTTP request from the client, parses the method, path, query parameters,
   * and body, then routes the request to the appropriate handler via
   * {@link #routeRequest(String, String, String, String)}.
   *
   * <p><strong>Request parsing:</strong>
   * <ul>
   * <li>Parses the first line to extract HTTP method and path with query.</li>
   * <li>Reads headers to find the Content-Length for request bodies.</li>
   * <li>Reads the request body if Content-Length is greater than 0.</li>
   * <li>Splits path and query parameters for routing.</li>
   * </ul>
   *
   * <p>Content-Type is determined based on the path:
   * <ul>
   * <li>/docs → text/html</li>
   * <li>.jpg/.jpeg → image/jpeg</li>
   * <li>.png → image/png</li>
   * <li>Other → application/json</li>
   * </ul>
   *
   * <p>Responses are sent via {@link #sendResponse(Socket, int, String, String)}.
   * All exceptions are caught and logged, and the socket is closed in the finally block.
   *
   * @param socket The client socket to handle.
   * @see #routeRequest(String, String, String, String)
   * @see #sendResponse(Socket, int, String, String)
   */
  private void handleClient(Socket socket) {
    try {
      InputStream inputStream = socket.getInputStream();
      InputStreamReader inputStreamReader = new InputStreamReader(inputStream);
      BufferedReader reader = new BufferedReader(inputStreamReader);
      String line = reader.readLine();
      if (line == null) return;

      String[] parts = line.split(" ");
      if (parts.length < 2) return;

      String method = parts[0];
      String pathAndQuery = parts[1];

      int contentLength = 0;
      String lineHeader = reader.readLine();
      while (lineHeader != null && !lineHeader.isEmpty()) {
        if (lineHeader.toLowerCase().startsWith("content-length:")) {
          String trimmed = lineHeader.substring("Content-Length:".length()).trim();
          contentLength = Integer.parseInt(trimmed);
        }
        lineHeader = reader.readLine();
      }

      StringBuilder bodyBuilder = new StringBuilder();
      if (contentLength > 0) {
        char[] buffer = new char[contentLength];
        int totalRead = 0;
        while (totalRead < contentLength) {
          int read = reader.read(buffer, totalRead,
              contentLength - totalRead);
          if (read == -1) break;
          totalRead += read;
        }
        bodyBuilder.append(buffer, 0, totalRead);
      }

      String body = bodyBuilder.toString();

      int questionMarkIndex = pathAndQuery.indexOf('?');
      String path = (questionMarkIndex != -1) ?
          pathAndQuery.substring(0, questionMarkIndex) : pathAndQuery;

      String query = (questionMarkIndex != -1) ?
          pathAndQuery.substring(questionMarkIndex + 1) : "";

      logger.debug("Incoming: " + method + " " + pathAndQuery);

      var responsePair = routeRequest(method, path, query, body);

      String contentType;
      if (path.equals("/docs") || path.equals("/docs/")) {
        contentType = "text/html; charset=utf-8";
      } else if (path.endsWith(".jpg") || path.endsWith(".jpeg")) {
        contentType = "image/jpeg";
      } else if (path.endsWith(".png")) {
        contentType = "image/png";
      } else {
        contentType = "application/json; charset=utf-8";
      }

      sendResponse(socket, responsePair.getFirst(), responsePair.getSecond(), contentType);
    } catch (Exception error) {
      logger.error("Error handling client", error);
      try {
        sendResponse(socket, 500, "{\"code\": 500, \"msg\": \"Internal Server Error\"}");
      } catch (Exception socketFailure) {
        logger.error("Error sending error response", socketFailure);
      }
    } finally {
      try {
        socket.close();
      } catch (Exception closeFailure) {
        logger.error("Error closing socket", closeFailure);
      }
    }
  }

  /**
   * Sends an HTTP response to the client socket with the specified status code,
   * response body, and content type. This method constructs a complete HTTP/1.1
   * response including headers, then writes both headers and body to the output stream.
   *
   * <p><strong>Response format:</strong>
   * <ul>
   * <li>Status line: {@code HTTP/1.1 {statusCode} OK}</li>
   * <li>Content-Type header: User-provided content type.</li>
   * <li>Content-Length header: Length of the response body in bytes.</li>
   * <li>Connection: close</li>
   * <li>Access-Control-Allow-Origin: * (CORS enabled for all origins).</li>
   * </ul>
   *
   * <p>Body encoding is handled differently based on content type:
   * <ul>
   * <li>Image content types (image/*) → ISO_8859_1 encoding.</li>
   * <li>All other content types → UTF-8 encoding.</li>
   * </ul>
   *
   * @param socket      The client socket to send the response to.
   * @param statusCode  The HTTP status code (e.g., 200, 404, 500).
   * @param body        The response body content.
   * @param contentType The Content-Type header value (e.g., "application/json").
   */
  private void sendResponse(Socket socket, int statusCode,
                            String body, String contentType) {
    try {
      OutputStream output = socket.getOutputStream();

      byte[] bodyBytes;
      if (contentType.startsWith("image/"))
        bodyBytes = body.getBytes(StandardCharsets.ISO_8859_1);
      else bodyBytes = body.getBytes(StandardCharsets.UTF_8);

      String responseHeaders = "HTTP/1.1 " + statusCode + " OK\r\n" +
          "Content-Type: " + contentType + "\r\n" +
          "Content-Length: " + bodyBytes.length + "\r\n" +
          "Connection: close\r\n" +
          "Access-Control-Allow-Origin: *\r\n" +
          "\r\n";

      output.write(responseHeaders.getBytes(StandardCharsets.UTF_8));
      output.write(bodyBytes);
      output.flush();
    } catch (IOException error) {
      logger.error("Error sending response", error);
    }
  }

  /**
   * Convenience overload of {@link #sendResponse(Socket, int, String, String)}
   * that sends a response with JSON content type. This method delegates to the
   * full version with the content type set to "application/json; charset=utf-8".
   *
   * <p>This is the most commonly used response type for API endpoints, providing
   * a simplified call signature for JSON responses.
   *
   * @param socket     The client socket to send the response to.
   * @param statusCode The HTTP status code (e.g., 200, 404, 500).
   * @param body       The JSON response body content.
   * @see #sendResponse(Socket, int, String, String)
   */
  private void sendResponse(Socket socket, int statusCode, String body) {
    sendResponse(socket, statusCode, body, "application/json; charset=utf-8");
  }

  /**
   * Routes an incoming HTTP request to the appropriate handler based on the path,
   * method, query parameters, and request body. This method serves as the main
   * request dispatcher for the local MovieBox server, handling API endpoints,
   * static content, and mock responses.
   *
   * <p><strong>Supported endpoints:</strong>
   * <ul>
   * <li><strong>Authentication:</strong> /user-info, /login, /register, /logout, /request-otp</li>
   * <li><strong>Content Discovery:</strong> /trending, /discovery, /search, /search-suggestions</li>
   * <li><strong>Subject Details:</strong> /detail/{subjectId} - Enriches with cast, dubs, detectors</li>
   * <li><strong>Episodes:</strong> /episodes/{seriesId} - Returns season/episode data for TV shows</li>
   * <li><strong>Streaming:</strong> /stream/{subjectId}?season=&episode=&quality= - Returns video stream</li>
   * <li><strong>Categories:</strong> /movies, /anime, /asian, /western, /short-tv, /kids</li>
   * <li><strong>Profile:</strong> /modify, /sts-token, /upload-avatar</li>
   * <li><strong>Watchlist:</strong> /wefeed-mobile-bff/subject-api/want-to-see, /see-list-v2</li>
   * <li><strong>Static:</strong> /docs, /uploads/avatar.jpg</li>
   * </ul>
   *
   * <p>For most endpoints, the method makes an official API request via
   * {@link #makeOfficialRequest(String, String, Map, String)}, parses the response,
   * and transforms it into the expected format. Fallback mock responses are
   * provided when the official API is unavailable.
   *
   * @param method The HTTP method (GET, POST, PUT).
   * @param path   The request path (e.g., "/detail/12345", "/login").
   * @param query  The raw query string (e.g., "page=1&q=matrix").
   * @param body   The request body as a string (for POST/PUT requests).
   * @return A {@link ApiResponse} containing the HTTP status code and response body.
   * @see #makeOfficialRequest(String, String, Map, String)
   * @see #mapItem(Map)
   * @see #formatTabSections(List)
   */
  @SuppressWarnings("unchecked")
  private ApiResponse routeRequest(String method, String path, String query, String body) {
    try {
      Map<String, String> qParams = parseQueryParams(query);

      switch (path) {
        case "/docs", "/docs/" -> {
          return new ApiResponse(200, RawHtmlLoader
              .loadLocalServerHtml(getApplication()));
        }
        case "/user-info" -> {
          SharedPreferences prefs = getApplication()
              .getSharedPreferences("moviebox_prefs", Context.MODE_PRIVATE);
          String token = prefs.getString("auth_token", null);

          if (token == null || token.isEmpty()) {
            return new ApiResponse(200, "{\"logged_in\": false, \"mode\": \"Guest Access\", \"session_id\": " +
                "\"local_session\"}");
          } else {
            String rawProfile;
            try {
              rawProfile = makeOfficialRequest("GET", "/wefeed-mobile-bff/user-api/profile/v2");
            } catch (Exception e) {
              rawProfile = "";
            }

            Map<String, Object> responseMap;
            try {
              responseMap = parseJsonToMap(rawProfile);
            } catch (Exception e) {
              logger.error("Error parsing profile response", e);
              responseMap = new HashMap<>();
            }

            Object dataObj = responseMap.get("data");
            Map<String, Object> userMap = null;

            if (dataObj instanceof Map<?, ?> rawMap) {
              userMap = new HashMap<>();
              for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
                if (entry.getKey() instanceof String) {
                  userMap.put((String) entry.getKey(), entry.getValue());
                }
              }
            } else {
              String userInfoJson = prefs.getString("user_info_json", null);
              if (userInfoJson != null && !userInfoJson.isEmpty()) {
                try {
                  userMap = parseJsonToMap(userInfoJson);
                } catch (Exception error) {
                  logger.error("Error parsing user info", error);
                }
              }
            }

            Map<String, Object> userInfo = safeGetMap(userMap, "userInfo");
            Map<String, Object> vipInfo = safeGetMap(userMap, "vipInfo");
            Map<String, Object> mySubject = safeGetMap(userMap, "mySubject");
            Map<String, Object> favoriteInfo = safeGetMap(userMap, "favoriteInfo");

            Map<String, Object> targetUser = new HashMap<>();
            targetUser.put("username", getFirstNonNull(
                userInfo != null ? userInfo.get("username") : null,
                userMap != null ? userMap.get("userName") : null,
                userMap != null ? userMap.get("nickname") : null,
                userInfo != null ? userInfo.get("nickname") : null,
                "User"
            ));

            targetUser.put("nickname", getFirstNonNull(
                userInfo != null ? userInfo.get("nickname") : null,
                userMap != null ? userMap.get("nickname") : null,
                "User"
            ));

            targetUser.put("avatar", getFirstNonNull(
                userInfo != null ? userInfo.get("avatar") : null,
                userMap != null ? userMap.get("avatarUrl") : null,
                ""
            ));

            targetUser.put("email", getFirstNonNull(
                userInfo != null ? userInfo.get("mail") : null,
                userMap != null ? userMap.get("email") : null,
                ""
            ));

            boolean isVip = (vipInfo != null &&
                Boolean.TRUE.equals(vipInfo.get("isActive"))) ||
                (userMap != null && userMap.get("vip") != null &&
                    toInt(String.valueOf(userMap.get("vip"))) == 1);

            targetUser.put("vip", isVip ? 1 : 0);
            targetUser.put("userId", getFirstNonNull(
                userInfo != null ? userInfo.get("userId") : null,
                userMap != null ? userMap.get("userId") : null,
                ""
            ));

            targetUser.put("vipExpire", vipInfo != null
                ? String.valueOf(vipInfo.get("expiryDate")) : "");

            targetUser.put("vipDaysLeft", vipInfo != null &&
                vipInfo.get("daysLeft") != null ?
                toInt(String.valueOf(vipInfo.get("daysLeft"))) : 0);

            targetUser.put("vipPoint", vipInfo != null &&
                vipInfo.get("point") != null ?
                toInt(String.valueOf(vipInfo.get("point"))) : 0);

            targetUser.put("wantToSeeCount", mySubject != null &&
                mySubject.get("wantToSeeCount") != null ?
                toInt(String.valueOf(mySubject.get("wantToSeeCount"))) : 0);

            targetUser.put("haveSeenCount", mySubject != null &&
                mySubject.get("haveSeenCount") != null ?
                toInt(String.valueOf(mySubject.get("haveSeenCount"))) : 0);

            targetUser.put("favoriteCount", favoriteInfo != null &&
                favoriteInfo.get("favoriteCount") != null ?
                toInt(String.valueOf(favoriteInfo.get("favoriteCount"))) : 0);

            Map<String, Object> responseObj = new HashMap<>();
            responseObj.put("logged_in", true);
            responseObj.put("mode", "Official Account");
            responseObj.put("user", targetUser);
            responseObj.put("session_id", "local_session");

            return new ApiResponse(200, toJsonString(responseObj));
          }
        }
        case "/request-otp" -> {
          Map<String, Object> requestMap = parseJsonToMap(body);
          String account = String.valueOf(requestMap.get("account"));
          int type = requestMap.get("type") != null ?
              toInt(String.valueOf(requestMap.get("type"))) : 1;

          Map<String, Object> payload = new HashMap<>();
          payload.put("package_name", "com.community.mbox.in");
          payload.put("type", type);
          payload.put("mail", account);
          payload.put("authType", 1);

          String payloadString = toJsonString(payload);
          String rawResponse = makeOfficialRequest("POST",
              "/wefeed-mobile-bff/user-api/get-sms-code", new HashMap<>(),
              payloadString);

          Map<String, Object> responseMap = parseJsonToMap(rawResponse);
          int code = responseMap.get("code") != null ?
              toInt(String.valueOf(responseMap.get("code"))) : -1;

          if (code == 0 || code == 200) {
            return new ApiResponse(200,
                "{\"status\": \"success\", \"msg\": \"OTP Sent\"}");

          } else {
            String msg = String.valueOf(getFirstNonNull(
                String.valueOf(responseMap.get("msg")),
                String.valueOf(responseMap.get("message")),
                "Failed to send OTP"
            ));
            return new ApiResponse(400,
                "{\"status\": \"error\", \"message\": \"" + msg + "\"}");
          }
        }
        case "/login" -> {
          Map<String, Object> requestMap = parseJsonToMap(body);
          String account = String.valueOf(requestMap.get("account"));
          String password = String.valueOf(requestMap.get("password"));

          String hashedPwd = md5(password);
          Map<String, Object> payload = new HashMap<>();
          payload.put("password", hashedPwd);
          payload.put("package_name", "com.community.mbox.in");
          payload.put("authType", 1);
          payload.put("type", 0);
          payload.put("mail", account);

          String payloadString = toJsonString(payload);
          String rawResponse = makeOfficialRequest("POST", "/wefeed-mobile-bff/user-api/login", new HashMap<>(),
              payloadString);

          Map<String, Object> responseMap = parseJsonToMap(rawResponse);
          int code = responseMap.get("code") != null ? toInt(String.valueOf(responseMap.get("code"))) : -1;
          Map<String, Object> data = (Map<String, Object>) responseMap.get("data");
          String token = data != null ? String.valueOf(data.get("token")) : null;

          if ((code == 0 || code == 200) && token != null && !token.isEmpty()) {
            SharedPreferences prefs = getApplication()
                .getSharedPreferences("moviebox_prefs", Context.MODE_PRIVATE);

            prefs.edit()
                .putString("auth_token", token)
                .putString("user_info_json", toJsonString(data))
                .apply();

            Map<String, Object> targetResponse = new HashMap<>();
            targetResponse.put("status", "success");

            Map<String, Object> userMap = new HashMap<>();
            userMap.put("username", getFirstNonNull(
                data.get("userName"), data.get("nickname"), account
            ));
            userMap.put("nickname", getFirstNonNull(data.get("nickname"), account));
            userMap.put("avatar", getFirstNonNull(data.get("avatarUrl"), ""));
            userMap.put("email", getFirstNonNull(data.get("email"), account));
            userMap.put("vip", getFirstNonNull(data.get("vip"), 0));
            userMap.put("userId", getFirstNonNull(data.get("userId"), ""));

            targetResponse.put("user", userMap);
            return new ApiResponse(200, toJsonString(targetResponse));
          } else {
            String msg = String.valueOf(getFirstNonNull(
                String.valueOf(responseMap.get("msg")),
                String.valueOf(responseMap.get("message")),
                "Login failed"
            ));
            return new ApiResponse(400, "{\"status\": \"error\", \"message\": \"" + msg + "\"}");
          }
        }
        case "/register" -> {
          Map<String, Object> requestMap = parseJsonToMap(body);
          String account = String.valueOf(requestMap.get("account"));
          String password = String.valueOf(requestMap.get("password"));
          String otp = String.valueOf(requestMap.get("otp"));

          String hashedPwd = md5(password);
          Map<String, Object> payload = new HashMap<>();
          payload.put("password", hashedPwd);
          payload.put("verificationCode", otp);
          payload.put("package_name", "com.community.mbox.in");
          payload.put("authType", 1);
          payload.put("type", 1);
          payload.put("mail", account);

          String payloadString = toJsonString(payload);
          Log.d("LocalMovieBoxServer", "Register payload: " + payloadString);
          String rawResponse = makeOfficialRequest("POST",
              "/wefeed-mobile-bff/user-api/register", new HashMap<>(), payloadString);

          logger.debug("Register rawResponse: " + rawResponse);

          Map<String, Object> responseMap = parseJsonToMap(rawResponse);
          int code = responseMap.get("code") != null ?
              toInt(String.valueOf(responseMap.get("code"))) : -1;
          Map<String, Object> data = (Map<String, Object>) responseMap.get("data");

          if (code == 0 || code == 200) {
            Map<String, Object> targetResponse = new HashMap<>();
            targetResponse.put("status", "success");

            Map<String, Object> userMap = new HashMap<>();
            userMap.put("username", getFirstNonNull(
                data != null ? data.get("userName") : null, account
            ));
            userMap.put("nickname", getFirstNonNull(
                data != null ? data.get("nickname") : null, account
            ));
            userMap.put("avatar", getFirstNonNull(
                data != null ? data.get("avatarUrl") : null, ""
            ));
            userMap.put("email", getFirstNonNull(
                data != null ? data.get("email") : null, account
            ));
            userMap.put("vip", getFirstNonNull(
                data != null ? data.get("vip") : null, 0
            ));
            userMap.put("userId", getFirstNonNull(
                data != null ? data.get("userId") : null, ""
            ));

            targetResponse.put("user", userMap);
            return new ApiResponse(200, toJsonString(targetResponse));
          } else {
            String msg = String.valueOf(getFirstNonNull(
                String.valueOf(responseMap.get("msg")),
                String.valueOf(responseMap.get("message")),
                "Registration failed"
            ));
            return new ApiResponse(400, "{\"status\": \"error\", \"message\": \"" + msg + "\"}");
          }
        }
        case "/logout" -> {
          SharedPreferences prefs = getApplication()
              .getSharedPreferences("moviebox_prefs", Context.MODE_PRIVATE);
          prefs.edit().remove("auth_token").remove("user_info_json").apply();
          return new ApiResponse(200, "{\"status\": \"success\"}");
        }
        case "/modify" -> {
          try {
            Map<String, Object> requestMap = parseJsonToMap(body);
            String nickname = String.valueOf(requestMap.get("nickname"));
            String avatar = String.valueOf(requestMap.get("avatar"));

            Map<String, Object> payload = new HashMap<>();
            payload.put("nickname", nickname);
            if (!avatar.isEmpty()) {
              payload.put("avatar", avatar);
            }

            String payloadString = toJsonString(payload);
            String rawResponse = makeOfficialRequest("POST",
                "/wefeed-mobile-bff/user-api/modify", new HashMap<>(),
                payloadString);
            return new ApiResponse(200, rawResponse);
          } catch (Exception error) {
            logger.error("Error modifying profile", error);
            return new ApiResponse(500,
                "{\"code\": 500, \"message\": \"" + error.getMessage() + "\"}");
          }
        }
        case "/sts-token" -> {
          try {
            String rawResponse = makeOfficialRequest("GET",
                "/wefeed-mobile-bff/upload/sts-token/v2");
            return new ApiResponse(200, rawResponse);
          } catch (Exception e) {
            return new ApiResponse(500,
                "{\"code\": 500, \"message\": \"" + e.getMessage() + "\"}");
          }
        }
        case "/upload-avatar" -> {
          try {
            Map<String, Object> requestMap = parseJsonToMap(body);
            String base64Str = String.valueOf(requestMap.get("image"));

            if (!base64Str.isEmpty()) {
              byte[] decodedBytes = Base64.decode(base64Str, Base64.NO_WRAP);
              File file = new File(application.getFilesDir(), "avatar.jpg");
              FileOutputStream fos = new FileOutputStream(file);
              fos.write(decodedBytes);
              fos.close();
              return new ApiResponse(200,
                  "{\"status\": \"success\", \"url\": \"http://127.0.0.1:3000/uploads/avatar" +
                      ".jpg\"}");
            } else {
              return new ApiResponse(400,
                  "{\"status\": \"error\", \"message\": \"Image data is empty\"}");
            }
          } catch (Exception error) {
            logger.error("Error uploading avatar", error);
            return new ApiResponse(500,
                "{\"status\": \"error\", \"message\": \"" + error.getMessage() + "\"}");
          }
        }
        case "/uploads/avatar.jpg" -> {
          try {
            File file = new File(getApplication().getFilesDir(), "avatar.jpg");
            if (file.exists()) {
              byte[] bytes = new byte[(int) file.length()];
              FileInputStream fis = new FileInputStream(file);
              fis.read(bytes);
              fis.close();
              String bodyString = new String(bytes, StandardCharsets.ISO_8859_1);
              return new ApiResponse(200, bodyString);
            } else {
              return new ApiResponse(404, "Not Found");
            }
          } catch (Exception error) {
            logger.error("Error reading avatar file", error);
            return new ApiResponse(500,
                error.getMessage() != null ? error.getMessage() : "Error");
          }
        }
        case "/wefeed-mobile-bff/subject-api/want-to-see" -> {
          try {
            String rawResponse = makeOfficialRequest("POST",
                "/wefeed-mobile-bff/subject-api/want-to-see",
                new HashMap<>(), body);
            return new ApiResponse(200, rawResponse);
          } catch (Exception error) {
            logger.error("Error making request", error);
            return new ApiResponse(500,
                "{\"code\": 500, \"message\": \"" + error.getMessage() + "\"}");
          }
        }
        case "/wefeed-mobile-bff/subject-api/see-list-v2" -> {
          try {
            String page = qParams.getOrDefault("page", "1");
            String pageSize = qParams.getOrDefault("pageSize", "20");
            String seeType = qParams.getOrDefault("seeType", "1");
            Map<String, String> params = new HashMap<>();
            params.put("page", page);
            params.put("pageSize", pageSize);
            params.put("seeType", seeType);
            String rawResponse = makeOfficialRequest("GET",
                "/wefeed-mobile-bff/subject-api/see-list-v2", params);
            return new ApiResponse(200, rawResponse);
          } catch (Exception error) {
            logger.error("Error making request", error);
            return new ApiResponse(500,
                "{\"code\": 500, \"message\": \"" + error.getMessage() + "\"}");
          }
        }
        case "/trending" -> {
          try {
            String rawResponse = makeOfficialRequest("POST",
                "/wefeed-mobile-bff/subject-api/trending/v2",
                new HashMap<>(), "{}");
            Map<String, Object> responseMap = parseJsonToMap(rawResponse);
            Map<String, Object> dataMap = (Map<String, Object>) responseMap.get("data");

            List<Map<String, Object>> list = null;
            if (dataMap != null) {
              list = (List<Map<String, Object>>)
                  getFirstNonNull(dataMap.get("list"), dataMap.get("items"),
                      dataMap.get("subjects"));
            }

            if (list == null) {
              list = (List<Map<String, Object>>) responseMap.get("data");
            }

            if (list == null) {
              list = new ArrayList<>();
            }

            List<Map<String, Object>> mapped = new ArrayList<>();
            for (Map<String, Object> item : list) {
              Map<String, Object> mappedItem = mapItem(item);
              if (mappedItem != null) {
                mapped.add(mappedItem);
              }
            }

            Map<String, Object> responseBody = new HashMap<>();
            responseBody.put("code", 0);
            responseBody.put("data", mapped);
            return new ApiResponse(200, toJsonString(responseBody));
          } catch (Exception e) {
            Log.e("LocalMovieBoxServer", "Trending error: " + e.getMessage());
            Map<String, Object> responseBody = new HashMap<>();
            responseBody.put("code", 0);
            responseBody.put("data", new ArrayList<>());
            return new ApiResponse(200, toJsonString(responseBody));
          }
        }
        case "/discovery" -> {
          try {
            String rawResponse = makeOfficialRequest("POST",
                "/wefeed-mobile-bff/subject-api/top-rec", new HashMap<>(),
                "{}");
            Map<String, Object> responseMap = parseJsonToMap(rawResponse);
            Map<String, Object> dataMap = (Map<String, Object>) responseMap.get("data");
            List<Map<String, Object>> list = null;

            if (dataMap != null) {
              list = (List<Map<String, Object>>)
                  getFirstNonNull(dataMap.get("list"), dataMap.get("items"),
                      dataMap.get("subjects"));
            }

            if (list == null) {
              list = (List<Map<String, Object>>) responseMap.get("data");
            }

            if (list == null) {
              list = new ArrayList<>();
            }

            List<Map<String, Object>> mapped = new ArrayList<>();
            for (Map<String, Object> item : list) {
              Map<String, Object> mappedItem = mapItem(item);
              if (mappedItem != null) {
                mapped.add(mappedItem);
              }
            }

            Map<String, Object> responseBody = new HashMap<>();
            responseBody.put("code", 0);
            responseBody.put("data", mapped);
            return new ApiResponse(200, toJsonString(responseBody));
          } catch (Exception error) {
            logger.error("Discovery error: " + error.getMessage());
            Map<String, Object> responseBody = new HashMap<>();
            responseBody.put("code", 0);
            responseBody.put("data", new ArrayList<>());
            return new ApiResponse(200, toJsonString(responseBody));
          }
        }
        case "/search" -> {
          String q = qParams.getOrDefault("q", "");
          int page = 1;
          if (qParams.containsKey("page")) {
            try {
              String pageStr = qParams.get("page");
              page = pageStr != null ? Integer.parseInt(pageStr) : 1;
            } catch (NumberFormatException error) {
              logger.error("Invalid page number: " + error.getMessage());
            }
          }

          try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("keyword", q);
            payload.put("page", page);
            payload.put("pageSize", 20);

            String payloadString = toJsonString(payload);
            String rawResponse = makeOfficialRequest("POST",
                "/wefeed-mobile-bff/subject-api/search", new HashMap<>(),
                payloadString);
            Map<String, Object> responseMap = parseJsonToMap(rawResponse);
            Map<String, Object> dataMap = (Map<String, Object>) responseMap.get("data");
            List<Map<String, Object>> list = null;

            if (dataMap != null) {
              list = (List<Map<String, Object>>)
                  getFirstNonNull(dataMap.get("list"), dataMap.get("items"),
                      dataMap.get("subjects"));
            }

            if (list == null) {
              list = (List<Map<String, Object>>) responseMap.get("data");
            }

            if (list == null) {
              list = new ArrayList<>();
            }

            List<Map<String, Object>> mapped = new ArrayList<>();
            for (Map<String, Object> item : list) {
              Map<String, Object> mappedItem = mapItem(item);
              if (mappedItem != null) {
                mapped.add(mappedItem);
              }
            }

            Map<String, Object> responseBody = new HashMap<>();
            responseBody.put("code", 0);
            Map<String, Object> data = new HashMap<>();
            data.put("items", mapped);
            responseBody.put("data", data);
            return new ApiResponse(200, toJsonString(responseBody));
          } catch (Exception error) {
            logger.error("Search error: " + error.getMessage());
            Map<String, Object> responseBody = new HashMap<>();
            responseBody.put("code", 0);
            Map<String, Object> data = new HashMap<>();
            data.put("items", new ArrayList<>());
            responseBody.put("data", data);
            return new ApiResponse(200, toJsonString(responseBody));
          }
        }
        case "/search-suggestions" -> {
          String q = qParams.getOrDefault("q", "");
          try {
            if (q != null && !q.isEmpty()) {
              Map<String, Object> payload = new HashMap<>();
              payload.put("keyword", q);
              payload.put("page", 1);
              payload.put("pageSize", 20);

              String payloadString = toJsonString(payload);
              String rawResponse = makeOfficialRequest("POST",
                  "/wefeed-mobile-bff/subject-api/search", new HashMap<>()
                  , payloadString);
              Map<String, Object> responseMap = parseJsonToMap(rawResponse);
              Map<String, Object> dataMap = (Map<String, Object>) responseMap.get("data");
              List<Map<String, Object>> list = null;

              if (dataMap != null) {
                list = (List<Map<String, Object>>)
                    getFirstNonNull(dataMap.get("list"), dataMap.get("items"),
                        dataMap.get("subjects"));
              }

              if (list == null) {
                list = (List<Map<String, Object>>) responseMap.get("data");
              }

              if (list == null) {
                list = new ArrayList<>();
              }

              List<String> suggestions = new ArrayList<>();
              for (Map<String, Object> item : list) {
                String suggestion = String.valueOf(getFirstNonNull(
                    String.valueOf(item.get("title")),
                    String.valueOf(item.get("name")),
                    String.valueOf(item.get("keyword"))
                ));
                if (suggestion != null) {
                  suggestions.add(suggestion);
                }
              }

              Map<String, Object> responseBody = new HashMap<>();
              responseBody.put("code", 0);
              responseBody.put("data", suggestions);
              return new ApiResponse(200, toJsonString(responseBody));
            } else {
              Map<String, String> params = new HashMap<>();
              params.put("page", "1");
              params.put("pageSize", "10");
              String rawResponse = makeOfficialRequest("GET",
                  "/wefeed-mobile-bff/subject-api/search-rank", params);
              Map<String, Object> responseMap = parseJsonToMap(rawResponse);
              Map<String, Object> dataMap = (Map<String, Object>) responseMap.get("data");
              List<Map<String, Object>> list = null;

              if (dataMap != null) {
                list = (List<Map<String, Object>>)
                    getFirstNonNull(dataMap.get("list"), dataMap.get("items"),
                        dataMap.get("subjects"), dataMap.get("keywords"));
              }

              if (list == null) {
                list = (List<Map<String, Object>>) responseMap.get("data");
              }

              if (list == null) {
                list = new ArrayList<>();
              }

              List<String> suggestions = new ArrayList<>();
              for (Map<String, Object> item : list) {
                String suggestion = String.valueOf(getFirstNonNull(
                    String.valueOf(item.get("keyword")),
                    String.valueOf(item.get("title")),
                    String.valueOf(item.get("name"))
                ));

                if (suggestion != null) {
                  suggestions.add(suggestion);
                }
              }

              Map<String, Object> responseBody = new HashMap<>();
              responseBody.put("code", 0);
              responseBody.put("data", suggestions);
              return new ApiResponse(200, toJsonString(responseBody));
            }
          } catch (Exception e) {
            logger.error("Search-suggestions fallback triggered: " + e.getMessage());
            List<String> suggestions =
                Arrays.asList("Matrix", "Spider-Man", "Dune", "Oppenheimer", "Interstellar");
            Map<String, Object> responseBody = new HashMap<>();
            responseBody.put("code", 0);
            responseBody.put("data", suggestions);
            return new ApiResponse(200, toJsonString(responseBody));
          }
        }
      }

      if (path.startsWith("/detail/")) {
        String subjectId = path.substring("/detail/".length());
        int queryIndex = subjectId.indexOf('?');
        int slashIndex = subjectId.indexOf('/');
        if (queryIndex != -1) subjectId = subjectId.substring(0, queryIndex);
        if (slashIndex != -1) subjectId = subjectId.substring(0, slashIndex);

        try {
          Map<String, String> params = new HashMap<>();
          params.put("subjectId", subjectId);
          String rawResponse = makeOfficialRequest("GET", "/wefeed-mobile-bff/subject-api/get", params);
          Map<String, Object> responseMap = parseJsonToMap(rawResponse);
          Map<String, Object> data = (Map<String, Object>) responseMap.get("data");
          if (data == null) return new ApiResponse(404, "{\"code\": 1, \"msg\": \"Not found\"}");

          List<Map<String, Object>> dubsList = (List<Map<String, Object>>) data.get("dubs");
          if (dubsList == null) dubsList = new ArrayList<>();
          Map<String, Object> originalDub = null;
          for (Map<String, Object> dub : dubsList) {
            if (Boolean.TRUE.equals(dub.get("original")) ||
                (dub.get("original") != null &&
                    Boolean.parseBoolean(String.valueOf(dub.get("original"))))) {
              originalDub = dub;
              break;
            }
          }

          String mainSubjectId = originalDub != null ?
              String.valueOf(originalDub.get("subjectId")) : null;
          if (mainSubjectId != null &&
              !mainSubjectId.isEmpty() &&
              !mainSubjectId.equals(subjectId)) {
            try {
              Map<String, String> mainParams = new HashMap<>();
              mainParams.put("subjectId", mainSubjectId);
              String mainResponseRaw = makeOfficialRequest("GET",
                  "/wefeed-mobile-bff/subject-api/get", mainParams);
              Map<String, Object> mainResponseMap = parseJsonToMap(mainResponseRaw);
              Map<String, Object> mainData = (Map<String, Object>) mainResponseMap.get("data");

              if (mainData != null) {
                Map<String, Object> mutableData = new HashMap<>(data);
                String[] keys = {"description", "duration", "year",
                    "imdbRating", "genres", "staffList", "actorList",
                    "totalSeasons", "totalEpisode"};

                for (String key : keys) {
                  Object mainVal = mainData.get(key);
                  Object currVal = data.get(key);
                  if (mainVal != null && (currVal == null || currVal.toString().isEmpty() ||
                      currVal.toString().equals("0") || currVal.toString().equals("0 min"))) {
                    mutableData.put(key, mainVal);
                  }
                }
                data = mutableData;
              }
            } catch (Exception error) {
              logger.error("Failed to fetch main detail for dub: " + error.getMessage());
            }
          }

          Map<String, Object> mapped = mapItem(data);
          if (mapped == null) mapped = data;
          Map<String, Object> mutableMapped = new HashMap<>(mapped);

          List<Map<String, Object>> rawCast = (List<Map<String, Object>>) getFirstNonNull(
              data.get("staffList"), data.get("actorList"));
          if (rawCast == null) rawCast = new ArrayList<>();

          List<Map<String, Object>> cast = new ArrayList<>();
          for (Map<String, Object> castMember : rawCast) {
            String name = String.valueOf(getFirstNonNull(
                String.valueOf(castMember.get("name")),
                String.valueOf(castMember.get("actorName")),
                "Unknown"
            ));

            String role = String.valueOf(getFirstNonNull(
                String.valueOf(castMember.get("character")),
                String.valueOf(castMember.get("role")),
                "Cast"
            ));

            String avatar = String.valueOf(
                getFirstNonNull(
                    String.valueOf(castMember.get("avatarUrl")),
                    String.valueOf(castMember.get("avatar")),
                    String.valueOf(castMember.get("photo")),
                    String.valueOf(castMember.get("poster")),
                    ""
                ));

            Map<String, Object> castEntry = new HashMap<>();
            castEntry.put("name", name);
            castEntry.put("role", role);
            castEntry.put("avatar", avatar);
            cast.add(castEntry);
          }
          mutableMapped.put("cast", cast);

          List<Map<String, Object>> consolidatedDetectors = new ArrayList<>();
          List<Map<String, Object>> rawDubs = (List<Map<String, Object>>) data.get("dubs");
          if (rawDubs == null) rawDubs = new ArrayList<>();

          for (Map<String, Object> dub : rawDubs) {
            if (dub.get("subjectId") == null) continue;
            String dubSubId = String.valueOf(dub.get("subjectId"));
            Map<String, Object> detector = new HashMap<>();
            detector.put("resourceId", "dub_" + dubSubId);
            detector.put("name", getFirstNonNull(dub.get("lanName"), "Custom Dub"));
            detector.put("totalEpisode", 0);
            consolidatedDetectors.add(detector);
          }

          List<Map<String, Object>> detectors =
              (List<Map<String, Object>>) data.get("resourceDetectors");
          if (detectors == null) detectors = new ArrayList<>();

          for (Map<String, Object> d : detectors) {
            if (d.get("resourceId") == null) continue;
            String resId = String.valueOf(d.get("resourceId"));
            Map<String, Object> detector = new HashMap<>();
            detector.put("resourceId", "res_" + resId);
            detector.put("name", getFirstNonNull(d.get("name"), d.get("uploadBy"), "Resource"));
            detector.put("totalEpisode", getFirstNonNull(d.get("totalEpisode"), 0));
            consolidatedDetectors.add(detector);
          }

          mutableMapped.put("resourceDetectors", consolidatedDetectors);

          Map<String, Object> responseBody = new HashMap<>();
          responseBody.put("code", 0);
          responseBody.put("data", mutableMapped);
          return new ApiResponse(200, toJsonString(responseBody));

        } catch (Exception error) {
          logger.error("Detail fallback triggered: " + error.getMessage());
          List<Map<String, Object>> mockTrending = getMockTrending();
          Map<String, Object> mockMovie = null;
          for (Map<String, Object> item : mockTrending) {
            if (subjectId.equals(item.get("subjectId"))) {
              mockMovie = item;
              break;
            }
          }

          if (mockMovie == null && !mockTrending.isEmpty()) {
            mockMovie = mockTrending.get(0);
          }

          if (mockMovie == null) mockMovie = new HashMap<>();

          Map<String, Object> responseBody = buildMovieResponse(mockMovie, subjectId);
          return new ApiResponse(200, toJsonString(responseBody));
        }
      }

      if (path.startsWith("/episodes/")) {
        String seriesId = path.substring("/episodes/".length());
        int queryIndex = seriesId.indexOf('?');
        int slashIndex = seriesId.indexOf('/');
        if (queryIndex != -1) seriesId = seriesId.substring(0, queryIndex);
        if (slashIndex != -1) seriesId = seriesId.substring(0, slashIndex);

        try {
          Map<String, String> params = new HashMap<>();
          params.put("subjectId", seriesId);
          String rawResponse = makeOfficialRequest("GET",
              "/wefeed-mobile-bff/subject-api/season-info", params);
          Map<String, Object> responseMap = parseJsonToMap(rawResponse);
          Map<String, Object> data = (Map<String, Object>) responseMap.get("data");
          if (data == null) data = responseMap;

          List<Map<String, Object>> rawSeasons = (List<Map<String, Object>>) getFirstNonNull(
              data.get("seasons"), data.get("seasonList"), data.get("list"));
          if (rawSeasons == null) rawSeasons = new ArrayList<>();

          List<Map<String, Object>> mappedSeasons = new ArrayList<>();

          for (Map<String, Object> sRaw : rawSeasons) {
            Object num = getFirstNonNull(sRaw.get("se"), sRaw.get("seasonNumber"), 1);
            List<Map<String, Object>> eps = new ArrayList<>();

            Object pool = getFirstNonNull(
                sRaw.get("allEp"), sRaw.get("epList"), sRaw.get("episodeList"),
                sRaw.get("episodes"), sRaw.get("list"), sRaw.get("items"));

            if (pool instanceof String) {
              String[] epNums = ((String) pool).split(",");
              for (String eNum : epNums) {
                if (!eNum.isEmpty()) {
                  Map<String, Object> ep = new HashMap<>();
                  ep.put("episodeNumber", eNum);
                  ep.put("title", "Episode " + eNum);
                  ep.put("id", seriesId + "_" + num + "_" + eNum);
                  eps.add(ep);
                }
              }
            } else if (pool instanceof List) {
              for (Object item : (List<?>) pool) {
                if (item instanceof Map<?, ?> itemMap) {
                  Object en = getFirstNonNull(itemMap.get("ep"),
                      itemMap.get("episodeNumber"), itemMap.get(
                          "episode_number"));

                  if (en != null) {
                    Map<String, Object> ep = new HashMap<>();
                    ep.put("episodeNumber", en.toString());
                    ep.put("title", getFirstNonNull(itemMap.get("title"), "Episode " + en));
                    ep.put("id", seriesId + "_" + num + "_" + en);
                    eps.add(ep);
                  }
                } else if (item != null) {
                  Map<String, Object> ep = new HashMap<>();
                  ep.put("episodeNumber", item.toString());
                  ep.put("title", "Episode " + item);
                  ep.put("id", seriesId + "_" + num + "_" + item);
                  eps.add(ep);
                }
              }
            }

            if (eps.isEmpty()) {
              Object maxEpVal = getFirstNonNull(sRaw.get("maxEp"), sRaw.get("max_ep"), 0);
              int maxEp = toInt(String.valueOf(maxEpVal));
              if (maxEp > 0) {
                for (int i = 1; i <= maxEp; i++) {
                  Map<String, Object> ep = new HashMap<>();
                  ep.put("episodeNumber", String.valueOf(i));
                  ep.put("title", "Episode " + i);
                  ep.put("id", seriesId + "_" + num + "_" + i);
                  eps.add(ep);
                }
              }
            }

            if (!eps.isEmpty()) {
              Map<String, Object> season = new HashMap<>();
              season.put("seasonNumber", num);
              season.put("episodes", eps);
              mappedSeasons.add(season);
            }
          }

          if (mappedSeasons.isEmpty()) {
            throw new Exception("No seasons from official API");
          }

          Map<String, Object> responseBody = new HashMap<>();
          responseBody.put("code", 0);
          Map<String, Object> dataMap = new HashMap<>();
          dataMap.put("seasons", mappedSeasons);
          responseBody.put("data", dataMap);
          return new ApiResponse(200, toJsonString(responseBody));
        } catch (Exception e) {
          logger.error("Episodes fallback triggered: " + e.getMessage());
          Map<String, Object> responseBody = buildSeriesResponse(seriesId);
          return new ApiResponse(200, toJsonString(responseBody));
        }
      }

      if (path.startsWith("/stream/")) {
        String subjectId = path.substring("/stream/".length());
        int queryIndex = subjectId.indexOf('?');
        int slashIndex = subjectId.indexOf('/');
        if (queryIndex != -1) subjectId = subjectId.substring(0, queryIndex);
        if (slashIndex != -1) subjectId = subjectId.substring(0, slashIndex);

        String season = qParams.getOrDefault("season", "1");
        String episode = qParams.getOrDefault("episode", "1");
        String quality = qParams.getOrDefault("quality", "720p");
        String resourceId = qParams.get("resource_id");

        try {
          boolean isMovie = false;
          String subResourceId = subjectId;
          try {
            Map<String, String> detailParams = new HashMap<>();
            detailParams.put("subjectId", subjectId);
            String detailResponseRaw = makeOfficialRequest("GET",
                "/wefeed-mobile-bff/subject-api/get", detailParams);
            Map<String, Object> detailResponse = parseJsonToMap(detailResponseRaw);
            Map<String, Object> detailData = (Map<String, Object>) detailResponse.get("data");
            Object type = getFirstNonNull(
                detailData != null ? detailData.get("subjectType") : null,
                detailData != null ? detailData.get("type") : null,
                1);
            isMovie = toInt(String.valueOf(type)) == 1;

            List<Map<String, Object>> detectors = detailData != null ?
                (List<Map<String, Object>>) detailData.get("resourceDetectors") : null;
            if (detectors == null) detectors = new ArrayList<>();
            if (!detectors.isEmpty() && detectors.get(0).get("resourceId") != null) {
              subResourceId = String.valueOf(detectors.get(0).get("resourceId"));
            } else {
              subResourceId = subjectId;
            }
          } catch (Exception ignored) {}

          String finalSubjectId = subjectId;
          String finalResourceId = null;
          if (resourceId != null) {
            if (resourceId.startsWith("dub_")) {
              finalSubjectId = resourceId.substring("dub_".length());
            } else if (resourceId.startsWith("res_")) {
              finalResourceId = resourceId.substring("res_".length());
            } else {
              finalResourceId = resourceId;
            }
          }

          String resSe = isMovie ? null : season;
          String resEp = isMovie ? null : episode;

          Map<String, String> params = new HashMap<>();
          params.put("subjectId", finalSubjectId);
          params.put("host", "api6.aoneroom.com");
          if (resSe != null) params.put("se", resSe);
          if (resEp != null) params.put("ep", resEp);
          if (finalResourceId != null) params.put("resourceId", finalResourceId);

          String rawResponse = makeOfficialRequest("GET",
              "/wefeed-mobile-bff/subject-api/play-info", params);
          Map<String, Object> responseMap = parseJsonToMap(rawResponse);
          Map<String, Object> data = (Map<String, Object>) responseMap.get("data");
          if (data == null) data = new HashMap<>();

          List<Map<String, Object>> streams = (List<Map<String, Object>>) getFirstNonNull(
              data.get("streamList"), data.get("streams"));
          if (streams == null) streams = new ArrayList<>();

          Object globalCookie = getFirstNonNull(responseMap.get("signCookie"), data.get("signCookie"), "");

          List<Map<String, Object>> prioritizedStreams = new ArrayList<>(streams);
          String workingUrl = "";
          String workingCookie = String.valueOf(globalCookie);

          if (!prioritizedStreams.isEmpty()) {
            prioritizedStreams.sort((s1, s2) -> {
              String u1 = String.valueOf(s1.get("url")).toLowerCase();
              String u2 = String.valueOf(s2.get("url")).toLowerCase();
              return Integer.compare(getStreamScore(u2), getStreamScore(u1));
            });

            Map<String, Object> bestStream = prioritizedStreams.get(0);
            String url = Objects.toString(bestStream.get("url"), "");
            String bestCookie = Objects.toString(bestStream.get("signCookie"), "");

            if (bestCookie.contains("urlprefix=")) {
              try {
                String base64Str = extractUrlPrefix(bestCookie);
                byte[] decodedPathBytes = Base64.decode(base64Str, Base64.DEFAULT);
                String decodedPath = new String(decodedPathBytes, StandardCharsets.UTF_8);
                url = decodedPath.endsWith("/") ? decodedPath + "index.mpd" : decodedPath + "/index.mpd";
                logger.info("Dummy video bypassed. Real URL: " + url);
              } catch (Exception bypassError) {
                logger.error("Failed to bypass dummy video: " + bypassError.getMessage());
              }
            }
            workingUrl = url;
            if (!bestCookie.isEmpty()) {
              workingCookie = bestCookie;
            }
          }

          List<Map<String, Object>> subtitlesMapped = new ArrayList<>();

          try {
            Map<String, String> subParams = new HashMap<>();
            subParams.put("subjectId", finalSubjectId);
            subParams.put("resourceId", subResourceId);
            subParams.put("episode", episode);
            String subResponseRaw = makeOfficialRequest("GET", "/wefeed-mobile-bff/subject-api/get-ext-captions",
                subParams);
            Map<String, Object> subResponseMap = parseJsonToMap(subResponseRaw);
            Map<String, Object> subData = (Map<String, Object>) subResponseMap.get("data");
            if (subData == null) subData = new HashMap<>();

            List<Map<String, Object>> extList = (List<Map<String, Object>>) getFirstNonNull(
                subData.get("extCaptions"), subData.get("list"));
            if (extList == null) extList = new ArrayList<>();

            for (Map<String, Object> sub : extList) {
              String lan = Objects.toString(sub.get("lan"), "");
              String lanName = Objects.toString(sub.get("lanName"), "");
              String subUrl = Objects.toString(sub.get("url"), "");

              if (!subUrl.isEmpty()) {
                Map<String, Object> subtitle = new HashMap<>();
                subtitle.put("lan", lan);
                subtitle.put("lanName", lanName);
                subtitle.put("url", subUrl);
                subtitlesMapped.add(subtitle);
              }
            }
          } catch (Exception error) {
            logger.error("Failed to fetch external subtitles: " + error.getMessage());
          }

          List<Map<String, Object>> subtitleList = (List<Map<String, Object>>) data.get("subTitleList");
          if (subtitleList == null) subtitleList = new ArrayList<>();

          for (Map<String, Object> sub : subtitleList) {
            String lan = Objects.toString(sub.get("lan"), "");
            String lanName = Objects.toString(sub.get("lanName"), "");
            String subUrl = Objects.toString(sub.get("url"), "");

            if (!subUrl.isEmpty()) {
              boolean exists = false;
              for (Map<String, Object> existing : subtitlesMapped) {
                if (subUrl.equals(existing.get("url"))) {
                  exists = true;
                  break;
                }
              }
              if (!exists) {
                Map<String, Object> subtitle = new HashMap<>();
                subtitle.put("lan", lan);
                subtitle.put("lanName", lanName);
                subtitle.put("url", subUrl);
                subtitlesMapped.add(subtitle);
              }
            }
          }

          Map<String, Object> responseBody = new HashMap<>();
          responseBody.put("code", 0);
          responseBody.put("url", workingUrl);
          responseBody.put("quality", quality);
          responseBody.put("cookie", workingCookie);
          responseBody.put("resolutions",
              !prioritizedStreams.isEmpty() &&
                  prioritizedStreams.get(0).get("resolutions"
                  ) != null ?
                  prioritizedStreams.get(0).get("resolutions") : "");
          responseBody.put("subtitles", subtitlesMapped);
          return new ApiResponse(200, toJsonString(responseBody));
        } catch (Exception error) {
          logger.error("Stream fallback triggered: " + error.getMessage());
          Map<String, Object> responseBody = buildVideoResponse(quality);
          return new ApiResponse(200, toJsonString(responseBody));
        }
      }

      Integer categoryId = resolveCategoryId(path);

      if (categoryId != null) {
        String page = qParams.getOrDefault("page", "1");
        try {
          Map<String, String> params = new HashMap<>();
          params.put("tabId", categoryId.toString());
          params.put("page", page);
          params.put("pageSize", "24");
          String rawResponse = makeOfficialRequest("GET",
              "/wefeed-mobile-bff/tab-operating", params);
          Map<String, Object> responseMap = parseJsonToMap(rawResponse);
          Map<String, Object> dataMap = (Map<String, Object>) responseMap.get("data");
          List<Map<String, Object>> list = null;

          if (dataMap != null) {
            list = (List<Map<String, Object>>)
                getFirstNonNull(dataMap.get("list"), dataMap.get("items"),
                    dataMap.get("subjects"));
          }

          if (list == null) {
            list = (List<Map<String, Object>>) responseMap.get("data");
          }

          if (list == null) {
            list = new ArrayList<>();
          }

          List<Map<String, Object>> formatted = formatTabSections(list);
          if (formatted.isEmpty()) {
            throw new Exception("Empty list from official API");
          }

          Map<String, Object> responseBody = new HashMap<>();
          responseBody.put("code", 0);
          Map<String, Object> data = new HashMap<>();
          data.put("list", formatted);
          responseBody.put("data", data);
          return new ApiResponse(200, toJsonString(responseBody));
        } catch (Exception error) {
          logger.error("Category fallback triggered: " + error.getMessage());
          Map<String, Object> responseBody = new HashMap<>();
          responseBody.put("code", 0);
          Map<String, Object> data = new HashMap<>();
          data.put("list", new ArrayList<>());
          responseBody.put("data", data);
          return new ApiResponse(200, toJsonString(responseBody));
        }
      } else {
        return new ApiResponse(404, "{\"code\": 404, \"msg\": \"Not Found\"}");
      }
    } catch (Exception e) {
      logger.error("Error routing request " + path, e);
      String message = e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "Unknown error";
      return new ApiResponse(500, "{\"code\": 500, \"msg\": \"" + message + "\"}");
    }
  }

  /**
   * Extracts the URL prefix value from a cookie string. This method locates the
   * {@code urlprefix=} parameter within the cookie, extracts the Base64-encoded
   * value that follows it, and ensures proper Base64 padding is applied. The
   * value is terminated by either a colon, a semicolon, or the end of the string.
   * If the extracted Base64 string lacks proper padding, the required number of
   * equals signs are appended to make it a valid Base64 value.
   *
   * @param bestCookie The cookie string containing the urlprefix parameter.
   * @return The properly padded Base64-encoded URL prefix value.
   */
  @NonNull
  private static String extractUrlPrefix(String bestCookie) {
    int prefixStart = bestCookie.indexOf("urlprefix=") + "urlprefix=".length();
    int prefixEnd = bestCookie.indexOf(":", prefixStart);
    if (prefixEnd == -1) prefixEnd = bestCookie.indexOf(";", prefixStart);
    if (prefixEnd == -1) prefixEnd = bestCookie.length();
    String base64Str = bestCookie.substring(prefixStart, prefixEnd);

    int padding = (4 - base64Str.length() % 4) % 4;
    StringBuilder padded = new StringBuilder(base64Str);
    for (int i = 0; i < padding; i++) padded.append('=');
    base64Str = padded.toString();
    return base64Str;
  }

  /**
   * Safely retrieves a value from a map and casts it to Map<String, Object>.
   * This method performs an instanceof check before casting to ensure type safety
   * and prevent ClassCastException at runtime.
   *
   * <p>The @SuppressWarnings("unchecked") annotation is used because the cast
   * from Object to Map<String, Object> is checked at runtime via the instanceof
   * check, ensuring type safety.
   *
   * @param userMap The source map to retrieve the value from.
   * @param key     The key to look up in the map.
   * @return The value as a Map<String, Object>, or null if the key is not present
   * or the value is not a Map.
   */
  @SuppressWarnings("unchecked")
  private Map<String, Object> safeGetMap(Map<String, Object> userMap, String key) {
    if (userMap == null) return null;
    Object value = userMap.get(key);
    return value instanceof Map ? (Map<String, Object>) value : null;
  }

  /**
   * Parses a URL query string into a map of key-value pairs. This method
   * decodes both keys and values using UTF-8 encoding, handling URL-encoded
   * characters like "%20" for spaces and "%2F" for slashes.
   *
   * <p>The query string is split on "&" characters, and each parameter is
   * split on "=" to separate the key and value. Parameters without a value
   * are assigned an empty string. Empty query strings return an empty map.
   *
   * @param query The query string to parse (e.g., "page=1&q=hello%20world").
   * @return A map containing the decoded query parameters.
   */
  private Map<String, String> parseQueryParams(String query) {
    Map<String, String> result = new HashMap<>();
    if (query.isEmpty()) return result;

    String[] params = query.split("&");
    for (String param : params) {
      String[] parts = param.split("=", 2);
      String key = URLDecoder.decode(parts[0], StandardCharsets.UTF_8);
      String value = parts.length > 1 ?
          URLDecoder.decode(parts[1], StandardCharsets.UTF_8) : "";
      result.put(key, value);
    }
    return result;
  }

  /**
   * Formats tab sections by extracting and normalizing movie data from various
   * nested data structures. This method handles multiple data formats including
   * direct movie lists, customData sections, banner sections, and subject lists.
   *
   * <p><strong>Data extraction priority:</strong>
   * <ol>
   * <li>CustomData → items</li>
   * <li>Banner → banners</li>
   * <li>List → list</li>
   * <li>Items → items</li>
   * <li>Subjects → subjects</li>
   * <li>MovieList → movieList</li>
   * </ol>
   *
   * <p>If the input is a direct list of movies (without section wrappers), the
   * method creates a single section titled "Content" containing all mapped items.
   * Otherwise, each row is processed as a separate section with its title and items.
   *
   * @param items The raw list of section or movie items to format.
   * @return A list of section maps, each containing a title and items list.
   */
  private List<Map<String, Object>> formatTabSections(List<Map<String, Object>> items) {
    List<Map<String, Object>> sections = new ArrayList<>();

    boolean isDirectMovies = true;
    for (Map<String, Object> row : items) {
      if (row.containsKey("list") ||
          row.containsKey("items") ||
          row.containsKey("subjects") ||
          row.containsKey("movieList") ||
          row.containsKey("customData") ||
          row.containsKey("banner")) {
        isDirectMovies = false;
        break;
      }
    }

    if (isDirectMovies && !items.isEmpty()) {
      List<Map<String, Object>> mapped = new ArrayList<>();
      for (Map<String, Object> item : items) {
        Map<String, Object> mappedItem = mapItem(item);
        if (mappedItem != null) {
          mapped.add(mappedItem);
        }
      }
      if (!mapped.isEmpty()) {
        List<Map<String, Object>> result = new ArrayList<>();
        Map<String, Object> section = new HashMap<>();
        section.put("title", "Content");
        section.put("items", mapped);
        result.add(section);
        return result;
      }
    }

    for (Map<String, Object> row : items) {
      Object titleObj = getFirstNonNull(row.get("title"), row.get("name"), "Section");
      String title = titleObj != null ? titleObj.toString() : "Section";
      List<Map<String, Object>> inner = new ArrayList<>();

      Object customDataObj = row.get("customData");
      if (customDataObj instanceof Map<?, ?> customDataRaw) {
        Object customItems = customDataRaw.get("items");
        if (customItems instanceof List && !((List<?>) customItems).isEmpty()) {
          inner = convertToTypedList((List<?>) customItems);
        }
      }

      if (inner.isEmpty()) {
        Object bannerObj = row.get("banner");
        if (bannerObj instanceof Map<?, ?> bannerRaw) {
          Object banners = bannerRaw.get("banners");
          if (banners instanceof List && !((List<?>) banners).isEmpty()) {
            inner = convertToTypedList((List<?>) banners);
          }
        }
      }

      if (inner.isEmpty()) {
        Object listObj = row.get("list");
        if (listObj instanceof List && !((List<?>) listObj).isEmpty()) {
          inner = convertToTypedList((List<?>) listObj);
        }
      }

      if (inner.isEmpty()) {
        Object itemsObj = row.get("items");
        if (itemsObj instanceof List && !((List<?>) itemsObj).isEmpty()) {
          inner = convertToTypedList((List<?>) itemsObj);
        }
      }

      if (inner.isEmpty()) {
        Object subjectsObj = row.get("subjects");
        if (subjectsObj instanceof List && !((List<?>) subjectsObj).isEmpty()) {
          inner = convertToTypedList((List<?>) subjectsObj);
        }
      }

      if (inner.isEmpty()) {
        Object movieListObj = row.get("movieList");
        if (movieListObj instanceof List && !((List<?>) movieListObj).isEmpty()) {
          inner = convertToTypedList((List<?>) movieListObj);
        }
      }

      List<Map<String, Object>> realMovies = new ArrayList<>();
      for (Map<String, Object> item : inner) {
        Object subjectObj = item.get("subject");
        if (subjectObj instanceof Map) {
          realMovies.add(convertToTypedMap((Map<?, ?>) subjectObj));
        } else if (item.containsKey("subjectId") || item.containsKey("id")) {
          realMovies.add(item);
        }
      }

      if (!realMovies.isEmpty()) {
        List<Map<String, Object>> mapped = new ArrayList<>();
        for (Map<String, Object> item : realMovies) {
          Map<String, Object> mappedItem = mapItem(item);
          if (mappedItem != null) {
            mapped.add(mappedItem);
          }
        }

        Map<String, Object> section = new HashMap<>();
        section.put("title", title);
        section.put("type", getFirstNonNull(row.get("subjectType"),
            row.get("type"), "SUBJECTS_MOVIE"));
        section.put("items", mapped);
        sections.add(section);
      }
    }

    return sections;
  }

  /**
   * Extracts and normalizes a movie subject from a raw map item. This method
   * handles various field name variations across different API endpoints to
   * produce a consistent movie data structure.
   *
   * <p><strong>Field extraction priority:</strong>
   * <ul>
   * <li>ID: subjectId → id → fallback</li>
   * <li>Title: title → name → subjectName → subject_name → ... → fallback "Unknown"</li>
   * <li>Poster URL: poster → cover → horizontalPoster → horizontalCover (nested map support)</li>
   * <li>Score: imdbRatingValue → imdbRate → starRating → score → fallback "8.5"</li>
   * <li>Year: releaseDate → releaseTime → year → fallback "2026"</li>
   * <li>Runtime: duration → runtime → minute → empty</li>
   * </ul>
   *
   * <p>If the subject ID or title is missing, invalid, or empty, the method
   * returns null to filter out invalid entries.
   *
   * @param item The raw map containing the subject data.
   * @return A normalized map with consistent keys, or {@code null} if the
   * subject data is invalid.
   */
  @SuppressWarnings("unchecked")
  private Map<String, Object> mapItem(Map<String, Object> item) {
    Map<String, Object> itemData = item;
    Object subjectObj = item.get("subject");
    if (subjectObj instanceof Map) {
      itemData = (Map<String, Object>) subjectObj;
    }

    String sid = String.valueOf(getFirstNonNull(
        itemData.get("subjectId"),
        itemData.get("id"),
        ""
    ));
    if (sid.isEmpty() || sid.equals("null")) return null;

    String title = String.valueOf(getFirstNonNull(
        itemData.get("title"),
        itemData.get("name"),
        itemData.get("subjectName"),
        itemData.get("subject_name"),
        itemData.get("categoryName"),
        itemData.get("content"),
        itemData.get("keyword"),
        itemData.get("keywordName"),
        itemData.get("itemName"),
        itemData.get("show_name"),
        itemData.get("showTitle"),
        itemData.get("titleName"),
        itemData.get("title_en"),
        itemData.get("tag"),
        itemData.get("label"),
        item.get("title"),
        item.get("name"),
        "Unknown"
    ));

    String posterUrl = "";
    Object poster = itemData.get("poster");
    if (poster instanceof Map<?, ?> posterMap) {
      Object url = posterMap.get("url");
      posterUrl = url != null ? url.toString() : "";
    } else if (poster instanceof String) {
      posterUrl = (String) poster;
    }

    if (posterUrl.isEmpty()) {
      Object cover = itemData.get("cover");
      if (cover instanceof Map<?, ?> coverMap) {
        Object url = coverMap.get("url");
        posterUrl = url != null ? url.toString() : "";
      } else if (cover instanceof String) {
        posterUrl = (String) cover;
      }
    }

    if (posterUrl.isEmpty()) {
      Object hp = getFirstNonNull(itemData.get("horizontalPoster"),
          itemData.get("horizontalCover"));
      if (hp instanceof Map<?, ?> hpMap) {
        Object url = hpMap.get("url");
        posterUrl = url != null ? url.toString() : "";
      } else if (hp instanceof String) {
        posterUrl = (String) hp;
      }
    }

    if (posterUrl.startsWith("//")) {
      posterUrl = "https:" + posterUrl;
    }

    String score = String.valueOf(getFirstNonNull(
        itemData.get("imdbRatingValue"),
        itemData.get("imdbRate"),
        itemData.get("starRating"),
        itemData.get("score"),
        "8.5"
    ));

    String releaseDate = String.valueOf(getFirstNonNull(
        itemData.get("releaseDate"),
        itemData.get("releaseTime"),
        itemData.get("year"),
        "2026"
    ));

    String year = releaseDate.length() >=
        4 ? releaseDate.substring(0, 4) : "2026";

    Object runtime = getFirstNonNull(
        itemData.get("duration"),
        itemData.get("runtime"),
        itemData.get("minute"),
        ""
    );

    if (title.isEmpty() ||
        title.equals("Unknown") ||
        title.trim().isEmpty() ||
        posterUrl.isEmpty() ||
        posterUrl.trim().isEmpty()) {
      return null;
    }

    Map<String, Object> result = new HashMap<>();
    result.put("subjectId", sid);
    result.put("id", sid);
    result.put("title", title);
    result.put("cover", posterUrl);
    result.put("poster", posterUrl);
    result.put("score", score);
    result.put("releaseTime", year);
    result.put("subjectType", getFirstNonNull(
        itemData.get("subjectType"),
        itemData.get("type"),
        1
    ));
    result.put("runtime", runtime);
    result.put("description", getFirstNonNull(itemData.get("description"), ""));

    return result;
  }

  /**
   * Convenience overload of {@link #makeOfficialRequest(String, String, Map, String)}
   * that makes a request without a request body. This method delegates to the
   * full version with an empty body string, suitable for GET requests and other
   * methods that do not require a payload.
   *
   * @param method      The HTTP method (GET, POST, PUT).
   * @param endpoint    The API endpoint path.
   * @param queryParams Map of query parameters to include in the request.
   * @return The response body as a string, or an empty string on failure.
   * @see #makeOfficialRequest(String, String, Map, String)
   */
  private String makeOfficialRequest(String method, String endpoint,
                                     Map<String, String> queryParams) {
    return makeOfficialRequest(method, endpoint, queryParams, "");
  }

  /**
   * Convenience overload of {@link #makeOfficialRequest(String, String, Map, String)}
   * that makes a request without query parameters or a request body. This method
   * delegates to the full version with an empty query map and empty body string,
   * suitable for simple GET requests.
   *
   * @param method   The HTTP method (GET, POST, PUT).
   * @param endpoint The API endpoint path.
   * @return The response body as a string, or an empty string on failure.
   * @see #makeOfficialRequest(String, String, Map, String)
   */
  private String makeOfficialRequest(String method, String endpoint) {
    return makeOfficialRequest(method, endpoint, Collections.emptyMap(), "");
  }

  /**
   * Makes an authenticated request to the MovieBox API with signature generation,
   * caching, and header injection. This method handles both GET and POST requests
   * and supports response caching for eligible endpoints.
   *
   * <p><strong>Features:</strong>
   * <ul>
   * <li><strong>Request Signing:</strong> Generates HMAC-MD5 signatures using a
   *     canonical string of request metadata for authentication.</li>
   * <li><strong>Response Caching:</strong> Caches responses for GET requests and
   *     eligible endpoints for up to 5 minutes to reduce network usage.</li>
   * <li><strong>Guest Token Bootstrap:</strong> Automatically bootstraps a guest
   *     token if no authentication token is available.</li>
   * <li><strong>Header Injection:</strong> Adds all required headers including
   *     User-Agent, X-Client-Token, x-tr-signature, and X-Client-Info.</li>
   * </ul>
   *
   * <p>Cacheable endpoints include GET requests and specific subject-api endpoints
   * that are frequently accessed and unlikely to change rapidly.
   *
   * @param method      The HTTP method (GET, POST, PUT).
   * @param endpoint    The API endpoint path.
   * @param queryParams Map of query parameters to include in the request.
   * @param bodyString  The request body as a string (for POST/PUT requests).
   * @return The response body as a string, or an empty string on failure.
   */
  private String makeOfficialRequest(String method, String endpoint,
                                     Map<String, String> queryParams, String bodyString) {
    boolean isCacheable = (method.equals("GET") || endpoint.contains("/subject-api/get") ||
        endpoint.contains("/subject-api/see-list-v2") || endpoint.contains("/subject-api/trending") ||
        endpoint.contains("/subject-api/top-rec") || endpoint.contains("/subject-api/search") ||
        endpoint.contains("/subject-api/search-rank") || endpoint.contains("/subject-api/season-info") ||
        endpoint.contains("/subject-api/play-info") || endpoint.contains("/subject-api/get-ext-captions"));

    List<Map.Entry<String, String>> sortedEntries = new ArrayList<>(queryParams.entrySet());
    sortedEntries.sort(Map.Entry.comparingByKey());

    StringBuilder cacheKeyBuilder = new StringBuilder();
    cacheKeyBuilder.append(method).append("|").append(endpoint).append("|");

    for (int i = 0; i < sortedEntries.size(); i++) {
      if (i > 0) cacheKeyBuilder.append("&");
      Map.Entry<String, String> entry = sortedEntries.get(i);
      cacheKeyBuilder.append(entry.getKey()).append("=").append(entry.getValue());
    }

    cacheKeyBuilder.append("|").append(bodyString);
    String cacheKey = cacheKeyBuilder.toString();

    if (isCacheable) {
      long now = System.currentTimeMillis();
      ResponseCacheEntry cached = responseCache.get(cacheKey);
      if (cached != null && (now - cached.getTimestamp()) < 300000) {
        return cached.getBody();
      }

      String cachedDiskStr = diskCachePrefs.getString(cacheKey, null);
      if (cachedDiskStr != null) {
        int pipeIndex = cachedDiskStr.indexOf('|');
        if (pipeIndex != -1) {
          String timeStr = cachedDiskStr.substring(0, pipeIndex);
          String body = cachedDiskStr.substring(pipeIndex + 1);
          long timeVal = 0L;
          try {
            timeVal = Long.parseLong(timeStr);
          } catch (NumberFormatException ignored) {}
          if ((now - timeVal) < 300000) {
            responseCache.put(cacheKey, new ResponseCacheEntry(timeVal, body));
            return body;
          }
        }
      }
    }

    String timestamp = String.valueOf(System.currentTimeMillis());
    String reversed = new StringBuilder(timestamp).reverse().toString();
    String clientToken = timestamp + "," + md5(reversed);

    String baseUrl = "https://api.inmoviebox.com";
    String fullUrlWithoutQuery = baseUrl + endpoint;

    HttpUrl.Builder urlBuilder = HttpUrl.get(fullUrlWithoutQuery).newBuilder();
    if (!queryParams.containsKey("host")) {
      urlBuilder.addQueryParameter("host", "api.inmoviebox.com");
    }

    for (Map.Entry<String, String> entry : queryParams.entrySet()) {
      urlBuilder.addQueryParameter(entry.getKey(), entry.getValue());
    }

    HttpUrl httpUrl = urlBuilder.build();

    List<String> queryParamNames = new ArrayList<>(httpUrl.queryParameterNames());
    Collections.sort(queryParamNames);
    StringBuilder sortedQueryStringBuilder = new StringBuilder();

    for (int i = 0; i < queryParamNames.size(); i++) {
      if (i > 0) sortedQueryStringBuilder.append("&");
      String name = queryParamNames.get(i);
      String value = httpUrl.queryParameter(name) != null ? httpUrl.queryParameter(name) : "";
      sortedQueryStringBuilder.append(name).append("=").append(value);
    }

    String sortedQueryString = sortedQueryStringBuilder.toString();
    String actualBodyLength = "";
    String bodyHash = "";

    if (!bodyString.isEmpty()) {
      byte[] bytes = bodyString.getBytes(StandardCharsets.UTF_8);
      actualBodyLength = String.valueOf(bytes.length);
      int limit = Math.min(bytes.length, 102400);
      byte[] subBytes = Arrays.copyOfRange(bytes, 0, limit);
      bodyHash = md5Bytes(subBytes);
    }

    String canonicalPathAndQuery = httpUrl.encodedPath() +
        (!sortedQueryString.isEmpty() ? "?" + sortedQueryString : "");
    String accept = "application/json";
    String contentType = "application/json;charset=UTF-8";

    String canonicalString = method + "\n" + accept + "\n" + contentType + "\n" +
        actualBodyLength + "\n" + timestamp + "\n" + bodyHash + "\n" + canonicalPathAndQuery;

    String signatureHeader = "";
    try {
      String keyStr = "76iRl07s0xSN9jqmEWAt79EBJZulIQIsV64FZr2O";
      byte[] keyBytes;
      try {
        keyBytes = Base64.decode(keyStr, Base64.DEFAULT);
      } catch (Exception decodeException) {
        logger.error("Error decoding key", decodeException);
        keyBytes = keyStr.getBytes();
      }
      byte[] signatureDigest = hmacMd5(keyBytes, canonicalString.getBytes(StandardCharsets.UTF_8));
      String base64Sig = Base64.encodeToString(signatureDigest, Base64.NO_WRAP);
      signatureHeader = timestamp + "|2|" + base64Sig;
    } catch (Exception signatureError) {
      logger.error("Error generating signature", signatureError);
    }

    RequestBody requestBody = null;
    if (method.equals("POST") || method.equals("PUT")) {
      MediaType mediaType = MediaType.parse("application/json;charset=UTF-8");
      requestBody = RequestBody.create(bodyString, mediaType);
    }

    SharedPreferences prefs = getApplication()
        .getSharedPreferences("moviebox_prefs",
            Context.MODE_PRIVATE);

    String spCode = prefs.getString("sp_code", "");
    if (spCode == null || spCode.isEmpty()) spCode = "404";

    String region = prefs.getString("custom_local_iso", "");
    if (region == null || region.isEmpty()) region = "IN";
    else region = region.toUpperCase();

    Map<String, Object> clientInfoMap = createClientInfo(region, spCode);
    String clientInfoJson = toJsonString(clientInfoMap);

    Request.Builder reqBuilder = new Request.Builder()
        .url(httpUrl)
        .header("User-Agent", "MovieBoxPro/16.2.1 (Android 14; com.community.mbox.in)")
        .header("Accept", accept)
        .header("Content-Type", contentType)
        .header("X-Sign-Version", "2.0")
        .header("appid", "4U01pxRu278GqCZKY9")
        .header("region", region)
        .header("lang", "en")
        .header("os", "android")
        .header("X-Timestamp", timestamp)
        .header("Referer", "https://api.inmoviebox.com/")
        .header("X-Client-Token", clientToken)
        .header("x-tr-signature", signatureHeader)
        .header("X-Play-Mode", "2")
        .header("X-Client-Info", clientInfoJson);

    String savedToken = prefs.getString("auth_token", null);
    if (savedToken == null || savedToken.isEmpty()) {
      if (guestToken == null || guestToken.isEmpty()) {
        bootstrapGuestToken();
      }
      savedToken = guestToken;
    }

    if (savedToken == null || savedToken.isEmpty()) {
      savedToken = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJ1aWQiOjcwNjU5NDg0MTAyMTM4" +
          "MTYyMzIsInV0cCI6MSwiZXhwIjoxNzkxNzMyMjMzLCJpYXQiOjE3ODM5NTU5MzN9.7iyEzTj4v" +
          "WAbOF0oXwNnZ0p3Nc1QaO6K9eMiGFyVfGs";
    }

    reqBuilder.header("Authorization", "Bearer " + savedToken);
    reqBuilder.header("X-Client-Status", "1");

    reqBuilder.method(method, requestBody);
    Request builtRequest = reqBuilder.build();

    try (Response response = okHttpClient.newCall(builtRequest).execute()) {
      String resBody = response.body() != null ? response.body().string() : "";
      if (isCacheable && !resBody.isEmpty() && !resBody.contains("Internal Server Error")) {
        long now = System.currentTimeMillis();
        responseCache.put(cacheKey, new ResponseCacheEntry(now, resBody));
        diskCachePrefs.edit()
            .putString(cacheKey, now + "|" + resBody)
            .apply();
      }
      return resBody;
    } catch (IOException error) {
      logger.error("Error making request", error);
      return "";
    }
  }

  /**
   * Bootstraps a guest token by making an authenticated request to the
   * tab-operating endpoint and extracting the token from the response headers.
   * This method generates the required signatures and headers for the request.
   *
   * <p>The guest token is used for unauthenticated API access when the user
   * is not logged in. The bootstrap process:
   * <ol>
   * <li>Generates a client token using timestamp and MD5 hash.</li>
   * <li>Creates a canonical string for HMAC-MD5 signature generation.</li>
   * <li>Builds the request with all required headers (User-Agent, X-Client-Token,
   *     x-tr-signature, X-Client-Info, etc.).</li>
   * <li>Extracts the guest token from the "x-user" or "X-User" response header.</li>
   * <li>Stores the extracted token in the guestToken static field.</li>
   * </ol>
   *
   * <p>If the token extraction fails or the request fails, the method logs
   * the error and continues without a guest token.
   *
   * @see #getClientInfo()
   * @see #toJsonString(Object)
   * @see #getRawToken(String)
   */
  private void bootstrapGuestToken() {
    try {
      logger.info("Bootstrapping guest credentials...");
      String timestamp = String.valueOf(System.currentTimeMillis());
      String reversed = new StringBuilder(timestamp).reverse().toString();
      String clientToken = timestamp + "," + md5(reversed);

      String baseUrl = "https://api.inmoviebox.com";
      String endpoint = "/wefeed-mobile-bff/tab-operating";
      String fullUrl = baseUrl + endpoint + "?host=api.inmoviebox.com&page=1&pageSize=24&tabId=1";

      String canonicalString = "GET\napplication/json\napplication/json;charset=UTF-8\n\n" +
          timestamp + "\n\n/wefeed-mobile-bff/tab-operating?host=api.inmoviebox.com" +
          "&page=1&pageSize=24&tabId=1";

      String signatureHeader;
      String keyStr = "76iRl07s0xSN9jqmEWAt79EBJZulIQIsV64FZr2O";

      byte[] keyBytes;
      try {
        keyBytes = Base64.decode(keyStr, Base64.DEFAULT);
      } catch (Exception error) {
        logger.error("Error decoding key", error);
        keyBytes = keyStr.getBytes();
      }

      byte[] signatureDigest = hmacMd5(keyBytes, canonicalString.getBytes(StandardCharsets.UTF_8));
      String base64Sig = Base64.encodeToString(signatureDigest, Base64.NO_WRAP);
      signatureHeader = timestamp + "|2|" + base64Sig;

      Map<String, Object> clientInfoMap = getClientInfo();
      String clientInfoJson = toJsonString(clientInfoMap);

      Request request = new Request.Builder()
          .url(fullUrl)
          .header("User-Agent", "MovieBoxPro/16.2.1 (Android 14; com.community.mbox.in)")
          .header("Accept", "application/json")
          .header("Content-Type", "application/json;charset=UTF-8")
          .header("X-Sign-Version", "2.0")
          .header("appid", "4U01pxRu278GqCZKY9")
          .header("region", "IN")
          .header("lang", "en")
          .header("os", "android")
          .header("X-Timestamp", timestamp)
          .header("Referer", "https://api.inmoviebox.com/")
          .header("X-Client-Token", clientToken)
          .header("x-tr-signature", signatureHeader)
          .header("X-Play-Mode", "2")
          .header("X-Client-Info", clientInfoJson)
          .header("X-Client-Status", "1")
          .build();

      Response response = okHttpClient.newCall(request).execute();
      String rawToken = response.header("x-user");
      if (rawToken == null || rawToken.isEmpty()) {
        rawToken = response.header("X-User");
      }

      if (rawToken != null && !rawToken.isEmpty()) {
        guestToken = getRawToken(rawToken);
        logger.info("Successfully bootstrapped dynamic guest token: " + guestToken);
      } else {
        logger.info("Failed to retrieve guest token from response headers. " +
            "Status: " + response.code());
      }
      response.close();
    } catch (Exception error) {
      logger.error("Guest bootstrap exception", error);
    }
  }

  /**
   * Creates a mock trending list containing five pre-populated movie data maps.
   * This method aggregates mock movie data from individual getter methods and
   * returns them as a list for testing purposes.
   *
   * <p>The mock list includes the following movies in order:
   * <ol>
   * <li>The Matrix Resurrections (ID: 11059)</li>
   * <li>Spider-Man: No Way Home (ID: 10543)</li>
   * <li>Dune: Part Two (ID: 11382)</li>
   * <li>Oppenheimer (ID: 11500)</li>
   * <li>Interstellar (ID: 11650)</li>
   * </ol>
   *
   * <p>This list is used when the mock server is enabled or when real API
   * responses are unavailable during development and testing.
   *
   * @return A non-null list of mock movie data maps representing trending movies.
   * @see #getMockMovieData1()
   * @see #getMockMovieData2()
   * @see #getMockMovieData3()
   * @see #getMockMovieData4()
   * @see #getMockMovieData5()
   */
  private List<Map<String, Object>> getMockTrending() {
    List<Map<String, Object>> mockList = new ArrayList<>();

    Map<String, Object> movie1 = getMockMovieData1();
    mockList.add(movie1);

    Map<String, Object> movie2 = getMockMovieData2();
    mockList.add(movie2);

    Map<String, Object> movie3 = getMockMovieData3();
    mockList.add(movie3);

    Map<String, Object> movie4 = getMockMovieData4();
    mockList.add(movie4);

    Map<String, Object> movie5 = getMockMovieData5();
    mockList.add(movie5);

    return mockList;
  }

  /**
   * Converts a Java object to a JSON string. This method handles nested structures
   * by recursively converting maps and lists to JSONObject and JSONArray respectively.
   *
   * <p>Primitive values, strings, and null values are handled directly. Maps are
   * converted to JSONObject with keys converted to strings, and lists are converted
   * to JSONArray. Null values are represented as JSONObject.NULL.
   *
   * @param obj The object to convert to JSON. Maybe a Map, List, primitive, or null.
   * @return A JSON string representation of the object, or "null" for null values.
   */
  private String toJsonString(Object obj) {
    if (obj instanceof Map<?, ?> map) {
      JSONObject json = new JSONObject();
      for (Map.Entry<?, ?> entry : map.entrySet()) {
        if (entry.getKey() != null) {
          try {
            json.put(entry.getKey().toString(), toJsonElement(entry.getValue()));
          } catch (JSONException error) {
            logger.error("Error putting JSON value", error);
          }
        }
      }
      return json.toString();
    } else if (obj instanceof List<?> list) {
      JSONArray array = new JSONArray();
      for (Object item : list) {
        array.put(toJsonElement(item));
      }
      return array.toString();
    } else {
      Object wrapped = JSONObject.wrap(obj);
      return wrapped != null ? wrapped.toString() : "null";
    }
  }

  /**
   * Recursively converts a Java object to a JSON-compatible value (JSONObject,
   * JSONArray, or primitive). This method is used internally by {@link #toJsonString(Object)}
   * to handle nested structures.
   *
   * <p>Maps are converted to JSONObject, lists to JSONArray, null to JSONObject. NULL,
   * and other values are returned as-is.
   *
   * @param obj The object to convert to a JSON element.
   * @return A JSON-compatible object (JSONObject, JSONArray, primitive, or JSONObject. NULL).
   */
  private Object toJsonElement(Object obj) {
    if (obj instanceof Map<?, ?> map) {
      JSONObject json = new JSONObject();
      for (Map.Entry<?, ?> entry : map.entrySet()) {
        if (entry.getKey() != null) {
          try {
            json.put(entry.getKey().toString(),
                toJsonElement(entry.getValue()));
          } catch (JSONException error) {
            logger.error("Error putting JSON value", error);
          }
        }
      }
      return json;
    } else if (obj instanceof List<?> list) {
      JSONArray array = new JSONArray();
      for (Object item : list) {
        array.put(toJsonElement(item));
      }
      return array;
    } else if (obj == null) {
      return JSONObject.NULL;
    } else {
      return obj;
    }
  }

  /**
   * Parses a JSON string into a Map<String, Object> representation.
   * This method handles nested JSON structures by recursively converting
   * JSONObjects to maps and JSONArrays to lists.
   *
   * <p>If the input string is empty or parsing fails, an empty map is returned
   * instead of throwing an exception, making it safe for use with optional
   * or incomplete data.
   *
   * @param jsonStr The JSON string to parse. May be empty or malformed.
   * @return A map containing the parsed JSON data, or an empty map on failure.
   */
  private Map<String, Object> parseJsonToMap(String jsonStr) {
    if (jsonStr.trim().isEmpty()) return new HashMap<>();
    try {
      JSONObject json = new JSONObject(jsonStr);
      return jsonToMap(json);
    } catch (JSONException e) {
      return new HashMap<>();
    }
  }

  /**
   * Recursively converts a JSONObject to a Map<String, Object>.
   * This method iterates through all keys in the JSON object and converts
   * each value appropriately:
   * <ul>
   * <li>JSONObject → recursive map conversion</li>
   * <li>JSONArray → recursive list conversion</li>
   * <li>JSONObject.NULL → Java null</li>
   * <li>Other values (primitives, strings) → added directly</li>
   * </ul>
   *
   * @param json The JSONObject to convert. Must not be null.
   * @return A map containing the converted JSON data.
   * @throws JSONException If a JSON parsing error occurs.
   */
  private Map<String, Object> jsonToMap(JSONObject json) throws JSONException {
    Map<String, Object> map = new HashMap<>();
    Iterator<String> keys = json.keys();
    while (keys.hasNext()) {
      String key = keys.next();
      Object value = json.get(key);
      if (value instanceof JSONObject) {
        map.put(key, jsonToMap((JSONObject) value));
      } else if (value instanceof JSONArray) {
        map.put(key, jsonToList((JSONArray) value));
      } else if (value == JSONObject.NULL) {
        map.put(key, null);
      } else {
        map.put(key, value);
      }
    }
    return map;
  }

  /**
   * Recursively converts a JSONArray to a List of Java objects. This method handles
   * nested JSON structures by recursively converting JSONObjects to maps and
   * JSONArrays to lists.
   *
   * <p>Special handling is provided for JSONObject.NULL values, which are
   * converted to Java null. Primitive values (strings, numbers, booleans)
   * are added directly without conversion.
   *
   * @param array The JSONArray to convert. Must not be null.
   * @return A List containing the converted Java objects.
   * @throws JSONException If a JSON parsing error occurs.
   */
  private List<Object> jsonToList(JSONArray array) throws JSONException {
    List<Object> list = new ArrayList<>();
    for (int i = 0; i < array.length(); i++) {
      Object value = array.get(i);
      if (value instanceof JSONObject) {
        list.add(jsonToMap((JSONObject) value));
      } else if (value instanceof JSONArray) {
        list.add(jsonToList((JSONArray) value));
      } else if (value == JSONObject.NULL) {
        list.add(null);
      } else {
        list.add(value);
      }
    }
    return list;
  }

  /**
   * Converts a raw list containing map entries to a typed list of String-keyed maps.
   * This method filters out items that are not instances of Map and ensures all
   * resulting maps have String keys via {@link #convertToTypedMap(Map)}.
   *
   * @param rawList The raw list to convert, which may contain mixed types.
   * @return A list of typed maps, containing only valid map entries from the input.
   */
  private List<Map<String, Object>> convertToTypedList(List<?> rawList) {
    List<Map<String, Object>> typedList = new ArrayList<>();
    for (Object item : rawList) {
      if (item instanceof Map) {
        typedList.add(convertToTypedMap((Map<?, ?>) item));
      }
    }
    return typedList;
  }

  /**
   * Converts a raw map with unknown key types to a typed map with String keys.
   * This method iterates through the entry set and only includes entries where
   * the key is an instance of String, ensuring type safety for JSON parsing.
   *
   * @param rawMap The raw map to convert. May contain keys of any type.
   * @return A typed map with String keys and Object values, containing only
   * entries where the original key was a String.
   */
  private Map<String, Object> convertToTypedMap(Map<?, ?> rawMap) {
    Map<String, Object> typedMap = new HashMap<>();
    for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
      if (entry.getKey() instanceof String) {
        typedMap.put((String) entry.getKey(), entry.getValue());
      }
    }
    return typedMap;
  }

  /**
   * Calculates a preference score for a stream URL based on its format and
   * codec. Higher scores indicate more preferred formats. H.265 (HEVC) streams
   * receive lower scores due to compatibility concerns on older devices.
   *
   * <p>Scoring logic:
   * <ul>
   * <li>HLS (.m3u8) → 10 (preferred) or 3 (H.265)</li>
   * <li>DASH (.mpd) → 9 (preferred) or 2 (H.265)</li>
   * <li>MP4 (.mp4) → 8 (preferred) or 1 (H.265)</li>
   * <li>Other → 5 (preferred) or 0 (H.265)</li>
   * </ul>
   *
   * @param url The stream URL containing the file format and codec information.
   * @return A score value from 0 to 10, where higher is more preferred.
   */
  private int getStreamScore(String url) {
    boolean isH265 = url.contains("h265") || url.contains("x265") || url.contains("hev1");
    if (url.contains(".m3u8")) return isH265 ? 3 : 10;
    if (url.contains(".mpd")) return isH265 ? 2 : 9;
    if (url.contains(".mp4")) return isH265 ? 1 : 8;
    return isH265 ? 0 : 5;
  }

  /**
   * Returns the first non-null value from the provided list of objects.
   * This is a utility method for safely selecting the first available value
   * from multiple optional sources, commonly used for parsing fallback fields.
   *
   * @param values The list of objects to check for non-null values.
   * @return The first non-null object found, or {@code null} if all are null.
   */
  private Object getFirstNonNull(Object... values) {
    for (Object value : values) {
      if (value != null) {
        return value;
      }
    }
    return null;
  }

  /**
   * Converts a string to an integer by parsing it as a double first.
   * This method handles decimal values by truncating them, and safely
   * returns 0 if the string cannot be parsed.
   *
   * <p>Examples: "1.5" → 1, "2.0" → 2, "10" → 10, "invalid" → 0.
   *
   * @param value The string to convert to an integer.
   * @return The parsed integer value, or 0 if parsing fails.
   */
  private int toInt(String value) {
    try {
      return (int) Double.parseDouble(value);
    } catch (NumberFormatException e) {
      return 0;
    }
  }

  /**
   * Checks whether the current thread task is active and not interrupted.
   * This method verifies that the thread is not interrupted and the
   * {@link ThreadTask} has not been canceled, indicating that the task
   * can continue processing.
   *
   * @return {@code true} if the thread is active and the task is not
   * canceled, {@code false} otherwise.
   */
  private boolean isThreadTaskActive() {
    return !Thread.currentThread().isInterrupted()
        && !threadTask.isCancelled();
  }

  /**
   * Returns the BaseApplication instance associated with the local server.
   * This provides access to the application context for resource loading,
   * shared preferences, and other application-level services.
   *
   * @return The {@link BaseApplication} instance.
   */
  public BaseApplication getApplication() {
    return application;
  }

  /**
   * Returns the ServerSocket instance currently used by the local server.
   * This socket is bound to a port and listens for incoming client connections.
   *
   * @return The {@link ServerSocket} instance, or {@code null} if the server
   * is not currently running or the socket has not been initialized.
   */
  @Nullable
  public ServerSocket getServerSocket() {
    return serverSocket;
  }

  /**
   * Sets the ServerSocket instance for the local server. This method is
   * typically called during server startup to assign the bound socket,
   * and during shutdown to clear the reference.
   *
   * @param serverSocket The {@link ServerSocket} instance to set, or
   *                     {@code null} to clear the reference.
   */
  public void setServerSocket(@Nullable ServerSocket serverSocket) {
    this.serverSocket = serverSocket;
  }

  /**
   * Returns whether the local server is currently running and accepting
   * connections. This status is updated when the server starts or stops.
   *
   * @return {@code true} if the server is active and listening for requests,
   * {@code false} if the server is stopped or not yet started.
   */
  public boolean isRunning() {
    return isRunning;
  }

  /**
   * Updates the running state of the local server. This method is typically
   * called internally during server start and stop operations to maintain
   * accurate status tracking.
   *
   * @param running {@code true} to mark the server as running,
   *                {@code false} to mark it as stopped.
   */
  public void setRunning(boolean running) {
    isRunning = running;
  }

  /**
   * Returns the Moshi JSON adapter instance used by the server for
   * serialization and deserialization of JSON data. This adapter is
   * configured with the necessary custom adapters for the server's
   * data models.
   *
   * @return The {@link Moshi} instance used by the server.
   */
  public Moshi getMoshi() {
    return moshi;
  }

  /**
   * Returns the port number on which the local server is listening for
   * incoming connections. This is the port bound during server startup.
   *
   * @return The server port number, or 0 if the server is not running.
   */
  public int getPort() {
    return port;
  }

  /**
   * Returns the JSON adapter for Map<String, Object> types, used for
   * generic JSON parsing and serialization. This adapter is used internally
   * for handling JSON responses and request bodies.
   *
   * @return The {@link JsonAdapter} for Map<String, Object>.
   */
  public JsonAdapter<Map<String, Object>> getMapAdapter() {
    return mapAdapter;
  }

  /**
   * Returns the SharedPreferences instance used for caching API responses
   * and storing server configuration settings. This disk cache helps reduce
   * network requests and improves offline capabilities.
   *
   * @return The SharedPreferences instance for disk cache.
   */
  public SharedPreferences getDiskCachePrefs() {
    return diskCachePrefs;
  }

  /**
   * Returns the ThreadTask instance used for asynchronous server operations.
   * This task manages background execution of server-related tasks such as
   * starting, stopping, and handling requests.
   *
   * @return The {@link ThreadTask} instance.
   */
  public ThreadTask<Void, Void> getThreadTask() {
    return threadTask;
  }
}
