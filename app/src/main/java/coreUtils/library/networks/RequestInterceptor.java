package coreUtils.library.networks;

import androidx.annotation.NonNull;

import java.io.IOException;

import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;

public interface RequestInterceptor extends Interceptor {
	
	@NonNull
	Request modify(@NonNull Request request);
	
	@NonNull
	@Override
	default Response intercept(@NonNull Chain chain) throws IOException {
		return chain.proceed(modify(chain.request()));
	}
}
