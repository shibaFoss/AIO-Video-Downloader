package sysModules.moviesPlugin.ported

import android.content.Context
import android.content.res.Resources
import com.nextgen.movieplugin.plugins.BasePlugin
import kotlin.Throws

/**
 * Abstract base class for movie plugin implementations. This class extends
 * {@link BasePlugin} and provides plugin-specific functionality including
 * resource access and settings navigation.
 *
 * <p>Plugins that extend this class must implement the abstract methods
 * defined in {@code BasePlugin}. The {@link #load(Context)} method is called
 * during plugin initialization and may throw exceptions that should be handled
 * by the plugin host.
 *
 * <p><strong>Properties:</strong>
 * <ul>
 * <li>{@link #resources} - Provides access to the application's resources
 *     for loading strings, drawables, and other assets.</li>
 * <li>{@link #openSettings} - Optional callback for launching the plugin's
 *     settings screen from the host application.</li>
 * </ul>
 *
 * <p>Subclasses should override {@link #load(Context)} to perform any
 * necessary setup and may optionally provide a settings UI via the
 * {@code openSettings} callback.
 *
 * @see BasePlugin
 * @see Context
 * @see Resources
 */
abstract class MovieExtension : BasePlugin() {
  /**
   * Loads the plugin with the given application context. This method is
   * called by the plugin host during initialization and should be overridden
   * by subclasses to perform setup operations.
   *
   * <p>The default implementation delegates to the parameterless {@link #load()}
   * method. Subclasses should override this method to handle the context
   * appropriately.
   *
   * @param context The application context for plugin initialization.
   * @throws Throwable If an error occurs during plugin loading.
   */
  @Throws(Throwable::class)
  open fun load(context: Context) {
    load()
  }

  /**
   * Reference to the application's resources, allowing plugins to access
   * strings, drawables, dimensions, and other resource values. This is
   * typically set by the plugin host during initialization.
   */
  var resources: Resources? = null

  /**
   * Callback for launching the plugin's settings screen. The host application
   * can invoke this callback to open a settings UI specific to this plugin.
   * The callback receives a Context parameter for starting activities.
   */
  var openSettings: ((context: Context) -> Unit)? = null
}