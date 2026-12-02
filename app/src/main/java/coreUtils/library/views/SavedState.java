package coreUtils.library.views;

import android.os.Bundle;
import android.os.Parcelable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public final class SavedState {
	
	private SavedState() {}
	
	@NonNull
	public static Bundle require(@Nullable Bundle savedInstanceState) {
		return savedInstanceState == null ? new Bundle() : savedInstanceState;
	}
	
	public static boolean contains(@Nullable Bundle bundle,
	                               @NonNull String key) {
		return bundle != null && bundle.containsKey(key);
	}
	
	@Nullable
	public static String getString(@Nullable Bundle bundle,
	                               @NonNull String key) {
		return bundle == null ? null : bundle.getString(key);
	}
	
	public static int getInt(@Nullable Bundle bundle,
	                         @NonNull String key,
	                         int def) {
		return bundle == null ? def : bundle.getInt(key, def);
	}
	
	public static long getLong(@Nullable Bundle bundle,
	                           @NonNull String key,
	                           long def) {
		return bundle == null ? def : bundle.getLong(key, def);
	}
	
	public static boolean getBoolean(@Nullable Bundle bundle,
	                                 @NonNull String key,
	                                 boolean def) {
		return bundle == null ? def : bundle.getBoolean(key, def);
	}
	
	@Nullable
	public static Parcelable getParcelable(@Nullable Bundle bundle,
	                                       @NonNull String key) {
		return bundle == null ? null : bundle.getParcelable(key);
	}
}
