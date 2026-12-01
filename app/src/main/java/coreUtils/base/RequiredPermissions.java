package coreUtils.base;

import android.Manifest;
import android.os.Build;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;

public final class RequiredPermissions {
	
	private RequiredPermissions() {}
	
	public interface Granted {
		
		boolean isGranted(@NonNull String permission);
	}
	
	@NonNull
	public static String[] missing(@NonNull Granted granted) {
		final List<String> missing = new ArrayList<>(3);
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
			addIfMissing(missing, granted, Manifest.permission.POST_NOTIFICATIONS);
		} else {
			addIfMissing(missing, granted, Manifest.permission.READ_EXTERNAL_STORAGE);
			addIfMissing(missing, granted, Manifest.permission.WRITE_EXTERNAL_STORAGE);
		}
		return missing.toArray(new String[0]);
	}
	
	private static void addIfMissing(@NonNull List<String> missing,
	                                 @NonNull Granted granted,
	                                 @NonNull String permission) {
		if (!granted.isGranted(permission)) missing.add(permission);
	}
}
