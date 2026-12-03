package sysModules.movieboxAPI;

import androidx.annotation.NonNull;

import com.squareup.moshi.Moshi;
import com.squareup.moshi.Types;

import java.io.IOException;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import coreUtils.library.process.LoggerUtils;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Utility class for rewriting and transforming JSON responses from various
 * MovieBox API endpoints into standardized formats expected by the client.
 * This class provides static methods to normalize, flatten, and enrich JSON
 * responses for consistent handling across the application.
 *
 * <p><strong>Transformation Methods:</strong>
 * <ul>
 * <li>{@link #rewriteDetailJson(String, String, String)} - Enriches subject
 *     detail responses with resource detectors and season/episode data for TV shows.</li>
 * <li>{@link #rewriteSearchJson(String)} - Standardizes search responses with
 *     success fields.</li>
 * <li>{@link #rewriteStreamJson(String)} - Converts streaming URL responses into
 *     structured stream and subtitle lists.</li>
 * <li>{@link #rewriteTrendingJson(String)} - Transforms trending responses into
 *     home list format.</li>
 * <li>{@link #flattenCategoryJson(String)} - Flattens nested category sections
 *     into a unified item list.</li>
 * </ul>
 *
 * <p>The class uses Moshi for JSON parsing and serialization. All methods are
 * static and thread-safe. The {@code @SuppressWarnings("unchecked")} annotation
 * is present to suppress warnings from unchecked casts when dealing with raw
 * JSON maps.
 *
 * @see Moshi
 * @see #rewriteDetailJson(String, String, String)
 * @see #rewriteSearchJson(String)
 * @see #rewriteStreamJson(String)
 * @see #rewriteTrendingJson(String)
 * @see #flattenCategoryJson(String)
 */
@SuppressWarnings("unchecked")
public final class JsonRewriter {
  private static final LoggerUtils logger = LoggerUtils.from(JsonRewriter.class);

  private static final Moshi moshi = new Moshi.Builder().build();
  private static final Type MAP_TYPE =
      Types.newParameterizedType(Map.class, String.class, Object.class);

  private static final OkHttpClient HTTP_CLIENT = new OkHttpClient.Builder()
      .connectTimeout(5, TimeUnit.SECONDS)
      .readTimeout(5, TimeUnit.SECONDS)
      .build();

  /**
   * Flattens a category list JSON response by extracting all items from nested
   * sections into a single unified list. This method transforms the hierarchical
   * category structure (sections with items) into a flat list suitable for
   * display in a single scrollable view.
   *
   * <p>The transformation process:
   * <ol>
   * <li>Extracts the "data" object from the response.</li>
   * <li>Retrieves the "list" array containing category sections.</li>
   * <li>Iterates through each section and collects all "items" into a single list.</li>
   * <li>Builds a new response with the flattened list in both "list" and "items" fields.</li>
   * </ol>
   *
   * <p>This is useful for category browsing screens where a unified list of
   * items is preferred over segmented sections.
   *
   * @param jsonStr The raw JSON string from the category API.
   * @return The flattened JSON string with all items in a single list,
   * or the original JSON if parsing fails.
   */
  public static String flattenCategoryJson(String jsonStr) {
    try {
      Map<String, Object> parsed = (Map<String, Object>)
          moshi.adapter(MAP_TYPE).fromJson(jsonStr);
      if (parsed == null) return jsonStr;

      Map<String, Object> data = (Map<String, Object>) parsed.get("data");
      if (data == null) return jsonStr;

      List<Map<String, Object>> list = (List<Map<String, Object>>) data.get("list");
      if (list == null) return jsonStr;

      List<Map<String, Object>> allItems = new ArrayList<>();
      for (Map<String, Object> section : list) {
        List<Map<String, Object>> items =
            (List<Map<String, Object>>) section.get("items");
        if (items != null) {
          allItems.addAll(items);
        }
      }

      Map<String, Object> innerData = new HashMap<>();
      innerData.put("list", allItems);
      innerData.put("items", allItems);

      Map<String, Object> responseMap = new HashMap<>();
      responseMap.put("code", 200);
      responseMap.put("message", "success");
      responseMap.put("data", innerData);

      return moshi.adapter(MAP_TYPE).toJson(responseMap);
    } catch (IOException error) {
      return jsonStr;
    }
  }

  /**
   * Rewrites a trending list JSON response into a standardized home list format.
   * This method transforms the raw trending data into a structure expected by
   * the client's home list adapter.
   *
   * <p>The rewritten response contains:
   * <ul>
   * <li>{@code code} - Always set to 200 for success.</li>
   * <li>{@code message} - Always set to "success".</li>
   * <li>{@code data} - Contains both {@code list} and {@code items} fields,
   *     both referencing the same trending items list.</li>
   * </ul>
   *
   * <p>This transformation ensures consistent data structure across different
   * list endpoints (trending, home, search) for unified client-side processing.
   *
   * @param jsonStr The raw JSON string from the trending API.
   * @return The rewritten JSON string with standardized home list structure,
   * or the original JSON if parsing fails.
   */
  public static String rewriteTrendingJson(String jsonStr) {
    try {
      Map<String, Object> parsed = (Map<String, Object>)
          moshi.adapter(MAP_TYPE).fromJson(jsonStr);
      if (parsed == null) return jsonStr;

      List<Map<String, Object>> items = (List<Map<String, Object>>) parsed.get("data");
      if (items == null) items = new ArrayList<>();

      Map<String, Object> innerData = new HashMap<>();
      innerData.put("list", items);
      innerData.put("items", items);

      Map<String, Object> responseMap = new HashMap<>();
      responseMap.put("code", 200);
      responseMap.put("message", "success");
      responseMap.put("data", innerData);

      return moshi.adapter(MAP_TYPE).toJson(responseMap);
    } catch (IOException error) {
      return jsonStr;
    }
  }

  /**
   * Rewrites a streaming URL JSON response into a standardized playback info format.
   * This method extracts the stream URL, cookie, and resolutions from the raw response,
   * generates a list of stream quality options, and normalizes subtitle data into
   * a consistent structure.
   *
   * <p>The rewritten response contains two main fields:
   * <ul>
   * <li>{@code streamList} - A list of stream quality options generated by
   *     {@link #generateStreamOptions(String, String, String)}.</li>
   * <li>{@code subTitleList} - A list of subtitle tracks with language, URL,
   *     and format (vtt or srt).</li>
   * </ul>
   *
   * <p>If subtitle language information is missing, "English" is used as the
   * default language. Subtitle format is auto-detected from the URL extension
   * (defaults to "srt" if not determinable).
   *
   * @param jsonStr The raw JSON string from the stream API.
   * @return The rewritten JSON string with standardized stream and subtitle lists,
   * or the original JSON if parsing fails.
   * @see #generateStreamOptions(String, String, String)
   */
  public static String rewriteStreamJson(String jsonStr) {
    try {
      Map<String, Object> parsed = (Map<String, Object>)
          moshi.adapter(MAP_TYPE).fromJson(jsonStr);
      if (parsed == null) return jsonStr;

      String url = getStringValue(parsed, "url", "");
      String cookie = getStringValue(parsed, "cookie", "");
      String resolutions = getStringValue(parsed, "resolutions", "");

      List<Map<String, Object>> streamList =
          generateStreamOptions(url, resolutions, cookie);
      List<Map<String, Object>> subtitles =
          (List<Map<String, Object>>) parsed.get("subtitles");
      if (subtitles == null) subtitles = new ArrayList<>();

      List<Map<String, Object>> subTitleList = new ArrayList<>();
      for (Map<String, Object> sub : subtitles) {
        String lan = getStringValue(sub, "lan", "");
        String lanName = getStringValue(sub, "lanName", "");
        String subUrl = getStringValue(sub, "url", "");

        String language = !lanName.isEmpty() ? lanName : (!lan.isEmpty() ? lan : "English");
        String format = subUrl.toLowerCase().endsWith(".vtt") ? "vtt" : "srt";

        Map<String, Object> subtitle = new HashMap<>();
        subtitle.put("language", language);
        subtitle.put("url", subUrl);
        subtitle.put("format", format);
        subTitleList.add(subtitle);
      }

      Map<String, Object> responseMap = new HashMap<>();
      responseMap.put("streamList", streamList);
      responseMap.put("subTitleList", subTitleList);

      return moshi.adapter(MAP_TYPE).toJson(responseMap);
    } catch (IOException error) {
      return jsonStr;
    }
  }

  /**
   * Generates a list of stream options from a base URL and resolution list.
   * This method creates stream objects for each resolution in the comma-separated
   * list, plus an "Auto" quality option that adapts to network conditions.
   *
   * <p>The generated stream list is used for playback quality selection, allowing
   * users to choose between automatic quality adjustment or a specific resolution.
   * Each stream object contains quality label, stream URL, size indicator, and
   * optional cookie for authenticated access.
   *
   * @param url         The base stream URL. If empty, an empty list is returned.
   * @param resolutions Comma-separated resolution values (e.g., "1080,720,480").
   * @param cookie      Optional cookie string for stream access.
   * @return A non-null list of stream option maps, each containing quality, url,
   * size, and cookie keys. Returns an empty list if the URL is empty.
   */
  @NonNull
  private static List<Map<String, Object>>
  generateStreamOptions(String url, String resolutions, String cookie) {
    List<Map<String, Object>> streamList = new ArrayList<>();
    if (!url.isEmpty()) {
      if (!resolutions.isEmpty()) {
        Map<String, Object> autoStream = new HashMap<>();
        autoStream.put("quality", "Auto");
        autoStream.put("url", url);
        autoStream.put("size", "Auto");
        autoStream.put("cookie", cookie);
        streamList.add(autoStream);

        String[] resArray = resolutions.split(",");
        for (String res : resArray) {
          String clean = res.trim();
          if (!clean.isEmpty()) {
            Map<String, Object> resStream = new HashMap<>();
            resStream.put("quality", clean + "p");
            resStream.put("url", url);
            resStream.put("size", "Dynamic");
            resStream.put("cookie", cookie);
            streamList.add(resStream);
          }
        }
      } else {
        Map<String, Object> autoStream = new HashMap<>();
        autoStream.put("quality", "Auto");
        autoStream.put("url", url);
        autoStream.put("size", "Auto");
        autoStream.put("cookie", cookie);
        streamList.add(autoStream);
      }
    }
    return streamList;
  }

  /**
   * Rewrites a search response JSON by ensuring it contains standard
   * success fields. This method parses the input JSON, adds or replaces
   * the "code" field with 200 and the "message" field with "success",
   * then returns the modified JSON string.
   *
   * <p>This transformation is useful for normalizing search API responses
   * to a consistent format expected by the client, regardless of the
   * original response structure.
   *
   * @param jsonStr The raw JSON string from the search API.
   * @return The rewritten JSON string with success fields, or the original
   * JSON if parsing fails.
   */
  public static String rewriteSearchJson(String jsonStr) {
    try {
      Map<String, Object> parsed = (Map<String, Object>)
          moshi.adapter(MAP_TYPE).fromJson(jsonStr);
      if (parsed == null) return jsonStr;

      Map<String, Object> mutableParsed = new HashMap<>(parsed);
      mutableParsed.put("code", 200);
      mutableParsed.put("message", "success");

      return moshi.adapter(MAP_TYPE).toJson(mutableParsed);
    } catch (IOException e) {
      return jsonStr;
    }
  }

  /**
   * Rewrites a subject detail JSON response by enriching it with additional
   * data from the backend. This method performs the following transformations:
   *
   * <ul>
   * <li>Ensures the response has a 200 status code and "success" message.</li>
   * <li>Extracts resource detectors from the "languages" array (where type is "resource")
   *     and adds them as a dedicated "resourceDetectors" field.</li>
   * <li>For TV shows (subjectType == 2), fetches episode data from the backend
   *     endpoint {@code /episodes/{subjectId}} and injects a "seasonList" field.</li>
   * </ul>
   *
   * <p>The rewritten JSON is returned as a string, preserving the original
   * data structure while enhancing it with additional metadata. If the
   * input JSON cannot be parsed, the original string is returned.
   *
   * @param jsonStr   The raw JSON string from the subject detail API.
   * @param subjectId The subject ID used to fetch episode data for TV shows.
   * @param mockHost  The base host URL for fetching episode data.
   * @return The enriched JSON string, or the original JSON on error.
   */
  public static String rewriteDetailJson(String jsonStr, String subjectId, String mockHost) {
    try {
      Map<String, Object> parsed = (Map<String, Object>)
          moshi.adapter(MAP_TYPE).fromJson(jsonStr);
      if (parsed == null) return jsonStr;

      Map<String, Object> mutableParsed = new HashMap<>(parsed);
      mutableParsed.put("code", 200);
      mutableParsed.put("message", "success");

      Map<String, Object> data = (Map<String, Object>) mutableParsed.get("data");
      if (data == null) return moshi.adapter(MAP_TYPE).toJson(mutableParsed);

      Map<String, Object> mutableData = new HashMap<>(data);
      List<Map<String, Object>> languages =
          (List<Map<String, Object>>) mutableData.get("languages");

      if (languages != null) {
        List<Map<String, Object>> resourceDetectors = new ArrayList<>();
        for (Map<String, Object> lang : languages) {
          String type = getStringValue(lang, "type", "");
          if ("resource".equals(type)) {
            String resourceId = getStringValue(lang, "id", null);
            String name = getStringValue(lang, "name", "Resource");
            if (resourceId != null) {
              Map<String, Object> detector = new HashMap<>();
              detector.put("resourceId", resourceId);
              detector.put("name", name);
              resourceDetectors.add(detector);
            }
          }
        }
        if (!resourceDetectors.isEmpty()) {
          mutableData.put("resourceDetectors", resourceDetectors);
        }
      }

      Object subjectTypeVal = mutableData.get("subjectType");
      if (subjectTypeVal == null) subjectTypeVal = mutableData.get("type");

      boolean isTvShow = false;
      if (subjectTypeVal != null) {
        try {
          double typeDouble = Double.parseDouble(subjectTypeVal.toString());
          isTvShow = ((int) typeDouble) == 2;
        } catch (NumberFormatException ignored) {}
      }

      if (isTvShow) {
        try {
          String epUrl = mockHost + "/episodes/" + subjectId;
          Request request = new Request.Builder()
              .url(epUrl)
              .header("User-Agent", "MovieBoxPro/16.2.1 (Android 12; Pixel 6)")
              .build();

          try (Response response = HTTP_CLIENT.newCall(request).execute()) {
            if (response.isSuccessful()) {
              String epJson = response.body() != null ? response.body().string() : "";
              if (!epJson.isEmpty()) {
                Map<String, Object> epParsed =
                    (Map<String, Object>) moshi.adapter(MAP_TYPE).fromJson(epJson);

                Map<String, Object> epData = epParsed != null
                    ? (Map<String, Object>) epParsed.get("data")
                    : null;

                List<Map<String, Object>> seasons = epData != null
                    ? (List<Map<String, Object>>) epData.get("seasons")
                    : null;

                if (seasons != null) {
                  List<Map<String, Object>> seasonList = new ArrayList<>();
                  for (Map<String, Object> season : seasons) {
                    Object seasonNumberVal = season.get("seasonNumber");
                    if (seasonNumberVal == null) seasonNumberVal = season.get("season");
                    if (seasonNumberVal == null) seasonNumberVal = season.get("se");
                    if (seasonNumberVal == null) seasonNumberVal = 1;

                    int seasonNumber = 1;
                    try {
                      seasonNumber = (int) Double.parseDouble(seasonNumberVal.toString());
                    } catch (NumberFormatException ignored) {}

                    List<Map<String, Object>> epsList = (List<Map<String, Object>>) season.get("episodes");
                    if (epsList != null) {
                      List<Map<String, Object>> episodeList = new ArrayList<>();
                      for (Map<String, Object> ep : epsList) {
                        Object episodeNumberVal = ep.get("episodeNumber");
                        if (episodeNumberVal == null) episodeNumberVal = ep.get("episode");
                        if (episodeNumberVal == null) episodeNumberVal = ep.get("ep");
                        if (episodeNumberVal == null) episodeNumberVal = 1;

                        int episodeNumber = 1;
                        try {
                          episodeNumber = (int) Double.parseDouble(episodeNumberVal.toString());
                        } catch (NumberFormatException ignored) {}

                        String title = getStringValue(ep, "title", "Episode " + episodeNumber);
                        String duration = getStringValue(ep, "duration", "");
                        String stillPath = getStringValue(ep, "stillPath", "");

                        Map<String, Object> episodeInfo = new HashMap<>();
                        episodeInfo.put("episode", episodeNumber);
                        episodeInfo.put("title", title);
                        episodeInfo.put("duration", duration);
                        episodeInfo.put("stillPath", stillPath);
                        episodeList.add(episodeInfo);
                      }

                      Map<String, Object> seasonInfo = new HashMap<>();
                      seasonInfo.put("season", seasonNumber);
                      seasonInfo.put("episodeList", episodeList);
                      seasonList.add(seasonInfo);
                    }
                  }
                  mutableData.put("seasonList", seasonList);
                }
              }
            }
          }
        } catch (Exception error) {
          logger.error("Error fetching episode list", error);
        }
      }

      mutableParsed.put("data", mutableData);
      return moshi.adapter(MAP_TYPE).toJson(mutableParsed);
    } catch (IOException error) {
      logger.error("Error rewriting detail JSON", error);
      return jsonStr;
    }
  }

  /**
   * Safely retrieves a string value from a map with a fallback default.
   * This helper method handles null values gracefully, returning the
   * default value if the key is not present or the value is null.
   *
   * <p>This method is useful for extracting values from JSON deserialized
   * maps where fields may be optional or null.
   *
   * @param map          The map to retrieve the value from.
   * @param key          The key to look up in the map.
   * @param defaultValue The default value to return if the key is missing or null.
   * @return The string representation of the value, or the default value
   * if the key is not present or the value is null.
   */
  private static String getStringValue(Map<String, Object> map,
                                       String key, String defaultValue) {
    Object value = map.get(key);
    if (value == null) return defaultValue;
    return value.toString();
  }
}