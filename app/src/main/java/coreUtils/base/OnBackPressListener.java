package coreUtils.base;

/**
 * Callback contract for fragments that want to react to the system back press
 * before their hosting activity applies its own fallback behavior.
 *
 * <p><strong>Back press flow:</strong>
 * <ol>
 * <li>System back press reaches the activity's {@code OnBackPressedDispatcher},
 *     which delegates to {@link BaseActivity#onBackButtonPress()}.</li>
 * <li>The activity looks up its displayed fragment (e.g., via
 *     {@code FragNavigator#getCurrentFragment()}) and forwards the event here,
 *     passing itself as {@code parentActivity} so the fragment can drive
 *     activity-level actions (navigation, finishing) when needed.</li>
 * <li>The fragment gets the first chance to consume the event (collapse an
 *     expanded panel, close a player, clear a selection, etc.).</li>
 * <li>Returning {@code false} leaves the decision to the activity's fallback.</li>
 * </ol></p>
 *
 * <p>{@link BaseFragment} provides a default implementation returning
 * {@code false}, so existing fragments compile without changes. Override
 * {@link #onBackPressed(BaseActivity)} only in fragments that need custom
 * handling.</p>
 *
 * @see BaseFragment#onBackPressed(BaseActivity)
 */
public interface OnBackPressListener {

  /**
   * Called when the user presses the system back button while this fragment
   * is the currently displayed one.
   *
   * @param parentActivity The hosting activity forwarding the event. Never
   *                       {@code null}. Use it when handling requires
   *                       activity scope (e.g., fragment navigation).
   * @return {@code true} if the fragment consumed the event and the activity
   * must do nothing further; {@code false} to let the activity run its
   * fallback behavior.
   */
  boolean onBackPressed(BaseActivity<?> parentActivity);
}
