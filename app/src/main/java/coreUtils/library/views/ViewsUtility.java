package coreUtils.library.views;

import static androidx.core.content.ContextCompat.getColor;

import android.app.Activity;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.media.MediaMetadataRetriever;
import android.view.DisplayCutout;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.IdRes;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;

import com.bumptech.glide.Glide;
import com.nextgen.R;

import org.jetbrains.annotations.NotNull;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.function.Consumer;

import coreUtils.base.BaseApplication;
import coreUtils.library.process.LoggerUtils;
import coreUtils.library.process.ThreadTask;
import coreUtils.library.storage.FileStorageUtility;
import coreUtils.library.strings.StringHelper;

public class ViewsUtility {
  private static final LoggerUtils logger = LoggerUtils.from(TextViewsUtils.class);

  private ViewsUtility() {}

  /**
   * Hides a view by setting its visibility to GONE without animation.
   * <p>
   * This convenience method immediately hides the target view without any fade effect.
   * The view will no longer occupy any space in the layout. This is the simplest
   * way to hide a view when animation is not required.
   * </p>
   *
   * @param targetView the view to hide (does nothing if null)
   */
  public static void hideView(View targetView) {
    hideView(targetView, View.GONE, false, 500);
  }

  /**
   * Hides a view with optional fade-out animation and custom duration.
   * <p>
   * This method hides the view by setting its visibility to GO. If animation is enabled,
   * the view fades out over the specified duration before being hidden. The animation
   * timeout determines how long the fade effect takes. Any existing animation on the
   * target view is canceled before starting a new one.
   * </p>
   *
   * @param targetView    the view to hide (does nothing if null)
   * @param shouldAnimate true to fade out the view, false to hide instantly
   * @param animTimeout   the duration of the fade animation in milliseconds
   */
  public static void hideView(View targetView, boolean shouldAnimate,
                              long animTimeout) {
    hideView(targetView, View.GONE, shouldAnimate, animTimeout);
  }

  /**
   * Shows a view instantly without animation.
   * <p>
   * This convenience method immediately makes the target view visible without any
   * fade effect. The view will reappear in its original position in the layout
   * and occupy space as defined by its layout parameters.
   * </p>
   *
   * @param targetView the view to show (does nothing if null)
   */
  public static void showView(View targetView) {
    showView(targetView, false, 500);
  }

  /**
   * Hides a view with configurable target visibility and optional fade-out animation.
   * <p>
   * This method allows specifying the final visibility state (e.g., GONE or INVISIBLE).
   * If animation is enabled, the view fades out over the specified duration before
   * having its visibility changed. The original alpha value is restored after the
   * animation completes to ensure the view is fully opaque if shown again later.
   * </p>
   *
   * @param targetView    the view to hide (does nothing if null or already hidden)
   * @param visibility    the target visibility (View.GONE or View.INVISIBLE)
   * @param shouldAnimate true to fade out the view, false to hide instantly
   * @param animTimeout   the duration of the fade animation in milliseconds
   */
  public static void hideView(View targetView, int visibility,
                              boolean shouldAnimate, long animTimeout) {
    if (targetView == null) return;
    if (targetView.getVisibility() != View.VISIBLE) return;

    targetView.animate().cancel();
    if (shouldAnimate) {
      targetView.animate()
          .alpha(0f)
          .setDuration(animTimeout)
          .withEndAction(() -> {
            targetView.setVisibility(visibility);
            targetView.setAlpha(1f);
          })
          .start();
    } else {
      targetView.setVisibility(visibility);
    }
  }

  /**
   * Shows a view with optional fade-in animation.
   * <p>
   * This method displays a hidden view. If animation is enabled, the view fades in
   * over the specified duration. The view is first made visible with alpha 0,
   * then animated to full opacity. Any existing animation on the target view is
   * canceled before starting the new animation.
   * </p>
   *
   * @param targetView    the view to show (does nothing if null or already visible)
   * @param shouldAnimate true to fade in the view, false to show instantly
   * @param animTimeout   the duration of the fade animation in milliseconds
   */
  public static void showView(View targetView, boolean shouldAnimate,
                              long animTimeout) {
    if (targetView == null) return;
    if (targetView.getVisibility() == View.VISIBLE) return;
    targetView.animate().cancel();

    if (shouldAnimate) {
      targetView.setAlpha(0f);
      targetView.setVisibility(View.VISIBLE);

      targetView.animate()
          .alpha(1f)
          .setDuration(animTimeout)
          .start();
    } else {
      targetView.setVisibility(View.VISIBLE);
    }
  }

  /**
   * Recursively clears background drawables and image bitmaps from a view
   * hierarchy to help prevent memory leaks. This method is useful when detaching
   * views or when an activity is being destroyed to free up resources that may
   * otherwise be held by background references.
   *
   * <p>For each view in the hierarchy, the method clears the background drawable.
   * For ImageView instances, the image bitmap is set to null. For ViewGroup
   * instances (excluding AdapterView), it recursively processes all children
   * and removes them to release references.
   *
   * <p>Exceptions during the unbinding process are caught and logged without
   * interrupting the cleanup of the remaining view hierarchy.
   *
   * @param view The root view of the hierarchy to clear. May be null.
   */
  public static void unbindDrawables(@Nullable View view) {
    try {
      if (view == null) {
        return;
      }

      Drawable background = view.getBackground();
      if (background != null) {
        background.setCallback(null);
      }

      if (view instanceof ImageView) {
        ((ImageView) view).setImageBitmap(null);
      } else if (view instanceof ViewGroup viewGroup) {

        for (int index = 0; index < viewGroup.getChildCount(); index++) {
          unbindDrawables(viewGroup.getChildAt(index));
        }

        if (!(viewGroup instanceof AdapterView)) {
          viewGroup.removeAllViews();
        }
      }
    } catch (Exception error) {
      logger.error(error);
    }
  }

  /**
   * Assigns a single click listener to multiple views by their resource IDs
   * within the given activity. This method finds each view by ID using
   * {@link Activity#findViewById(int)} and sets the provided listener. The
   * method returns silently if the activity or the IDs array is null.
   *
   * @param clickListener The click listener to assign to all specified views.
   * @param activity      The activity hosting the views.
   * @param ids           Variable number of view resource IDs.
   */
  public static void setViewOnClickListener(
      @Nullable View.OnClickListener clickListener,
      @Nullable Activity activity,
      @IdRes int... ids
  ) {
    if (activity == null || ids == null) {
      return;
    }

    for (int id : ids) {
      View view = activity.findViewById(id);

      if (view != null) {
        view.setOnClickListener(clickListener);
      }
    }
  }

  /**
   * Assigns a single click listener to multiple views by their resource IDs
   * within the given parent layout. This method finds each view by ID using
   * {@link View#findViewById(int)} and sets the provided listener. The method
   * returns silently if the layout or the IDs array is null.
   *
   * @param onClickListener The click listener to assign to all specified views.
   * @param layout          The parent layout containing the target views.
   * @param ids             Variable number of view resource IDs.
   */
  public static void setViewOnClickListener(
      @Nullable View.OnClickListener onClickListener,
      @Nullable View layout,
      @IdRes int... ids
  ) {
    if (layout == null || ids == null) {
      return;
    }

    for (int id : ids) {
      View view = layout.findViewById(id);

      if (view != null) {
        view.setOnClickListener(onClickListener);
      }
    }
  }

  /**
   * Applies an infinite clockwise rotation animation to the target view using
   * a predefined animation resource. The animation is loaded from the app's
   * animation resources and started on the specified view. If the activity or
   * view is null, the method returns silently.
   *
   * @param activity The activity context used to load the animation resource.
   * @param view     The view to animate. Must not be null for the animation to start.
   * @see R.anim#anim_rotate_clockwise
   */
  public static void animateInfiniteRotation(
      @Nullable Activity activity,
      @Nullable View view) {
    if (activity == null || view == null) {
      return;
    }

    Animation animation = AnimationUtils.loadAnimation(
        activity,
        R.anim.anim_rotate_clockwise
    );

    view.startAnimation(animation);
  }

  /**
   * Shows the soft input keyboard for the specified view using the provided
   * activity context. This method requests focus for the view and schedules
   * the keyboard to appear using the activity's input method service.
   *
   * @param activity    The activity context used to obtain the input method service.
   * @param focusedView The view that should receive keyboard input. May be null.
   */
  public static void showOnScreenKeyboard(@Nullable Activity activity,
                                          @Nullable View focusedView) {
    if (activity == null || focusedView == null) return;
    focusedView.requestFocus();
    focusedView.post(() -> {
      WindowInsetsController controller =
          focusedView.getWindowInsetsController();
      if (controller != null) controller.show(WindowInsets.Type.ime());
    });
  }

  /**
   * Hides the soft input keyboard from the screen using the provided activity
   * context. This method attempts to hide the keyboard for the specified view
   * using the activity's input method service and the view's window token.
   *
   * @param activity    The activity context used to obtain the input method service.
   * @param focusedView The view associated with the window token for hiding the
   *                    keyboard. May be null.
   */
  public static void hideOnScreenKeyboard(
      @Nullable Activity activity,
      @Nullable View focusedView) {
    if (activity == null || focusedView == null) {
      return;
    }

    InputMethodManager inputMethodManager =
        (InputMethodManager) activity.getSystemService(
            Context.INPUT_METHOD_SERVICE
        );

    if (inputMethodManager != null) {
      inputMethodManager.hideSoftInputFromWindow(
          focusedView.getWindowToken(),
          0
      );
    }
  }

  /**
   * Checks whether the given Unicode script is Latin. This method is a convenience
   * wrapper for comparing a {@link Character.UnicodeScript} instance with the
   * Latin script constant.
   *
   * <p>This is used internally for text normalization and script detection
   * in mixed-script text processing.
   *
   * @param script The Unicode script to check. May be null.
   * @return {@code true} if the script is Latin, {@code false} otherwise.
   */
  private static boolean isLatin(@Nullable Character.UnicodeScript script) {
    return script == Character.UnicodeScript.LATIN;
  }

  /**
   * Applies the application's primary color as a tint to the provided drawable.
   * This method retrieves {@code R.color.style_color_primary} and applies it as
   * a tint using {@link DrawableCompat#setTint(Drawable, int)}. If the drawable
   * is null, the method returns silently.
   *
   * <p>This is useful for theming icons, vector drawables, and other assets
   * to match the app's primary color scheme.
   *
   * @param targetDrawable The drawable to tint. May be null.
   * @see #tintDrawableWithSecondaryColor(Drawable)
   */
  public static void tintDrawableWithPrimaryColor(@Nullable Drawable targetDrawable) {
    if (targetDrawable == null) return;
    int tintColor = getColor(BaseApplication.getInstance(), R.color.color_primary);
    DrawableCompat.setTint(targetDrawable, tintColor);
  }

  /**
   * Applies the application's secondary color as a tint to the provided drawable.
   * This method retrieves {@code R.color.style_color_secondary} and applies it as
   * a tint using {@link DrawableCompat#setTint(Drawable, int)}. If the drawable
   * is null, the method returns silently.
   *
   * <p>This is useful for theming icons, vector drawables, and other assets
   * to match the app's secondary color scheme.
   *
   * @param targetDrawable The drawable to tint. May be null.
   * @see #tintDrawableWithPrimaryColor(Drawable)
   */
  public static void tintDrawableWithSecondaryColor(@Nullable Drawable targetDrawable) {
    if (targetDrawable == null) return;
    int tintColor = getColor(BaseApplication.getInstance(), R.color.color_secondary);
    DrawableCompat.setTint(targetDrawable, tintColor);
  }

  /**
   * Applies a tint color to a drawable using a color resource ID. This method
   * retrieves the color from the application context and applies it as a tint
   * to the provided drawable using {@link DrawableCompat#setTint(Drawable, int)}.
   *
   * <p>If the drawable is null, the method returns silently without making any
   * changes. The tint is applied directly to the drawable instance, which is
   * useful for theming icons and vector drawables at runtime.
   *
   * @param targetDrawable The drawable to tint. May be null.
   * @param colorResId     The color resource ID to use for the tint (e.g., R.color.primary).
   * @see DrawableCompat#setTint(Drawable, int)
   */
  public static void tintDrawableWithProvidedColor(
      @Nullable Drawable targetDrawable,
      int colorResId
  ) {
    if (targetDrawable == null) return;
    int tintColor = getColor(BaseApplication.getInstance(), colorResId);
    DrawableCompat.setTint(targetDrawable, tintColor);
  }

  /**
   * Determines whether the soft input keyboard is currently visible on the screen.
   * This method calculates the visible display frame of the root view and compares
   * it to the total screen height. A difference greater than 100 pixels typically
   * indicates that the keyboard is displayed.
   *
   * <p>This method is useful for adjusting UI layout when the keyboard appears
   * and disappears, such as scrolling to keep input fields visible.
   *
   * @param activity The activity context used to obtain the root view.
   * @return {@code true} if the keyboard is visible, {@code false} otherwise.
   */
  public static boolean isOnScreenKeyboardVisible(@Nullable Activity activity) {
    if (activity == null) return false;

    View rootView = activity.findViewById(android.R.id.content);
    if (rootView == null) return false;

    Rect rect = new Rect();
    rootView.getWindowVisibleDisplayFrame(rect);

    int screenHeight = rootView.getRootView().getHeight();
    int keypadHeight = screenHeight - rect.bottom;

    return keypadHeight > 100;
  }

  /**
   * Toggles the visibility of a target view with optional fade animation.
   * When animated, the view fades out (alpha 1 → 0) when becoming hidden,
   * and fades in (alpha 0 → 1) when becoming visible. The animation duration
   * is controlled by the {@code animTimeout} parameter.
   *
   * <p>When animation is disabled, the visibility is toggled immediately
   * between {@link View#VISIBLE} and {@link View#GONE} without any visual
   * transition.
   *
   * @param targetView    The view whose visibility will be toggled.
   * @param shouldAnimate If true, a fade animation is applied during the toggle.
   * @param animTimeout   The duration of the fade animation in milliseconds.
   */
  public static void toggleViewVisibility(
      View targetView, boolean shouldAnimate, long animTimeout) {
    if (targetView == null) return;

    if (shouldAnimate) {
      if (targetView.getVisibility() == View.VISIBLE) {

        targetView.animate()
            .alpha(0f)
            .setDuration(animTimeout)
            .withEndAction(() ->
                targetView.setVisibility(View.GONE)
            );

      } else {

        targetView.setAlpha(0f);
        targetView.setVisibility(View.VISIBLE);

        targetView.animate()
            .alpha(1f)
            .setDuration(animTimeout);
      }

    } else {
      targetView.setVisibility(
          targetView.getVisibility() == View.VISIBLE
              ? View.GONE
              : View.VISIBLE
      );
    }
  }

  /**
   * Toggles the visibility of a target view without animation using a default
   * timeout value of 300ms (ignored when animation is disabled). This method
   * is a convenience wrapper around {@link #toggleViewVisibility(View, boolean, long)}.
   *
   * @param targetView The view whose visibility will be toggled.
   */
  public static void toggleViewVisibility(View targetView) {
    toggleViewVisibility(targetView, false, 300);
  }

  /**
   * Toggles the visibility of a target view with the specified animation
   * setting and a default timeout of 300ms. This method is a convenience
   * wrapper around {@link #toggleViewVisibility(View, boolean, long)}.
   *
   * @param targetView    The view whose visibility will be toggled.
   * @param shouldAnimate If true, a fade animation is applied during the toggle.
   */
  public static void toggleViewVisibility(View targetView, boolean shouldAnimate) {
    toggleViewVisibility(targetView, shouldAnimate, 300);
  }

  public static int getTopCutoutHeight(@Nullable Activity activity) {
    if (activity == null) return 0;

    WindowInsets windowInsets = activity.getWindow()
        .getDecorView()
        .getRootWindowInsets();

    if (windowInsets == null ||
        windowInsets.getDisplayCutout() == null) {
      return 0;
    }

    return windowInsets.getDisplayCutout().getSafeInsetTop();
  }

  /**
   * Sets the top margin of a view to accommodate the display cutout (notch) height.
   * This method retrieves the cutout height using {@link #getTopCutoutHeight(Activity)}
   * and applies it as the top margin of the specified view. This is useful for
   * positioning content below the status bar area when the app is displayed
   * edge-to-edge with a notch.
   *
   * <p>If the view or activity is null, or if the view's layout parameters are
   * not of type {@link ViewGroup.MarginLayoutParams}, the method returns silently.
   *
   * @param view     The view whose top margin should be adjusted. May be null.
   * @param activity The activity context used to retrieve the cutout height.
   * @see #getTopCutoutHeight(Activity)
   */
  public static void setTopMarginWithCutout(
      @Nullable View view, @Nullable Activity activity
  ) {
    if (view == null || activity == null) return;

    ViewGroup.LayoutParams params = view.getLayoutParams();
    if (!(params instanceof ViewGroup.MarginLayoutParams layoutParams)) return;

    layoutParams.topMargin = getTopCutoutHeight(activity);
    view.setLayoutParams(layoutParams);
  }

  /**
   * Measures a view to determine its width and height without being constrained
   * by its parent layout. This method uses {@link View#measure(int, int)} with
   * {@link View.MeasureSpec#UNSPECIFIED} to allow the view to report its natural
   * size. The measured dimensions are returned as an integer array.
   *
   * <p>This is useful for calculating the size of a view before it is laid out,
   * such as for animations or custom layout calculations.
   *
   * @param view The view to measure. May be null.
   * @return An array containing [measuredWidth, measuredHeight], or [0, 0] if
   * the view is null.
   */
  public static int[] measureViewSize(View view) {
    if (view == null) return new int[]{0, 0};

    view.measure(
        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
    );

    return new int[]{
        view.getMeasuredWidth(),
        view.getMeasuredHeight()
    };
  }

  /**
   * Animates the visibility of a target view by smoothly fading it in or out
   * over the specified duration. The view's visibility is set to the target
   * state before the animation starts (for fading in) or after it ends (for
   * fading out) to prevent layout flickering.
   *
   * <p>When fading in, the view is made visible at the start of the animation
   * so the alpha transition is visible. When fading out, the view remains
   * visible during the animation and is set to the target visibility (usually
   * GONE or INVISIBLE) after the animation completes.
   *
   * @param targetView The view to animate. May be null.
   * @param visibility The target visibility state (VISIBLE, GONE, or INVISIBLE).
   * @param duration   The duration of the fade animation in milliseconds.
   */
  public static void animateViewVisibility(
      View targetView, int visibility, int duration
  ) {
    if (targetView == null) return;

    float alpha = visibility == View.VISIBLE ? 1f : 0f;

    targetView.animate()
        .alpha(alpha)
        .setDuration(duration)
        .withStartAction(() -> {
          if (visibility == View.VISIBLE) {
            targetView.setVisibility(View.VISIBLE);
          }
        })
        .withEndAction(() -> {
          if (visibility != View.VISIBLE) {
            targetView.setVisibility(visibility);
          }
        });
  }

  /**
   * Applies an infinite pulsing animation to the target view by alternating
   * its alpha value between 0 and 1. The animation runs continuously with a
   * duration of 500ms per cycle and reverses direction (fade in → fade out → fade in).
   *
   * <p>This is useful for drawing attention to a view, such as a loading indicator
   * or a call-to-action button. The animation is only applied if no animation
   * is currently running on the view.
   *
   * @param targetView The view to animate. May be null.
   */
  public static void animateFadInOutAnim(@Nullable View targetView) {
    if (targetView == null) return;
    Animation current = targetView.getAnimation();
    if (current != null && !current.hasEnded()) return;

    AlphaAnimation anim = new AlphaAnimation(0f, 1f);
    anim.setDuration(500);
    anim.setRepeatCount(Animation.INFINITE);
    anim.setRepeatMode(Animation.REVERSE);

    targetView.startAnimation(anim);
  }

  /**
   * Stops and clears any running animation on the target view. This method
   * calls {@link View#clearAnimation()} on the provided view, immediately
   * stopping any ongoing animation and resetting the view's state.
   *
   * <p>This is useful for preventing multiple overlapping animations or for
   * cleaning up animations when a view is no longer visible.
   *
   * @param view The view whose animation should be cleared. May be null.
   */
  public static void closeAnyAnimation(@Nullable View view) {
    if (view != null) {
      view.clearAnimation();
    }
  }

  /**
   * Applies a fade-out animation to the target view, reducing its alpha from
   * 1.0 to 0.0 over the specified duration. The view remains in its final
   * (invisible) state after the animation completes via {@code setFillAfter(true)}.
   * An optional callback can be executed when the animation ends.
   *
   * @param view           The view to animate. May be null.
   * @param duration       The duration of the fade-out animation in milliseconds.
   * @param onAnimationEnd Optional callback to run when the animation completes.
   */
  public static void fadeOutView(
      @Nullable View view, long duration,
      @Nullable Runnable onAnimationEnd) {
    if (view == null) return;

    AlphaAnimation fadeOut = new AlphaAnimation(1.0f, 0.0f);
    fadeOut.setDuration(duration);
    fadeOut.setFillAfter(true);

    fadeOut.setAnimationListener(new Animation.AnimationListener() {
      @Override
      public void onAnimationStart(Animation animation) {}

      @Override
      public void onAnimationEnd(Animation animation) {
        if (onAnimationEnd != null) {
          onAnimationEnd.run();
        }
      }

      @Override
      public void onAnimationRepeat(Animation animation) {}
    });

    view.startAnimation(fadeOut);
  }

  /**
   * Fades out the target view over a default duration of 300 milliseconds,
   * executing the provided callback when the animation completes. This method
   * is a convenience wrapper around {@link #fadeOutView(View, long, Runnable)}.
   *
   * @param view           The view to animate. May be null.
   * @param onAnimationEnd Optional callback to run when the animation completes.
   */
  public static void fadeOutView(@Nullable View view,
                                 @Nullable Runnable onAnimationEnd) {
    fadeOutView(view, 300L, onAnimationEnd);
  }

  /**
   * Fades out the target view over a default duration of 300 milliseconds
   * without any completion callback. This method is a convenience wrapper
   * around {@link #fadeOutView(View, long, Runnable)}.
   *
   * @param view The view to animate. May be null.
   */
  public static void fadeOutView(@Nullable View view) {
    fadeOutView(view, 300L, null);
  }

  /**
   * Loads a thumbnail image from a URL into an ImageView with automatic rotation
   * correction for portrait-oriented images. This method executes the network
   * request on a background thread using {@link ThreadTask} and processes the
   * bitmap before displaying it via Glide on the main thread.
   *
   * <p>If the downloaded image has a portrait aspect ratio (height > width),
   * it is rotated by 90 degrees to ensure proper display orientation. Placeholder
   * images are displayed when loading fails or the URL is invalid.
   *
   * <p>Network timeouts are set to 5 seconds for both connect and read operations
   * to prevent hanging. All network resources are properly released in the finally
   * block, including input stream and HTTP connection.
   *
   * @param thumbnailUrl          The URL of the thumbnail image to load.
   * @param targetImageView       The ImageView to display the loaded thumbnail.
   * @param placeHolderDrawableId Optional drawable resource ID to show on error or while loading.
   * @param onDoneListener        Optional callback invoked when loading completes or fails.
   * @see ThreadTask
   * @see Glide
   * @see #rotateBitmap(Bitmap, float)
   */
  public static void loadThumbnailFromUrl(
      @NotNull String thumbnailUrl,
      @NotNull ImageView targetImageView,
      @Nullable Integer placeHolderDrawableId,
      @Nullable OnDoneListener onDoneListener
  ) {
    if (thumbnailUrl.isEmpty()) return;
    ThreadTask.executeInBackground(() -> {
      InputStream input = null;
      HttpURLConnection connection = null;

      try {
        URL url = new URL(thumbnailUrl);
        connection = (HttpURLConnection) url.openConnection();
        connection.setDoInput(true);
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(5000);
        connection.connect();
        input = connection.getInputStream();

        Bitmap bitmap = BitmapFactory.decodeStream(input);
        if (bitmap == null) return;

        boolean isPortrait = bitmap.getHeight() > bitmap.getWidth();

        Bitmap rotatedBitmap = isPortrait
            ? rotateBitmap(bitmap, 90f)
            : bitmap;

        ThreadTask.executeOnMainThread(() ->
            targetImageView.post(() -> {
                  Glide.with(targetImageView.getContext())
                      .load(rotatedBitmap)
                      .into(targetImageView);
                  if (onDoneListener != null) {
                    onDoneListener.onDone();
                  }
                }
            )
        );
      } catch (Exception error) {
        logger.error(error);
        ThreadTask.executeOnMainThread(() ->
            targetImageView.post(() -> {
              if (placeHolderDrawableId != null) {
                targetImageView.setImageResource(placeHolderDrawableId);
              }

              if (onDoneListener != null) {
                onDoneListener.onDone();
              }
            }));
      } finally {
        try {
          if (input != null) {
            input.close();
          }
        } catch (Exception error) {
          logger.error(error);
        }

        if (connection != null) {
          connection.disconnect();
        }
      }
    });
  }

  /**
   * Rotates a bitmap by the specified angle in degrees. This method creates a new
   * bitmap with the rotation applied using a transformation matrix. The original
   * bitmap is recycled to free memory if a new bitmap is created.
   *
   * <p>If the input bitmap is already recycled, it is returned without modification.
   * The rotation is performed around the center of the bitmap using the
   * {@link Matrix#postRotate(float)} method. The resulting bitmap may have different
   * dimensions depending on the rotation angle.
   *
   * @param bitmap The bitmap to rotate. Must not be null and should not be recycled.
   * @param angle  The rotation angle in degrees (clockwise).
   * @return The rotated bitmap. If a new bitmap is created, the original is recycled.
   * If the bitmap is already recycled, the original is returned.
   * @see Matrix#postRotate(float)
   * @see Bitmap#createBitmap(Bitmap, int, int, int, int, Matrix, boolean)
   */
  public static Bitmap rotateBitmap(@NotNull Bitmap bitmap, float angle) {
    if (bitmap.isRecycled()) return bitmap;

    Matrix matrix = new Matrix();
    matrix.postRotate(angle);

    Bitmap rotatedBitmap = Bitmap.createBitmap(bitmap, 0, 0,
        bitmap.getWidth(), bitmap.getHeight(), matrix, true);

    if (rotatedBitmap != bitmap &&
        !bitmap.isRecycled()) {
      bitmap.recycle();
    }

    return rotatedBitmap;
  }

  /**
   * Extracts a thumbnail image from a file based on its type. This method supports
   * audio files (album art), image files (scaled bitmap), APK files (app icon),
   * and video files (frame capture via MediaMetadataRetriever). For each file type,
   * the appropriate extraction method is used to obtain a thumbnail.
   *
   * <p>Audio files use {@link #extractAudioAlbumArt(File)} to extract embedded
   * album art. Image files are decoded and scaled to the required width. APK
   * files use PackageManager to load the app icon. Video files capture a frame
   * at 5 seconds into the video. A fallback thumbnail URL can be provided for
   * unsupported file types or when extraction fails.
   *
   * <p>All extracted bitmaps are scaled to the specified width while maintaining
   * aspect ratio.
   *
   * @param targetFile         The file to extract a thumbnail from. Must not be null.
   * @param fallbackThumbUrl   Optional URL to download a fallback thumbnail if extraction fails.
   * @param requiredThumbWidth The desired width of the thumbnail in pixels.
   * @return The extracted and scaled bitmap, or {@code null} if extraction fails.
   * @see #extractAudioAlbumArt(File)
   * @see #getBitmapFromFile(File)
   * @see #loadApkIcon(File, ImageView, Drawable, Consumer)
   * @see MediaMetadataRetriever
   */
  @Nullable
  public static Bitmap getThumbnailFromFile(
      @NotNull File targetFile,
      @Nullable String fallbackThumbUrl,
      int requiredThumbWidth
  ) {
    if (!targetFile.exists() || !targetFile.isFile()) return null;
    try {
      if (FileStorageUtility.isAudioByName(targetFile.getName())) {
        Bitmap bitmap = extractAudioAlbumArt(targetFile);
        if (bitmap != null) return bitmap;

      } else if (FileStorageUtility.isImageByName(targetFile.getName())) {
        Bitmap bitmap = getBitmapFromFile(targetFile);
        if (bitmap != null) return scaleBitmap(bitmap, requiredThumbWidth);

      } else if (targetFile.getName().toLowerCase(Locale.ROOT).endsWith(".apk")) {
        final Bitmap[] apkBitmap = new Bitmap[1];
        loadApkIcon(targetFile, null, null, bitmap -> apkBitmap[0] = bitmap);
        if (apkBitmap[0] != null) return apkBitmap[0];
      }

      Bitmap originalBitmap = null;

      if (fallbackThumbUrl != null && !fallbackThumbUrl.isEmpty()) {
        originalBitmap = getBitmapFromThumbnailUrl(fallbackThumbUrl);
      }

      if (originalBitmap == null) {
        try (MediaMetadataRetriever retriever =
                 new MediaMetadataRetriever()) {

          retriever.setDataSource(targetFile.getAbsolutePath());

          originalBitmap = retriever.getFrameAtTime(
              5_000_000,
              MediaMetadataRetriever.OPTION_CLOSEST_SYNC
          );

          if (originalBitmap == null) {
            originalBitmap = retriever.getFrameAtTime();
          }
        }
      }

      if (originalBitmap != null
          && originalBitmap.getWidth() > 0
          && originalBitmap.getHeight() > 0
          && requiredThumbWidth > 0) {

        float aspectRatio =
            (float) originalBitmap.getHeight()
                / originalBitmap.getWidth();

        int targetHeight =
            Math.max(1, (int) (requiredThumbWidth * aspectRatio));

        return Bitmap.createScaledBitmap(
            originalBitmap,
            requiredThumbWidth,
            targetHeight,
            false
        );
      }

    } catch (Exception error) {
      logger.error("Error while getting thumbnail from file:", error);
    }

    return null;
  }

  /**
   * Loads an APK file's icon as a drawable or bitmap. This method uses
   * {@link PackageManager#getPackageArchiveInfo(String, int)} to extract
   * the application icon from the APK file. If an ImageView is provided,
   * the icon is displayed there. If a Consumer callback is provided, the
   * icon is returned as a bitmap.
   *
   * <p>The method validates that the file exists, is an APK, and contains
   * valid application metadata before attempting to load the icon. If loading
   * fails or the file is invalid, a default drawable is displayed in the
   * ImageView (if provided).
   *
   * @param apkFile              The APK file to extract the icon from.
   * @param imageViewHolder      Optional ImageView to display the icon in.
   * @param defaultThumbDrawable Optional default drawable to show on error.
   * @param onApkIconFound       Optional callback to receive the icon bitmap.
   * @return {@code true} if the icon was successfully loaded and displayed,
   * {@code false} otherwise.
   * @see PackageManager#getPackageArchiveInfo(String, int)
   * @see ApplicationInfo#loadIcon(PackageManager)
   */
  public static boolean loadApkIcon(
      @NotNull File apkFile,
      @Nullable ImageView imageViewHolder,
      @Nullable Drawable defaultThumbDrawable,
      @Nullable Consumer<Bitmap> onApkIconFound
  ) {
    final ImageView.ScaleType centerInside =
        ImageView.ScaleType.CENTER_INSIDE;

    final String apkPath = apkFile.getAbsolutePath();
    if (imageViewHolder != null) imageViewHolder.setTag(apkPath);
    if (!apkFile.exists() || !apkFile.isFile() || !apkFile.getName()
        .toLowerCase(Locale.ROOT)
        .endsWith(".apk")) {

      ThreadTask.executeOnMainThread(() -> {
        if (imageViewHolder != null) {
          if (!apkPath.equals(imageViewHolder.getTag())) return;

          imageViewHolder.setScaleType(centerInside);
          imageViewHolder.setPadding(0, 0, 0, 0);
          imageViewHolder.setImageDrawable(defaultThumbDrawable);
        }
      });

      return false;
    }

    PackageManager packageManager =
        BaseApplication.getInstance().getPackageManager();

    try {
      int getMetaData = PackageManager.GET_META_DATA;
      PackageInfo packageInfo =
          packageManager.getPackageArchiveInfo(apkPath, getMetaData);

      if (packageInfo == null
          || packageInfo.applicationInfo == null) {

        ThreadTask.executeOnMainThread(() -> {
          if (imageViewHolder != null) {
            if (!apkPath.equals(imageViewHolder.getTag())) return;
            imageViewHolder.setScaleType(centerInside);
            imageViewHolder.setPadding(0, 0, 0, 0);
            imageViewHolder.setImageDrawable(defaultThumbDrawable);
          }
        });

        return false;
      }

      ApplicationInfo appInfo = packageInfo.applicationInfo;
      appInfo.sourceDir = apkPath;
      appInfo.publicSourceDir = apkPath;

      Drawable drawableIcon = appInfo.loadIcon(packageManager);

      if (drawableIcon == null) {
        ThreadTask.executeOnMainThread(() -> {
          if (imageViewHolder != null) {
            if (!apkPath.equals(imageViewHolder.getTag())) return;
            imageViewHolder.setScaleType(centerInside);
            imageViewHolder.setPadding(0, 0, 0, 0);
            imageViewHolder.setImageDrawable(defaultThumbDrawable);
          }
        });

        return false;
      }

      ThreadTask.executeOnMainThread(() -> {
        if (imageViewHolder != null) {
          if (!apkPath.equals(imageViewHolder.getTag())) return;
          imageViewHolder.setImageDrawable(drawableIcon);
          imageViewHolder.setScaleType(centerInside);
          imageViewHolder.setPadding(0, 0, 0, 0);
        }
      });

      Bitmap bitmap = drawableToBitmap(drawableIcon);
      if (bitmap != null && onApkIconFound != null) {
        onApkIconFound.accept(bitmap);
      }

      return true;

    } catch (Exception error) {
      logger.error("Error while extracting app icon from apk file:", error);
      ThreadTask.executeOnMainThread(() -> {
        if (imageViewHolder != null) {
          if (!apkPath.equals(imageViewHolder.getTag())) return;
          imageViewHolder.setScaleType(ImageView.ScaleType.FIT_CENTER);
          imageViewHolder.setPadding(0, 0, 0, 0);
          imageViewHolder.setImageDrawable(defaultThumbDrawable);
        }
      });

      return false;
    }
  }

  /**
   * Decodes a bitmap from an image file on disk. This method checks that the
   * file exists and is a regular file before attempting to decode it using
   * {@link BitmapFactory#decodeFile(String)}.
   *
   * <p>This method is suitable for loading images from local storage such as
   * downloaded thumbnails, captured photos, or cached images. For large images,
   * consider using {@link BitmapFactory.Options} with inSampleSize to avoid
   * memory issues.
   *
   * @param imageFile The image file to decode. Must not be null.
   * @return The decoded {@link Bitmap}, or {@code null} if the file does not exist,
   * is not a file, or an error occurs during decoding.
   * @see BitmapFactory#decodeFile(String)
   */
  public static Bitmap getBitmapFromFile(@NotNull File imageFile) {
    try {
      if (imageFile.exists() && imageFile.isFile()) {
        return BitmapFactory.decodeFile(imageFile.getAbsolutePath());
      }

      return null;
    } catch (Exception error) {
      logger.error("Error found while getting bitmap from a file:", error);
      return null;
    }
  }

  /**
   * Determines whether an image file contains only black pixels (a completely
   * black thumbnail). This method first checks if the file exists, then uses
   * {@link BitmapFactory.Options#inJustDecodeBounds} to get the image dimensions
   * without loading the full bitmap. A sample size is calculated to scale the
   * image to a maximum of 64 pixels on the largest dimension for efficient
   * pixel checking.
   *
   * <p>This method is useful for detecting corrupted or placeholder images that
   * appear black, allowing the app to fall back to a placeholder or skip display.
   * The bitmap is recycled after pixel analysis to prevent memory leaks.
   *
   * @param targetImageFile The image file to check. Must not be null.
   * @return {@code true} if all pixels in the sampled image are black,
   * {@code false} if the file does not exist, cannot be decoded,
   * or contains any non-black pixels.
   * @see BitmapFactory.Options#inJustDecodeBounds
   * @see Bitmap#getPixel(int, int)
   * @see Bitmap#recycle()
   */
  public static boolean isBlackThumbnail(@NotNull File targetImageFile) {
    if (!targetImageFile.exists()) return false;

    BitmapFactory.Options options = new BitmapFactory.Options();
    options.inJustDecodeBounds = true;
    String imagePath = targetImageFile.getAbsolutePath();
    BitmapFactory.decodeFile(imagePath, options);

    int maxSize = 64;
    int maxDimension = Math.max(options.outWidth, options.outHeight);
    int scale = Math.max(1, maxDimension / maxSize);

    BitmapFactory.Options decodeOptions = new BitmapFactory.Options();
    decodeOptions.inSampleSize = scale;

    Bitmap bitmap = BitmapFactory.decodeFile(imagePath, decodeOptions);

    if (bitmap == null) return false;

    try {
      for (int x = 0; x < bitmap.getWidth(); x++) {
        for (int y = 0; y < bitmap.getHeight(); y++) {
          if (bitmap.getPixel(x, y) != Color.BLACK) {
            return false;
          }
        }
      }

      return true;
    } finally {
      bitmap.recycle();
    }
  }

  /**
   * Downloads a bitmap image from a remote URL and returns it as a {@link Bitmap}.
   * This method performs a synchronous HTTP GET request and validates that the
   * response contains an image content type before decoding the input stream.
   *
   * <p>Network timeouts are set to 5 seconds for both connect and read operations
   * to prevent hanging. The method checks that the response code is HTTP 200 OK
   * and that the content type includes "image" before attempting to decode the
   * stream. All network resources are properly released in the finally block.
   *
   * <p>This method should be called on a background thread to avoid blocking
   * the UI thread. For asynchronous loading with automatic rotation correction,
   * consider using {@link #loadThumbnailFromUrl(String, ImageView, Integer, OnDoneListener)}.
   *
   * @param thumbnailUrl The URL of the thumbnail image to download.
   * @return The decoded {@link Bitmap}, or {@code null} if the URL is empty,
   * the response is invalid, or an error occurs during download.
   * @see HttpURLConnection
   * @see BitmapFactory#decodeStream(InputStream)
   */
  public static Bitmap getBitmapFromThumbnailUrl(@NotNull String thumbnailUrl) {
    if (thumbnailUrl.isEmpty()) return null;

    HttpURLConnection connection = null;
    InputStream inputStream = null;

    try {
      URL url = new URL(thumbnailUrl);

      connection = (HttpURLConnection) url.openConnection();
      connection.setConnectTimeout(5000);
      connection.setReadTimeout(5000);
      connection.setDoInput(true);
      connection.connect();

      if (connection.getResponseCode() == HttpURLConnection.HTTP_OK
          && connection.getContentType() != null
          && connection.getContentType()
          .toLowerCase(Locale.ROOT).contains("image")) {
        inputStream = new BufferedInputStream(connection.getInputStream());
        return BitmapFactory.decodeStream(inputStream);
      }

      return null;

    } catch (Exception error) {
      logger.error("Error found while getting thumbnail from a remote url:", error);
      return null;

    } finally {
      if (inputStream != null) {
        try {
          inputStream.close();
        } catch (IOException error) {
          logger.error(error);
        }
      }

      if (connection != null) {
        connection.disconnect();
      }
    }
  }

  /**
   * Converts a {@link Drawable} object into a {@link Bitmap}. If the drawable is
   * already a {@link BitmapDrawable}, the underlying bitmap is returned directly.
   * Otherwise, a new bitmap is created with the drawable's intrinsic dimensions
   * and the drawable is rendered onto it using a canvas.
   *
   * <p>This method handles drawables with zero or invalid intrinsic dimensions by
   * defaulting to a minimum size of 1x1 pixel to avoid canvas errors. The bitmap
   * is created with ARGB_8888 configuration for quality retention.
   *
   * @param drawable The drawable to convert. May be null.
   * @return The converted {@link Bitmap}, or {@code null} if the drawable is null
   * or an error occurs during conversion.
   * @see BitmapDrawable
   * @see Canvas
   */
  public static Bitmap drawableToBitmap(Drawable drawable) {
    if (drawable == null) return null;

    if (drawable instanceof BitmapDrawable) {
      return ((BitmapDrawable) drawable).getBitmap();
    }

    int width = drawable.getIntrinsicWidth() > 0
        ? drawable.getIntrinsicWidth()
        : 1;

    int height = drawable.getIntrinsicHeight() > 0
        ? drawable.getIntrinsicHeight()
        : 1;

    try {
      Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
      Canvas canvas = new Canvas(bitmap);
      drawable.setBounds(0, 0, canvas.getWidth(), canvas.getHeight());
      drawable.draw(canvas);
      return bitmap;

    } catch (Exception error) {
      logger.error("Error found while converting drawable to a bitmap:", error);
      return null;
    }
  }

  /**
   * Scales a bitmap to a target width while preserving its aspect ratio. The height
   * is calculated proportionally based on the original aspect ratio. If the bitmap
   * already matches the target width and calculated height, the original bitmap is
   * returned without modification.
   *
   * <p>If the input bitmap is null, has zero width, or the target width is invalid,
   * the original bitmap is returned. The scaling is performed using
   * {@link Bitmap#createScaledBitmap(Bitmap, int, int, boolean)}.
   *
   * @param targetBitmap       The bitmap to scale. May be null.
   * @param requiredThumbWidth The desired width in pixels. Must be > 0.
   * @return The scaled bitmap, or the original bitmap if no scaling is needed or
   * the input is invalid.
   */
  public static Bitmap scaleBitmap(
      @NotNull Bitmap targetBitmap,
      int requiredThumbWidth
  ) {
    if (requiredThumbWidth <= 0 ||
        targetBitmap.getWidth() <= 0) {
      return targetBitmap;
    }

    float aspectRatio = (float)
        targetBitmap.getHeight() / targetBitmap.getWidth();

    int targetHeight = (int)
        (requiredThumbWidth * aspectRatio);

    if (targetBitmap.getWidth() == requiredThumbWidth
        && targetBitmap.getHeight() == targetHeight) {
      return targetBitmap;
    }

    return Bitmap.createScaledBitmap(
        targetBitmap,
        requiredThumbWidth,
        targetHeight,
        false
    );
  }

  /**
   * Extracts the embedded album art (cover image) from an audio file using
   * {@link MediaMetadataRetriever}. The extracted image is decoded and scaled
   * to a maximum dimension of 412 pixels while preserving aspect ratio to avoid
   * memory issues with large embedded images.
   *
   * <p>The method decodes the embedded picture with inJustDecodeBounds first to
   * determine its dimensions, then calculates a sample size to scale it down to
   * a maximum of 412px on the largest side. This prevents OutOfMemory errors
   * when dealing with high-resolution album art.
   *
   * @param audioFile The audio file to extract album art from. Must exist.
   * @return A decoded {@link Bitmap} of the album art, or {@code null} if no
   * embedded picture is found or an error occurs.
   * @see MediaMetadataRetriever#getEmbeddedPicture()
   */
  @Nullable
  public static Bitmap extractAudioAlbumArt(@NotNull File audioFile) {
    if (!audioFile.exists()) return null;

    try (MediaMetadataRetriever retriever = new MediaMetadataRetriever()) {
      retriever.setDataSource(audioFile.getAbsolutePath());

      byte[] embeddedPicture = retriever.getEmbeddedPicture();
      if (embeddedPicture == null) return null;

      BitmapFactory.Options optionsBounds =
          new BitmapFactory.Options();

      optionsBounds.inJustDecodeBounds = true;
      BitmapFactory.decodeByteArray(embeddedPicture, 0,
          embeddedPicture.length, optionsBounds);

      int maxSize = 412;
      int largestDimension = Math.max(
          optionsBounds.outWidth,
          optionsBounds.outHeight
      );

      int scale = Math.max(1, largestDimension / maxSize);
      BitmapFactory.Options decodeOptions =
          new BitmapFactory.Options();

      decodeOptions.inSampleSize = scale;
      return BitmapFactory.decodeByteArray(embeddedPicture, 0,
          embeddedPicture.length, decodeOptions);

    } catch (Exception error) {
      logger.error(error);
      return null;
    }
  }

  /**
   * Updates the height of a view to match the height of the top display cutout
   * (notch) on devices that have one. This method retrieves the root window
   * insets, checks for a display cutout, and if found, sets the view's height
   * to the height of the cutout's bounding rectangle located at the top of the
   * screen.
   *
   * <p>This is useful for creating status bar replacement views that match the
   * notch height, or for ensuring proper layout alignment on devices with
   * notches, punch-holes, or camera cutouts.
   *
   * @param view The view whose height should be updated to match the cutout height.
   *             Must not be null.
   * @see View#getRootWindowInsets()
   * @see DisplayCutout
   * @see WindowInsets
   */
  public static void setTopCutoutHeight(@NotNull View view) {
    WindowInsets rootWindowInsets = view.getRootWindowInsets();
    if (rootWindowInsets == null) return;

    DisplayCutout cutout = rootWindowInsets.getDisplayCutout();

    if (cutout != null) {
      int cutoutHeight = 0;

      for (Rect rect : cutout.getBoundingRects()) {
        if (rect.top == 0) {
          cutoutHeight = rect.height();
          break;
        }
      }

      ViewGroup.LayoutParams params = view.getLayoutParams();

      if (params != null) {
        params.height = cutoutHeight;
        view.setLayoutParams(params);
      }
    }
  }

  /**
   * Returns the current screen orientation of the device as a string.
   * This method checks the configuration orientation of the given activity
   * and returns either "landscape", "portrait", or "undefined" if the
   * orientation cannot be determined or the activity is null.
   *
   * <p>This is useful for logging, analytics tracking, or conditional UI
   * adjustments based on orientation state.
   *
   * @param activity The activity whose configuration orientation to check.
   *                 May be null.
   * @return "landscape" for landscape orientation, "portrait" for portrait
   * orientation, or "undefined" if the activity is null or the
   * orientation is unknown.
   * @see Configuration#ORIENTATION_LANDSCAPE
   * @see Configuration#ORIENTATION_PORTRAIT
   */
  public static String getCurrentDeviceOrientation(Activity activity) {
    if (activity == null) return "undefined";
    return switch (activity.getResources().getConfiguration().orientation) {
      case Configuration.ORIENTATION_LANDSCAPE -> "landscape";
      case Configuration.ORIENTATION_PORTRAIT -> "portrait";
      default -> "undefined";
    };
  }

  /**
   * Shrinks a text string to fit within the width of a TextView by removing
   * characters while preserving a specific ending pattern. This method measures
   * the available width of the TextView (accounting for padding) and iteratively
   * removes characters from the end of the text until it fits within the view.
   *
   * <p>If the text ends with the specified {@code endMatch} pattern (e.g., "..."
   * or "More"), the method first removes the pattern, then continues removing
   * characters one by one until the text fits. The original text is restored
   * if an error occurs during processing.
   *
   * <p>If the view width is not yet measured (availableWidth ≤ 0), the method
   * posts the operation to be re-run after layout is complete.
   *
   * @param textView The TextView to display the shrunk text. Must not be null.
   * @param text     The original text to shrink. Must not be null.
   * @param endMatch The suffix pattern to preserve while shrinking (e.g., "...", "»").
   *                 Must not be null.
   * @see Paint#measureText(String)
   */
  public static void shrinkTextToFitView(@NotNull TextView textView,
                                         @NotNull String text,
                                         @NotNull String endMatch) {
    int availableWidth = textView.getWidth()
        - textView.getPaddingStart()
        - textView.getPaddingEnd();

    if (availableWidth <= 0) {
      textView.post(() ->
          shrinkTextToFitView(textView, text, endMatch)
      );
      return;
    }

    String newText = text;
    Paint paint = new Paint(textView.getPaint());

    try {
      if (newText.toLowerCase(Locale.ROOT)
          .endsWith(endMatch.toLowerCase(Locale.ROOT))) {

        while (paint.measureText(newText) > availableWidth
            && newText.length() > 4) {

          if (newText.toLowerCase(Locale.ROOT)
              .endsWith(endMatch.toLowerCase(Locale.ROOT))) {
            newText = newText.substring(0, newText.length() - endMatch.length());
          } else {
            newText = newText.substring(0, newText.length() - 1);
          }
        }
      }

      textView.setText(StringHelper.text(textView, newText));
    } catch (Exception error) {
      logger.error("Error found while shrinking text to fit view", error);
      textView.setText(StringHelper.text(textView, text));
    }
  }

  /**
   * Sets the text color of a TextView using a color resource ID. This method
   * retrieves the color from the context using {@link ContextCompat#getColor(Context, int)}
   * and applies it to the TextView. This provides a convenient wrapper for color
   * resource resolution with backward compatibility.
   *
   * @param textView   The TextView whose text color should be updated. Must not be null.
   * @param colorResId The color resource ID (e.g., {@code R.color.style_color_text_primary}).
   * @see TextView#setTextColor(int)
   * @see ContextCompat#getColor(Context, int)
   */
  public static void setTextColor(@NotNull TextView textView,
                                  int colorResId) {
    Context context = textView.getContext();
    int textColor = getColor(context, colorResId);
    textView.setTextColor(textColor);
  }

  /**
   * Sets a left-side compound drawable on a TextView from a drawable resource ID.
   * This method retrieves the drawable from the context, sets its bounds to its
   * intrinsic dimensions, and applies it as the left compound drawable.
   *
   * <p>Any existing left drawable is replaced. If the drawable resource ID is
   * invalid or the drawable cannot be loaded, the left drawable is cleared.
   *
   * @param textView      The TextView to apply the drawable to. If null, the method returns.
   * @param drawableResId The resource ID of the drawable to set on the left side.
   * @see TextView#setCompoundDrawables(Drawable, Drawable, Drawable, Drawable)
   * @see ContextCompat#getDrawable(Context, int)
   */
  public static void setLeftSideDrawable(@NotNull TextView textView, int drawableResId) {
    Context textViewContext = textView.getContext();
    Drawable drawable = ContextCompat.getDrawable(textViewContext, drawableResId);

    if (drawable != null) {
      int intrinsicWidth = drawable.getIntrinsicWidth();
      int intrinsicHeight = drawable.getIntrinsicHeight();
      drawable.setBounds(0, 0, intrinsicWidth, intrinsicHeight);
    }

    textView.setCompoundDrawables(drawable, null, null, null);
  }

  /**
   * Sets a right-side compound drawable on a TextView from a drawable resource ID.
   * This method retrieves the drawable from the context, sets its bounds to its
   * intrinsic dimensions, and applies it as the right compound drawable.
   *
   * <p>This method provides two modes: preserving existing drawables on other sides
   * (left, top, bottom) or replacing all compound drawables with only the right
   * drawable. If the drawable resource ID is invalid or the drawable cannot be
   * loaded, the right drawable is cleared.
   *
   * @param textView                  The TextView to apply the drawable to. Must not be null.
   * @param drawableResId             The resource ID of the drawable to set on the right side.
   * @param preserveExistingDrawables If {@code true}, existing drawables on other sides
   *                                  (left, top, bottom) are preserved; if {@code false},
   *                                  all other drawables are cleared.
   * @see TextView#setCompoundDrawables(Drawable, Drawable, Drawable, Drawable)
   * @see ContextCompat#getDrawable(Context, int)
   */
  public static void setRightSideDrawable(
      @NotNull TextView textView,
      int drawableResId,
      boolean preserveExistingDrawables) {
    Context context = textView.getContext();
    Drawable newDrawable = ContextCompat.getDrawable(context, drawableResId);

    if (newDrawable != null) {
      int intrinsicWidth = newDrawable.getIntrinsicWidth();
      int intrinsicHeight = newDrawable.getIntrinsicHeight();
      newDrawable.setBounds(0, 0, intrinsicWidth, intrinsicHeight);
    }

    if (preserveExistingDrawables) {
      Drawable[] drawables = textView.getCompoundDrawables();

      Drawable left = drawables[0];
      Drawable top = drawables[1];
      Drawable bottom = drawables[3];

      textView.setCompoundDrawables(left, top, newDrawable, bottom);
    } else {
      textView.setCompoundDrawables(null, null, newDrawable, null);
    }
  }

  /**
   * Callback interface for receiving a notification when an asynchronous operation
   * has completed. Implement this interface to be notified when a background task,
   * animation, or other process finishes execution.
   *
   * <p>This is a simple, generic completion callback without any result data.
   * For callbacks that need to pass a result value, consider using a parameterized
   * interface such as {@code OnResultListener<T>}.
   *
   * <p><strong>Usage example:</strong>
   * <pre>
   * doAsyncTask(new OnDoneListener() {
   *     public void onDone() {
   *         // Update UI or perform follow-up action
   *     }
   * });
   * </pre>
   *
   * @see #onDone()
   */
  public interface OnDoneListener {
    /**
     * Called when the operation has completed successfully.
     * Implementations should perform any necessary follow-up actions
     * or UI updates within this method.
     */
    void onDone();
  }
}
