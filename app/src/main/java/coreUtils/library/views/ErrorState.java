package coreUtils.library.views;

import androidx.annotation.Nullable;

public final class ErrorState {
	
	@Nullable
	public final String message;
	@Nullable
	public final Throwable cause;
	public final boolean retryable;
	
	public ErrorState(@Nullable String message,
	                  @Nullable Throwable cause,
	                  boolean retryable) {
		this.message = message;
		this.cause = cause;
		this.retryable = retryable;
	}
	
	public static ErrorState of(@Nullable String message) {
		return new ErrorState(message, null, true);
	}
	
	public static ErrorState of(@Nullable Throwable cause) {
		return new ErrorState(cause == null ? null : cause.getMessage(), cause, true);
	}
}
