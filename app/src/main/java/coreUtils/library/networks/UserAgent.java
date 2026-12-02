package coreUtils.library.networks;

import android.content.Context;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public final class UserAgent {
	
	private UserAgent() {}
	
	@NonNull
	public static String defaultUserAgent(@NonNull Context context,
	                                      @NonNull String appName,
	                                      @NonNull String appVersion) {
		String packageName = context.getPackageName();
		return appName + "/" + appVersion + " (Android " + Build.VERSION.RELEASE
			+ "; " + Build.MODEL + "; " + packageName + ")";
	}
	
	@Nullable
	public static String systemUserAgent() {
		return System.getProperty("http.agent", "");
	}
}
