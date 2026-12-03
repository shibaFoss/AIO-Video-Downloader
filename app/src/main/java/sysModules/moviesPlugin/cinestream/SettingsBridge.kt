package sysModules.moviesPlugin.cinestream

import android.content.Context
import com.nextgen.movieplugin.getContext
import sysModules.moviesPlugin.ported.DataStore

/**
 * Drop-in replacements for CloudStream's `CloudStreamApp.getKey` / `setKey`
 * top-level functions.
 *
 * <p>CineStream's `Settings` object is written against those two functions, which
 * in CloudStream read the plugin's own preferences through its Application
 * singleton. They do not exist here, so rather than rewrite every call site
 * inside `Settings.kt`, this file supplies the same two names backed by the app's
 * existing preference store.
 *
 * <p>Why not call `DataStore` directly from `Settings.kt`? Because every
 * `DataStore` accessor is a `Context` extension (`Context.getKey(...)`), and
 * `Settings` is a top-level object with no receiver to extend from. Resolving
 * the application context once, here, keeps `Settings.kt` byte-identical to
 * upstream apart from two import lines.
 *
 * <p>Values are stored JSON-encoded by `DataStore.setKey` and decoded with the
 * same Jackson mapper CloudStream used, so a `Boolean`, `Int` or `String` round
 * trips unchanged.
 *
 * <p>A read returns null when the context is not yet available. That is the same
 * "unconfigured" answer the defaults in [Settings] already handle, so a lookup
 * during early startup degrades to a default rather than throwing.
 */

/** Reads a stored value, or null when absent or when no context is ready. */
inline fun <reified T : Any> getKey(path: String): T? = getKey(path, null as T?)

/** Reads a stored value, falling back to [defVal] when absent. */
inline fun <reified T : Any> getKey(path: String, defVal: T?): T? {
  val ctx = getContext() as? Context ?: return defVal
  // DataStore's accessors are member extensions on DataStore taking a Context as
  // the extension receiver, so the call needs the object in scope. Delegating the
  // one-arg overload to the two-arg one keeps a single place where that happens.
  return with(DataStore) { ctx.getKey(path, defVal) }
}

/** Writes a value. Silently does nothing when no context is ready. */
fun <T> setKey(path: String, value: T) {
  val ctx = getContext() as? Context ?: return
  with(DataStore) { ctx.setKey(path, value) }
}
