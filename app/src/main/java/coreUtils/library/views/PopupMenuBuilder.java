package coreUtils.library.views;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.PopupWindow;

import androidx.annotation.LayoutRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleEventObserver;
import androidx.lifecycle.LifecycleOwner;

import com.tubeaio.R;

import java.lang.ref.WeakReference;
import java.util.Objects;

import coreUtils.base.BaseActivity;
import coreUtils.library.process.LoggerUtils;

public final class PopupMenuBuilder {
	
	private static final LoggerUtils logger = LoggerUtils.from(PopupMenuBuilder.class);
	private static final int NO_CONTENT = -1;
	
	private final WeakReference<BaseActivity<?>> activityRef;
	private final WeakReference<View> popupAnchorViewRef;
	private final PopupWindow popupWindow;
	private final View popupLayout;
	private final Handler mainHandler = new Handler(Looper.getMainLooper());
	
	private LifecycleOwner lifecycleOwner;
	private LifecycleEventObserver lifecycleObserver;
	private View anchorLayoutListenerView;
	private View.OnLayoutChangeListener anchorLayoutListener;
	private WindowInsetsController insetsController;
	private boolean hideSystemBars;
	
	public PopupMenuBuilder(@NonNull BaseActivity<?> activity,
	                        @LayoutRes int popupLayoutId,
	                        @NonNull View popupAnchorView) {
		this(activity, popupLayoutId, null, popupAnchorView);
	}
	
	public PopupMenuBuilder(@NonNull BaseActivity<?> activity,
	                        @NonNull View popupContentView,
	                        @NonNull View popupAnchorView) {
		this(activity, NO_CONTENT, popupContentView, popupAnchorView);
	}
	
	private PopupMenuBuilder(@NonNull BaseActivity<?> activity,
	                         int popupLayoutId,
	                         @Nullable View popupContentView,
	                         @NonNull View popupAnchorView) {
		this.activityRef = new WeakReference<>(Objects.requireNonNull(activity, "activity"));
		this.popupAnchorViewRef = new WeakReference<>(
			Objects.requireNonNull(popupAnchorView, "popupAnchorView"));
		Context popupContext = new ContextThemeWrapper(
			activity.getApplicationContext(), activity.getTheme());
		this.popupWindow = new PopupWindow(popupContext);
		this.popupLayout = resolveContentView(popupLayoutId, popupContentView, popupContext);
		setupPopupWindow();
	}
	
	public void show(boolean hideStatusAndNavbar) {
		if (!isMainThread()) {
			mainHandler.post(() -> show(hideStatusAndNavbar));
			return;
		}
		try {
			if (popupWindow.isShowing()) return;
			BaseActivity<?> activity = activityRef.get();
			if (!isValidForWindowManagement(activity)) return;
			View anchor = popupAnchorViewRef.get();
			if (!isValidAnchor(anchor)) return;
			if (popupLayout.getParent() != null) {
				logger.debug("Popup content is already attached to a parent");
				return;
			}
			registerLifecycleObserver(activity);
			addAnchorLayoutListener(anchor);
			this.hideSystemBars = hideStatusAndNavbar;
			showPopupWindow(activity, anchor);
			if (hideStatusAndNavbar) enableImmersiveMode();
		} catch (Exception error) {
			logger.error("Error found while showing popup-view:", error);
			if (popupWindow.isShowing()) popupWindow.dismiss();
			cleanupAfterDismiss();
		}
	}
	
	public void show() {
		show(false);
	}
	
	public void close() {
		if (!isMainThread()) {
			mainHandler.post(this::close);
			return;
		}
		try {
			if (popupWindow.isShowing()) popupWindow.dismiss();
			else cleanupAfterDismiss();
		} catch (Exception error) {
			logger.error("Error found while closing popup-view:", error);
			cleanupAfterDismiss();
		}
	}
	
	public boolean isShowing() {
		return popupWindow.isShowing();
	}
	
	@NonNull
	public View getPopupView() {
		return popupLayout;
	}
	
	@NonNull
	public PopupWindow getPopupWindow() {
		return popupWindow;
	}
	
	@NonNull
	private View resolveContentView(int popupLayoutId,
	                                @Nullable View popupContentView,
	                                @NonNull Context popupContext) {
		try {
			if (popupLayoutId != NO_CONTENT) {
				LayoutInflater inflater = LayoutInflater.from(popupContext);
				return inflater.inflate(popupLayoutId, null, false);
			}
			if (popupContentView != null) {
				return popupContentView;
			}
			throw new IllegalArgumentException(
				"Must provide valid content via popupLayoutId or popupContentView");
		} catch (Exception error) {
			logger.error("Error found while initializing the Popup Builder:", error);
			throw error;
		}
	}
	
	private void setupPopupWindow() {
		logger.debug("Setting up popup window properties");
		
		popupWindow.setTouchable(true);
		popupWindow.setFocusable(true);
		popupWindow.setOutsideTouchable(true);
		popupWindow.setBackgroundDrawable(createTransparentBackground());
		popupWindow.setOnDismissListener(() -> {
			logger.debug("Popup window dismissed");
			cleanupAfterDismiss();
		});
		popupWindow.setWidth(WindowManager.LayoutParams.WRAP_CONTENT);
		popupWindow.setHeight(WindowManager.LayoutParams.WRAP_CONTENT);
		popupWindow.setContentView(popupLayout);
		
		logger.debug("Popup window setup complete");
	}
	
	@NonNull
	private Drawable createTransparentBackground() {
		logger.debug("Creating transparent background for popup window");
		return new ColorDrawable(Color.TRANSPARENT);
	}
	
	private void registerLifecycleObserver(@NonNull BaseActivity<?> activity) {
		if (lifecycleObserver != null) return;
		lifecycleObserver = (owner, event) -> {
			if (event == Lifecycle.Event.ON_STOP || event == Lifecycle.Event.ON_DESTROY) {
				if (popupWindow.isShowing()) popupWindow.dismiss();
				else cleanupAfterDismiss();
			}
		};
		lifecycleOwner = activity;
		activity.getLifecycle().addObserver(lifecycleObserver);
	}
	
	private void addAnchorLayoutListener(@NonNull View anchor) {
		if (anchorLayoutListener != null) return;
		anchorLayoutListener = (view, left, top, oldLeft, oldTop,
		                        right, bottom, oldRight, oldBottom) -> {
			if (popupWindow.isShowing()) popupWindow.dismiss();
		};
		anchorLayoutListenerView = anchor;
		anchor.addOnLayoutChangeListener(anchorLayoutListener);
	}
	
	private void enableImmersiveMode() {
		logger.debug("Enabling immersive mode for popup window");
		WindowInsetsController controller = popupLayout.getWindowInsetsController();
		if (controller == null) return;
		insetsController = controller;
		controller.hide(WindowInsets.Type.systemBars());
		controller.setSystemBarsBehavior(
			WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
	}
	
	private void showPopupWindow(@NonNull BaseActivity<?> activity,
	                             @NonNull View anchor) {
		logger.debug("Measuring and positioning popup window on screen");
		
		Rect bounds = new Rect();
		activity.getWindow().getDecorView().getWindowVisibleDisplayFrame(bounds);
		int visibleWidth = bounds.right - bounds.left;
		int visibleHeight = bounds.bottom - bounds.top;
		int endMarginInPx = popupLayout.getResources().getDimensionPixelSize(R.dimen._10);
		int availableWidth = Math.max(0, visibleWidth - 2 * endMarginInPx);
		int availableHeight = Math.max(0, visibleHeight - 2 * endMarginInPx);
		
		popupWindow.setWidth(WindowManager.LayoutParams.WRAP_CONTENT);
		popupWindow.setHeight(WindowManager.LayoutParams.WRAP_CONTENT);
		popupLayout.measure(
			View.MeasureSpec.makeMeasureSpec(availableWidth, View.MeasureSpec.AT_MOST),
			View.MeasureSpec.makeMeasureSpec(availableHeight, View.MeasureSpec.AT_MOST));
		int popupWidth = popupLayout.getMeasuredWidth();
		int popupHeight = popupLayout.getMeasuredHeight();
		if (popupWidth > availableWidth) {
			popupWidth = availableWidth;
			popupWindow.setWidth(popupWidth);
			popupLayout.measure(
				View.MeasureSpec.makeMeasureSpec(popupWidth, View.MeasureSpec.EXACTLY),
				View.MeasureSpec.makeMeasureSpec(availableHeight, View.MeasureSpec.AT_MOST));
			popupHeight = popupLayout.getMeasuredHeight();
		}
		
		int[] anchorLocation = new int[2];
		anchor.getLocationOnScreen(anchorLocation);
		int anchorX = anchorLocation[0];
		int anchorY = anchorLocation[1];
		int minX = bounds.left + endMarginInPx;
		int maxX = Math.max(minX, bounds.right - popupWidth - endMarginInPx);
		int xOffset = Math.min(Math.max(anchorX, minX), maxX);
		int minY = bounds.top + endMarginInPx;
		int maxY = Math.max(minY, bounds.bottom - popupHeight - endMarginInPx);
		int yOffset = Math.min(Math.max(anchorY, minY), maxY);
		if (anchorY + popupHeight > bounds.bottom - endMarginInPx) {
			int aboveAnchorY = anchorY - popupHeight;
			if (aboveAnchorY >= minY) yOffset = aboveAnchorY;
		}
		
		popupWindow.showAtLocation(anchor, android.view.Gravity.NO_GRAVITY, xOffset, yOffset);
		logger.debug("Popup window shown at X=" + xOffset + ", Y=" + yOffset);
	}
	
	private void cleanupAfterDismiss() {
		restoreSystemBars();
		removeAnchorLayoutListener();
		removeLifecycleObserver();
	}
	
	private void restoreSystemBars() {
		if (!hideSystemBars) return;
		try {
			if (insetsController != null) {
				insetsController.show(WindowInsets.Type.systemBars());
				insetsController.setSystemBarsBehavior(
					WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
			}
		} catch (Exception error) {
			logger.debug("Could not restore system bars after popup dismissal: " + error);
		} finally {
			hideSystemBars = false;
			insetsController = null;
		}
	}
	
	private void removeAnchorLayoutListener() {
		if (anchorLayoutListener == null) return;
		try {
			if (anchorLayoutListenerView != null) {
				anchorLayoutListenerView.removeOnLayoutChangeListener(anchorLayoutListener);
			}
		} catch (Exception error) {
			logger.debug("Could not remove popup anchor layout listener: " + error);
		} finally {
			anchorLayoutListener = null;
			anchorLayoutListenerView = null;
		}
	}
	
	private void removeLifecycleObserver() {
		if (lifecycleObserver == null) return;
		try {
			if (lifecycleOwner != null) {
				lifecycleOwner.getLifecycle().removeObserver(lifecycleObserver);
			}
		} catch (Exception error) {
			logger.debug("Could not remove popup lifecycle observer: " + error);
		} finally {
			lifecycleObserver = null;
			lifecycleOwner = null;
		}
	}
	
	private boolean isValidAnchor(@Nullable View anchor) {
		if (anchor == null || !anchor.isAttachedToWindow()
			|| anchor.getVisibility() != View.VISIBLE
			|| anchor.getWidth() <= 0 || anchor.getHeight() <= 0
			|| !anchor.getGlobalVisibleRect(new Rect())) {
			logger.debug("Popup anchor is not usable");
			return false;
		}
		return true;
	}
	
	private boolean isValidForWindowManagement(@Nullable BaseActivity<?> activity) {
		boolean valid = activity != null && !activity.isFinishing() && !activity.isDestroyed();
		logger.debug("Activity valid for window management: " + valid);
		return valid;
	}
	
	private boolean isMainThread() {
		return Looper.myLooper() == Looper.getMainLooper();
	}
}
