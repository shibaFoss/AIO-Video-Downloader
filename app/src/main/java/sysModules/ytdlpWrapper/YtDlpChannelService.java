package sysModules.ytdlpWrapper;

import androidx.annotation.Nullable;

import com.tubeaio.R;

import org.json.JSONArray;
import org.json.JSONObject;

import coreUtils.library.networks.HttpClientProvider;
import coreUtils.library.process.LoggerUtils;
import coreUtils.library.strings.StringHelper;
import dataRepo.dbManager.PocketBaseClient;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;


/**
 * Service class for retrieving yt-dlp channel configuration from the remote
 * PocketBase server. This class provides a static method to fetch the currently
 * active yt-dlp channel identifier used for video extraction and download
 * operations.
 *
 * <p>The yt-dlp channel determines which set of extraction rules and
 * configurations are used when fetching video streams from YouTube and
 * other supported platforms. The channel can be updated remotely without
 * requiring an app update.
 *
 * <p>This class uses OkHttpClient with 3-second timeouts and follows a
 * utility pattern with a private constructor to prevent instantiation.
 *
 * <p><strong>Usage example:</strong>
 * <pre>
 * String channel = YtDlpChannelService.getActiveYtDlpChannel();
 * if (channel != null) {
 *     // Use the channel for yt-dlp operations
 * }
 * </pre>
 *
 * @see PocketBaseClient
 * @see HttpClientProvider
 * @see #getActiveYtDlpChannel()
 */
public final class YtDlpChannelService {

  private static final LoggerUtils logger = LoggerUtils.from(YtDlpChannelService.class);

  /**
   * Retrieves the currently active yt-dlp channel identifier from the remote
   * PocketBase server. This method queries the "ytdlpChannel" collection for
   * a record containing the active channel field.
   *
   * <p><strong>Request details:</strong>
   * GET request to {@code /api/collections/ytdlpChannel/records?fields=activeChannel}
   * with a desktop User-Agent header. The response expects an "items" array
   * containing at least one record with the "activeChannel" field.
   *
   * <p>The method uses a 3-second connection and read timeout configured via
   * {@link HttpClientProvider#getOkHttpClient(int, int)}. If the request fails
   * or no records are found, null is returned.
   *
   * @return The active yt-dlp channel identifier string, or {@code null} if
   *         the request fails or no records are available.
   * @see PocketBaseClient#API_ENDPOINT
   * @see HttpClientProvider#getOkHttpClient(int, int)
   */
  @Nullable
  public static String getActiveYtDlpChannel() {
    String path = "/api/collections/ytdlpChannel/records?fields=activeChannel";
    int desktopHttpUserAgent = R.string.ua_browser_desktop;
    Request request = new Request.Builder()
        .url(PocketBaseClient.API_ENDPOINT + path)
        .addHeader("User-Agent", StringHelper.getText(desktopHttpUserAgent))
        .get()
        .build();

    OkHttpClient okHttpClient = HttpClientProvider.getOkHttpClient(3, 3);
    try (Response response = okHttpClient.newCall(request).execute()) {
      if (response.isSuccessful()) {
        String body = response.body().string();

        JSONObject json = new JSONObject(body);
        JSONArray items = json.getJSONArray("items");
        if (items.length() > 0) {
          return items.getJSONObject(0)
              .getString("activeChannel");
        }
      }
    } catch (Exception error) {
      logger.error("Get active ytdlp channel failed.", error);
      return null;
    }

    return null;
  }
}
