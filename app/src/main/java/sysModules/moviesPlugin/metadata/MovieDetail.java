package sysModules.moviesPlugin.metadata;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Everything the app knows about one movie or TV series, as a single immutable
 * snapshot.
 *
 * <p>This is the aggregate root of the metadata package. It is what
 * {@code MovieMetadata.getDetail} returns once every cache tier has been
 * consulted, and it is the hand-off point between parsing and everything
 * downstream: the detail screen renders it, the extraction-payload builder
 * serializes it, and the anime crosswalk resolver reads it. Nothing else in the
 * package is passed around in its place.
 *
 * <p><strong>One request buys all of it.</strong>
 * Every field arrives inside a single TMDB detail request. The sub-resources are
 * folded together by {@code append_to_response}, so the cast and the crew share
 * one {@code credits} payload, the external identifiers come from
 * {@code external_ids}, and the certification, dates and artwork come from their
 * respective appends. The class therefore costs no extra network traffic beyond
 * the one call its tiered cache misses require.
 *
 * <p><strong>Failure is signalled, not thrown.</strong>
 * The tiered read - L1, then PocketBase, then ObjectBox, then the network - has
 * many ways to fail, and rather than propagating nulls or exceptions every one of
 * them funnels into {@link #empty(int, MovieMediaType)}. An instance whose
 * {@link #title} is empty is therefore the single, universal "could not load"
 * result, and consumers test for that one condition. See
 * {@link MovieDetail#empty(int, MovieMediaType)} for the sentinel's contract.
 *
 * <p><strong>Series versus film.</strong>
 * {@link #mediaType} is authoritative and is carried through verbatim even on the
 * empty placeholder, so a failed load still reports which type was requested.
 * Series-only fields ({@link #seasons}, {@link #tvSubtype}) are empty or
 * {@link MovieTvSubtype#UNKNOWN} for a film rather than being absent, which keeps
 * consumers free of null checks.
 *
 * <p><strong>Derived values worth knowing about.</strong>
 * Several fields are computed rather than copied, and their derivation matters
 * because a naive read of the API would differ:
 * <ul>
 * <li>{@link #isAnime} is stricter than "has the Animation genre". Plenty of
 *     live-action titles carry that genre, so it additionally requires the
 *     original language to be Chinese, Japanese or Korean.</li>
 * <li>{@link #certification} comes from different sub-resources per type. Films
 *     carry it inside {@code release_dates}; series carry it in
 *     {@code content_ratings}, under the key {@code rating} rather than
 *     {@code certification}.</li>
 * <li>{@link #releaseDate} is a plain {@code yyyy-MM-dd} for both types. TMDB's
 *     nested per-release dates are full ISO timestamps and are truncated.</li>
 * <li>{@link #crew} is already narrowed to the credits the detail screen shows,
 *     rather than holding TMDB's full crew list.</li>
 * </ul>
 *
 * <p><strong>Note on list immutability.</strong>
 * The list fields are wrapped with {@link Collections#unmodifiableList}, which
 * stops the reference from being replaced but is a live view rather than a
 * defensive copy - a caller that kept its own reference to the underlying
 * {@code ArrayList} and mutated it afterwards would still be visible through this
 * object. Every current caller passes a list freshly built by a parse method and
 * then discards its own reference, so this is documented rather than defended:
 * taking real copies would double the allocation on every detail parse to guard
 * against a caller that does not exist.
 *
 * @see #isMovie()
 * @see #empty(int, MovieMediaType)
 * @see CastMember
 */
public final class MovieDetail {

  public final int tmdbId;
  public final int year;
  public final int runtimeMinutes;
  public final double voteAverage;

  @NonNull public final String trailerYoutubeKey;
  @NonNull public final MovieMediaType mediaType;
  @NonNull public final String title;
  @NonNull public final String plot;
  @NonNull public final String posterUrl;
  @NonNull public final String backdropUrl;
  @NonNull public final String logoUrl;
  @NonNull public final String certification;
  @NonNull public final String status;
  @NonNull public final String releaseDate;
  @NonNull public final List<MovieCredits> crew;
  @NonNull public final String imdbId;
  @NonNull public final List<MovieGenre> genres;
  @NonNull public final List<CastMember> cast;

  @NonNull public final List<MovieSeason> seasons;
  @NonNull public final MovieTvSubtype tvSubtype;
  public final boolean isAnime;

  /**
   * Constructs a fully populated detail snapshot.
   *
   * <p>Almost never called directly outside this package. Production code builds
   * one through {@code MovieMetadata.parseDetail}, which is the single place that
   * knows how TMDB's payload maps onto these fields, or through
   * {@link #empty(int, MovieMediaType)} for the failure placeholder.
   *
   * <p>The parameter list is long because the payload is wide, and the order
   * follows the shape of a detail response: identity, presentation, facts, then
   * the nested collections. Read {@link #empty(int, MovieMediaType)}'s call site
   * for how to keep positional arguments aligned when this changes.
   *
   * <p>Empty strings represent "TMDB did not supply this", never {@code null};
   * consumers concatenate these fields without null checks. The five list
   * arguments are wrapped with {@link Collections#unmodifiableList} on the way in.
   *
   * @param tmdbId            TMDB identifier, and the primary half of this
   *                          title's cache key alongside {@code mediaType}.
   * @param mediaType         Validated content type. Authoritative: nothing in
   *                          the pipeline infers a type it was not given.
   * @param title             Display title. Empty marks the failure placeholder.
   * @param year              Four-digit release year, or {@code 0} when TMDB's
   *                          date was missing or unparseable - which TMDB itself
   *                          also uses as its "unknown year" sentinel.
   * @param plot              Overview text, possibly empty.
   * @param posterUrl         Fully-qualified poster URL, or empty when absent.
   *                          A missing poster yields {@code ""}, never a URL
   *                          containing the literal text {@code "null"}.
   * @param backdropUrl       Fully-qualified backdrop URL, or empty. Callers
   *                          should fall back to {@link #posterUrl} when this is
   *                          empty rather than treating it as an error.
   * @param logoUrl           Production logo URL, or empty when the title has no
   *                          logo. This is often empty for series and for
   *                  titles without a distributor mark; the detail screen
   *                          hides its logo view when it is.
   * @param certification     Age or content rating such as {@code "PG-13"} or
   *                          {@code "TV-MA"}. Sourced differently per media type,
   *                          and often empty when TMDB lists no rating for any
   *                          region.
   * @param status            Production status such as {@code "Released"} or
   *                          {@code "Ended"}; empty when absent.
   * @param releaseDate       Release or first-air date as {@code yyyy-MM-dd}, or
   *                          empty. Full ISO timestamps from TMDB's nested
   *                          per-release array are truncated before storage.
   * @param crew              Director and creator credits only, capped during
   *                          parsing. Frequently empty, because TMDB does not
   *                          credit a {@code "Creator"} job for every series.
   * @param imdbId            IMDb identifier such as {@code "tt0245429"}, or
   *                          empty. Note this comes from the detail payload, not
   *                          from the anime crosswalk.
   * @param genres            Genres as id-and-name pairs. Classification reads
   *                          the id, never the display name, so it survives a
   *                          change of request language.
   * @param runtimeMinutes    Runtime in minutes for a film; {@code 0} when
   *                          TMDB omits it or the value is not positive. Series
   *                          runtimes are per-episode and not represented here.
   * @param voteAverage       TMDB's 0-10 average, or {@code 0.0} when unrated.
   *                          Treat {@code 0} as "no rating" rather than a real
   *                          zero score.
   * @param trailerYoutubeKey Bare YouTube key from the appended videos payload,
   *                          never a full URL. Empty when no trailer exists.
   * @param cast              Cast members, already trimmed to the display cap.
   * @param seasons           Season summaries; always empty for a film. Season
   *                          0 is TMDB's specials bucket and is still present
   *                          here - filtering it is the caller's choice.
   * @param tvSubtype         TMDB's series subtype; {@link MovieTvSubtype#UNKNOWN}
   *                          for a film or an unrecognized value. Read from the
   *                          {@code type} field only, so a distinction TMDB makes
   *                          solely via {@code sub_type} collapses into its
   *                          parent type.
   * @param isAnime           Whether this is animation with a Chinese, Japanese
   *                          or Korean original language. Deliberately stricter
   *                          than the Animation genre alone.
   */
  public MovieDetail(int tmdbId,
                     @NonNull MovieMediaType mediaType,
                     @NonNull String title,
                     int year,
                     @NonNull String plot,
                     @NonNull String posterUrl,
                     @NonNull String backdropUrl,
                     @NonNull String logoUrl,
                     @NonNull String certification,
                     @NonNull String status,
                     @NonNull String releaseDate,
                     @NonNull List<MovieCredits> crew,
                     @NonNull String imdbId,
                     @NonNull List<MovieGenre> genres,
                     int runtimeMinutes,
                     double voteAverage,
                     @NonNull String trailerYoutubeKey,
                     @NonNull List<CastMember> cast,
                     @NonNull List<MovieSeason> seasons,
                     @NonNull MovieTvSubtype tvSubtype,
                     boolean isAnime) {
    this.tmdbId = tmdbId;
    this.mediaType = mediaType;
    this.title = title;
    this.year = year;
    this.plot = plot;
    this.posterUrl = posterUrl;
    this.backdropUrl = backdropUrl;
    this.logoUrl = logoUrl;
    this.certification = certification;
    this.status = status;
    this.releaseDate = releaseDate;
    this.crew = Collections.unmodifiableList(crew);
    this.imdbId = imdbId;
    this.genres = Collections.unmodifiableList(genres);
    this.runtimeMinutes = runtimeMinutes;
    this.voteAverage = voteAverage;
    this.trailerYoutubeKey = trailerYoutubeKey;
    this.cast = Collections.unmodifiableList(cast);
    this.seasons = Collections.unmodifiableList(seasons);
    this.tvSubtype = tvSubtype;
    this.isAnime = isAnime;
  }

  /**
   * Whether this title is a film rather than a series.
   *
   * <p>Tests {@link #mediaType} directly instead of inferring from the presence
   * of seasons. A series with exactly one season and a film both look similar
   * structurally, so shape is not a safe discriminator here.
   *
   * @return {@code true} only when the validated type is
   *     {@link MovieMediaType#MOVIE}.
   */
  public boolean isMovie() {
    return mediaType == MovieMediaType.MOVIE;
  }

  /**
   * The genre display names, in the order TMDB returned them.
   *
   * <p>Builds a fresh list on each call rather than caching one, because it is
   * only ever called once per detail view. The returned list is mutable; callers
   * that need to store it should copy it, since this object's own
   * {@link #genres} list is unmodifiable.
   *
   * <p>Use the ids in {@link #genres} for classification and this list for
   * display - names are localized with the request language, ids are not.
   *
   * @return Display-ready names, safe to join into a single line.
   */
  @NonNull
  public List<String> genreNames() {
    List<String> names = new ArrayList<>(genres.size());
    for (MovieGenre genre : genres) {
      names.add(genre.name);
    }
    return names;
  }

  /**
   * Whether this is a series for which TMDB supplied a recognizable subtype.
   *
   * <p>Gates inclusion of the subtype in the extraction payload handed to the
   * download flow: emitting {@code "UNKNOWN"} there would be worse than omitting
   * it, so callers ask this first.
   *
   * <p>False for every film, regardless of {@link #tvSubtype}.
   *
   * @return {@code true} only when the type is TV and the subtype is one this
   *     build recognizes rather than {@link MovieTvSubtype#UNKNOWN}.
   */
  public boolean hasTvSubtype() {
    return mediaType == MovieMediaType.TV && tvSubtype.isKnown();
  }

  /**
   * Whether TMDB listed any seasons for this title.
   *
   * <p>The signal that a series is worth offering a season picker for. Note this
   * counts season entries as TMDB returned them, which includes the season 0
   * specials bucket; a series whose only season is specials still reports
   * {@code true} here even though the picker may end up with nothing to show.
   *
   * @return {@code true} when at least one season was parsed.
   */
  public boolean hasSeasons() {
    return !seasons.isEmpty();
  }

  /**
   * One credited performer, as distinct from {@link MovieCredits} which covers the
   * people behind the camera.
   *
   * <p>Parsed from {@code credits.cast}, the same appended payload that supplies
   * the crew, so cast membership costs no additional request.
   *
   * <p>All three fields are {@code @NonNull}, with empty string standing for
   * absence - notably {@link #profileUrl}, which is empty for the many performers
   * TMDB has no photograph for.
   */
  public static final class CastMember {
    @NonNull public final String name;
    @NonNull public final String character;
    @NonNull public final String profileUrl;

    /**
     * Constructs one cast entry.
     *
     * @param name       The performer's display name. Never empty in practice:
     *                   parsing discards entries without one, so a member with an
     *                   empty name means a hand-built instance rather than parsed
     *                   data.
     * @param character  The character portrayed, or empty when TMDB credits the
     *                   performer without one. Currently displayed nowhere - the
     *                   detail screen joins names only - but retained because it
     *                   is the natural next thing to render.
     * @param profileUrl Fully-qualified profile image URL, or empty when the
     *                   performer has no photo. Also, currently unread; a missing
     *                   photo is common, so any future avatar UI must handle it.
     */
    public CastMember(@NonNull String name,
                      @NonNull String character,
                      @NonNull String profileUrl) {
      this.name = name;
      this.character = character;
      this.profileUrl = profileUrl;
    }
  }

  /**
   * A compact identification string for logs and debug output.
   *
   * <p>Deliberately excludes the plot, images and lists: this is what you want
   * in a single log line, not a full dump. An empty instance produced by
   * {@link #empty(int, MovieMediaType)} renders as {@code " (0) [tmdb:… imdb:]"},
   * which still identifies the title the load was attempted for.
   *
   * @return Title and year followed by the TMDb and IMDb identifiers.
   */
  @NonNull @Override
  public String toString() {
    return title + " (" + year + ") [tmdb:" + tmdbId + " imdb:" + imdbId + "]";
  }

  /**
   * Creates the placeholder instance returned when every tier of the detail
   * pipeline fails. Only the identifiers and the media type are populated;
   * every other field takes its empty value.
   *
   * <p>An empty {@link #title} is the single signal callers test for failure, so
   * this method is what every error path in {@code getDetail} funnels into - no
   * caller needs to handle {@code null}.
   *
   * <p>Public because callers outside this package need the same placeholder,
   * most notably the ViewModel's L1 fallback. Hand-rebuilding these 21 positional
   * arguments at a second call site is a silent-corruption hazard: a field added
   * or removed here shifts every argument after it with no compile error when the
   * types happen to line up.
   *
   * @param tmdbId    The TMDb identifier of the requested title.
   * @param mediaType The requested media type, carried through verbatim rather
   *     than defaulted so that even an empty result reports the type the caller
   *     asked for.
   * @return A new instance with an empty title and otherwise empty values.
   */
  @NonNull
  public static MovieDetail empty(int tmdbId, @NonNull MovieMediaType mediaType) {
    return new MovieDetail(
        tmdbId,                       // tmdbId
        mediaType,                    // mediaType
        "",                           // title - the failure signal
        0,                            // year
        "",                           // plot
        "",                           // posterUrl
        "",                           // backdropUrl
        "",                           // logoUrl
        "",                           // certification
        "",                           // status
        "",                           // releaseDate
        Collections.emptyList(),      // crew
        "",                           // imdbId
        Collections.emptyList(),      // genres
        0,                            // runtimeMinutes
        0.0,                          // voteAverage
        "",                           // trailerYoutubeKey
        Collections.emptyList(),      // cast
        Collections.emptyList(),      // seasons
        MovieTvSubtype.UNKNOWN,       // tvSubtype
        false);                       // isAnime
  }
}
