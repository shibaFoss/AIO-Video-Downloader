package coreUtils.library.storage;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import coreUtils.library.process.LoggerUtils;

public final class PreferencesStore {
	
	private static final LoggerUtils logger = LoggerUtils.from(PreferencesStore.class);
	
	@NonNull
	private final SharedPreferences prefs;
	
	public PreferencesStore(@NonNull Context context, @NonNull String name) {
		logger.debug("PreferencesStore", "Initializing PreferencesStore: " + name);
		Context app = context.getApplicationContext();
		Context safe = app != null ? app : context;
		this.prefs = safe.getSharedPreferences(name, Context.MODE_PRIVATE);
	}
	
	public boolean getBoolean(@NonNull String key, boolean def) {
		return prefs.getBoolean(key, def);
	}
	
	public void putBoolean(@NonNull String key, boolean value) {
		prefs.edit().putBoolean(key, value).apply();
	}
	
	public int getInt(@NonNull String key, int def) {
		return prefs.getInt(key, def);
	}
	
	public void putInt(@NonNull String key, int value) {
		prefs.edit().putInt(key, value).apply();
	}
	
	public long getLong(@NonNull String key, long def) {
		return prefs.getLong(key, def);
	}
	
	public void putLong(@NonNull String key, long value) {
		prefs.edit().putLong(key, value).apply();
	}
	
	public float getFloat(@NonNull String key, float def) {
		return prefs.getFloat(key, def);
	}
	
	public void putFloat(@NonNull String key, float value) {
		prefs.edit().putFloat(key, value).apply();
	}
	
	@Nullable
	public String getString(@NonNull String key, @Nullable String def) {
		return prefs.getString(key,
			def);
	}
	
	public void putString(@NonNull String key, @Nullable String value) {
		prefs.edit().putString(key,
			value).apply();
	}
	
	public boolean contains(@NonNull String key) {
		return prefs.contains(key);
	}
	
	public void remove(@NonNull String key) {
		prefs.edit().remove(key).apply();
	}
	
	public void clear() {
		logger.debug("clear", "Clearing preferences store");
		prefs.edit().clear().apply();
	}
	
	@NonNull
	public SharedPreferences raw() {
		return prefs;
	}
}
