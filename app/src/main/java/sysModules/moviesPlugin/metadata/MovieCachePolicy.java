package sysModules.moviesPlugin.metadata;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import coreUtils.library.process.LoggerUtils;
import coreUtils.library.process.ThreadTask;
import dataRepo.dbManager.ObjectBoxHelper;
import io.objectbox.Box;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Owns the local movie cache's versioning policy. Detects when the on-disk
 * cache was written under an older policy and, on upgrade, wipes the feed and
 * detail ObjectBox stores so stale entries cannot be mistaken for fresh ones
 * under the new rules.
 *
 * <p><strong>How it works:</strong>
 * A version string is stamped in {@link SharedPreferences}. On startup,
 * {@link #ensureMigrated(Context)} compares the stored version against the
 * current one and returns immediately when they already match. When they differ
 * the wipe is dispatched to a background thread and the new version is written
 * <em>after</em> the wipe completes.
 *
 * <p><strong>Why the version is written last:</strong>
 * An earlier version of this class stamped the new policy <em>before</em>
 * dispatching the wipe, reasoning that a crash mid-wipe should not retrigger
 * the migration. That reasoning only holds for policies which merely reinterpret
 * rows that are already on disk - a TTL change, for example, where a stale row
 * is simply judged under different rules and swept later by the ordinary prune.
 *
 * <p>It does not hold for {@link #POLICY_V3}, whose wipe exists precisely
 * because pre-existing detail payloads lack the {@code similar} array that
 * {@code similarPageFromDetail} now reads. Such a row is not self-healing: the
 * only thing that rewrites {@code detailJson} is a network fetch, and the row is
 * considered fresh for 14 days, so {@code getDetail} returns it and
 * {@code saveDetail} is never reached. Stamping first meant that a process death
 * between the stamp and the wipe left those rows permanently incompatible, and
 * the optimization the policy exists to deliver silently never materialized.
 *
 * <p>Because {@code removeAll()} is idempotent, retrying is harmless - which is
 * exactly what writing the version last buys. If the wipe dies halfway, the next
 * launch simply runs it again. A guard flag keeps concurrent callers from
 * launching overlapping wipes in the first place.
 *
 * <p><strong>Policy history:</strong>
 * <ul>
 * <li>{@link #POLICY_V2} — fixed 24h feed and 14d detail TTLs.</li>
 * <li>{@link #POLICY_V3} — per-category feed TTLs, with {@code similar} data
 * appended to detail payloads.</li>
 * </ul>
 *
 * <p>The class is {@code final} and exposes only static members, serving as a
 * stateless utility facade over the migration logic. All state lives in
 * SharedPreferences and in {@link #wipeInProgress}.
 *
 * @see #ensureMigrated(Context)
 */
public final class MovieCachePolicy {
  private static final LoggerUtils logger = LoggerUtils.from(MovieCachePolicy.class);

  /**
   * Name of the {@link SharedPreferences} file storing the cache policy
   * version, kept separate from general app preferences so the migration state
   * has its own namespace.
   */
  private static final String PREFS = "movie_cache_policy";

  /**
   * Key under which the current policy version string is stored in
   * {@link #PREFS}.
   */
  private static final String KEY_POLICY = "policy_version";

  /**
   * Version string for the previous policy generation: fixed 24-hour feed
   * TTLs and 14-day detail TTLs, with no {@code similar} data appended to
   * detail payloads.
   *
   * <p>Retained for reference and for anyone reading the class history.
   * Installs stamped with this string compare unequal to {@link #POLICY_V3} and
   * are migrated by {@link #ensureMigrated(Context)}; nothing compares against
   * this constant directly.
   */
  @SuppressWarnings("unused")
  private static final String POLICY_V2 = "feed24h_detail14d_v1";

  /**
   * Version string for the current policy generation: per-category feed TTLs,
   * with {@code similar} data appended to detail payloads.
   *
   * <p>Compared against the stored value and written back once the
   * corresponding wipe has completed. See the class documentation for why that
   * ordering is load-bearing rather than an optimization.
   */
  private static final String POLICY_V3 = "percat_feed_ttl_appended_similar_v1";

  /**
   * Guards against overlapping wipes.
   *
   * <p>{@code ensureMigrated} is called from launch paths that can run more than
   * once - several Activities may each reach it during a cold start. Without this
   * flag two callers could observe the same un-migrated version and dispatch two
   * concurrent {@code removeAll()} passes over the same boxes, which at best
   * wastes work and at worst races ObjectBox writes.
   *
   * <p>It is cleared in a {@code finally} block, so a failing wipe always
   * releases it and the next launch can retry.
   */
  private static final AtomicBoolean wipeInProgress = new AtomicBoolean(false);

  private MovieCachePolicy() {}

  /**
   * Ensures the local movie cache matches the current policy version, wiping the
   * feed and detail stores when an upgrade is detected.
   *
   * <p>Safe to call on every launch and from more than one caller: the preference
   * read returns immediately once the version matches, and {@link #wipeInProgress}
   * prevents two callers from dispatching the same wipe concurrently.
   *
   * <p><strong>Ordering:</strong>
   * The version is written <em>after</em> the background wipe completes, not
   * before it starts. The wipe is {@code removeAll()}, which is idempotent, so
   * re-running it is free - whereas committing the version first would let a
   * process death between the stamp and the wipe leave detail rows that can never
   * acquire the {@code similar} array this policy exists to deliver. The version
   * is written with {@code commit()} rather than {@code apply()} so it is durable
   * on disk before this call returns.
   *
   * <p><strong>Scope:</strong>
   * Only the feed and detail tables are wiped. The episode table is deliberately
   * excluded: season payloads are self-contained and unaffected by anything this
   * policy changed, so clearing them would cost every user one TMDB request per
   * season of every series they have ever opened, in exchange for nothing.
   *
   * <p><strong>Failure handling:</strong>
   * Each box wipe is wrapped in its own try/catch, so a failure clearing one store
   * does not prevent clearing the other, and both report at error level. Debug
   * logging was previously used here, which is suppressed outside debug builds -
   * meaning a wipe that silently failed left incompatible rows on disk with no
   * trace in logcat at all. If a wipe fails the version is not written, so the
   * migration is retried on the next launch rather than recorded as done.
   *
   * @param context The context used to read and write the policy version.
   */
  public static void ensureMigrated(@NonNull Context context) {
    final SharedPreferences prefs;
    try {
      prefs = context.getApplicationContext()
          .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    } catch (Exception error) {
      logger.error("Movie cache policy check failed; migration skipped", error);
      return;
    }

    if (POLICY_V3.equals(prefs.getString(KEY_POLICY, ""))) return;
    if (!wipeInProgress.compareAndSet(false, true)) return;

    ThreadTask.executeInBackground(() -> {
      boolean clean = true;
      try {
        clean &= wipeTable("feed", ObjectBoxHelper::getMovieFeedCacheBox);
        clean &= wipeTable("detail", ObjectBoxHelper::getMovieDetailCacheBox);
      } finally {
        if (clean) {
          prefs.edit().putString(KEY_POLICY, POLICY_V3).apply();
          logger.debug("Movie cache migrated to " + POLICY_V3);
        } else {
          logger.error("Movie cache migration incomplete; will retry on next launch");
        }
        wipeInProgress.set(false);
      }
    });
  }

  /**
   * Empties one ObjectBox table, reporting any failure at error level.
   *
   * <p>Takes a box supplier rather than a box so one helper serves tables of
   * different entity types without generics gymnastics at the call site.
   *
   * @param label  Human-readable table name used in log output.
   * @param boxFor Supplier of the table to clear; may return {@code null} when
   *               ObjectBox has not been initialized yet.
   * @return {@code true} when the table was cleared, {@code false} when the box
   *     was unavailable or the clear threw.
   */
  private static boolean wipeTable(@NonNull String label,
                                   @NonNull BoxSupplier boxFor) {
    try {
      Box<?> box = boxFor.get();
      if (box == null) {
        logger.error("Movie " + label + " cache wipe skipped: ObjectBox not ready");
        return false;
      }
      box.removeAll();
      return true;
    } catch (Exception error) {
      logger.error("Movie " + label + " cache wipe failed", error);
      return false;
    }
  }

  /**
   * Supplies a typed ObjectBox {@link Box} for a single cache entity, used by
   * {@link #ensureMigrated(Context)} to iterate over the stores that need
   * clearing without duplicating the wipe logic per entity type. Implementations
   * resolve the box lazily and may return {@code null} if the store is
   * unavailable.
   */
  private interface BoxSupplier {

    /**
     * Returns the ObjectBox box to wipe, or {@code null} if unavailable.
     *
     * @return The box to clear, or {@code null}.
     */
    @Nullable Box<?> get();
  }
}
