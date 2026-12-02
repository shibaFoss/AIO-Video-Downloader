package coreUtils.library.views;

public final class LoadingState {
	
	public final boolean isLoading;
	public final String message;
	
	public LoadingState(boolean isLoading, String message) {
		this.isLoading = isLoading;
		this.message = message;
	}
	
	public static LoadingState loading() {
		return new LoadingState(true, null);
	}
	
	public static LoadingState loading(String message) {
		return new LoadingState(true, message);
	}
	
	public static LoadingState idle() {
		return new LoadingState(false, null);
	}
}
