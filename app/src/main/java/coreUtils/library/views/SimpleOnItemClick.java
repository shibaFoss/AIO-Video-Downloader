package coreUtils.library.views;

import android.view.View;

import androidx.annotation.NonNull;

import java.util.function.IntConsumer;

public interface SimpleOnItemClick {

  void onItemClick(int position, @NonNull View view);

  @NonNull
  default View.OnClickListener listener(@NonNull IntConsumer consumer,
                                        int position) {
    return v -> consumer.accept(position);
  }
}
