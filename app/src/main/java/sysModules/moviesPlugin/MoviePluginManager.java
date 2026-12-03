package sysModules.moviesPlugin;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import coreUtils.library.networks.HttpClientProvider;
import coreUtils.library.process.LoggerUtils;
import dataRepo.dbManager.PocketBaseClient;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Manages the downloading, storage, and synchronization of movie plugins
 * from a remote PocketBase server. This class handles plugin discovery,
 * version checking, file download, and local file management.
 *
 * <p><strong>Core responsibilities:</strong>
 * <ul>
 * <li>Fetches the list of available plugins from the remote server.</li>
 * <li>Downloads plugins that are missing or outdated.</li>
 * <li>Maintains version markers to track plugin versions.</li>
 * <li>Prunes stale plugins that are no longer available remotely.</li>
 * <li>Provides access to local plugin files for the movie player.</li>
 * </ul>
 *
 * <p>Plugin files are stored in the app's internal files directory under
 * {@code /plugins/}. Version markers are stored alongside with a ".v"
 * extension. File names are sanitized for filesystem compatibility.
 *
 * @see MoviePlugin
 * @see #syncPlugins(boolean)
 * @see #fetchRemotePlugins()
 * @see #downloadPlugin(MoviePlugin, boolean)
 */
public final class MoviePluginManager {

  public static final String STORAGE_DIR_NAME = "moviesPlugin";
  private static final String PLUGIN_EXTENSION = ".cs3";

  private final LoggerUtils logger = LoggerUtils.from(getClass());
  private final File storageDir;
  private final OkHttpClient httpClient = HttpClientProvider.getOkHttpClient(15, 30);
  private volatile boolean hasNewDownloads;

  /**
   * Constructs a new MoviePluginDownloader instance with the specified context.
   * The plugin storage directory is created under the application's internal
   * files directory with the name specified by {@link #STORAGE_DIR_NAME}.
   *
   * <p>The directory is used to store downloaded plugin files and their
   * associated version markers. The OkHttpClient is configured with
   * 10-second timeouts for both connect and read operations.
   *
   * @param context The application context used to access the files' directory.
   *                Must not be null.
   * @see Context#getFilesDir()
   * @see #STORAGE_DIR_NAME
   */
  public MoviePluginManager(@NonNull Context context) {
    this.storageDir = new File(context.getFilesDir(), STORAGE_DIR_NAME);
  }

  /**
   * Returns whether any plugins were downloaded during the last
   * {@link #syncPlugins(boolean)} call. The flag is reset to
   * {@code false} after being read.
   *
   * @return {@code true} if at least one plugin was downloaded,
   *         {@code false} otherwise.
   */
  public boolean hasNewDownloads() {
    boolean result = hasNewDownloads;
    hasNewDownloads = false;
    return result;
  }

  /**
   * Data class representing a movie plugin record from the PocketBase server.
   * This class encapsulates the metadata for a downloadable plugin including
   * its unique identifier, collection ID, file name, display name, and version.
   *
   * <p>Instances are immutable and constructed only through the private
   * constructor, which is called by {@link MoviePluginManager#fetchRemotePlugins()}
   * when parsing the server response. The class provides methods to construct
   * the file download URL and a human-readable string representation.
   *
   * <p><strong>Fields:</strong>
   * <ul>
   * <li>{@code id} – The unique record identifier from PocketBase.</li>
   * <li>{@code recordCollectionId} – The PocketBase collection ID.</li>
   * <li>{@code pluginFile} – The plugin file name (e.g., "plugin.jar").</li>
   * <li>{@code pluginName} – The display name of the plugin (e.g., "Netflix Plugin").</li>
   * <li>{@code pluginVersion} – The version number of the plugin.</li>
   * </ul>
   *
   * @see MoviePluginManager
   * @see #fileUrl()
   * @see #toString()
   */
  public static final class MoviePlugin {
    @NonNull public final String id;
    @NonNull public final String recordCollectionId;
    @NonNull public final String pluginFile;
    @NonNull public final String pluginName;
    public final int pluginVersion;
    @NonNull public final String pluginHash;

    /**
     * Constructs a new MoviePlugin instance with the provided metadata.
     * All fields are required and provided by the remote server response.
     *
     * @param id                   The unique record identifier from PocketBase.
     * @param recordCollectionId   The PocketBase collection ID for the plugin.
     * @param pluginFile           The plugin file name (e.g., "plugin.jar").
     * @param pluginName           The display name of the plugin (e.g., "Netflix Plugin").
     * @param pluginVersion        The version number of the plugin.
     * @param pluginHash           The content hash of the plugin file (PocketBase
     *                             "pluginHash" column). Empty when the server does
     *                             not provide one; staleness then falls back to
     *                             version comparison only.
     */
    private MoviePlugin(@NonNull String id,
                        @NonNull String recordCollectionId,
                        @NonNull String pluginFile,
                        @NonNull String pluginName,
                        int pluginVersion,
                        @NonNull String pluginHash) {
      this.id = id;
      this.recordCollectionId = recordCollectionId;
      this.pluginFile = pluginFile;
      this.pluginName = pluginName;
      this.pluginVersion = pluginVersion;
      this.pluginHash = pluginHash;
    }

    /**
     * Constructs the full download URL for the plugin file from the PocketBase
     * server. The URL follows the PocketBase file serving pattern:
     * {@code /api/files/{collectionId}/{recordId}/{fileName}}.
     *
     * @return A non-null string containing the complete file URL.
     * @see PocketBaseClient#API_ENDPOINT
     */
    @NonNull
    public String fileUrl() {
      return PocketBaseClient.API_ENDPOINT + "/api/files/" +
          recordCollectionId + "/" + id + "/" + pluginFile;
    }

    /**
     * Returns a string representation of the plugin containing its name,
     * version number, and file name. This is useful for logging and
     * debugging purposes.
     *
     * @return A string in the format "{pluginName} v{version} ({pluginFile})".
     */
    @NonNull @Override
    public String toString() {
      return pluginName + " v" + pluginVersion + " (" + pluginFile + ")";
    }
  }

  /**
   * Directory where downloaded plugins are stored.
   *
   * @return the non-null storage directory (may not exist yet)
   */
  @NonNull
  public File getStorageDir() {
    return storageDir;
  }


  /**
   * Fetches the list of available movie plugins from the remote PocketBase
   * server. This method queries the "moviePlugins" collection and returns
   * a list of {@link MoviePlugin} objects containing plugin metadata.
   *
   * <p><strong>Request details:</strong>
   * GET request to {@code /api/collections/moviePlugins/records}. The response
   * is expected to contain an "items" JSON array with plugin records.
   *
   * <p>Each plugin record includes:
   * <ul>
   * <li>id – The unique record identifier.</li>
   * <li>collectionId – The PocketBase collection ID.</li>
   * <li>pluginFile – The plugin file name.</li>
   * <li>pluginName – The display name of the plugin.</li>
   * <li>pluginVersion – The version number of the plugin.</li>
   * <li>pluginHash – The content hash of the plugin file (maybe empty).</li>
   * </ul>
   *
   * <p>If the request fails or no plugins are available, an empty list is returned.
   *
   * @return A non-null, unmodifiable list of {@link MoviePlugin} objects.
   *         Returns an empty list if the request fails or no plugins are found.
   * @see MoviePlugin
   * @see PocketBaseClient#API_ENDPOINT
   */
  @NonNull
  public List<MoviePlugin> fetchRemotePlugins() {
    String url = PocketBaseClient.API_ENDPOINT + "/api/collections/moviePlugins/records";
    try {
      Request request = new Request.Builder()
          .url(url)
          .get()
          .build();

      try (Response response = httpClient.newCall(request).execute()) {
        if (!response.isSuccessful()) {
          logger.debug("Fetch plugins failed code=" + response.code());
          return Collections.emptyList();
        }

        ResponseBody body = response.body();
        JSONObject root = new JSONObject(body.string());
        JSONArray items = root.optJSONArray("items");
        if (items == null || items.length() == 0) return Collections.emptyList();

        List<MoviePlugin> plugins = new ArrayList<>(items.length());
        for (int i = 0; i < items.length(); i++) {
          JSONObject item = items.getJSONObject(i);
          plugins.add(new MoviePlugin(
              item.optString("id", ""),
              item.optString("collectionId", ""),
              item.optString("pluginFile", ""),
              item.optString("pluginName", "Unnamed"),
              item.optInt("pluginVersion", 0),
              item.optString("pluginHash", "")
          ));
        }
        return Collections.unmodifiableList(plugins);
      }
    } catch (Exception error) {
      logger.error("Fetch plugins failed.", error);
      return Collections.emptyList();
    }
  }

  /**
   * Downloads a single plugin binary from the remote server into the local
   * storage directory. When the target file already exists it is overwritten.
   *
   * @param plugin the remote plugin record to download; must not be null
   * @return the saved {@link File}, or {@code null} when the download failed
   * @see #downloadPlugin(MoviePlugin, boolean)
   */
  @Nullable
  public File downloadPlugin(@NonNull MoviePlugin plugin) {
    return downloadPlugin(plugin, true);
  }

  /**
   * Downloads a plugin from the remote server and saves it to the local
   * storage directory. This method checks if the plugin is already current
   * and skips the download unless {@code forceDownload} is {@code true}.
   *
   * <p><strong>Download process:</strong>
   * <ol>
   * <li>If not forcing download and the plugin is current, returns {@code null}.</li>
   * <li>Creates the storage directory if it does not exist.</li>
   * <li>Sanitizes the file name and constructs the target file path.</li>
   * <li>Sends a GET request to the plugin's file URL.</li>
   * <li>Writes the response body to the target file with an 8KB buffer.</li>
   * <li>Writes a version marker via {@link #writeVersionMarker(MoviePlugin, File)}.</li>
   * </ol>
   *
   * @param plugin        The {@link MoviePlugin} to download.
   * @param forceDownload If {@code true}, downloads even if the plugin is current.
   * @return The downloaded {@link File} object, or {@code null} if the download
   *         fails or is skipped.
   * @see #isCurrent(MoviePlugin)
   * @see #writeVersionMarker(MoviePlugin, File)
   * @see #sanitizeFileName(String)
   */
  @Nullable
  public File downloadPlugin(@NonNull MoviePlugin plugin, boolean forceDownload) {
    if (!forceDownload && isCurrent(plugin)) {
      logger.debug("Plugin already current, skipping " + plugin);
      return null;
    }

    if (!storageDir.exists() && !storageDir.mkdirs()) {
      logger.error("Could not create plugin storage dir: " + storageDir);
      return null;
    }

    String safeFileName = sanitizeFileName(plugin.pluginFile);
    File target = new File(storageDir, safeFileName);

    try {
      Request request = new Request.Builder()
          .url(plugin.fileUrl())
          .get()
          .build();

      try (Response response = httpClient.newCall(request).execute()) {
        if (!response.isSuccessful()) {
          logger.debug("Download plugin failed code=" + response.code() + " " + plugin);
          return null;
        }

        ResponseBody body = response.body();
        try (InputStream in = body.byteStream();
             OutputStream out = new FileOutputStream(target)) {
          byte[] buffer = new byte[8192];
          int read;
          while ((read = in.read(buffer)) != -1) {
            out.write(buffer, 0, read);
          }
        }

        writeVersionMarker(plugin, target);
        logger.info("Downloaded plugin " + plugin + " -> " + target);
        return target;
      }
    } catch (Exception error) {
      logger.error("Download plugin failed for " + plugin, error);
      return null;
    }
  }

  /**
   * Synchronizes local plugins with the remote repository. This method fetches
   * the latest plugin list from the server, downloads any missing or outdated
   * plugins, and removes stale plugins that are no longer available remotely.
   *
   * <p><strong>Sync process:</strong>
   * <ol>
   * <li>Fetches the remote plugin list via {@link #fetchRemotePlugins()}.</li>
   * <li>If no remote plugins are available, returns the current local plugins.</li>
   * <li>Downloads each remote plugin via {@link #downloadPlugin(MoviePlugin, boolean)}.</li>
   * <li>Builds a list of remote file names and prunes stale local files via
   *     {@link #pruneStalePlugins(List)}.</li>
   * <li>Returns the updated list of local plugin files.</li>
   * </ol>
   *
   * @param forceDownload If {@code true}, forces download of all remote plugins,
   *                      even if they are current. If {@code false}, only outdated
   *                      or missing plugins are downloaded.
   * @return A non-null list of {@link File} objects representing the local plugins.
   * @see #fetchRemotePlugins()
   * @see #downloadPlugin(MoviePlugin, boolean)
   * @see #pruneStalePlugins(List)
   */
  @NonNull
  public List<File> syncPlugins(boolean forceDownload) {
    hasNewDownloads = false;

    List<MoviePlugin> remotePlugins = fetchRemotePlugins();
    if (remotePlugins.isEmpty()) {
      logger.debug("No remote plugins available.");
      return getLocalPlugins();
    }

    for (MoviePlugin plugin : remotePlugins) {
      if (downloadPlugin(plugin, forceDownload) != null) {
        hasNewDownloads = true;
      }
    }

    List<String> remoteFileNames = new ArrayList<>(remotePlugins.size());
    for (MoviePlugin plugin : remotePlugins) {
      remoteFileNames.add(sanitizeFileName(plugin.pluginFile));
    }

    logger.debug("Remote plugins: " + remoteFileNames);
    pruneStalePlugins(remoteFileNames);
    return getLocalPlugins();
  }

  /**
   * Returns a list of all local plugin files currently stored in the
   * storage directory. This method filters files that have the
   * {@link #PLUGIN_EXTENSION} extension.
   *
   * <p>The returned list is unmodifiable to prevent external modification
   * of the plugin files collection.
   *
   * @return A non-null, unmodifiable list of local plugin {@link File} objects.
   *         Returns an empty list if no plugins are found.
   * @see #PLUGIN_EXTENSION
   */
  @NonNull
  public List<File> getLocalPlugins() {
    File[] files = storageDir.listFiles((dir, name) -> name.endsWith(PLUGIN_EXTENSION));
    if (files == null || files.length == 0) return Collections.emptyList();
    List<File> result = new ArrayList<>(files.length);
    Collections.addAll(result, files);
    return Collections.unmodifiableList(result);
  }

  /**
   * Checks whether the installed plugin is up-to-date by comparing its
   * version marker file with the plugin's current version and content hash.
   * The marker stores the version on the first line and the content hash on
   * the second line (written by {@link #writeVersionMarker(MoviePlugin, File)}).
   *
   * <p>A plugin is current only when the version matches AND the hash matches.
   * When the server provides no hash (empty {@code pluginHash}), the check
   * falls back to version comparison so old records keep working. Markers
   * written before hashes existed contain no hash line and therefore count
   * as stale, triggering exactly one re-download that upgrades the marker.
   *
   * @param plugin The {@link MoviePlugin} to check.
   * @return {@code true} if the plugin is current (version and hash match),
   *         {@code false} otherwise.
   * @see #versionMarkerFor(MoviePlugin)
   * @see #writeVersionMarker(MoviePlugin, File)
   */
  private boolean isCurrent(@NonNull MoviePlugin plugin) {
    File versionMarker = versionMarkerFor(plugin);
    if (!versionMarker.isFile()) return false;
    try (FileInputStream in = new FileInputStream(versionMarker)) {
      long length = versionMarker.length();
      if (length <= 0 || length > 4096) return false;
      byte[] bytes = new byte[(int) length];
      int offset = 0;
      while (offset < bytes.length) {
        int read = in.read(bytes, offset, bytes.length - offset);
        if (read == -1) break;
        offset += read;
      }
      if (offset != bytes.length) return false;
      String[] parts = new String(bytes, StandardCharsets.UTF_8).split("\n", -1);
      if (!parts[0].equals(String.valueOf(plugin.pluginVersion))) return false;
      if (plugin.pluginHash.isEmpty()) return true;
      String localHash = parts.length > 1 ? parts[1].trim() : "";
      return plugin.pluginHash.equals(localHash);
    } catch (Exception error) {
      logger.error("Could not read version marker for " + plugin, error);
      return false;
    }
  }

  /**
   * Writes the version marker file for a plugin after a successful download
   * or update. The marker stores the plugin's version on the first line and
   * its content hash on the second line, allowing {@link #isCurrent(MoviePlugin)}
   * to detect same-version content changes. If writing fails, a warning is
   * logged but no exception is thrown.
   *
   * <p>The marker file is created in the storage directory with the same
   * base name as the plugin file but with a ".v" extension.
   *
   * @param plugin     The {@link MoviePlugin} whose version is being written.
   * @param pluginFile The plugin file that was downloaded or updated.
   * @see #versionMarkerFor(MoviePlugin)
   * @see #isCurrent(MoviePlugin)
   */
  private void writeVersionMarker(@NonNull MoviePlugin plugin,
                                  @NonNull File pluginFile) {
    String hash = plugin.pluginHash;
    String content = plugin.pluginVersion + "\n" + hash;
    try (FileOutputStream out = new FileOutputStream(versionMarkerFor(plugin))) {
      out.write(content.getBytes(StandardCharsets.UTF_8));
    } catch (Exception error) {
      logger.warning("Could not write version marker for " + pluginFile, error);
    }
  }

  /**
   * Returns the version marker file for a given movie plugin. The version
   * marker is a file with a ".v" extension that stores the current version
   * of the plugin, used to determine if the plugin needs to be updated.
   *
   * <p>The marker file is created in the plugin storage directory with the
   * same base name as the plugin file but with a ".v" extension. The name
   * is sanitized via {@link #sanitizeFileName(String)} to ensure filesystem
   * compatibility.
   *
   * @param plugin The {@link MoviePlugin} to get the version marker for.
   * @return A non-null File object pointing to the version marker file.
   * @see #sanitizeFileName(String)
   */
  @NonNull
  private File versionMarkerFor(@NonNull MoviePlugin plugin) {
    return new File(storageDir, sanitizeFileName(plugin.pluginFile) + ".v");
  }

  /**
   * Removes stale plugin files and version markers that are no longer needed.
   * This method scans the storage directory and deletes files that are not
   * in the list of files to keep.
   *
   * <p>Files considered for removal include:
   * <ul>
   * <li>Plugin files with extension {@link #PLUGIN_EXTENSION}.</li>
   * <li>Version marker files ending with ".v".</li>
   * </ul>
   *
   * <p>Files that match the base name of any file in the keep list are preserved.
   *
   * @param keepFileNames The list of base file names to keep. These are the
   *                      sanitized names of plugins that should be retained.
   * @see #sanitizeFileName(String)
   * @see #PLUGIN_EXTENSION
   */
  private void pruneStalePlugins(@NonNull List<String> keepFileNames) {
    File[] files = storageDir.listFiles();
    if (files == null) return;
    for (File file : files) {
      String name = file.getName();
      boolean isMarker = name.endsWith(".v");
      String base = isMarker ? name.substring(0, name.length() - 2) : name;
      if (keepFileNames.contains(base)) continue;
      if (name.endsWith(PLUGIN_EXTENSION) || isMarker) {
        logger.debug("Removing stale plugin file: " + file.getName());
        file.delete();
      }
    }
  }

  /**
   * Sanitizes a file name by replacing characters that are invalid on
   * filesystems with underscores. This prevents errors when creating
   * files with names that contain path separators or special characters.
   *
   * <p>Characters replaced include: \, /, :, *, ?, ", <, >, |, and spaces.
   * If the sanitized name is empty, the method returns {@link #PLUGIN_EXTENSION}
   * as a fallback.
   *
   * @param fileName The file name to sanitize.
   * @return A non-null, filesystem-safe version of the file name.
   */
  @NonNull
  private static String sanitizeFileName(@NonNull String fileName) {
    String safe = fileName.replaceAll("[\\\\/:*?\"<>|\\s]", "_");
    return safe.isEmpty() ? PLUGIN_EXTENSION : safe;
  }
}