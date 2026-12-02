package coreUtils.library.process;

import androidx.annotation.NonNull;

import coreUtils.library.storage.PreferencesStore;

public final class FeatureFlags {

  private static final LoggerUtils logger = LoggerUtils.from(FeatureFlags.class);

  @NonNull private final PreferencesStore preferences;

  public FeatureFlags(@NonNull PreferencesStore preferences) {
    this.preferences = preferences;
  }

  public boolean isEnabled(@NonNull String flag, boolean defaultValue) {
    return preferences.getBoolean(key(flag), defaultValue);
  }

  public void setEnabled(@NonNull String flag, boolean enabled) {
    preferences.putBoolean(key(flag), enabled);
    logger.debug("Feature flag '" + flag + "' = " + enabled);
  }

  @NonNull
  private String key(@NonNull String flag) {
    return "feature_flag_" + flag;
  }
}
