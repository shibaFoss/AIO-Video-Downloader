package sysModules.moviesPlugin.metadata;

import androidx.annotation.NonNull;

import io.objectbox.annotation.Entity;
import io.objectbox.annotation.Id;
import io.objectbox.annotation.Index;

/**
 * ObjectBox row holding one cached TMDB season response, one row per
 * {@code (tmdbId, mediaType, seasonNumber)} triple.
 *
 * <p>The season-level counterpart to {@link MovieDetailCache}: this is the
 * phone-local tier of the episode pipeline, which is separately fetchable
 * because TMDB serves seasons individually rather than inlining them into the
 * detail response.
 *
 * <p><strong>Why the payload is stored as raw JSON.</strong>
 * The same reasoning as {@link MovieDetailCache}, and the same trade-offs. The
 * stored document is a valid season response, so a cached hit is handed back by
 * re-running {@code parseEpisodes} over it and passes through the identical
 * parsing path as a live response - no second model, and no schema change when
 * TMDB adds a field. It is also <em>slimmed</em> on the way in:
 * {@code slimSeasonPayload} keeps only the eight per-episode fields that are
 * actually parsed and discards {@code crew}, {@code guest_stars},
 * {@code popularity}, {@code vote_count}, {@code order}, {@code production_code}
 * and {@code episode_type}. Without that, every episode of every series ever
 * opened would carry a cast and crew listing nobody reads.
 *
 * <p><strong>Composite key.</strong>
 * Episodes are cached per season, not per title, so {@link #seasonNumber} is a
 * first-class part of the key rather than a payload field. A viewer browsing
 * several seasons of one long-running series accumulates one row per season
 * without those rows colliding.
 *
 * <p><strong>Shared, not local-only.</strong>
 * Rows here are mirrored to the {@code cacheMoviesEpisodes} PocketBase
 * collection and are read back from it on a miss, so the first user to open a
 * season pays the TMDB request for everyone after. This is the same
 * store-raw-JSON-and-share-the-text approach used for feeds and details; the
 * payload stays a single opaque string rather than being normalized into
 * per-episode rows, which would multiply record count without helping anything
 * read it.
 *
 * <p><strong>Expiry is bounded on both sides.</strong>
 * {@link #updatedAt} is indexed and drives both the freshness check and a bulk
 * prune, so the table cannot grow without limit. An origin timestamp is
 * preserved when a row is mirrored from the shared cache rather than restamped,
 * which stops a shared row re-mirroring itself in perpetuity.
 *
 * <p>This class holds no behaviour - every read, write, freshness test and prune
 * lives in {@link MovieMetadata}.
 *
 * @see MovieMetadata
 * @see MovieDetailCache
 * @see MovieEpisode
 */
@Entity
public class MovieEpisodeCache {

  @Id public long objectBoxId = 0L;
  @Index public int tmdbId = -1;
  @Index public int seasonNumber = -1;
  @Index @NonNull public String mediaType = "";
  @NonNull public String seasonJson = "";
  @Index public long updatedAt = 0L;
}
