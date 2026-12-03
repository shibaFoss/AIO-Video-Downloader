package dataRepo.userDetails;

/**
 * Callback interface for handling session validation results. Implement this
 * interface to receive notifications when a user session is validated or
 * determined to be invalid. This is used in conjunction with
 * {@link UserAuthUtils#validateSession(String, UserAuthCallback)}
 * to perform asynchronous session validation.
 *
 * <p>The callback provides two methods: one for successful validation with
 * the validated user object, and one for invalid sessions where the user
 * cannot be authenticated or authorized.
 *
 * @see UserAuthUtils#validateSession(String, UserAuthCallback)
 * @see AppUser
 */
public interface UserAuthCallback {
  /**
   * Called when the session validation succeeds.
   *
   * @param user The validated {@link AppUser} object containing session data.
   */
  void onValid(AppUser user);

  /**
   * Called when the session validation fails, indicating that the session
   * is invalid, expired, or cannot be authenticated.
   */
  void onInvalid();

  /**
   * Called when the session could not be validated because of a transient
   * network or server error, rather than an invalid token. Implementations
   * should typically keep the stored session unchanged and not force a
   * re-login.
   */
  default void onNetworkError() {}
}