package sysModules.moviesPlugin.metadata;

import androidx.annotation.NonNull;

import org.json.JSONObject;

/**
 * One credited crew member on a title - a single person, the single job they
 * performed, and the department that job belongs to.
 *
 * <p>Despite the plural name this models <em>one</em> credit, not a collection.
 * {@link MovieDetail#crew} is the {@code List} of these. Renaming to
 * {@code MovieCredit} would read more accurately, but was left alone to keep the
 * diff for this file limited to documentation.
 *
 * <p><strong>Why it costs nothing to populate.</strong>
 * TMDB returns crew and cast from the same {@code credits} sub-resource:
 * {@code credits.cast} holds actors, {@code credits.crew} holds the people
 * behind the camera. The detail request already appends {@code credits} because
 * the cast is needed, so every field here arrives inside a response the app was
 * downloading regardless. There is no extra request, and no extra payload
 * beyond these few strings.
 *
 * <p><strong>Scope of what is kept.</strong>
 * {@code parseCrew} retains at most the first 20 crew entries in TMDB's own
 * order and then the UI keeps only the members for which
 * {@link #isDirector()} or {@link #isCreator()} is true. TMDB returns the crew
 * in department order rather than by billing importance, so for a title with a
 * large crew the retained window can fall entirely on roles the UI never shows.
 * The fields a filtered-out member carries are still stored in the detail
 * payload. This is a known trade-off rather than a correctness guarantee, and is
 * recorded in {@code docs/works/ai_memory.txt}.
 *
 * <p><strong>Immutability.</strong>
 * All four fields are {@code final} and {@code @NonNull}, with no setters. An
 * instance is fully constructed by the constructor and is then safe to share
 * across threads and to hold inside a cached detail blob. Empty string is the
 * representation for "TMDB did not supply this", never {@code null}, so
 * consumers can concatenate without null checks.
 *
 * @see MovieDetail#crew
 * @see MovieMetadata#parseCrew(JSONObject)
 */
public final class MovieCredits {

  @NonNull public final String name;
  @NonNull public final String job;
  @NonNull public final String department;
  @NonNull public final String profileUrl;

  /**
   * Constructs a single crew credit.
   *
   * <p>Callers should pass {@code ""} for any value TMDB omitted; the fields are
   * {@code @NonNull} and this type never represents absence as {@code null}.
   *
   * @param name        The person's display name, for example "David Fincher".
   *                    Never empty in practice - {@code parseCrew} discards
   *                    entries without one.
   * @param job         The specific job performed, for example "Director",
   *                    "Screenplay" or "Original Music Composer". This is the
   *                    free-text TMDB label and is what {@link #isDirector()} and
   *                    {@link #isCreator()} test against, so its exact spelling
   *                    matters. May be empty when TMDB credits a department
   *                    without a job.
   * @param department  The broader department the job belongs to, for example
   *                    "Directing". Carried for completeness; no consumer in the
   *                    app currently reads it.
   * @param profileUrl  Fully-qualified TMDB image URL for the person, or
   *                    {@code ""} when they have no photo. Built by
   *                    {@code imageUrl}, which rejects the literal JSON-null
   *                    string so an absent photo never yields a request for a
   *                    broken URL.
   */
  public MovieCredits(@NonNull String name,
                      @NonNull String job,
                      @NonNull String department,
                      @NonNull String profileUrl) {
    this.name = name;
    this.job = job;
    this.department = department;
    this.profileUrl = profileUrl;
  }

  /**
   * Whether this credit is a directing credit.
   *
   * <p>Used by the detail screen to decide that a film has a director to
   * display. TMDB spells the job {@code "Director"} for films, and the
   * comparison ignores case so a change in TMDB's capitalization cannot silently
   * empty the crew section.
   *
   * @return {@code true} when {@link #job} is the Director label.
   */
  public boolean isDirector() {
    return "Director".equalsIgnoreCase(job);
  }

  /**
   * Whether this credit is a series-creator credit, used as the television
   * counterpart to {@link #isDirector()}.
   *
   * <p>Note that {@code "Creator"} is not a job label TMDB emits. Checked
   * against live credits for film and series titles, {@code credits.crew} used
   * labels such as {@code Staff Writer}, {@code Executive Producer},
   * {@code Original Music Composer} and {@code Novel}, and neither
   * {@code Creator} nor {@code Director} appeared for a large series. The
   * predicate is retained because the detail screen calls it, but it should not
   * be relied on to populate the crew section for series; verify against current
   * TMDB data before extending it to drive UI.
   *
   * @return {@code true} when {@link #job} equals the Creator label.
   */
  public boolean isCreator() {
    return "Creator".equalsIgnoreCase(job);
  }

  /**
   * Renders this credit as a single human-readable line.
   *
   * <p>When {@link #job} is empty the person's name stands alone, which is the
   * only sensible presentation for a department-level credit with no specific
   * role. Otherwise, the job and name are joined by a middle dot, matching the
   * format used elsewhere in the detail screen.
   *
   * <p>Currently unused: the detail activity rebuilds this exact string inline
   * rather than calling here. Kept because it is the correct single place for
   * the format, and so callers stop duplicating it.
   *
   * @return The formatted label, for example {@code "Director · David Fincher"}.
   */
  @NonNull
  public String label() {
    return job.isEmpty() ? name : job + " · " + name;
  }
}