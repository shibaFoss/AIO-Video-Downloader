package sysModules.moviesPlugin.metadata;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * TMDB's descriptive subtype axis for TV series - Scripted, Reality,
 * Documentary, Miniseries and the rest.
 *
 * <p><strong>This axis never selects an endpoint.</strong>
 * That is the entire reason it exists separately from {@link MovieMediaType}.
 * TMDB only serves {@code /movie/{id}} and {@code /tv/{id}}, so a Documentary
 * and a Talk Show are both {@link MovieMediaType#TV} - fetched from the TV
 * endpoint - while this enum describes what kind of series it is. Collapsing the
 * two would mean either inventing endpoints that do not exist, or losing the
 * distinction between a scripted drama and a reality show.
 *
 * <p><strong>Read from {@code type} only.</strong>
 * An earlier version of this Javadoc claimed the subtype was read from both
 * {@code type} and {@code sub_type}. That was wrong. {@code sub_type} is never
 * read anywhere in the app, and live TMDB responses do not carry it - a series
 * detail payload returns {@code type} populated and {@code sub_type} absent
 * entirely. So a distinction TMDB were ever to make solely through
 * {@code sub_type} would collapse into its parent {@code type}, which is a known
 * limitation rather than an implemented feature.
 *
 * <p><strong>Parsing degrades, it does not guess.</strong>
 * An unrecognized or missing value yields {@link #UNKNOWN}, never a nearby
 * subtype. That keeps a future eighth TMDB value from being misreported as
 * {@link #SCRIPTED}, and {@link #isKnown()} lets a caller distinguish "TMDB said
 * Scripted" from "we have no idea".
 *
 * @see #isKnown()
 * @see MovieMediaType
 */
public enum MovieTvSubtype {

  SCRIPTED("Scripted"),
  REALITY("Reality"),
  DOCUMENTARY("Documentary"),
  MINISERIES("Miniseries"),
  NEWS("News"),
  TALK_SHOW("Talk Show"),
  VIDEO_GAME("Video Game"),
  UNKNOWN("");

  @NonNull private final String tmdbValue;

  /**
   * Constructs a subtype with its wire spelling.
   *
   * @param tmdbValue The exact string TMDB uses, or the empty string for
   *                  {@link #UNKNOWN}.
   */
  MovieTvSubtype(@NonNull String tmdbValue) {
    this.tmdbValue = tmdbValue;
  }

  /**
   * The exact string TMDB uses for this subtype.
   *
   * @return The wire value such as {@code "Scripted"}, or an empty string for
   *     {@link #UNKNOWN} - which is why {@link #isKnown()} exists rather than
   *     callers checking for an empty string themselves.
   */
  @NonNull
  public String tmdbValue() {
    return tmdbValue;
  }

  /**
   * Parses a TMDB {@code type} value, degrading to {@link #UNKNOWN}.
   *
   * <p>Case-insensitive, unlike {@link MovieMediaType#fromTmdb(String)}, because
   * this value is only ever compared against a fixed table and never used to
   * build a URL or a remote filter - so tolerating a capitalization difference
   * here costs nothing and avoids dropping a recognized subtype over casing.
   *
   * <p>{@link #UNKNOWN} is skipped during matching so an empty or absent value
   * cannot resolve to it by comparison; it is returned by the fallthrough instead.
   *
   * @param raw The raw value; may be {@code null} or empty.
   * @return The matching subtype, or {@link #UNKNOWN} when unrecognized.
   */
  @NonNull
  public static MovieTvSubtype fromTmdb(@Nullable String raw) {
    if (raw == null) return UNKNOWN;
    String trimmed = raw.trim();
    if (trimmed.isEmpty()) return UNKNOWN;
    for (MovieTvSubtype subtype : values()) {
      if (subtype != UNKNOWN && subtype.tmdbValue.equalsIgnoreCase(trimmed)) {
        return subtype;
      }
    }
    return UNKNOWN;
  }

  /**
   * Whether TMDB actually named a subtype for this series.
   *
   * <p>Gate this before emitting a subtype anywhere. Passing {@link #UNKNOWN}
   * onward to the extraction payload would present a guess as a fact, so callers
   * use this to omit the field instead.
   *
   * @return {@code false} only for {@link #UNKNOWN}.
   */
  public boolean isKnown() {
    return this != UNKNOWN;
  }

  /**
   * Returns the wire value, or an empty string for {@link #UNKNOWN}.
   *
   * @return The same string as {@link #tmdbValue()}.
   */
  @NonNull
  @Override
  public String toString() {
    return tmdbValue;
  }
}
