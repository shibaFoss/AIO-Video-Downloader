package coreUtils.library.storage;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.nio.charset.StandardCharsets;

import coreUtils.library.encoding.Base64Utility;
import coreUtils.library.process.LoggerUtils;
import coreUtils.library.security.KeystoreUtility;

public final class SecurePreferences {
	
	private static final LoggerUtils logger = LoggerUtils.from(SecurePreferences.class);
	
	@NonNull
	private final SharedPreferences prefs;
	@NonNull
	private final String keyAlias;
	
	public SecurePreferences(@NonNull Context context,
	                         @NonNull String name,
	                         @NonNull String keyAlias) {
		Context app = context.getApplicationContext();
		Context safe = app != null ? app : context;
		this.prefs = safe.getSharedPreferences(name, Context.MODE_PRIVATE);
		this.keyAlias = keyAlias;
	}
	
	public void putString(@NonNull String key,
	                      @Nullable String value) {
		if (value == null) {
			prefs.edit().remove(key).apply();
			return;
		}
		String encrypted = encrypt(value);
		if (encrypted != null) prefs.edit().putString(key, encrypted).apply();
	}
	
	@Nullable
	public String getString(@NonNull String key) {
		String stored = prefs.getString(key, null);
		if (stored == null) return null;
		return decrypt(stored);
	}
	
	public void remove(@NonNull String key) {
		prefs.edit().remove(key).apply();
	}
	
	public void clear() {
		prefs.edit().clear().apply();
	}
	
	@Nullable
	private String encrypt(@NonNull String plain) {
		try {
			byte[] out = KeystoreUtility
				.encrypt(KeystoreUtility.getOrCreateAesKey(keyAlias),
					plain.getBytes(StandardCharsets.UTF_8));
			return Base64Utility.encode(out);
		} catch (Exception error) {
			logger.error("SecurePreferences encrypt failed", error);
			return null;
		}
	}
	
	@Nullable
	private String decrypt(@NonNull String stored) {
		try {
			byte[] out = KeystoreUtility.decrypt(
				KeystoreUtility.getOrCreateAesKey(keyAlias),
				Base64Utility.decode(stored));
			return new String(out, StandardCharsets.UTF_8);
		} catch (Exception error) {
			logger.error("SecurePreferences decrypt failed", error);
			return null;
		}
	}
}
