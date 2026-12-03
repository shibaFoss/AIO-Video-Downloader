package sysModules.moviesPlugin

import android.content.Context
import android.content.res.AssetManager
import android.content.res.Resources
import com.nextgen.movieplugin.APIHolder
import com.nextgen.movieplugin.plugins.BasePlugin
import com.nextgen.movieplugin.utils.extractorApis
import dalvik.system.PathClassLoader
import coreUtils.library.process.LoggerUtils
import org.json.JSONObject
import sysModules.moviesPlugin.ported.HomeReloadNotifier
import sysModules.moviesPlugin.ported.MovieExtension
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.ConcurrentHashMap

/**
 * A singleton object responsible for loading, unloading, and managing
 * movie plugins in the application. This loader handles plugin discovery,
 * dynamic loading via class loaders, resource management, and cleanup.
 *
 * <p><strong>Core features:</strong>
 * <ul>
 * <li>Loads plugins from ".cs3" files using a custom {@link PathClassLoader}.</li>
 * <li>Parses plugin manifests to extract metadata (name, version, class name).</li>
 * <li>Supports plugins that require additional resources via {@link AssetManager}.</li>
 * <li>Manages plugin lifecycle: load, unload, and cleanup.</li>
 * <li>Detects changes in plugin files and reloads automatically.</li>
 * <li>Cleans up API mappings and service providers on unload.</li>
 * </ul>
 *
 * <p>Usage: Call {@link #loadAllPlugins(Context, List)} to load plugins,
 * {@link #getLoadedPlugins()} to retrieve them, and {@link #unloadAllPlugins()}
 * to clean up.
 *
 * @see BasePlugin
 * @see MovieExtension
 * @see PathClassLoader
 */
object MoviePluginLoader {

  private val logger = LoggerUtils.from(MoviePluginLoader.javaClass)
  private val loadedPlugins = ConcurrentHashMap<String, BasePlugin>()
  private val loadedFingerprints = ConcurrentHashMap<String, String>()

  /**
   * Loads all plugins from the provided list of files. This method filters
   * for ".cs3" extension files, checks if there have been changes since the
   * last load, and if so, unloads all existing plugins and loads the new ones.
   *
   * <p><strong>Load flow:</strong>
   * <ol>
   * <li>Filters the file list to include only files with the ".cs3" extension.</li>
   * <li>Checks if the plugin files have changed using {@link #hasChanges(List)}.</li>
   * <li>If changes are detected, unloads all existing plugins via
   *     {@link #unloadAllPlugins()}.</li>
   * <li>Iterates through the plugin files and loads each one via
   *     {@link #loadPlugin(Context, File)}.</li>
   * <li>Triggers a reload of the main activity's home screen.</li>
   * </ol>
   *
   * @param context     The application context.
   * @param pluginFiles The list of plugin files to load.
   * @return {@code true} if any plugins were loaded (changes detected),
   *         {@code false} otherwise.
   */
  @Synchronized
  fun loadAllPlugins(context: Context, pluginFiles: List<File>): Boolean {
    val cs3Files = pluginFiles.filter { it.extension == "cs3" }

    if (hasChanges(cs3Files)) {
      unloadAllPlugins()
      for (file in cs3Files) {
        loadPlugin(context, file)
      }
      HomeReloadNotifier.notifyReload(true)
      return true
    }
    return false
  }

  /**
   * Checks whether the current plugin files have changed compared to
   * the loaded plugins. Compares the file count, the absolute path set,
   * and per-file fingerprints (lastModified + length), so a re-downloaded
   * file with the same path but new content is still detected.
   *
   * @param currentFiles The list of plugin files currently available.
   * @return {@code true} if the files have changed, {@code false} otherwise.
   */
  private fun hasChanges(currentFiles: List<File>): Boolean {
    if (currentFiles.size != loadedPlugins.size) return true
    val currentPaths = currentFiles.map { it.absolutePath }.toSet()
    if (currentPaths != loadedPlugins.keys) return true
    return currentFiles.any { fingerprint(it) != loadedFingerprints[it.absolutePath] }
  }

  /**
   * Generates a unique fingerprint string for a file based on its last
   * modified timestamp and file size. This fingerprint can be used to
   * detect changes to the file over time.
   *
   * <p>The fingerprint format is "{lastModified}:{length}", where
   * {@code lastModified} is the file's last modified timestamp in
   * milliseconds and {@code length} is the file size in bytes.
   *
   * <p>This method is useful for caching purposes, allowing the app to
   * determine whether a file has changed since it was last processed
   * without reading the entire file content.
   *
   * @param file The file to generate a fingerprint for. Must not be null.
   * @return A string fingerprint in the format "timestamp:size".
   * @see File#lastModified()
   * @see File#length()
   */
  private fun fingerprint(file: File): String {
    return "${file.lastModified()}:${file.length()}"
  }

  /**
   * Loads a single plugin from a file. This method:
   * <ol>
   * <li>Creates a {@link PathClassLoader} for the plugin file.</li>
   * <li>Parses the manifest.json file from the plugin.</li>
   * <li>Instantiates the plugin class via reflection.</li>
   * <li>If the plugin requires resources and is a {@link MovieExtension},
   *     creates an AssetManager for the plugin file.</li>
   * <li>Adds the plugin to the loaded plugins registry.</li>
   * <li>Calls {@link BasePlugin#load()} or {@link MovieExtension#load(Context)}
   *     on the plugin instance.</li>
   * </ol>
   *
   * @param context The application context.
   * @param file    The plugin file to load.
   * @return {@code true} if the plugin was loaded successfully,
   *         {@code false} otherwise.
   */
  private fun loadPlugin(context: Context, file: File): Boolean {
    return try {
      val loader = PathClassLoader(file.absolutePath, context.classLoader)

      val manifest = loader.getResourceAsStream("manifest.json")?.use { stream ->
        InputStreamReader(stream).use { reader ->
          parseManifest(reader.readText())
        }
      } ?: run {
        logger.error("No manifest found in ${file.name}")
        return false
      }

      val pluginClass = loader.loadClass(manifest.pluginClassName)
      val pluginInstance = pluginClass.getDeclaredConstructor()
        .newInstance() as BasePlugin
      pluginInstance.filename = file.absolutePath

      if (manifest.requiresResources && pluginInstance is MovieExtension) {
        val assetManagerType = AssetManager::class.java
        val assets = assetManagerType.getDeclaredConstructor().newInstance()
        val addAssetPath = assetManagerType.getMethod("addAssetPath", String::class.java)
        addAssetPath.invoke(assets, file.absolutePath)
        @Suppress("DEPRECATION")
        pluginInstance.resources = Resources(
          assets,
          context.resources.displayMetrics,
          context.resources.configuration
        )
      }

      loadedPlugins[file.absolutePath] = pluginInstance
      loadedFingerprints[file.absolutePath] = fingerprint(file)

      if (pluginInstance is MovieExtension) {
        pluginInstance.load(context)
      } else {
        pluginInstance.load()
      }

      logger.info("Loaded plugin: ${manifest.name} v${manifest.version}")
      true
    } catch (error: Exception) {
      logger.error("Failed to load ${file.name}: ${error.message}", error)
      false
    }
  }

  /**
   * Unloads all currently loaded plugins and performs comprehensive cleanup
   * of their associated resources, including API mappings and service providers.
   *
   * <p>For each loaded plugin, this method:
   * <ol>
   * <li>Calls {@link BasePlugin#beforeUnload()} to allow plugin-specific cleanup.</li>
   * <li>Removes all API mappings associated with the plugin from {@link APIHolder}.</li>
   * <li>Removes all service providers associated with the plugin from
   *     {@link APIHolder#allProviders}.</li>
   * <li>Removes all extractor APIs associated with the plugin from the
   *     extractor APIs list.</li>
   * </ol>
   *
   * <p>Any exceptions thrown during the unload process are caught and ignored
   * to ensure that unloading one plugin does not prevent the unloading of others.
   * After all plugins have been processed, the loaded plugins registry is cleared.
   *
   * @see BasePlugin#beforeUnload()
   * @see APIHolder
   * @see #loadedPlugins
   */
  @Synchronized
  fun unloadAllPlugins() {
    for ((_, plugin) in loadedPlugins) {
      try {
        plugin.beforeUnload()
      } catch (_: Exception) {
      }

      val filename = plugin.filename ?: continue
      APIHolder.apis.filter { it.sourcePlugin == filename }
        .forEach {
          APIHolder.removePluginMapping(it)
        }

      APIHolder.allProviders.withLock {
        APIHolder.allProviders
          .removeAll { it.sourcePlugin == filename }
      }

      extractorApis.withLock {
        extractorApis.removeAll {
          it.sourcePlugin == filename
        }
      }
    }
    loadedPlugins.clear()
    loadedFingerprints.clear()
  }

  /**
   * Returns a snapshot of the currently loaded plugins as a map.
   * This method provides read-only access to the loaded plugins,
   * where the key is the plugin file path and the value is the
   * instantiated plugin instance.
   *
   * @return A map containing all currently loaded plugins.
   */
  fun getLoadedPlugins(): Map<String, BasePlugin> {
    return loadedPlugins.toMap()
  }

  /**
   * Returns a list of files representing the plugin files that are
   * currently loaded. This is useful for tracking which plugins are
   * active without accessing the plugin instances directly.
   *
   * @return A list of {@link File} objects for the loaded plugin files.
   */
  fun getLoadedPluginFiles(): List<File> {
    return loadedPlugins.keys.map { File(it) }
  }

  /**
   * Parses a JSON string into a {@link Manifest} object. This method
   * extracts the plugin metadata from the JSON, using default values
   * for optional fields that are not present in the JSON structure.
   *
   * <p><strong>Field mapping:</strong>
   * <ul>
   * <li>{@code pluginClassName} - Required: The fully qualified class name.</li>
   * <li>{@code name} - Optional: Defaults to "Unknown".</li>
   * <li>{@code version} - Optional: Defaults to 0.</li>
   * <li>{@code requiresResources} - Optional: Defaults to false.</li>
   * </ul>
   *
   * @param json The JSON string containing the manifest data.
   * @return A {@link Manifest} object populated with the parsed data.
   */
  private fun parseManifest(json: String): Manifest {
    val obj = JSONObject(json)
    return Manifest(
      pluginClassName = obj.getString("pluginClassName"),
      name = obj.optString("name", "Unknown"),
      version = obj.optInt("version", 0),
      requiresResources = obj.optBoolean("requiresResources", false)
    )
  }

  /**
   * Data class representing a movie plugin's manifest information.
   * This class contains the metadata required to identify, load, and
   * configure a plugin within the application's plugin system.
   *
   * <p><strong>Properties:</strong>
   * <ul>
   * <li>{@code pluginClassName} - The fully qualified class name of the
   *     plugin implementation to be instantiated via reflection.</li>
   * <li>{@code name} - The human-readable display name of the plugin.</li>
   * <li>{@code version} - The version number of the plugin (integer).</li>
   * <li>{@code requiresResources} - Flag indicating whether the plugin
   *     requires additional resource files to function.</li>
   * </ul>
   *
   * @see MovieExtension
   * @see MoviePluginLoader
   */
  data class Manifest(
    val pluginClassName: String,
    val name: String,
    val version: Int,
    val requiresResources: Boolean
  )
}
