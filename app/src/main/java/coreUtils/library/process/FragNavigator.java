package coreUtils.library.process;

import androidx.annotation.IdRes;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import coreUtils.base.BaseFragment;

/**
 * A utility class for managing fragment navigation within a single container.
 * This class simplifies fragment transactions by providing a consistent API
 * for replacing fragments instantly, with optional back stack support.
 *
 * <p><strong>Core responsibilities:</strong>
 * <ul>
 * <li>Handles fragment replacement transactions with no transition animation.</li>
 * <li>Prevents redundant navigation to the currently displayed fragment.</li>
 * <li>Supports adding transactions to the back stack for back button navigation.</li>
 * <li>Provides a clean abstraction over {@link FragmentTransaction} operations.</li>
 * </ul>
 *
 * <p><strong>Usage example:</strong>
 * <pre>
 * FragNavigator navigator = new FragNavigator(getSupportFragmentManager(), R.id.container);
 * navigator.navigateTo(new HomeFragment(), true);
 * navigator.navigateTo(new SettingsFragment(), true);
 * </pre>
 *
 * <p>The navigator is typically initialized in an Activity's {@code onCreate()}
 * and reused for all fragment navigation within that Activity.
 *
 * @see FragmentManager
 * @see FragmentTransaction
 * @see BaseFragment
 */
public class FragNavigator {

  private final FragmentManager fragmentManager;
  private final @IdRes int containerId;

  /**
   * Constructs a new FragNavigator instance with the specified FragmentManager and
   * container ID. This navigator is responsible for managing fragment transactions
   * within the given container.
   *
   * @param fragmentManager The FragmentManager used to execute fragment transactions.
   *                        Must not be {@code null}.
   * @param containerId     The resource ID of the container view (e.g., FrameLayout)
   *                        where fragments will be placed.
   */
  public FragNavigator(FragmentManager fragmentManager, @IdRes int containerId) {
    this.fragmentManager = fragmentManager;
    this.containerId = containerId;
  }

  /**
   * Navigates to the specified fragment by replacing the current fragment in the
   * container. If the requested fragment is already displayed, the method returns
   * without performing any transaction. No transition animation is applied, so
   * the swap is instantaneous.
   *
   * <p><strong>Behavior details:</strong>
   * <ul>
   * <li>Checks the currently displayed fragment; if it matches the target fragment,
   *     the navigation is skipped to avoid redundant replacements.</li>
   * <li>Deliberately sets no custom animation. A fade here doubled up with the
   *     fragment's own loading state and made every tab switch feel like a stall
   *     before the new screen appeared. Each screen animates its own content
   *     instead, starting the moment it is laid out.</li>
   * <li>If {@code addToBackStack} is {@code true}, the transaction is added to the
   *     back stack using the fragment's class simple name as the tag.</li>
   * </ul>
   *
   * @param fragment       The fragment to navigate to. Must not be {@code null}.
   * @param addToBackStack If {@code true}, the transaction is added to the back
   *                       stack, allowing the user to press back to return to the
   *                       previous fragment.
   * @see FragmentTransaction#replace(int, Fragment, String)
   * @see FragmentTransaction#addToBackStack(String)
   */
  public void navigateTo(BaseFragment<?> fragment, boolean addToBackStack) {
    String tag = fragment.getClass().getSimpleName();
    Fragment currentFragment = fragmentManager.findFragmentById(containerId);
    if (currentFragment != null) {
      Class<? extends Fragment> currentFragmentClass = currentFragment.getClass();
      if (currentFragmentClass.equals(fragment.getClass())) return;
    }

    FragmentTransaction transaction = fragmentManager.beginTransaction();
    transaction.setReorderingAllowed(true);
    transaction.replace(containerId, fragment, tag);
    if (addToBackStack) {
      transaction.addToBackStack(tag);
    }

    transaction.commit();
  }

  /**
   * Returns the fragment currently displayed in the managed container, or
   * {@code null} if the container is empty (e.g., before the first
   * navigation).
   *
   * <p>This lookup is the link between an activity-level event and the active
   * fragment in the back press flow: the activity calls this to find whom to
   * forward the event to via {@link coreUtils.base.OnBackPressListener}.</p>
   *
   * @return The currently displayed {@link Fragment}, or {@code null}.
   * @see FragmentManager#findFragmentById(int)
   * @see coreUtils.base.OnBackPressListener#onBackPressed(coreUtils.base.BaseActivity)
   */
  @Nullable
  public Fragment getCurrentFragment() {
    return fragmentManager.findFragmentById(containerId);
  }
}