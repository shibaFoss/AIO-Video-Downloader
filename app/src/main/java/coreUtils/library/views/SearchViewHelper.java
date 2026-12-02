package coreUtils.library.views;

import android.widget.SearchView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public final class SearchViewHelper {

  public interface QueryListener {
    void onQuery(@NonNull String query);
    void onSubmitted(@NonNull String query);
  }

  private SearchViewHelper() {}

  public static void bind(@NonNull SearchView searchView,
                          @NonNull QueryListener listener) {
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
    searchView.setQuery(query, submit);
  }
}
