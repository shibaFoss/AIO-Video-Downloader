package sysModules.moviesPlugin.metadata;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import coreUtils.library.process.LoggerUtils;

/**
 * Data class representing the various identifiers for an anime title across
 * multiple anime and media databases. This class aggregates IDs from Simkl,
 * MyAnimeList (MAL), AniList, Kitsu, IMDb, and TMDb to enable cross-referencing
 * and content matching across different platforms. Supported identifiers
 * include Simkl ID for tracking and recommendations, MAL ID from MyAnimeList,
 * AniList ID, Kitsu's string-based identifier, IMDb ID (e.g., "tt1234567"),
 * and TMDb ID from The Movie Database. This class is immutable and provides
 * a method to check if any valid anime IDs are present. It also includes a
 * factory method for creating an empty instance with only TMDb and IMDb IDs.
 *
 * @see #hasAnimeIds()
 * @see #empty(int, String)
 */
public final class MovieAnimeIds {
  private static final LoggerUtils logger = LoggerUtils.from(MovieAnimeIds.class);

  public final int simklId;
  public final int malId;
  public final int anilistId;
  @NonNull public final String kitsuId;
  @NonNull public final String imdbId;
  public final int tmdbId;

  /**
   * Constructs an AnimeIds object with the specified identifiers from various
   * anime databases. All parameters are provided to enable cross-referencing
   * anime content across multiple sources.
   *
   * @param simklId   The Simkl ID for the anime.
   * @param malId     The MyAnimeList ID for the anime.
   * @param anilistId The AniList ID for the anime.
   * @param kitsuId   The Kitsu ID for the anime.
   * @param imdbId    The IMDb ID for the anime.
   * @param tmdbId    The TMDb ID for the anime.
   */
  public MovieAnimeIds(int simklId,
                          int malId,
                          int anilistId,
                          @NonNull String kitsuId,
                          @NonNull String imdbId,
                          int tmdbId) {
    this.simklId = simklId;
    this.malId = malId;
    this.anilistId = anilistId;
    this.kitsuId = kitsuId;
    this.imdbId = imdbId;
    this.tmdbId = tmdbId;
  }

  /**
   * Checks whether this AnimeIds object contains at least one valid anime
   * identifier. A valid ID is considered to be a positive MAL or AniList ID,
   * or a non-empty Kitsu ID.
   *
   * @return {@code true} if the object contains at least one valid anime ID,
   * {@code false} otherwise.
   */
  public boolean hasAnimeIds() {
    return malId > 0 || anilistId > 0 || !kitsuId.isEmpty();
  }

  /**
   * Returns a string representation of this AnimeIds object containing the
   * MAL, AniList, Kitsu, and Simkl IDs for debugging purposes.
   *
   * @return A formatted string containing the anime identifiers.
   */
  @NonNull @Override
  public String toString() {
    return "AnimeIds{mal=" + malId + " anilist=" + anilistId
        + " kitsu=" + kitsuId + " simkl=" + simklId + "}";
  }

  /**
   * Creates an empty AnimeIds object with only the TMDb and IMDb IDs set.
   * All other IDs are set to -1 (or empty string for string fields).
   *
   * @param tmdbId The TMDb ID for the anime.
   * @param imdbId The IMDb ID for the anime.
   * @return A new AnimeIds instance with only TMDb and IMDb IDs populated.
   */
  @NonNull
  static MovieAnimeIds empty(int tmdbId, @NonNull String imdbId) {
    return new MovieAnimeIds(-1, -1, -1, "", imdbId, tmdbId);
  }

  /**
   * Safely retrieves a numeric ID from a JSONObject using multiple possible keys.
   * This method attempts to extract an integer value from the first key that
   * contains a valid positive number. If a key contains a string representation
   * of a number, it is parsed and returned as an integer.
   *
   * <p>The method checks keys in the order they are provided. If no key contains
   * a valid positive integer, -1 is returned.
   *
   * @param ids  The JSONObject containing ID fields. May be null.
   * @param keys The keys to check in order of priority.
   * @return The parsed integer ID, or -1 if no valid ID is found.
   */
  static int optId(@Nullable JSONObject ids, @NonNull String... keys) {
    if (ids == null) return -1;
    for (String key : keys) {
      int asInt = ids.optInt(key, -1);
      if (asInt > 0) return asInt;
      try {
        String asString = ids.optString(key, "");
        if (!asString.isEmpty()) {
          return Integer.parseInt(asString);
        }
      } catch (NumberFormatException error) {
        logger.error("Failed to parse " + key + " as integer.", error);
      }
    }
    return -1;
  }

  /**
   * Safely retrieves an ID as a string from a JSONObject using multiple keys.
   * This method attempts to extract a non-empty, non-zero, non-null string value
   * from the first key that contains valid data. If a numeric value is found,
   * it is converted to a string. If no valid ID is found, an empty string is returned.
   *
   * <p>This is useful when IDs may be stored as strings or numbers in different
   * API responses. The method checks keys in the order they are provided.
   *
   * @param ids  The JSONObject containing ID fields. May be null.
   * @param keys The keys to check in order of priority.
   * @return The ID as a string, or an empty string if no valid ID is found.
   */
  @NonNull
  static String optIdString(@Nullable JSONObject ids,
                            @NonNull String... keys) {
    if (ids == null) return "";
    for (String key : keys) {
      String value = ids.optString(key, "");
      if (!value.isEmpty() && !"0".equals(value) &&
          !"null".equals(value)) return value;
      long numeric = ids.optLong(key, -1);
      if (numeric > 0) return String.valueOf(numeric);
    }
    return "";
  }
}
