package coreUtils.library.networks;

import androidx.annotation.NonNull;

import java.util.function.Supplier;

import okhttp3.Request;

public final class AuthInterceptor implements RequestInterceptor {
	
	@NonNull
	private final String headerName;
	@NonNull
	private final Supplier<String> tokenSupplier;
	
	public AuthInterceptor(@NonNull Supplier<String> tokenSupplier) {
		this("Authorization", () -> "Bearer " + tokenSupplier.get());
	}
	
	public AuthInterceptor(@NonNull String headerName,
	                       @NonNull Supplier<String> valueSupplier) {
		this.headerName = headerName;
		this.tokenSupplier = valueSupplier;
	}
	
	@NonNull
	@Override
	public Request modify(@NonNull Request request) {
		String value = tokenSupplier.get();
		if (value == null || value.isEmpty()) return request;
		return request.newBuilder().header(headerName, value).build();
	}
}
