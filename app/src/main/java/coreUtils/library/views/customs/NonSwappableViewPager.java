package coreUtils.library.views.customs;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.viewpager.widget.ViewPager;

public final class NonSwappableViewPager extends ViewPager {
	private boolean isPagingEnabled = true;
	
	public NonSwappableViewPager(@NonNull Context context) {
		super(context);
	}
	
	public NonSwappableViewPager(@NonNull Context context,
                               @Nullable AttributeSet attrs) {
		super(context, attrs);
	}
	
	@Override
	public boolean onTouchEvent(MotionEvent event) {
		if (event.getAction() == MotionEvent.ACTION_UP) {
			performClick();
		}
		return isPagingEnabled && super.onTouchEvent(event);
	}
	
	@Override
	public boolean performClick() {
		return super.performClick();
	}
	
	@Override
	public boolean onInterceptTouchEvent(MotionEvent event) {
		return isPagingEnabled && super.onInterceptTouchEvent(event);
	}
	
	public boolean isPagingEnabled() {
		return isPagingEnabled;
	}
	
	public void setPagingEnabled(boolean enabled) {
		this.isPagingEnabled = enabled;
	}
}
