package sysModules.moviesPlugin.cinestream

import android.os.SystemClock
import com.nextgen.movieplugin.SubtitleFile
import com.nextgen.movieplugin.utils.ExtractorLink

/**
 * Remembers the sources found for a title, so the same episode need not be
 * searched twice.
 *
 * <p>Without this, reopening the player for something already playing discards
 * every source it had found and re-scrapes the whole provider set. That search is
 * slow even with per-provider timeouts, because it is bounded by the slowest
 * provider rather than the fastest.
 *
 * <p>The model follows CloudStream's `RepoLinkGenerator` cache: entries are keyed
 * by the title they belong to, expire on a sliding window, and a partially
 * completed search is still worth keeping.
 *
 * <p><strong>Partial results are kept on purpose.</strong> If a search hits its
 * 40-second ceiling with nine of twenty providers answered, those nine are what
 * the user was just shown. Caching them means reopening replays exactly that
 * list, rather than silently producing a different one.
 *
 * <p><strong>In memory only:</strong> these are short-lived signed URLs from
 * third-party providers. Persisting them to disk would mean serving a URL that
 * has since expired, which looks like a dead provider rather than a stale cache.
 * Process death simply costs one search.
 */
object PlaybackSourceCache {

    /**
     * How long an entry stays usable.
     *
     * <p>Twenty minutes, matching CloudStream. Long enough that reopening a player
     * mid-session is instant, short enough that a provider whose signed URLs have
     * expired gets re-searched before the user notices.
     */
    private const val TTL_MS = 20 * 60 * 1000L

    /**
     * Cap on retained entries.
     *
     * <p>CloudStream's equivalent is unbounded and leaks. A small bound costs
     * nothing here, because the least-recently-used entries are the ones a user is
     * least likely to reopen.
     */
    private const val MAX_ENTRIES = 32

    /** Identifies one searchable target. */
    data class Key(val tmdbId: Int, val mediaType: String, val season: Int, val episode: Int) {

        /**
         * Encodes this key as one opaque string.
         *
         * <p>Exists so the key can ride along on a play queue item. The player
         * has no business knowing how sources are keyed, so it stores this string
         * without interpreting it and hands it back later; [keyOf] turns it into a
         * [Key] again. Keeping the format inside this object means the two halves
         * cannot drift apart.
         *
         * @return A string that [keyOf] parses back to this key.
         */
        fun encode(): String = "$tmdbId|$mediaType|$season|$episode"
    }

    /** One remembered search result. */
    class Entry(val links: List<ExtractorLink>, val subtitles: List<SubtitleFile>)

    /**
     * Guards [entries] and [storedAt].
     *
     * <p>An explicit lock rather than `@Synchronized`, because that annotation on
     * an `object` member compiles to an instance method, which would stop Java
     * callers reaching this class at all.
     */
    private val lock = Any()

    /** Access-ordered so the eldest entry is the one evicted. */
    private val entries = LinkedHashMap<Key, Entry>(16, 0.75f, true)

    private val storedAt = LinkedHashMap<Key, Long>(16, 0.75f, true)

    /**
     * Builds a key from a playback target.
     *
     * @param tmdbId    TMDB id of the title.
     * @param mediaType TMDB media-type spelling.
     * @param season    Season number, or 0 for a film.
     * @param episode   Episode number, or 0 for a film.
     * @return The key, or null when the id or type is unusable.
     */
    @JvmStatic
    fun keyOf(tmdbId: Int, mediaType: String?, season: Int, episode: Int): Key? {
        if (tmdbId <= 0 || mediaType.isNullOrEmpty()) return null
        return Key(tmdbId, mediaType, season, episode)
    }

    /**
     * Decodes a key produced by [Key.encode].
     *
     * @param encoded The string carried by a play queue item, or null.
     * @return The key, or null when absent or malformed.
     */
    @JvmStatic
    fun keyOf(encoded: String?): Key? {
        if (encoded.isNullOrEmpty()) return null
        val parts = encoded.split('|')
        if (parts.size != 4) return null
        val tmdbId = parts[0].toIntOrNull() ?: return null
        val season = parts[2].toIntOrNull() ?: return null
        val episode = parts[3].toIntOrNull() ?: return null
        if (tmdbId <= 0 || parts[1].isEmpty()) return null
        return Key(tmdbId, parts[1], season, episode)
    }

    /**
     * Reads a remembered result, or null when there is nothing usable.
     *
     * <p>Expired entries are dropped on read rather than by a background sweep, so
     * the cache needs no timer and cannot leak a scheduled task.
     *
     * @param key The target.
     * @return The remembered result, or null when absent or stale.
     */
    @JvmStatic
    fun get(key: Key): Entry? = synchronized(lock) {
        val stamp = storedAt[key]
        if (stamp == null) return null
        if (SystemClock.elapsedRealtime() - stamp > TTL_MS) {
            entries.remove(key)
            storedAt.remove(key)
            return null
        }
        val entry = entries[key] ?: return null
        if (entry.links.isEmpty()) return null
        entry
    }

    /**
     * Remembers a result, replacing any earlier one for the same target.
     *
     * <p>Safe to call repeatedly while a search is still running, which is how a
     * partial result survives even if the search is later abandoned.
     *
     * @param key       The target.
     * @param links     Sources found.
     * @param subtitles Subtitle tracks found.
     */
    @JvmStatic
    fun put(key: Key, links: List<ExtractorLink>, subtitles: List<SubtitleFile>) {
        if (links.isEmpty()) return
        synchronized(lock) {
            entries[key] = Entry(ArrayList(links), ArrayList(subtitles))
            storedAt[key] = SystemClock.elapsedRealtime()
            while (entries.size > MAX_ENTRIES) {
                val eldest = entries.keys.firstOrNull() ?: break
                entries.remove(eldest)
                storedAt.remove(eldest)
            }
        }
    }

    /**
     * Forgets one target, forcing the next open to search again.
     *
     * @param key The target to forget.
     */
    @JvmStatic
    fun invalidate(key: Key) {
        synchronized(lock) {
            entries.remove(key)
            storedAt.remove(key)
        }
    }

    /** Forgets everything, for tests and a manual reload. */
    @JvmStatic
    fun clear() {
        synchronized(lock) {
            entries.clear()
            storedAt.clear()
        }
    }

    /**
     * How many targets are currently remembered.
     *
     * @return The entry count, including expired ones not yet read.
     */
    @JvmStatic
    fun size(): Int = synchronized(lock) { entries.size }
}