package dataRepo.userDetails;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import org.jetbrains.annotations.NotNull;
import org.json.JSONObject;

import java.io.IOException;

import coreUtils.library.process.LoggerUtils;
import dataRepo.dbManager.PocketBaseClient;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Utility class providing authentication and session validation methods for
 * the application's user system. This class offers static helper methods to
 * check user login status, session validity, and full authentication state
 * based on the {@link AppUser} entity.
 *
 * <p>Authentication is determined by three key factors: the user's login flag,
 * the presence of a non-empty session token, and email verification status.
 * These methods are used throughout the app to conditionally show login screens,
 * restrict access to protected content, or determine user state before performing
 * privileged operations.
 *
 * <p>This class also implements the email-based one-time-password (OTP) login
 * flow against the PocketBase <code>userDetails</code> auth collection using
 * PocketBase's native OTP endpoints:
 * <ul>
 * <li>{@code POST /api/collections/userDetails/request-otp} - sends the OTP email
 *     and returns an {@code otpId}.</li>
 * <li>{@code POST /api/collections/userDetails/auth-with-otp} - trades the OTP for
 *     a session token and the (auto-verified) auth record.</li>
 * <li>{@code POST /api/collections/userDetails/auth-refresh} - refreshes a stored
 *     session token on app launch.</li>
 * </ul>
 *
 * <p>This class is designed to be used with {@link AppUserRepo#getUser()} to
 * retrieve the current user, then pass it to the utility methods for validation.
 *
 * @see AppUser
 * @see AppUserRepo
 * @see #hasSession(AppUser)
 * @see #isAuthenticated(AppUser)
 * @see #requestOtp(String, OtpRequestCallback)
 * @see #authenticateWithOtp(String, String, UserAuthCallback)
 */
public final class UserAuthUtils extends PocketBaseClient {
  private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
  private final LoggerUtils logger = LoggerUtils.from(getClass());

  /**
   * Checks whether a user has an active session. A session is considered active
   * if the user object is not null, the user is logged in, and the session token
   * is non-null and non-empty after trimming whitespace.
   *
   * <p>This method performs a basic session validity check without verifying
   * email verification status. Use {@link #isAuthenticated(AppUser)} for a
   * full authentication check that includes email verification.
   *
   * @param user The {@link AppUser} object to check. May be null.
   * @return {@code true} if the user has a valid session token,
   * {@code false} otherwise.
   * @see #isAuthenticated(AppUser)
   * @see AppUser#isUserLoggedIn
   * @see AppUser#sessionToken
   */
  public static boolean hasSession(AppUser user) {
    if (user == null) return false;
    if (!user.isUserLoggedIn) return false;
    return user.sessionToken != null && !user.sessionToken.trim().isEmpty();
  }

  /**
   * Checks whether a user is fully authenticated. A user is considered
   * authenticated if they have a valid session via {@link #hasSession(AppUser)}
   * and their email has been verified.
   *
   * <p>This method is the recommended way to check if a user can access
   * protected content or perform privileged operations. Guest mode users
   * are not considered authenticated even if they have a session.
   *
   * @param user The {@link AppUser} object to check. May be null.
   * @return {@code true} if the user has a valid session and verified email,
   * {@code false} otherwise.
   * @see #hasSession(AppUser)
   * @see AppUser#isEmailVerified
   */
  public static boolean isAuthenticated(AppUser user) {
    return hasSession(user) && user.isEmailVerified;
  }

  @NonNull
  @Override
  protected String getCollectionName() {
    return "userDetails";
  }

  /**
   * Requests a one-time-password (OTP) for the given email address from the
   * PocketBase <code>userDetails</code> auth collection. PocketBase sends the
   * OTP email asynchronously and returns an {@code otpId} that must be passed
   * to {@link #authenticateWithOtp(String, String, UserAuthCallback)} along with
   * the code the user received.
   *
   * <p><strong>Prerequisite:</strong> a record with the given email must already
   * exist in the collection (otherwise PocketBase returns a dummy {@code otpId}
   * and never sends an email). Callers should ensure the record exists via
   * {@link AppUserRepo#resolveUserServerId(String, Runnable, Runnable)} before
   * invoking this method.
   *
   * @param email    The email address to send the OTP to. Must not be null or empty.
   * @param callback The callback invoked on the main thread with the resulting
   *                 {@code otpId} on success, or {@link OtpRequestCallback#onFailure()}
   *                 on error.
   * @see #authenticateWithOtp(String, String, UserAuthCallback)
   * @see OtpRequestCallback
   */
  public void requestOtp(@NonNull String email,
                         @NonNull OtpRequestCallback callback) {
    try {
      String url = API_ENDPOINT + "/api/collections/" + getCollectionName() + "/request-otp";
      MediaType mediaType = MediaType.parse("application/json");
      String bodyString = new JSONObject().put("email", email).toString();
      RequestBody requestBody = RequestBody.create(bodyString, mediaType);

      Request request = new Request.Builder()
          .url(url)
          .post(requestBody)
          .build();

      httpClient.newCall(request).enqueue(new Callback() {

        @Override
        public void onFailure(@NotNull Call call, @NotNull IOException error) {
          logger.error("Request OTP failed", error);
          MAIN_HANDLER.post(callback::onFailure);
        }

        @Override
        public void onResponse(@NotNull Call call,
                               @NotNull Response response) {
          try {
            if (!response.isSuccessful()) {
              logger.debug("Request OTP rejected code=" + response.code());
              MAIN_HANDLER.post(callback::onFailure);
              return;
            }

            ResponseBody body = response.body();
            if (body.contentLength() == 0) {
              MAIN_HANDLER.post(callback::onFailure);
              return;
            }

            String json = body.string();
            String otpId = new JSONObject(json).optString("otpId");
            if (otpId.isEmpty()) {
              MAIN_HANDLER.post(callback::onFailure);
              return;
            }

            MAIN_HANDLER.post(() -> callback.onSuccess(otpId));
          } catch (Exception error) {
            logger.error("Error parsing OTP response:", error);
            MAIN_HANDLER.post(callback::onFailure);
          }
        }
      });
    } catch (Exception error) {
      logger.error("Failed to build OTP request", error);
      MAIN_HANDLER.post(callback::onFailure);
    }
  }

  /**
   * Authenticates the user by exchanging the {@code otpId} (obtained from
   * {@link #requestOtp(String, OtpRequestCallback)}) and the OTP code the user
   * received by email for a fresh session token from PocketBase's
   * {@code auth-with-otp} endpoint.
   *
   * <p>On success the returned session token and record metadata (id, email,
   * verified flag) are persisted into the local {@link AppUser} via
   * {@link AppUserRepo#save(AppUser, boolean)} (local-only, no cloud PATCH), so
   * the user passes the authentication gate on subsequent app launches.
   *
   * @param otpId    The OTP id returned by {@link #requestOtp(String, OtpRequestCallback)}.
   * @param otpCode  The one-time code the user entered.
   * @param callback The callback invoked on the main thread with the updated user
   *                 on success, or {@link UserAuthCallback#onInvalid()} on failure
   *                 (invalid/expired code, rate limit, or network error).
   * @see #requestOtp(String, OtpRequestCallback)
   * @see UserAuthCallback
   */
  public void authenticateWithOtp(@NonNull String otpId,
                                  @NonNull String otpCode,
                                  @NonNull UserAuthCallback callback) {
    try {
      String url = API_ENDPOINT + "/api/collections/" + getCollectionName() + "/auth-with-otp";
      MediaType mediaType = MediaType.parse("application/json");
      String bodyString = new JSONObject()
          .put("otpId", otpId)
          .put("password", otpCode)
          .toString();
      RequestBody requestBody = RequestBody.create(bodyString, mediaType);

      Request request = new Request.Builder()
          .url(url)
          .post(requestBody)
          .build();

      httpClient.newCall(request).enqueue(new Callback() {

        @Override
        public void onFailure(@NotNull Call call, @NotNull IOException error) {
          logger.error("Auth with OTP failed", error);
          MAIN_HANDLER.post(callback::onInvalid);
        }

        @Override
        public void onResponse(@NotNull Call call,
                               @NotNull Response response) {
          try {
            if (!response.isSuccessful()) {
              logger.debug("Auth with OTP rejected code=" + response.code());
              MAIN_HANDLER.post(callback::onInvalid);
              return;
            }

            ResponseBody body = response.body();
            if (body.contentLength() == 0) {
              MAIN_HANDLER.post(callback::onInvalid);
              return;
            }

            String json = body.string();
            JSONObject object = new JSONObject(json);
            String token = object.optString("token");
            JSONObject record = object.optJSONObject("record");
            if (token.isEmpty() || record == null) {
              MAIN_HANDLER.post(callback::onInvalid);
              return;
            }

            AppUser user = AppUserRepo.getUser();
            user.sessionToken = token;
            user.isUserLoggedIn = true;
            user.isEmailVerified = record.optBoolean("verified", true);
            user.userWantedInGuestMode = false;
            user.email = record.optString("email", user.email);
            user.name = record.optString("name", user.name);
            String serverId = record.optString("id");
            if (!serverId.isEmpty()) {
              user.userServerId = serverId;
            }
            AppUserRepo.save(user, false);

            logger.debug("Authenticated via OTP for: " + user.email);
            AppUserRepo.syncWithServer();
            MAIN_HANDLER.post(() -> callback.onValid(user));
          } catch (Exception error) {
            logger.error("Error parsing auth response:", error);
            MAIN_HANDLER.post(callback::onInvalid);
          }
        }
      });
    } catch (Exception error) {
      logger.error("Failed to build OTP auth request", error);
      MAIN_HANDLER.post(callback::onInvalid);
    }
  }

  /**
   * Validates a user session token by sending an authentication refresh request
   * to the PocketBase server. This method performs an asynchronous network call
   * to verify that the provided session token is still valid and retrieves the
   * latest user record data.
   *
   * <p>If the token is valid, the user's {@link AppUser} entity is updated with
   * the new token and verification status, then persisted locally. The callback
   * is invoked with the updated user object. If the token is invalid (401/403),
   * the callback's {@link UserAuthCallback#onInvalid()} method is called. On a
   * transient network or server error, {@link UserAuthCallback#onNetworkError()}
   * is called instead so the stored session is not discarded.</p>
   *
   * <p>The refresh endpoint is {@code /api/collections/userDetails/auth-refresh}
   * with the session token provided in the Authorization header.
   *
   * @param sessionToken The session token to validate. If null or empty,
   *                     the callback is immediately invoked with invalid.
   * @param callback     The callback to receive the validation result.
   * @see UserAuthCallback
   * @see AppUser#save()
   */
  public void validateSession(String sessionToken, UserAuthCallback callback) {
    if (sessionToken == null || sessionToken.trim().isEmpty()) {
      MAIN_HANDLER.post(callback::onInvalid);
      return;
    }

    Request request = new Request.Builder()
        .url(API_ENDPOINT + "/api/collections/" + getCollectionName() + "/auth-refresh")
        .get().addHeader("Authorization", sessionToken)
        .build();

    httpClient.newCall(request).enqueue(new Callback() {

      @Override
      public void onFailure(@NotNull Call call, @NotNull IOException error) {
        MAIN_HANDLER.post(callback::onNetworkError);
      }

      @Override
      public void onResponse(@NotNull Call call,
                             @NotNull Response response) {
        try {
          if (!response.isSuccessful()) {
            int code = response.code();
            if (code == 401 || code == 403) {
              MAIN_HANDLER.post(callback::onInvalid);
            } else {
              logger.debug("Session refresh rejected code=" + code);
              MAIN_HANDLER.post(callback::onNetworkError);
            }
            return;
          }

          ResponseBody body = response.body();
          if (body.contentLength() == 0) {
            MAIN_HANDLER.post(callback::onInvalid);
            return;
          }

          String json = body.string();
          JSONObject object = new JSONObject(json);
          String token = object.optString("token");
          JSONObject record = object.optJSONObject("record");

          if (token.isEmpty() || record == null) {
            MAIN_HANDLER.post(callback::onInvalid);
            return;
          }

          AppUser user = AppUserRepo.getUser();
          user.isUserLoggedIn = true;
          user.sessionToken = token;
          user.isEmailVerified = record.optBoolean("verified", false);
          user.userWantedInGuestMode = false;
          user.save();
          MAIN_HANDLER.post(() -> callback.onValid(user));
        } catch (Exception error) {
          logger.error("Error validating session:", error);
          MAIN_HANDLER.post(callback::onInvalid);
        }
      }
    });
  }

  /**
   * Callback interface for the email-OTP request flow. Implement this interface
   * to receive the {@code otpId} needed to authenticate via
   * {@link UserAuthUtils#authenticateWithOtp(String, String, UserAuthCallback)},
   * or a failure notification when the OTP could not be sent.
   *
   * @see UserAuthUtils#requestOtp(String, OtpRequestCallback)
   */
  public interface OtpRequestCallback {
    /**
     * Called when the OTP request succeeded.
     *
     * @param otpId The {@code otpId} returned by the server, used together with
     *              the user-entered code to authenticate.
     */
    void onSuccess(String otpId);

    /**
     * Called when the OTP request failed (network error or server rejection).
     */
    void onFailure();
  }
}