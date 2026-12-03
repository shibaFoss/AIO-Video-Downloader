package sysModules.movieboxAPI;

import android.content.Context;
import android.content.res.Resources;

import androidx.annotation.NonNull;

import com.nextgen.R;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import coreUtils.library.process.LoggerUtils;

/**
 * Utility class for reading raw resource files from the application's
 * resources directory. This class provides methods to load HTML content
 * from raw resources for display in WebViews or further processing.
 *
 * <p>The class is final with a private constructor to prevent instantiation,
 * as all functionality is provided through static methods. The primary
 * method {@link #loadLocalServerHtml(Context)} reads HTML files from the
 * raw resources folder and returns their content as a string.
 *
 * <p>This is useful for loading embedded HTML content such as privacy
 * policies, terms of service, about pages, or help documentation that
 * should be bundled with the application rather than fetched from a
 * remote server.
 *
 * @see #loadLocalServerHtml(Context)
 * @see Resources#openRawResource(int)
 */
public final class RawHtmlLoader {
  private final LoggerUtils logger = LoggerUtils.from(getClass());

  private RawHtmlLoader() {}

  /**
   * Reads the content of a raw HTML resource file from the application's
   * resources directory and returns it as a string. This method is useful
   * for loading HTML content from raw resource files for display in
   * WebViews or for parsing with HTML processors.
   *
   * <p>The resource is opened using {@link Resources#openRawResource(int)}
   * and read line by line with UTF-8 encoding. Each line is appended with a
   * newline character to preserve the original formatting. The input stream
   * is automatically closed via try-with-resources.
   *
   * @param context The application context used to access resources. Must not be null.
   * @return A non-null string containing the complete HTML content.
   * @throws IOException If the resource cannot be opened or read.
   * @see Resources#openRawResource(int)
   * @see StandardCharsets#UTF_8
   */
  @NonNull
  public static String loadLocalServerHtml(Context context) throws IOException {
    InputStream inputStream = context.getResources()
        .openRawResource(R.raw.moviebox_local_server);

    try (BufferedReader reader = new BufferedReader(
        new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {

      StringBuilder html = new StringBuilder();
      String line;

      while ((line = reader.readLine()) != null) {
        html.append(line).append('\n');
      }

      return html.toString();
    }
  }
}