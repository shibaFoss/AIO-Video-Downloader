package sysModules.moviesPlugin.metadata;

import androidx.annotation.NonNull;

import io.objectbox.annotation.Entity;
import io.objectbox.annotation.Id;
import io.objectbox.annotation.Index;

/**
 * ObjectBox row holding one title's cached TMDB detail payload, one row per
 * {@code (tmdbId, mediaType)} pair.
 *
 * <p>This is the phone-local tier of the detail pipeline, sitting behind the
 * in-memory L1 cache and in front of PocketBase and the network. Its entire job
 * is to answer one question cheaply: <em>has this title already been fetched,
 * and is the answer still fresh?</em>
 *
 * <p><strong>Why the payload is stored as raw JSON.</strong>
 * {@link #detailJson} holds TMDB's response verbatim rather than a flattened set
 * of columns. Three consequences follow, all of them deliberate:
 * <ul>
 * <li>A cached hit is handed back by re-running {@code parseDetail} over the
 *     stored string, so a cached value passes through the <em>exact same</em>
 *     parsing, defaults and validation as a live network response. There is no
 *     second model to drift out of sync with the first.</li>
 * <li>A new TMDB field requires no schema change and no migration - it simply
 *     starts being parsed out of rows that already contain it.</li>
 * <li>Serialization is TMDB's own, so there is no mapping layer to get wrong.
 *     The cost is that the stored text is larger than a normalized row would be
 *     and that removing a field from {@link MovieDetail} stops it being read but
 *     does not shrink what is stored.</li>
 * </ul>
 *
 * <p><strong>Two timestamps, deliberately independent.</strong>
 * {@link #updatedAt} ages the detail payload; {@link #animeResolvedAt} ages the
 * anime crosswalk, with {@link #animeResolved} recording whether a crosswalk was
 * ever completed. They are separate so the two lifetimes can be judged
 * separately: a title whose detail is still fresh at its full TTL may have a
 * crosswalk worth re-resolving, and a fresh crosswalk is useful even when the
 * detail payload has aged out. Sharing one timestamp would have forced the two to
 * expire together, guaranteeing one of them was always judged against the wrong
 * window.
 *
 * <p><strong>Composite key and indexes.</strong>
 * The key is {@link #tmdbId} plus {@link #mediaType}, and both are indexed
 * alongside {@link #updatedAt}. Indexing the pair lets a lookup resolve in the
 * index instead of fetching every row for an id and filtering the media type in
 * Java - without it, indexing {@code mediaType} alone would be pure write
 * overhead with no read path to serve.
 *
 * <p><strong>A row may legitimately carry no detail payload.</strong>
 * The anime crosswalk can be resolved for a title whose detail row does not yet
 * exist, and the write path creates a row holding only the crosswalk columns,
 * leaving {@link #detailJson} empty. Such a row is not valid for the detail read
 * path - which requires a non-empty payload - but is exactly what the crosswalk
 * read paths want, and all of them test for the empty payload before relying on
 * it. A row in this state is reclaimed normally once it ages out - the expiry
 * prune no longer skips empty payloads, because such a row's anime columns are
 * governed by the same {@code CACHE_TTL_MS} as {@link #updatedAt}, so anything
 * old enough to be stale for one is stale for the other.
 *
 * <p><strong>This class holds no behaviour.</strong>
 * Every read, write, freshness test and prune lives in {@link MovieMetadata};
 * this type is pure stored state plus the {@code @Entity} annotations. It is kept
 * as a separate class rather than nested in {@code MovieMetadata} for the same
 * reason the generated {@code MovieDetailCache_} and {@code ...Cursor} classes
 * exist: ObjectBox needs a top-level entity type it can generate code against.
 *
 * @see MovieMetadata
 * @see MovieDetail
 * @see MovieAnimeIds
 */
@Entity
public class MovieDetailCache {

  @Id public long objectBoxId = 0L;
  @Index public int tmdbId = -1;
  @Index @NonNull public String mediaType = "";
  @NonNull public String detailJson = "";

  @NonNull public String kitsuId = "";
  public boolean animeResolved = false;
  public long animeResolvedAt = 0L;
  public int simklId = -1;
  public int malId = -1;
  public int anilistId = -1;
  @Index public long updatedAt = 0L;
}
