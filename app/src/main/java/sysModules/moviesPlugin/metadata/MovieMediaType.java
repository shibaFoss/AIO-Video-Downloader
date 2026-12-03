package sysModules.moviesPlugin.metadata;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * TMDB's endpoint-selecting media type axis - the three values TMDB itself
 * reports in a {@code media_type} field.
 *
 * <p>This enum answers exactly one question: <em>which URL do we request?</em>
 * Nothing else about a title is inferred from it. A Documentary and a Talk Show
 * are both {@link #TV} here, because TMDB serves both from {@code /tv/{id}}.
 *
 * <p><strong>Parsing is strict, and that is deliberate.</strong>
 * {@link #fromTmdb(String)} returns {@code null} for anything unrecognized
 * rather than guessing, and {@link #requireTmdb(String)} turns that into a loud
 * failure. This is the direct consequence of a bug worth remembering: the earlier
 * code inferred "not a movie, therefore TV", which meant any unrecognized or
 * missing {@code media_type} silently produced a TV request against a movie id -
 * a 404 that surfaced as an empty screen with no explanation. Nothing in this
 * package infers a type it was not given.
 *
 * <p><strong>The wire spelling is the only stored form.</strong>
 * {@link #tmdbValue()} is what appears in cache keys, PocketBase filters and
 * request paths, so a value survives a round trip through all three unchanged
 * and a cache row written by one build stays readable by the next.
 *
 * <p><strong>PERSON is recognized but not modelled.</strong>
 * It is a real TMDB type with no detail endpoint this app can use, and there is
 * no person model behind it. It is modelled here so a person result can be
 * identified and skipped explicitly at the call sites that cannot represent it,
 * rather than being misparsed as one of the other two.
 *
 * @see #fromTmdb(String)
 * @see #requireTmdb(String)
 * @see MovieTvSubtype
 */
public enum MovieMediaType {

  MOVIE("movie"),
  TV("tv"),
  PERSON("person");

  @NonNull private final String tmdbValue;

  /**
   * Constructs a type with its wire spelling. The value is stored verbatim and
   * becomes the string used in cache keys, PocketBase filters, and request
   * paths, so it must match TMDB's own lowercase form exactly.
   *
   * @param tmdbValue The exact lowercase string TMDB uses, such as
   *                  {@code "movie"} or {@code "tv"}.
   */
  MovieMediaType(@NonNull String tmdbValue) {
    this.tmdbValue = tmdbValue;
  }

  /**
   * Returns the exact string TMDB uses for this type. Lowercase and exact,
   * unlike {@link MovieTvSubtype}'s wire value, because this string is used to
   * build URLs, cache keys, and remote filter expressions where the precise
   * bytes matter — a case mismatch would produce a different key or a 404.
   *
   * @return The wire value, such as {@code "movie"}, {@code "tv"}, or
   * {@code "person"}.
   */
  @NonNull
  public String tmdbValue() {
    return tmdbValue;
  }

  /**
   * Parses a TMDB {@code media_type} value, returning {@code null} when
   * unrecognized.
   *
   * <p>Surrounding whitespace is tolerated, but the comparison itself is
   * case-sensitive, since TMDB emits these values lowercase and a differing case
   * is a signal worth surfacing rather than absorbing.
   *
   * <p>Use this on paths that can legitimately encounter a type this app cannot
   * use, such as a search or list result, where the right response is to skip the
   * entry. Do not substitute a default.
   *
   * @param raw The raw value; may be {@code null} or empty.
   * @return The matching type, or {@code null} when unrecognized.
   */
  @Nullable
  public static MovieMediaType fromTmdb(@Nullable String raw) {
    if (raw == null) return null;
    String trimmed = raw.trim();
    for (MovieMediaType type : values()) {
      if (type.tmdbValue.equals(trimmed)) return type;
    }
    return null;
  }

  /**
   * Parses a TMDB {@code media_type} value, failing loudly when unrecognized.
   *
   * <p>Use this wherever falling back to another type would be a bug rather than
   * a skip - a detail or similar-title lookup, for instance, where guessing TV
   * against a movie id produces a 404 that looks like an empty title.
   *
   * @param raw The raw value; may be {@code null} or empty.
   * @return The matching type, never {@code null}.
   * @throws IllegalArgumentException When the value is not a known TMDB type.
   */
  @NonNull
  public static MovieMediaType requireTmdb(@Nullable String raw) {
    MovieMediaType type = fromTmdb(raw);
    if (type == null) {
      throw new IllegalArgumentException("Unrecognised TMDB media_type: " + raw);
    }
    return type;
  }

  /**
   * Whether TMDB serves a detail document for this type.
   *
   * <p>Only {@link #MOVIE} and {@link #TV} do. {@link #PERSON} has no detail
   * endpoint this app can use, which is what lets callers reject it before
   * building a request rather than discovering the problem later as an
   * unparseable or 404 response.
   *
   * @return {@code true} for {@link #MOVIE} and {@link #TV}; {@code false} for
   * {@link #PERSON}.
   */
  public boolean hasDetailEndpoint() {
    return this != PERSON;
  }

  /**
   * Returns the wire value so string concatenation and logging both produce
   * something readable. Equivalent to calling {@link #tmdbValue()} directly;
   * overridden so implicit string conversions carry the TMDB spelling rather
   * than the enum constant name.
   *
   * @return The same string as {@link #tmdbValue()}.
   */
  @NonNull
  @Override
  public String toString() {
    return tmdbValue;
  }
}
