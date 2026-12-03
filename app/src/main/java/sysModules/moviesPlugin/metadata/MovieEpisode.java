package sysModules.moviesPlugin.metadata;

import androidx.annotation.NonNull;

import java.util.Locale;

/**
 * One episode of one season, read from TMDB's per-season
 * {@code /tv/{series_id}/season/{season_number}} response.
 *
 * <p>This is the finest-grained unit of metadata in the package and the only one
 * fetched lazily: an episode costs one request per <em>season</em>, so the
 * detail request deliberately does not attempt to inline them. A user who opens a
 * series and never taps a season chip never pays for episodes at all.
 *
 * <p><strong>One season response, heavily reduced.</strong>
 * TMDB returns the whole season at once, including per-episode {@code crew},
 * {@code guest_stars}, {@code episode_type}, {@code id}, {@code show_id},
 * {@code production_code} and {@code vote_count}. None of that is parsed, so it
 * is stripped before the payload is cached rather than being carried into
 * ObjectBox and PocketBase for every episode of every series ever opened.
 *
 * <p><strong>{@link #seasonNumber} is authoritative, not echoed.</strong>
 * TMDB does repeat {@code season_number} on each episode, but that value is
 * deliberately not read. The requested season is used instead, because both the
 * cache key and the season label the user tapped derive from the requested value -
 * trusting the echo let a mismatched season produce a display code that disagreed
 * with the chip that was actually selected. There is no cost to this: the echo
 * carries no information the request did not already supply.
 *
 * <p><strong>Zero is the "unknown" sentinel for the numeric fields.</strong>
 * {@link #runtimeMinutes} and {@link #voteAverage} are both {@code 0} when TMDB
 * omits them, and consumers are expected to test {@code > 0} rather than
 * rendering the zero - a film with no rating should not be shown as having a
 * rating of zero. A missing {@link #episodeNumber} would likewise become
 * {@code 0}; TMDB does not currently emit such an episode.
 *
 * <p><strong>{@link #airDate} stays a string on purpose.</strong>
 * TMDB already supplies {@code yyyy-MM-dd}, and it is stored and displayed
 * exactly as received. Converting it would add a parsing step and a timezone
 * question - and this detail's date is a broadcast date, not an instant, so a
 * timezone conversion could shift it to the wrong day. Note this differs from
 * {@link MovieDetail#releaseDate}, which does need trimming because TMDB's nested
 * per-release values are full ISO timestamps; the difference is in the API, not
 * an inconsistency.
 *
 * @see MovieSeason
 * @see #code()
 */
public final class MovieEpisode {

  public final int seasonNumber;
  public final int episodeNumber;
  @NonNull public final String name;
  @NonNull public final String overview;
  @NonNull public final String stillUrl;
  @NonNull public final String airDate;
  public final int runtimeMinutes;
  public final double voteAverage;

  /**
   * Constructs one episode.
   *
   * <p>Built only by {@code parseEpisodes}, which supplies the requested season
   * number rather than the one echoed in the payload - see the class
   * documentation for why.
   *
   * @param seasonNumber    The season this episode was requested under, not a
   *                        value read from the payload.
   * @param episodeNumber   Position within the season. Displayed zero-padded as
   *                        {@code E04}, and also the sort key, so it must be
   *                        meaningful for the list to be in broadcast order.
   * @param name            Episode title, or empty when TMDB has none. Consumers
   *                        substitute their own placeholder rather than showing
   *                        a blank row.
   * @param overview        Synopsis, or empty. Displayed only when non-empty.
   * @param stillUrl        Fully-qualified still-frame URL, or empty when the
   *                        episode has no image. An absent still yields
   *                        {@code ""}, never a URL containing the literal text
   *                        {@code "null"} - the image view checks this field
   *                        before issuing any request.
   * @param airDate         Broadcast date as {@code yyyy-MM-dd}, or empty for an
   *                        unaired episode.
   * @param runtimeMinutes  Episode runtime, or {@code 0} when unknown. Rendered
   *                        only when greater than zero.
   * @param voteAverage     TMDB's 0-10 score, or {@code 0.0} when unrated.
   *                        Rendered only when greater than zero.
   */
  public MovieEpisode(int seasonNumber,
                      int episodeNumber,
                      @NonNull String name,
                      @NonNull String overview,
                      @NonNull String stillUrl,
                      @NonNull String airDate,
                      int runtimeMinutes,
                      double voteAverage) {
    this.seasonNumber = seasonNumber;
    this.episodeNumber = episodeNumber;
    this.name = name;
    this.overview = overview;
    this.stillUrl = stillUrl;
    this.airDate = airDate;
    this.runtimeMinutes = runtimeMinutes;
    this.voteAverage = voteAverage;
  }

/**
   * The conventional season-and-episode code, such as {@code S01E04}.
   *
   * <p>Pinned to {@link Locale#US} so the zero padding and digits are stable
   * regardless of device locale - a locale that renders digits differently would
   * otherwise produce a mismatched label.
   *
   * <p><strong>Currently unused.</strong> The detail screen builds its own
   * episode label from {@link #episodeNumber} alone and renders just
   * {@code E04}, omitting the season because the season chip row above the list
   * already shows the selection. This method is the fuller form and is kept as
   * the canonical spelling, but the two label formats currently coexist - if the
   * list is ever shown outside a season context, this is the one to use and the
   * UI should be switched over rather than growing a third variant.
   *
   * @return A zero-padded {@code SxxExx} code.
   */
  @NonNull
  public String code() {
return String.format(Locale.US, "S%02dE%02d", seasonNumber, episodeNumber);
  }
}
