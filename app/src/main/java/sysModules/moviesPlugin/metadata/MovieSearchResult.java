package sysModules.moviesPlugin.metadata;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import coreUtils.library.process.LoggerUtils;

/**
 * Data class representing a search result item from the MetaSearch service.
 * This class encapsulates metadata for a movie or TV show found during search,
 * including its TMDb ID, media type, title, year, poster URL, vote average,
 * and a provisional flag indicating whether the content is likely to be anime.
 * The provisional anime flag is determined from search-time data based on the
 * Animation genre combined with East Asian languages (JA, ZH, KO). The
 * authoritative verdict is available on the fully loaded {@link MovieDetail}
 * object after detailed metadata is fetched.
 *
 * @see #isMovie()
 * @see #parseYear(String)
 */
public final class MovieSearchResult {
  private static final LoggerUtils logger =
      LoggerUtils.from(MovieSearchResult.class);

  public final int tmdbId;
  public final int year;

  @NonNull public final String title;
  @NonNull public final String posterUrl;
  @NonNull public final MovieMediaType mediaType;

  public final double voteAverage;
  public final boolean probablyAnime;

  /**
   * Constructs a MetaSearchItem object with the specified metadata for a movie
   * or TV show search result. This creates a complete search item with all
   * necessary fields for display and identification.
   *
   * @param tmdbId        The TMDb (The Movie Database) unique identifier.
   * @param mediaType     The validated type of content.
   * @param title         The display title of the content.
   * @param year          The release year of the content.
   * @param posterUrl     The URL to the poster image of the content.
   * @param voteAverage   The average vote rating (0-10 scale).
   * @param probablyAnime Flag indicating if the content is likely anime.
   */
  public MovieSearchResult(int tmdbId,
                      @NonNull MovieMediaType mediaType,
                      @NonNull String title,
                      int year,
                      @NonNull String posterUrl,
                      double voteAverage,
                      boolean probablyAnime) {
    this.tmdbId = tmdbId;
    this.mediaType = mediaType;
    this.title = title;
    this.year = year;
    this.posterUrl = posterUrl;
    this.voteAverage = voteAverage;
    this.probablyAnime = probablyAnime;
  }

  /**
   * Checks whether this content item is a movie (as opposed to a TV series).
   *
   * @return {@code true} if the media type is "movie", {@code false} otherwise.
   */
  public boolean isMovie() {
    return mediaType == MovieMediaType.MOVIE;
  }

  /**
   * Returns a string representation of this MetaSearchItem containing the title,
   * year, and TMDb ID for debugging and display purposes.
   *
   * @return A formatted string in the format "Title (Year) [tmdb:ID]".
   */
  @NonNull @Override
  public String toString() {
    return title + " (" + year + ") [tmdb:" + tmdbId + "]";
  }

  /**
   * Parses the year from a date string by extracting the first four characters.
   * This method is used to extract the release year from various date formats
   * returned by different APIs.
   *
   * @param date The date string to parse. May be null or shorter than 4 characters.
   * @return The parsed year as an integer, or 0 if parsing fails or the input
   * is invalid.
   */
  static int parseYear(@Nullable String date) {
    if (date == null || date.length() < 4) return 0;
    try {
      return Integer.parseInt(date.substring(0, 4));
    } catch (NumberFormatException error) {
      logger.error("Year parse failed for " + date, error);
      return 0;
    }
  }
}
