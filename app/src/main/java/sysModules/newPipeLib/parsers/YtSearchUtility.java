package sysModules.newPipeLib.parsers;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.search.SearchExtractor;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import java.util.ArrayList;
import java.util.List;

import coreUtils.library.process.LoggerUtils;
import sysModules.newPipeLib.cache.YtStreamInfo;

/**
 * Utility class providing search functionality for YouTube videos using the
 * NewPipe Extractor library. This class offers static methods to perform
 * video searches and retrieve results as {@link YtStreamInfo} objects.
 *
 * <p>The search is performed synchronously and should be executed on a
 * background thread to avoid blocking the UI. Results are returned as a
 * list of cached stream info objects that can be displayed in UI components
 * or stored in the database.
 *
 * <p><strong>Usage example:</strong>
 * <pre>
 * ThreadTask.executeInBackground(() -> {
 *     List<YtStreamInfo> results = SearchUtility.searchVideos("cats", 10);
 *     // Process results on main thread
 * });
 * </pre>
 *
 * @see SearchExtractor
 * @see YtStreamInfo
 * @see ServiceList
 */
public final class YtSearchUtility {
  private static final LoggerUtils logger = LoggerUtils.from(YtSearchUtility.class);

  /**
   * Searches for YouTube videos matching the given query using the NewPipe
   * Extractor library. This method creates a {@link SearchExtractor} for
   * YouTube, fetches the initial search results page, and converts each
   * {@link StreamInfoItem} into a {@link YtStreamInfo} object.
   *
   * <p>The search is performed synchronously and may perform network requests.
   * It should be called on a background thread to avoid blocking the UI.
   * Results are limited by the specified limit parameter.
   *
   * @param query The search query string. Must not be null or empty.
   * @param limit The maximum number of results to return. A value of 0 or
   *              negative returns all available results from the first page.
   * @return A list of {@link YtStreamInfo} objects containing the search results.
   *         Returns an empty list if the search fails or no results are found.
   * @see SearchExtractor
   * @see ServiceList#YouTube
   * @see YtStreamInfo#YtStreamInfo(StreamInfoItem)
   */
  public static List<YtStreamInfo> searchVideos(String query, int limit) {
    List<YtStreamInfo> results = new ArrayList<>();
    logger.debug("Searching for: " + query + " with limit: " + limit);
    try {
      SearchExtractor extractor = ServiceList.YouTube.getSearchExtractor(query);
      extractor.fetchPage();

      extractor.getInitialPage();
      if (extractor.getInitialPage().getItems() != null) {
        List<InfoItem> items = extractor.getInitialPage().getItems();
        logger.debug("Found " + items.size() + " items for query: " + query);
        for (InfoItem item : items) {
          if (results.size() >= limit) break;
          if (item instanceof StreamInfoItem) {
            results.add(new YtStreamInfo((StreamInfoItem) item));
          }
        }
      } else {
        logger.warning("No results found for query: " + query);
      }
    } catch (Exception error) {
      logger.error("Search failed for query: " + query, error);
    }
    return results;
  }
}
