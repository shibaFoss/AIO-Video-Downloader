package sysModules.moviesPlugin.metadata;

import androidx.annotation.NonNull;

/**
 * One season of a TV series, as summarized by TMDB inside the main
 * {@code /tv/{id}} detail response.
 *
 * <p><strong>Seasons cost nothing extra.</strong>
 * The {@code seasons} array is part of the detail payload that is already
 * fetched and already cached verbatim, so a list of these is available on the
 * network path and on both cache tiers with no additional request and no schema
 * change. Only the episodes behind a season cost anything - see
 * {@link MovieEpisode}.
 *
 * <p><strong>Summary data only, by design.</strong>
 * A season carries a name, an air date, an episode count and key art. It holds
 * no episodes, because episodes arrive from a separate per-season request and
 * mixing the two granularities into one type would imply they were fetched
 * together. TMDB supplies eight fields per season; the two dropped are its own
 * {@code id} and {@code vote_average}, neither of which anything reads.
 *
 * <p><strong>Season 0 is not a season.</strong>
 * TMDB uses number 0 for the specials bucket, which routinely reports zero
 * episodes. {@link #isSpecial()} and {@link #hasEpisodes()} exist so a season
 * picker can skip it rather than offering a tab that returns nothing - the app
 * currently hides specials and starts at season 1.
 *
 * <p><strong>Note on unread fields.</strong>
 * {@link #posterUrl} and {@link #airDate} are parsed and cached for every season
 * but are not yet rendered anywhere; they are cheap to keep and the obvious
 * inputs for a season header or a poster strip if one is added. Verify before
 * relying on either.
 *
 * @see MovieEpisode
 * @see MovieDetail#seasons
 */
public final class MovieSeason {

  public final int seasonNumber;
  @NonNull public final String name;
  @NonNull public final String overview;
  @NonNull public final String posterUrl;
  @NonNull public final String airDate;
  public final int episodeCount;

  /**
   * Constructs one season summary.
   *
   * @param seasonNumber TMDB's number for this season, where {@code 0} is the
   *                     specials bucket rather than a first season.
   * @param name         Season title, or empty when untitled.
   * @param overview     Season synopsis, or empty.
   * @param posterUrl    Fully-qualified season poster URL, or {@code ""} when
   *                     absent. An absent poster yields an empty string, never a
   *                     URL containing the literal text {@code "null"}.
   * @param airDate      Season air date as {@code yyyy-MM-dd}, or empty for a
   *                     season that has not aired. Kept as TMDB's own string
   *                     rather than parsed, so no timezone is involved.
   * @param episodeCount Number of episodes TMDB lists. {@code 0} means none
   *                     listed, which is normal for the specials bucket and
   *                     possible for an unaired season.
   */
  public MovieSeason(int seasonNumber,
                     @NonNull String name,
                     @NonNull String overview,
                     @NonNull String posterUrl,
                     @NonNull String airDate,
                     int episodeCount) {
    this.seasonNumber = seasonNumber;
    this.name = name;
    this.overview = overview;
    this.posterUrl = posterUrl;
    this.airDate = airDate;
    this.episodeCount = episodeCount;
  }

  /**
   * Whether TMDB lists any episodes for this season.
   *
   * <p>Used to skip seasons that would come back empty. This is not merely a
   * cosmetic guard: an unaired season whose endpoint returns no episodes would
   * otherwise occupy a chip and produce an empty list with no explanation.
   *
   * @return {@code true} when at least one episode is listed.
   */
  public boolean hasEpisodes() {
    return episodeCount > 0;
  }

  /**
   * Whether this is TMDB's specials bucket rather than a numbered season.
   *
   * <p>Season {@code 0} is how TMDB models extras, trailers and unaired
   * material. The app currently hides these from the picker and starts at
   * season 1, so this is the predicate driving that choice.
   *
   * @return {@code true} for season {@code 0}.
   */
  public boolean isSpecial() {
    return seasonNumber == 0;
  }
}
