package coreUtils.library.views;

import androidx.annotation.Nullable;

public final class EmptyState {
	
	@Nullable
	public final String title;
	@Nullable
	public final String message;
	public final int iconResId;
	
	public EmptyState(@Nullable String title,
	                  @Nullable String message,
	                  int iconResId) {
		this.title = title;
		this.message = message;
		this.iconResId = iconResId;
	}
	
	public static EmptyState of(@Nullable String message) {
		return new EmptyState(null, message, 0);
	}
}
