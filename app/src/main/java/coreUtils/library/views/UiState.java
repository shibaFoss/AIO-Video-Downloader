package coreUtils.library.views;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public sealed interface UiState<T>
	permits UiState.Loading, UiState.Success, UiState.Empty, UiState.Error {
	
	record Loading<T>() implements UiState<T> {}
	
	record Success<T>(@Nullable T data) implements UiState<T> {}
	
	record Empty<T>() implements UiState<T> {}
	
	record Error<T>(@Nullable String message,
	                @Nullable Throwable cause) implements UiState<T> {
		public Error(@Nullable String message) {this(message, null);}
	}
	
	@NonNull
	static <T> UiState<T> loading() {return new Loading<>();}
	
	@NonNull
	static <T> UiState<T> success(@Nullable T data) {
		return new Success<>(data);
	}
	
	@NonNull
	static <T> UiState<T> empty() {
		return new Empty<>();
	}
	
	@NonNull
	static <T> UiState<T> error(@Nullable String message) {
		return new Error<>(message);
	}
}
