package sysModules.moviesPlugin.ported

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import com.nextgen.movieplugin.InternalAPI
import com.nextgen.movieplugin.mvvm.logError
import com.nextgen.movieplugin.utils.AppUtils.parseJson
import com.nextgen.movieplugin.utils.AppUtils.toJsonLiteral

/**
 * The name of the SharedPreferences file used by the movie plugin module.
 * This file is private to the application and stores all plugin-related
 * preferences, including settings, cached data, and user configurations.
 *
 * This preference file is accessed via {@link Context#getSharedPrefs()}
 * and managed by the {@link DataStore} utility object.
 *
 * @see DataStore
 * @see Context#getSharedPrefs()
 */
const val PREFERENCES_NAME = "nextgen_movies_prefs"

/**
 * A fluent wrapper around [SharedPreferences.Editor] that provides a convenient
 * API for storing raw values of various types. This class handles the mapping
 * of Kotlin types to the appropriate SharedPreferences storage methods and
 * supports batch operations with automatic key-value persistence.
 *
 * Supported types for direct storage include Boolean, Int, String, Float,
 * Long, and Set of Strings. All other types are ignored.
 *
 * <p>Use this class when you need to store primitive values or String Sets
 * without JSON serialization. For complex objects, use the JSON-based
 * storage methods in [DataStore].
 *
 * <p>Changes are not persisted until {@link #apply()} is called.
 *
 * @param editor The underlying SharedPreferences.Editor to delegate operations to.
 * @see DataStore#editor(Context, Boolean)
 * @see SharedPreferences.Editor
 */
data class Editor(val editor: SharedPreferences.Editor) {

  /**
   * Stores a raw value in SharedPreferences under the specified key without
   * JSON serialization. This method directly stores primitive types and
   * String Sets using the appropriate SharedPreferences editor methods.
   *
   * If the value is a Set of Strings, it is stored as a String Set.
   * All other types are stored using their corresponding primitive methods.
   * Unsupported types are ignored (no operation performed).
   *
   * The editor is expected to be initialized and available in the
   * calling context. This method does not apply the changes; call
   * {@link #apply()} to persist the changes.
   *
   * @param path The SharedPreferences key to store the value under.
   * @param value The raw value to store. Must be of a supported type.
   * @param T The type of the value to store.
   * @see #apply()
   * @see #isStringSet(Any?)
   */
  fun <T> setKeyRaw(path: String, value: T) {
    @Suppress("UNCHECKED_CAST")
    if (isStringSet(value)) {
      editor.putStringSet(path, value as Set<String>)
    } else {
      when (value) {
        is Boolean -> editor.putBoolean(path, value)
        is Int -> editor.putInt(path, value)
        is String -> editor.putString(path, value)
        is Float -> editor.putFloat(path, value)
        is Long -> editor.putLong(path, value)
      }
    }
  }

  /**
   * Checks whether the given value is a {@link Set} containing only
   * {@link String} elements. This method is used internally to determine
   * if a value can be stored as a String Set via {@code putStringSet}.
   *
   * A Set is considered a String Set if all its elements are instances
   * of {@code String}. Empty sets are also considered valid String Sets.
   *
   * @param value The value to check. May be null.
   * @return {@code true} if the value is a non-null Set containing only
   *         Strings, {@code false} otherwise.
   */
  private fun isStringSet(value: Any?): Boolean {
    if (value is Set<*>) {
      return value.filterIsInstance<String>().size == value.size
    }
    return false
  }

  /**
   * Applies the pending changes from the editor to SharedPreferences
   * asynchronously and then triggers garbage collection.
   *
   * This method calls {@link SharedPreferences.Editor#apply()} to
   * commit changes without blocking the calling thread, and then
   * suggests the system perform garbage collection to clean up
   * any temporary objects. The GC call is a hint and may not
   * immediately free memory.
   *
   * This method should be called after one or more
   * {@link #setKeyRaw(String, Object)} calls to persist the changes.
   */
  fun apply() {
    editor.apply()
    System.gc()
  }
}

/**
 * A utility object providing comprehensive SharedPreferences management for
 * the application. This object offers extension functions on [Context] for
 * storing, retrieving, and managing key-value pairs with support for
 * hierarchical keys, JSON serialization, and batch operations.
 *
 *
 * All operations are safe and handle exceptions gracefully, logging errors
 * via [logError]. The underlying SharedPreferences file is named
 * `moviebox_prefs` and is private to the application.
 *
 * @see Context#getSharedPrefs()
 * @see Editor
 * @see #getFolderName
 */
object DataStore {

  /**
   * Retrieves the application's private SharedPreferences instance with the
   * name [PREFERENCES_NAME]. This method is used internally by
   * [Context.getSharedPrefs] and is not intended for external use.
   *
   * @param context The context used to access SharedPreferences.
   * @return The SharedPreferences instance with the application-specific name.
   * @see PREFERENCES_NAME
   */
  private fun getPreferences(context: Context): SharedPreferences {
    return context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
  }

  /**
   * Extension function on [Context] that returns the application's private
   * SharedPreferences instance. This is a convenience wrapper around
   * [getSharedPreferences] using the predefined [PREFERENCES_NAME].
   *
   * Use this method to access preferences for the current module or
   * application-specific settings.
   *
   * @receiver The context used to access SharedPreferences.
   * @return The SharedPreferences instance.
   * @see PREFERENCES_NAME
   */
  fun Context.getSharedPrefs(): SharedPreferences {
    return getPreferences(this)
  }

  /**
   * Constructs a composite key from a folder name and a path, separated by
   * a forward slash. This utility function is used to create hierarchical keys
   * for SharedPreferences, enabling logical grouping of related settings.
   *
   * Example: `getFolderName("user", "profile")` returns `"user/profile"`.
   *
   * @param folder The parent folder/namespace.
   * @param path   The specific key within the folder.
   * @return The combined key string in the format `"folder/path"`.
   */
  fun getFolderName(folder: String, path: String): String {
    return "${folder}/${path}"
  }

  /**
   * Creates an [Editor] wrapper for performing batch operations on SharedPreferences.
   * The editor provides a fluent API for putting values, removing keys, and applying
   * changes. By default, the editor operates on the application's private preferences
   * obtained via [Context.getSharedPrefs]. If [isEditingAppSettings] is true, it uses
   * the default shared preferences obtained via [Context.getDefaultSharedPrefs].
   *
   * @param context The context used to access SharedPreferences.
   * @param isEditingAppSettings If true, uses the default shared preferences;
   *                             otherwise uses the application-specific preferences.
   * @return An [Editor] instance for performing batch operations.
   * @see Editor
   * @see Context.getSharedPrefs
   * @see Context.getDefaultSharedPrefs
   */
  fun editor(context: Context, isEditingAppSettings: Boolean = false): Editor {
    val editor: SharedPreferences.Editor =
      if (isEditingAppSettings) context.getDefaultSharedPrefs()
        .edit() else context.getSharedPrefs().edit()
    return Editor(editor)
  }

  /**
   * Returns the default SharedPreferences instance for the application, as provided by
   * [PreferenceManager.getDefaultSharedPreferences]. This is typically used for
   * system-level preferences or settings that are shared across components.
   *
   * @receiver The context used to obtain the default SharedPreferences.
   * @return The default SharedPreferences instance.
   * @see PreferenceManager.getDefaultSharedPreferences
   */
  fun Context.getDefaultSharedPrefs(): SharedPreferences {
    return PreferenceManager.getDefaultSharedPreferences(this)
  }

  /**
   * Returns a list of all SharedPreferences keys that belong to a specific folder.
   * The folder is normalized to end with a trailing slash to ensure proper matching.
   * This is useful for iterating over or deleting all keys within a logical namespace.
   *
   * @param folder The folder name (e.g., "plugin_settings").
   * @return A list of keys that start with the folder prefix.
   * @see #removeKeys
   * @see #getSharedPrefs
   */
  fun Context.getKeys(folder: String): List<String> {
    val fixedFolder = folder.trimEnd('/') + "/"
    return this.getSharedPrefs().all.keys.filter { it.startsWith(fixedFolder) }
  }

  /**
   * Removes a single key-value pair from SharedPreferences under a composite key
   * formed from a folder and a path. This is a convenience overload that delegates
   * to [removeKey] after constructing the final key using [getFolderName].
   *
   * @param folder The folder/namespace prefix for the key.
   * @param path   The specific path within the folder.
   * @see removeKey
   * @see getFolderName
   */
  fun Context.removeKey(folder: String, path: String) {
    removeKey(getFolderName(folder, path))
  }

  /**
   * Checks whether a value exists in SharedPreferences under a composite key
   * constructed from a folder and a path. This method delegates to
   * {@link #containsKey(String)} after combining the folder and path using
   * {@link #getFolderName(String, String)}.
   *
   * @param folder The folder/namespace prefix for the key.
   * @param path   The specific path within the folder.
   * @return {@code true} if a value exists under the composite key,
   *         {@code false} otherwise.
   * @see #containsKey(String)
   * @see #getFolderName(String, String)
   */
  fun Context.containsKey(folder: String, path: String): Boolean {
    return containsKey(getFolderName(folder, path))
  }

  /**
   * Checks whether a value exists in SharedPreferences under the specified key.
   * This method uses the SharedPreferences instance obtained via
   * {@link #getSharedPrefs()} and checks for the presence of the key.
   *
   * @param path The SharedPreferences key to check.
   * @return {@code true} if a value exists under the given key,
   *         {@code false} otherwise.
   * @see #getSharedPrefs()
   */
  fun Context.containsKey(path: String): Boolean {
    val prefs = getSharedPrefs()
    return prefs.contains(path)
  }

  /**
   * Removes a single key-value pair from SharedPreferences if it exists.
   * This method safely handles cases where the key does not exist and
   * catches any exceptions during the removal process, logging them via
   * {@link #logError(Throwable)}.
   *
   * If the key does not exist, the method returns silently without
   * throwing an exception.
   *
   * @param path The SharedPreferences key to remove.
   * @see #removeKeys(String)
   * @see #getSharedPrefs()
   */
  fun Context.removeKey(path: String) {
    try {
      val prefs = getSharedPrefs()
      if (prefs.contains(path)) {
        prefs.edit {
          remove(path)
        }
      }
    } catch (e: Exception) {
      logError(e)
    }
  }

  /**
   * Removes all keys under a specific folder/namespace. This method retrieves
   * all keys that start with the folder prefix (trailing slash) and removes
   * them in a single batch operation.
   *
   * The folder prefix is built as {@code "$folder/"} to ensure that only
   * keys within that namespace are removed. The method returns the number
   * of keys that were successfully removed.
   *
   * @param folder The folder/namespace prefix for the keys to remove.
   * @return The number of keys that were removed.
   * @see #removeKey(String)
   * @see #getKeys(String)
   * @see #getSharedPrefs()
   */
  fun Context.removeKeys(folder: String): Int {
    val keys = getKeys("$folder/")
    try {
      getSharedPrefs().edit {
        keys.forEach { value ->
          remove(value)
        }
      }
      return keys.size
    } catch (e: Exception) {
      logError(e)
      return 0
    }
  }

  /**
   * Stores a value in SharedPreferences as a JSON string using the specified key.
   * The value is serialized to JSON using {@link #toJsonLiteral()} and stored
   * under the provided path. Errors during serialization or storage are caught
   * and logged via {@link #logError(Throwable)}.
   *
   * This method is marked with {@code @OptIn(InternalAPI::class)} as it uses
   * internal JSON serialization APIs. It should be used carefully in production code.
   *
   * @param path The SharedPreferences key to store the value under.
   * @param value The value to serialize and store. May be null.
   * @param T The type of the value to store.
   * @see #getKey(String, Class)
   * @see #getSharedPrefs()
   */
  @OptIn(InternalAPI::class)
  fun <T> Context.setKey(path: String, value: T) {
    try {
      getSharedPrefs().edit {
        putString(path, value?.toJsonLiteral())
      }
    } catch (e: Exception) {
      logError(e)
    }
  }

  /**
   * Retrieves a deserialized value of type T from SharedPreferences using the
   * specified key and class type. The stored JSON string is parsed into an
   * instance of the provided class. If the key does not exist or parsing fails,
   * null is returned.
   *
   * This method uses the Kotlin reflection API to deserialize the JSON,
   * requiring the {@code kotlin-reflect} dependency. Errors are silently
   * suppressed and null is returned.
   *
   * @param path The SharedPreferences key to look up.
   * @param valueType The class type of the expected value.
   * @param T The type of the value to retrieve.
   * @return The deserialized object, or null if the key is missing or parsing fails.
   * @see #setKey(String, Object)
   * @see #getSharedPrefs()
   */
  @OptIn(InternalAPI::class)
  fun <T : Any> Context.getKey(path: String, valueType: Class<T>): T? {
    return try {
      val json: String = getSharedPrefs().getString(path, null) ?: return null
      parseJson(json, valueType.kotlin)
    } catch (_: Exception) {
      null
    }
  }

  /**
   * Convenience overload of {@link #setKey(String, Object)} that constructs a
   * composite key from a folder and a path. The folder and path are combined
   * using {@link #getFolderName(String, String)} to form the final SharedPreferences key.
   *
   * This method is useful for organizing related settings under a common namespace.
   *
   * @param folder The folder/namespace prefix for the key.
   * @param path The specific path within the folder.
   * @param value The value to serialize and store.
   * @param T The type of the value to store.
   * @see #setKey(String, Object)
   * @see #getFolderName(String, String)
   */
  fun <T> Context.setKey(folder: String, path: String, value: T) {
    setKey(getFolderName(folder, path), value)
  }

  /**
   * Retrieves a deserialized value of type T from SharedPreferences using a JSON
   * string stored under the given key. This extension function attempts to parse
   * the stored JSON string into an instance of T. If the key does not exist or
   * parsing fails, the specified default value is returned.
   *
   * This method uses the SharedPreferences instance obtained via
   * {@link #getSharedPrefs()} and expects the stored value to be a valid JSON
   * representation of type T.
   *
   * @param path   The SharedPreferences key to look up.
   * @param defVal The default value to return if the key is missing or parsing fails.
   * @param <T>    The target type to deserialize into (reified).
   * @return The deserialized value, or the default if not found or invalid.
   * @see #getSharedPrefs()
   */
  inline fun <reified T : Any> Context.getKey(path: String, defVal: T?): T? {
    return try {
      val json: String = getSharedPrefs().getString(path, null) ?: return defVal
      parseJson<T>(json)
    } catch (_: Exception) {
      null
    }
  }

  /**
   * Retrieves a deserialized value of type T from SharedPreferences using a JSON
   * string stored under the given key. This is a convenience overload that returns
   * null if the key is missing or parsing fails.
   *
   * @param path The SharedPreferences key to look up.
   * @param <T>  The target type to deserialize into (reified).
   * @return The deserialized value, or null if not found or invalid.
   * @see #getKey(String, T?)
   */
  inline fun <reified T : Any> Context.getKey(path: String): T? {
    return getKey(path, null)
  }

  /**
   * Retrieves a deserialized value of type T from SharedPreferences using a
   * key built from a folder and a path. This method combines the folder name
   * and the path using {@link #getFolderName(String, String)} to form the
   * final key. The default value is null.
   *
   * @param folder The folder/namespace prefix for the key.
   * @param path   The specific path within the folder.
   * @param <T>    The target type to deserialize into (reified).
   * @return The deserialized value, or null if not found or invalid.
   * @see #getKey(String, T?)
   */
  inline fun <reified T : Any> Context.getKey(folder: String, path: String): T? {
    return getKey(getFolderName(folder, path), null)
  }

  /**
   * Retrieves a deserialized value of type T from SharedPreferences using a
   * key built from a folder and a path, with a default value. This method
   * combines the folder name and the path using {@link #getFolderName(String, String)}
   * to form the final key, then returns the default if the key is missing or
   * parsing fails.
   *
   * @param folder The folder/namespace prefix for the key.
   * @param path   The specific path within the folder.
   * @param defVal The default value to return if the key is missing or parsing fails.
   * @param <T>    The target type to deserialize into (reified).
   * @return The deserialized value, or the default if not found or invalid.
   * @see #getKey(String, T?)
   */
  inline fun <reified T : Any> Context.getKey(
    folder: String, path: String, defVal: T?
  ): T? {
    return getKey(getFolderName(folder, path), defVal) ?: defVal
  }
}
