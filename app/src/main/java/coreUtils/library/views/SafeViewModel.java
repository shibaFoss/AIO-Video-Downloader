package coreUtils.library.views;

import android.annotation.SuppressLint;

import androidx.lifecycle.ViewModel;

import coreUtils.library.process.LoggerUtils;

public abstract class SafeViewModel extends ViewModel {

  protected final LoggerUtils logger = LoggerUtils.from(getClass());

  @SuppressLint("EmptySuperCall")
  @Override
  protected void onCleared() {
    try {
      onClearedSafe();
    } catch (RuntimeException error) {
      logger.error("Error in onCleared", error);
    } finally {
      super.onCleared();
    }
  }

  protected void onClearedSafe() {}
}
