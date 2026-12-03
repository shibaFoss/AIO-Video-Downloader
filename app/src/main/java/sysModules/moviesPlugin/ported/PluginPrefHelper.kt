package sysModules.moviesPlugin.ported

import android.content.Context
import com.nextgen.movieplugin.getContext
import sysModules.moviesPlugin.ported.DataStore.getKey
import sysModules.moviesPlugin.ported.DataStore.getKeys
import sysModules.moviesPlugin.ported.DataStore.removeKey
import sysModules.moviesPlugin.ported.DataStore.setKey

/**
 * A utility object providing convenient access to SharedPreferences operations
 * for the movie plugin module. This object wraps the [DataStore] functionality
 * with simplified top-level functions that automatically handle context
 * retrieval via [getContext].
 *
 * <p>Core features include JSON-based storage for complex objects via [setKey]
 * and [getKey], hierarchical key structure using folder/path combinations,
 * and safe operations that handle missing context gracefully.
 *
 * <p>This object is designed to be used throughout the plugin module without
 * requiring explicit context passing. All methods use [ctx()] to obtain the
 * application context via [getContext].
 *
 * @see DataStore
 * @see #ctx()
 */
object PluginPrefHelper {

  /**
   * Retrieves the current application context and attempts to cast it to a
   * Context object. This function is used internally by the DataStore utility
   * to access SharedPreferences operations.
   *
   * <p>The context is obtained via {@link ContextHelper#getContext()}, which
   * returns a weak reference to the context. If the reference has been cleared
   * or the object is not a Context, this function returns null.
   *
   * @return The application Context, or null if not available.
   * @see getContext()
   */
  fun ctx() = getContext() as? Context

  /**
   * Stores a value in SharedPreferences under the specified key using JSON
   * serialization. This is a convenience top-level function that delegates to
   * {@link Context#setKey(path, value)} using the application context obtained
   * via {@link #ctx()}. If the context is null, this function does nothing.
   *
   * <p>The value is serialized to JSON using {@link #toJsonLiteral()} before
   * storage. Errors during serialization are caught and logged.
   *
   * @param path  The SharedPreferences key to store the value under.
   * @param value The value to serialize and store.
   * @param T     The type of the value to store.
   * @see Context#setKey(String, Object)
   */
  fun <T> setKey(path: String, value: T) {
    ctx()?.setKey(path, value)
  }

  /**
   * Stores a value in SharedPreferences under a composite key constructed from
   * a folder and a path. This is a convenience top-level function that delegates
   * to {@link Context#setKey(folder, path, value)} using the application context
   * obtained via {@link #ctx()}. If the context is null, this function does nothing.
   *
   * <p>The folder and path are combined using {@link getFolderName} to form the
   * final key. The value is serialized to JSON using {@link #toJsonLiteral()}
   * before storage.
   *
   * @param folder The folder/namespace prefix for the key.
   * @param path   The specific path within the folder.
   * @param value  The value to serialize and store.
   * @param T      The type of the value to store.
   * @see Context#setKey(String, String, Object)
   */
  fun <T> setKey(folder: String, path: String, value: T) {
    ctx()?.setKey(folder, path, value)
  }

  /**
   * Retrieves a deserialized value of type T from SharedPreferences using the
   * specified key and a default value. This is a convenience top-level function
   * that delegates to {@link Context#getKey(path, defVal)} using the application
   * context obtained via {@link #ctx()}. If the context is null, the default
   * value is returned.
   *
   * @param path   The SharedPreferences key to look up.
   * @param defVal The default value to return if the key is missing or parsing fails.
   * @param T      The target type to deserialize into (reified).
   * @return The deserialized value, or the default if not found or the context is null.
   * @see Context#getKey(String, T?)
   */
  inline fun <reified T : Any> getKey(
    path: String, defVal: T?
  ): T? {
    return ctx()?.getKey(path, defVal)
  }

  /**
   * Retrieves a deserialized value of type T from SharedPreferences using the
   * specified key. This is a convenience top-level function that delegates to
   * {@link Context#getKey(path)} using the application context obtained via
   * {@link #ctx()}. If the context is null, this function returns null.
   *
   * @param path The SharedPreferences key to look up.
   * @param T    The target type to deserialize into (reified).
   * @return The deserialized value, or null if not found or the context is null.
   * @see Context#getKey(String)
   */
  inline fun <reified T : Any> getKey(path: String): T? {
    return ctx()?.getKey(path)
  }

  /**
   * Retrieves a deserialized value of type T from SharedPreferences using a
   * folder and path combination. This is a convenience top-level function that
   * delegates to {@link Context#getKey(folder, path)} using the application
   * context obtained via {@link #ctx()}. If the context is null, this function
   * returns null.
   *
   * @param folder The folder/namespace prefix for the key.
   * @param path   The specific path within the folder.
   * @param T      The target type to deserialize into (reified).
   * @return The deserialized value, or null if not found or the context is null.
   * @see Context#getKey(String, String)
   */
  inline fun <reified T : Any> getKey(
    folder: String, path: String
  ): T? {
    return ctx()?.getKey(folder, path)
  }

  /**
   * Retrieves a deserialized value of type T from SharedPreferences using a
   * folder and path combination. This is a convenience top-level function that
   * delegates to {@link Context#getKey(folder, path, defVal)} using the
   * application context obtained via {@link #ctx()}. If the context is null,
   * this function returns the default value.
   *
   * @param folder The folder/namespace prefix for the key.
   * @param path   The specific path within the folder.
   * @param defVal The default value to return if the key is missing or parsing fails.
   * @param T      The target type to deserialize into (reified).
   * @return The deserialized value, or the default if not found or the context is null.
   * @see Context#getKey(String, String, T?)
   */
  inline fun <reified T : Any> getKey(
    folder: String, path: String, defVal: T?
  ): T? {
    return ctx()?.getKey(folder, path, defVal)
  }

  /**
   * Retrieves a list of all SharedPreferences keys under the specified folder.
   * This is a convenience top-level function that delegates to
   * {@link Context#getKeys(String)} using the application context obtained
   * via {@link #ctx()}. If the context is null, this function returns null.
   *
   * @param folder The folder/namespace prefix to list keys for.
   * @return A list of keys under the folder, or null if the context is null.
   * @see Context#getKeys(String)
   */
  fun getKeys(folder: String): List<String>? {
    return ctx()?.getKeys(folder)
  }

  /**
   * Removes a single key-value pair from SharedPreferences using the specified
   * path. This is a convenience top-level function that delegates to
   * {@link Context#removeKey(String)} using the application context obtained
   * via {@link #ctx()}. If the context is null, this function does nothing.
   *
   * @param path The SharedPreferences key to remove.
   * @see Context#removeKey(String)
   */
  fun removeKey(path: String) {
    ctx()?.removeKey(path)
  }

  /**
   * Removes a single key-value pair from SharedPreferences using a folder and
   * path combination. This is a convenience top-level function that delegates
   * to {@link Context#removeKey(folder, path)} using the application context
   * obtained via {@link #ctx()}. If the context is null, this function does nothing.
   *
   * @param folder The folder/namespace prefix for the key.
   * @param path   The specific path within the folder.
   * @see Context#removeKey(String, String)
   */
  fun removeKey(folder: String, path: String) {
    ctx()?.removeKey(folder, path)
  }
}
