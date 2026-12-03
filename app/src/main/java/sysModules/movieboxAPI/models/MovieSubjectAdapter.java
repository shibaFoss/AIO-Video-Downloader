package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import com.squareup.moshi.FromJson;
import com.squareup.moshi.ToJson;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Moshi adapter for deserializing and serializing {@link MovieSubject} objects
 * from various API response formats. This adapter handles multiple field name
 * variations across different API endpoints, providing robust parsing for
 * movie and TV show data.
 *
 * <p>The adapter supports flexible field mapping for common metadata:
 * <ul>
 * <li>ID: subjectId, id</li>
 * <li>Title: title, name, subjectName, subject_name, etc.</li>
 * <li>Poster: poster, cover, horizontalPoster, horizontalCover</li>
 * <li>Rating: imdbRatingValue, imdbRate, starRating, score</li>
 * <li>Year: releaseDate, releaseTime, year</li>
 * <li>Genres: genres, cats, category</li>
 * <li>Cast: cast, staffList, actorList</li>
 * <li>Seasons: seasonList, seasonList from map</li>
 * </ul>
 *
 * <p>This adapter is registered with Moshi to handle {@link MovieSubject}
 * serialization and deserialization in Retrofit API calls.
 */
public final class MovieSubjectAdapter {

  /**
   * Formats the season and episode data from a {@link MovieSubject} into a list
   * of structured maps suitable for JSON serialization. This method transforms
   * the internal {@link SeasonInfo} and {@link EpisodeInfo} objects into a
   * generic Map representation for use with Moshi or other JSON serialization
   * frameworks.
   *
   * <p>Each season map contains:
   * <ul>
   * <li>{@code season} - The season number.</li>
   * <li>{@code episodeList} - A list of episode maps, each containing:
   *     {@code episode}, {@code title}, {@code duration}, and {@code stillPath}.</li>
   * </ul>
   *
   * @param subject The {@link MovieSubject} containing the season list to format.
   * @return A non-null list of maps representing the season and episode data.
   * @see SeasonInfo
   * @see EpisodeInfo
   */
  @NonNull
  private static List<Map<String, Object>> formatSeasonMapData(MovieSubject subject) {
    List<Map<String, Object>> seasonMaps = new ArrayList<>();
    for (SeasonInfo season : subject.getSeasonList()) {
      Map<String, Object> seasonMap = new java.util.LinkedHashMap<>();
      seasonMap.put("season", season.getSeason());
      List<Map<String, Object>> episodeMaps = new ArrayList<>();
      for (EpisodeInfo ep : season.getEpisodeList()) {
        Map<String, Object> epMap = new java.util.LinkedHashMap<>();
        epMap.put("episode", ep.getEpisode());
        epMap.put("title", ep.getTitle());
        epMap.put("duration", ep.getDuration());
        epMap.put("stillPath", ep.getStillPath());
        episodeMaps.add(epMap);
      }
      seasonMap.put("episodeList", episodeMaps);
      seasonMaps.add(seasonMap);
    }
    return seasonMaps;
  }

  /**
   * Deserializes a JSON map into a {@link MovieSubject} object using Moshi.
   * This method handles flexible field name variations across different API
   * endpoints, extracting core movie/show metadata from nested map structures.
   *
   * <p>The method performs the following extractions:
   * <ul>
   * <li>Subject ID from subjectId, id, or other variations.</li>
   * <li>Title from title, name, subjectName, show_name, and multiple other fields.</li>
   * <li>Poster URL from poster, cover, horizontalPoster, with nested map support.</li>
   * <li>Rating from imdbRatingValue, imdbRate, starRating, or score.</li>
   * <li>Year from releaseDate, releaseTime, or year (extracts first 4 characters).</li>
   * <li>Subject type to determine if content is a movie (1) or TV show (2).</li>
   * <li>Seasons and episodes from seasonList or nested structures.</li>
   * <li>Cast members from cast, staffList, or actorList.</li>
   * <li>Genres from genres, cats, or category.</li>
   * <li>Resource detectors for streaming availability.</li>
   * </ul>
   *
   * <p>The method handles both flat and nested data structures, allowing it to
   * work with various API response formats without requiring changes.
   *
   * @param map The raw JSON map containing the subject data.
   * @return A fully populated {@link MovieSubject} instance.
   * @see MovieSubject
   * @see FromJson
   */
  @FromJson
  public MovieSubject fromJson(Map<String, Object> map) {
    @SuppressWarnings("unchecked")
    Map<String, Object> item = (Map<String, Object>) map.get("subject");
    if (item == null) item = map;

    // ID extraction
    Object idObj = item.get("subjectId");
    if (idObj == null) idObj = item.get("id");
    String id = idObj != null ? idObj.toString() : "";

    // Name extraction with multiple fallbacks
    Object titleObj = item.get("title");
    if (titleObj == null) titleObj = item.get("name");
    if (titleObj == null) titleObj = item.get("subjectName");
    if (titleObj == null) titleObj = item.get("subject_name");
    if (titleObj == null) titleObj = item.get("categoryName");
    if (titleObj == null) titleObj = item.get("content");
    if (titleObj == null) titleObj = item.get("keyword");
    if (titleObj == null) titleObj = item.get("keywordName");
    if (titleObj == null) titleObj = item.get("itemName");
    if (titleObj == null) titleObj = item.get("show_name");
    if (titleObj == null) titleObj = item.get("showTitle");
    if (titleObj == null) titleObj = item.get("titleName");
    if (titleObj == null) titleObj = item.get("title_en");
    if (titleObj == null) titleObj = item.get("tag");
    if (titleObj == null) titleObj = item.get("label");
    if (titleObj == null) titleObj = map.get("title");
    if (titleObj == null) titleObj = map.get("name");
    String name = titleObj != null ? titleObj.toString() : "Unknown";

    // Poster extraction
    String posterUrl = "";
    Object posterObj = item.get("poster");
    if (posterObj instanceof Map<?, ?> posterMap) {
      Object urlObj = posterMap.get("url");
      if (urlObj != null) posterUrl = urlObj.toString();
    } else if (posterObj instanceof String) {
      posterUrl = (String) posterObj;
    }

    if (posterUrl.isEmpty()) {
      Object coverObj = item.get("cover");
      if (coverObj instanceof Map<?, ?> coverMap) {
        Object urlObj = coverMap.get("url");
        if (urlObj != null) posterUrl = urlObj.toString();
      } else if (coverObj instanceof String) {
        posterUrl = (String) coverObj;
      }
    }

    if (posterUrl.isEmpty()) {
      Object hpObj = item.get("horizontalPoster");
      if (hpObj == null) hpObj = item.get("horizontalCover");
      if (hpObj instanceof Map<?, ?> hpMap) {
        Object urlObj = hpMap.get("url");
        if (urlObj != null) posterUrl = urlObj.toString();
      } else if (hpObj instanceof String) {
        posterUrl = (String) hpObj;
      }
    }

    if (posterUrl.startsWith("//")) {
      posterUrl = "https:" + posterUrl;
    }

    // Rating extraction
    Object ratingObj = item.get("imdbRatingValue");
    if (ratingObj == null) ratingObj = item.get("imdbRate");
    if (ratingObj == null) ratingObj = item.get("starRating");
    if (ratingObj == null) ratingObj = item.get("score");
    String rating = ratingObj != null ? ratingObj.toString() : "8.5";

    // Year extraction
    Object releaseObj = item.get("releaseDate");
    if (releaseObj == null) releaseObj = item.get("releaseTime");
    if (releaseObj == null) releaseObj = item.get("year");
    String releaseDate = releaseObj != null ? releaseObj.toString() : "2026";
    String year = releaseDate.length() >= 4 ? releaseDate.substring(0, 4) : "2026";

    // Subject type
    Object subjectTypeObj = item.get("subjectType");
    if (subjectTypeObj == null) subjectTypeObj = item.get("type");
    if (subjectTypeObj == null) subjectTypeObj = item.get("subject_type");
    int subjectType = 1;
    if (subjectTypeObj instanceof Number) {
      subjectType = ((Number) subjectTypeObj).intValue();
    } else if (subjectTypeObj instanceof String) {
      try {
        subjectType = Integer.parseInt((String) subjectTypeObj);
      } catch (NumberFormatException ignored) {}
    }

    boolean isTvShow = (subjectType == 2) ||
        item.containsKey("episodeCount") ||
        item.containsKey("seasonCount");

    // Total seasons
    Object seasonListRaw = item.get("seasonList");
    if (seasonListRaw == null) seasonListRaw = map.get("seasonList");

    Object totalSeasonsObj = item.get("seasonCount");
    if (totalSeasonsObj == null) totalSeasonsObj = 1;
    int totalSeasons = 1;
    if (totalSeasonsObj instanceof Number) {
      totalSeasons = ((Number) totalSeasonsObj).intValue();
    } else if (totalSeasonsObj instanceof String) {
      try {
        totalSeasons = Integer.parseInt((String) totalSeasonsObj);
      } catch (NumberFormatException ignored) {}
    }

    if (seasonListRaw instanceof List) {
      if (((List<?>) seasonListRaw).size() > totalSeasons) {
        totalSeasons = ((List<?>) seasonListRaw).size();
      }
    }

    // Duration
    Object durationObj = item.get("duration");
    if (durationObj == null) durationObj = item.get("runtime");
    if (durationObj == null) durationObj = item.get("minute");
    String duration;
    if (durationObj instanceof Number) {
      duration = ((Number) durationObj).intValue() + " min";
    } else {
      duration = durationObj != null ?
          durationObj.toString() : "0 min";
    }

    // Description
    Object descObj = item.get("description");
    String description = descObj != null ? descObj.toString() : "";

    // Cast mapping
    List<CastMember> castList = new ArrayList<>();
    Set<String> seenNames = new HashSet<>();
    Object staffList = item.get("cast");
    if (staffList == null) staffList = item.get("staffList");
    if (staffList == null) staffList = item.get("actorList");

    if (staffList instanceof List) {
      for (Object staffObj : (List<?>) staffList) {
        if (staffObj instanceof Map<?, ?> staffMap) {
          Object nameObj = staffMap.get("name");
          if (nameObj == null) nameObj = staffMap.get("actorName");
          String staffName = nameObj != null ? nameObj.toString().trim() : "";
          if (!staffName.isEmpty() && !seenNames.contains(staffName)) {
            seenNames.add(staffName);
            Object roleObj = staffMap.get("character");
            if (roleObj == null) roleObj = staffMap.get("role");
            String role = roleObj != null ? roleObj.toString() : "Cast";
            Object avatarObj = staffMap.get("avatarUrl");
            if (avatarObj == null) avatarObj = staffMap.get("avatar");
            if (avatarObj == null) avatarObj = staffMap.get("photo");
            if (avatarObj == null) avatarObj = staffMap.get("poster");
            String avatar = avatarObj != null ? avatarObj.toString() : "";
            castList.add(new CastMember(staffName, role, avatar));
          }
        } else if (staffObj instanceof String) {
          String staffName = ((String) staffObj).trim();
          if (!staffName.isEmpty() && !seenNames.contains(staffName)) {
            seenNames.add(staffName);
            castList.add(new CastMember(staffName, "", ""));
          }
        }
      }
    }

    // Genres mapping
    List<String> genresList = new ArrayList<>();
    Object genresRaw = item.get("genres");
    if (genresRaw == null) genresRaw = item.get("cats");
    if (genresRaw == null) genresRaw = item.get("category");
    if (genresRaw instanceof List) {
      for (Object g : (List<?>) genresRaw) {
        if (g != null) {
          genresList.add(g.toString());
        }
      }
    } else if (genresRaw instanceof String) {
      String[] parts = ((String) genresRaw).split(",");
      for (String part : parts) {
        genresList.add(part.trim());
      }
    }

    // Resource Detectors mapping
    List<ResourceDetector> detectorsList = new ArrayList<>();
    Object detectorsRaw = item.get("resourceDetectors");
    if (detectorsRaw == null) detectorsRaw = map.get("resourceDetectors");
    if (detectorsRaw instanceof List) {
      for (Object detObj : (List<?>) detectorsRaw) {
        if (detObj instanceof Map<?, ?> detMap) {
          Object resIdObj = detMap.get("resourceId");
          String resourceId = resIdObj != null ? resIdObj.toString() : "";
          Object nameObj = detMap.get("name");
          String detName = nameObj != null ? nameObj.toString() : "";
          if (!resourceId.isEmpty()) {
            detectorsList.add(new ResourceDetector(resourceId, detName));
          }
        }
      }
    }

    // Season List mapping
    List<SeasonInfo> seasonList = new ArrayList<>();
    if (seasonListRaw instanceof List) {
      for (Object sObj : (List<?>) seasonListRaw) {
        if (sObj instanceof Map<?, ?> sMap) {
          Object seasonNumObj = sMap.get("season");
          if (seasonNumObj == null) seasonNumObj = sMap.get("seasonNumber");
          if (seasonNumObj == null) seasonNumObj = sMap.get("se");
          int seasonNum = 1;
          try {
            if (seasonNumObj instanceof Number) {
              seasonNum = ((Number) seasonNumObj).intValue();
            } else if (seasonNumObj instanceof String) {
              seasonNum = (int) Double.parseDouble((String) seasonNumObj);
            }
          } catch (Exception ignored) {}

          List<EpisodeInfo> epsList = new ArrayList<>();
          Object episodeListRaw = sMap.get("episodeList");
          if (episodeListRaw == null) episodeListRaw = sMap.get("episodes");
          if (episodeListRaw == null) episodeListRaw = sMap.get("list");
          if (episodeListRaw == null) episodeListRaw = sMap.get("items");

          if (episodeListRaw instanceof List) {
            for (Object epObj : (List<?>) episodeListRaw) {
              if (epObj instanceof Map<?, ?> epMap) {
                Object epNumObj = epMap.get("episode");
                if (epNumObj == null) epNumObj = epMap.get("episodeNumber");
                if (epNumObj == null) epNumObj = epMap.get("ep");
                int epNum = 1;
                try {
                  if (epNumObj instanceof Number) {
                    epNum = ((Number) epNumObj).intValue();
                  } else if (epNumObj instanceof String) {
                    epNum = (int) Double.parseDouble((String) epNumObj);
                  }
                } catch (Exception ignored) {}

                Object epTitleObj = epMap.get("title");
                if (epTitleObj == null) epTitleObj = epMap.get("name");
                String epTitle = epTitleObj != null ? epTitleObj.toString() : "Episode " + epNum;
                Object epDurObj = epMap.get("duration");
                if (epDurObj == null) epDurObj = epMap.get("runtime");
                String epDuration = epDurObj != null ? epDurObj.toString() : "";
                Object epStillObj = epMap.get("stillPath");
                if (epStillObj == null) epStillObj = epMap.get("poster");
                String epStill = epStillObj != null ? epStillObj.toString() : "";
                epsList.add(new EpisodeInfo(epNum, epTitle, epDuration, epStill));
              }
            }
          }
          seasonList.add(new SeasonInfo(seasonNum, epsList));
        }
      }
    }

    return new MovieSubject(id, name, posterUrl, description,
        rating, year, genresList, isTvShow, totalSeasons,
        duration, castList, new ArrayList<>(),
        seasonList, detectorsList);
  }

  /**
   * Serializes a {@link MovieSubject} object into a structured Map for JSON
   * output using Moshi's {@link ToJson} annotation. This method converts all
   * fields of the MovieSubject, including nested objects like cast, seasons,
   * episodes, and resource detectors, into a format suitable for API responses
   * or local storage.
   *
   * <p>The resulting map contains the following keys:
   * <ul>
   * <li>id, name, poster, description, rating, year, genres, isTvShow,
   *     totalSeasons, duration</li>
   * <li>cast - List of maps with name, role, avatar</li>
   * <li>seasonList - Formatted via {@link #formatSeasonMapData(MovieSubject)}</li>
   * <li>resourceDetectors - List of maps with resourceId, name</li>
   * </ul>
   *
   * @param subject The {@link MovieSubject} to serialize. Must not be null.
   * @return A non-null Map containing all movie subject data in a structured format.
   * @see #formatSeasonMapData(MovieSubject)
   */
  @ToJson
  public Map<String, Object> toJson(MovieSubject subject) {
    Map<String, Object> result = new java.util.LinkedHashMap<>();
    result.put("id", subject.getId());
    result.put("name", subject.getName());
    result.put("poster", subject.getPoster());
    result.put("description", subject.getDescription());
    result.put("rating", subject.getRating());
    result.put("year", subject.getYear());
    result.put("genres", subject.getGenres());
    result.put("isTvShow", subject.isTvShow());
    result.put("totalSeasons", subject.getTotalSeasons());
    result.put("duration", subject.getDuration());

    List<Map<String, Object>> castMaps = new ArrayList<>();
    for (CastMember cast : subject.getCast()) {
      Map<String, Object> castMap = new java.util.LinkedHashMap<>();
      castMap.put("name", cast.getName());
      castMap.put("role", cast.getRole());
      castMap.put("avatar", cast.getAvatar());
      castMaps.add(castMap);
    }
    result.put("cast", castMaps);

    List<Map<String, Object>> seasonMaps = formatSeasonMapData(subject);
    result.put("seasonList", seasonMaps);

    List<Map<String, Object>> detectorMaps = new ArrayList<>();
    for (ResourceDetector det : subject.getResourceDetectors()) {
      Map<String, Object> detMap = new java.util.LinkedHashMap<>();
      detMap.put("resourceId", det.getResourceId());
      detMap.put("name", det.getName());
      detectorMaps.add(detMap);
    }
    result.put("resourceDetectors", detectorMaps);

    return result;
  }
}