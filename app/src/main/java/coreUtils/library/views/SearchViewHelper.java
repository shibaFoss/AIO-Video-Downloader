package coreUtils.library.views;

import android.widget.SearchView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import coreUtils.library.process.LoggerUtils;

public final class SearchViewHelper {

  private static final LoggerUtils logger = LoggerUtils.from(SearchViewHelper.class);

  public interface QueryListener {
    void onQuery(@NonNull String query);
    void onSubmitted(@NonNull String query);
  }

  private SearchViewHelper() {}

  public static void bind(@NonNull SearchView searchView,
                          @NonNull QueryListener listener) {
    logger.debug("bind", "Binding search view query listener");
    searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
      @Override
      public boolean onQueryTextSubmit(String query) {
        listener.onSubmitted(query == null ? "" : query);
        return true;
      }

      @Override
      public boolean onQueryTextChange(String newText) {
        listener.onQuery(newText == null ? "" : newText);
        return true;
      }
    });
  }

  public static void setQuery(@NonNull SearchView searchView,
                              @Nullable String query,
                              boolean submit) {
    logger.debug("setQuery", "Setting query on search view: " + query);
    searchView.setQuery(query, submit);
  }
}
