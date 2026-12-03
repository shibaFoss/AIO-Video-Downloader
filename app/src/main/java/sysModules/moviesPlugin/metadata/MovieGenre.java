package sysModules.moviesPlugin.metadata;

import androidx.annotation.NonNull;

/**
 * One genre as TMDB labels it, carrying both the stable numeric id and the
 * localized display name.
 *
 * <p><strong>Classify by id, display by name.</strong>
 * The id is the part with meaning. Animation detection used to compare the
 * English name against the literal string {@code "Animation"}, which only held
 * while every request was pinned to {@code en-US} - changing the request
 * language silently turned every anime into live action. The id is a fixed
 * integer in every locale, so {@link #isAnimation()} now runs off it and the
 * name is free to be localized. The same rule applies to any future genre test.
 *
 * <p><strong>The id alone is not unambiguous across types.</strong>
 * Movie and TV genres are numbered from separate ranges that can collide, so a
 * genre id is only meaningful alongside the media type that produced it. That is
 * one reason {@link MovieMediaType} exists as a separate axis rather than being
 * folded into this type.
 *
 * <p>Note that id {@value #ID_ANIMATION} on its own does not mean the title is
 * anime: TMDB's TV Animation genre also covers Western animated series. The
 * stricter {@link MovieDetail#isAnime} test additionally requires a Chinese,
 * Japanese or Korean original language for exactly that reason.
 *
 * @see #isAnimation()
 * @see MovieDetail#isAnime
 */
public final class MovieGenre {

  public static final int ID_ANIMATION = 16;

  public final int id;
  @NonNull public final String name;

  /**
   * Constructs a genre with its TMDB identifier and display name. The name is
   * shown verbatim in the detail screen's genre line, so it should be the
   * localized value TMDB returned rather than a constant.
   *
   * @param id   The TMDB genre identifier.
   * @param name The display name, as returned by TMDB.
   */
  public MovieGenre(int id, @NonNull String name) {
    this.id = id;
    this.name = name;
  }

  /**
   * Whether this genre is animation. Matched on the TMDB identifier rather than
   * the name, so the check holds regardless of the language TMDB returned the
   * name in. Used by the anime-detection logic during detail parsing.
   *
   * @return {@code true} when this genre is TMDB's animation genre.
   */
  public boolean isAnimation() {
    return id == ID_ANIMATION;
  }

  /**
   * Returns the display name.
   *
   * <p>Deliberately the name rather than something like {@code "Genre(16)"}.
   * This type is mostly used in string joins for the detail screen, so returning
   * the display form means a genre can be concatenated wherever a string is
   * expected without an unwrap step at every call site.
   *
   * @return The localized genre name.
   */
  @NonNull
  @Override
  public String toString() {
    return name;
  }
}
