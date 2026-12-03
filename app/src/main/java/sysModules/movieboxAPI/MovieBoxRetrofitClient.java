package sysModules.movieboxAPI;

import com.squareup.moshi.Moshi;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.moshi.MoshiConverterFactory;
import sysModules.movieboxAPI.models.MovieSubjectAdapter;

/**
 * Retrofit client factory for creating MovieBox API service instances.
 * This class provides a singleton-style configuration for the Retrofit client,
 * including custom interceptors, Moshi JSON adapter, and base URL configuration.
 *
 * <p>The client is configured with:
 * <ul>
 * <li>Connect and read timeouts of 15 seconds each.</li>
 * <li>{@link CookieInterceptor} for session cookie management.</li>
 * <li>{@link MovieBoxApiInterceptor} for request signing and mock routing.</li>
 * <li>Moshi with {@link MovieSubjectAdapter} for flexible JSON parsing.</li>
 * </ul>
 *
 * <p>The base URL is set to {@code https://api6.aoneroom.com/} for all API endpoints.
 * This class is final with a private constructor to prevent instantiation,
 * as all functionality is provided through the static {@link #getApi(PreferencesManager)} method.
 *
 * @see MediaApiService
 * @see Retrofit
 * @see OkHttpClient
 * @see Moshi
 */
public final class MovieBoxRetrofitClient {
  private static final String BASE_URL = "https://api6.aoneroom.com/";

  private MovieBoxRetrofitClient() {}

  /**
   * Creates and configures a Retrofit instance for the MovieBox API.
   * This method builds an OkHttpClient with cookie and signature interceptors,
   * configures Moshi with the custom {@link MovieSubjectAdapter} for flexible
   * JSON deserialization, and returns the {@link MediaApiService} service interface.
   *
   * <p><strong>Configuration details:</strong>
   * <ul>
   * <li>Connect timeout: 15 seconds.</li>
   * <li>Read timeout: 15 seconds.</li>
   * <li>{@link CookieInterceptor} - Manages session cookies.</li>
   * <li>{@link MovieBoxApiInterceptor} - Handles request signing and mock routing.</li>
   * <li>Moshi with {@link MovieSubjectAdapter} - Supports flexible field mapping.</li>
   * </ul>
   *
   * @param prefs The PreferencesManager instance for cookie and signature configuration.
   * @return A configured {@link MediaApiService} instance for making API calls.
   * @see MediaApiService
   * @see Retrofit
   * @see OkHttpClient
   */
  public static MediaApiService getApi(PreferencesManager prefs) {
    OkHttpClient client = new OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .addInterceptor(new CookieInterceptor(prefs))
        .addInterceptor(new MovieBoxApiInterceptor(prefs))
        .build();

    Moshi moshi = new Moshi.Builder()
        .add(new MovieSubjectAdapter())
        .build();

    MoshiConverterFactory moshiConverterFactory =
        MoshiConverterFactory.create(moshi);

    Retrofit retrofit = new Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(client)
        .addConverterFactory(moshiConverterFactory)
        .build();

    return retrofit.create(MediaApiService.class);
  }
}