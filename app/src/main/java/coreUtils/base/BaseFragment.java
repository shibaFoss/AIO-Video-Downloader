package coreUtils.base;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.viewbinding.ViewBinding;

/**
 * Abstract base fragment that provides common functionality for all app
 * screens, including view binding integration, safe context access, back press
 * handling, and lifecycle-aware cleanup. The type parameter {@code VB}
 * represents the specific view binding class generated for each fragment's
 * layout.
 *
 * <p><strong>Core responsibilities:</strong>
 * <ul>
 * <li>Manages a type-safe view binding instance for the fragment's layout.</li>
 * <li>Caches the host context and {@link BaseApplication} reference on attach.</li>
 * <li>Clears context and binding references on detach to prevent leaks.</li>
 * <li>Routes back press events through {@link OnBackPressListener}.</li>
 * <li>Provides null-safe accessors for arguments and binding.</li>
 * </ul>
 *
 * <p><strong>Subclass requirements:</strong>
 * Subclasses must implement {@link #inflateBinding(LayoutInflater, ViewGroup)}
 * to supply their layout binding and {@link #onLoadedLayout()} for post-inflation
 * initialization.
 *
 * @param <VB> The view binding type generated for a specific layout resource.
 * @see Fragment
 * @see ViewBinding
 * @see OnBackPressListener
 */
public abstract class BaseFragment<VB extends ViewBinding>
    extends Fragment implements OnBackPressListener {

  protected BaseApplication application;
  protected Context context;
  protected VB binding;

  /**
   * Inflates the fragment's layout using view binding and returns the generated
   * binding instance. Subclasses must implement this to provide the type-safe
   * binding for their layout, typically via the generated {@code inflate()} method.
   *
   * @param inflater  The inflater used to create the view hierarchy.
   * @param container The parent view, or {@code null} if none.
   * @return The binding instance for this fragment's layout.
   */
  protected abstract VB inflateBinding(LayoutInflater inflater, ViewGroup container);

  /**
   * Performs post-layout initialization after the view hierarchy has been
   * created and bound. Subclasses must implement this to configure views, attach
   * listeners, and load data once the binding is available.
   */
  protected abstract void onLoadedLayout();

  /**
   * Called when the fragment is attached to its host context. Caches the context
   * reference and resolves the {@link BaseApplication} instance from the
   * application context when it matches the expected type.
   *
   * @param context The context to which the fragment is now attached.
   */
  @Override
  public void onAttach(@NonNull Context context) {
    super.onAttach(context);
    this.context = context;
    Context applicationContext = context.getApplicationContext();
    if (applicationContext instanceof BaseApplication) {
      application = (BaseApplication) applicationContext;
    }
  }

  /**
   * Creates and returns the fragment's view hierarchy using view binding.
   * Inflates the binding via {@link #inflateBinding(LayoutInflater, ViewGroup)}
   * and returns its root view for the fragment framework to display.
   *
   * @param inflater           The inflater used to create the view hierarchy.
   * @param container          The parent view, or {@code null} if none.
   * @param savedInstanceState Previously saved state, or {@code null}.
   * @return The root view of the inflated binding.
   */
  @Nullable
  @Override
  public View onCreateView(@NonNull LayoutInflater inflater,
                           @Nullable ViewGroup container,
                           @Nullable Bundle savedInstanceState) {
    binding = inflateBinding(inflater, container);
    return binding.getRoot();
  }

  /**
   * Called immediately after the view hierarchy has been created. Delegates to
   * {@link #onLoadedLayout()} so subclasses can initialize views, bind data, and
   * attach listeners once the binding is available.
   *
   * @param view               The newly created root view.
   * @param savedInstanceState Previously saved state, or {@code null}.
   */
  @Override
  public void onViewCreated(@NonNull View view,
                            @Nullable Bundle savedInstanceState) {
    super.onViewCreated(view, savedInstanceState);
    onLoadedLayout();
  }
  /**
   * Called when the fragment is detached from its host activity. Releases the
   * context and binding references to avoid memory leaks, then delegates to the
   * superclass implementation. After this call, {@link #getBinding()} returns
   * {@code null}.
   *
   * @see #isFragmentAlive()
   * @see #getBinding()
   */
  @Override
  public void onDetach() {
    super.onDetach();
    context = null;
    binding = null;
  }

  /**
   * Handles a back press event forwarded from the parent activity. Return
   * {@code true} to consume the event and prevent the activity from processing
   * it further, or {@code false} to let it propagate. The base implementation
   * always returns {@code false}.
   *
   * @param parentActivity The host {@link BaseActivity} dispatching the event.
   * @return {@code true} if the fragment consumed the back press; {@code false}
   * otherwise.
   */
  @Override
  public boolean onBackPressed(BaseActivity<?> parentActivity) {
    return false;
  }

  /**
   * Returns the view binding instance for this fragment's layout, or {@code null}
   * if the view has not yet been created or has already been destroyed. Guard
   * access with {@link #isFragmentAlive()} in asynchronous callbacks.
   *
   * @return The current {@link ViewBinding} instance, or {@code null}.
   * @see #onDetach()
   */
  public VB getBinding() {
    return binding;
  }

  /**
   * Returns the arguments bundle supplied to this fragment, or {@code null} if
   * none were set. A nullability-explicit wrapper around {@link #getArguments()}.
   *
   * @return The arguments {@link Bundle}, or {@code null}.
   * @see #getArguments()
   */
  @Nullable
  protected Bundle getArgumentsSafe() {
    return getArguments();
  }

  /**
   * Determines whether this fragment is currently in a valid, attached state
   * suitable for interacting with its host activity and views. This guard method
   * consolidates the three most common lifecycle checks into a single call,
   * preventing {@link IllegalStateException} or {@link NullPointerException}
   * when performing operations that require an attached fragment.
   *
   * @return {@code true} if the fragment is added, attached to a non-null activity,
   * and not detached; {@code false} otherwise.
   * @see #isAdded()
   * @see #getActivity()
   * @see #isDetached()
   * @see #requireSafeContext()
   */
  protected boolean isFragmentAlive() {
    return isAdded() && getActivity() != null && !isDetached();
  }

  /**
   * Returns a non-null {@link Context} guaranteed to be associated with a valid
   * host activity, or throws an exception if the fragment is not currently
   * attached. This method is a thin convenience wrapper around
   * {@link #requireContext()}, providing a single, consistently named entry
   * point for obtaining a safe context within subclasses of this fragment.
   *
   * @return A non-null {@link Context} associated with the fragment's host.
   * @throws IllegalStateException if the fragment is not currently attached to
   *                               a context.
   * @see #requireContext()
   * @see #isFragmentAlive()
   */
  protected Context requireSafeContext() {
    return requireContext();
  }

  /**
   * Returns the {@link BaseApplication} instance associated with this fragment's
   * host process. This method exposes the application object through a
   * type-safe accessor, avoiding repeated casts from
   * {@link Context#getApplicationContext()} in subclasses.
   *
   * @return The application instance as {@link BaseApplication}, or {@code null}
   * if the field has not yet been initialized.
   * @see BaseApplication
   */
  protected BaseApplication getApp() {
    return application;
  }
}
