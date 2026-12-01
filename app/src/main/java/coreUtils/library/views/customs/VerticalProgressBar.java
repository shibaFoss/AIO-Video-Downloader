package coreUtils.library.views.customs;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.tubeaio.R;

public final class VerticalProgressBar extends View {
	
	private static final int TRACK_WIDTH_DP = 10;
	private static final int TOUCH_WIDTH_DP = 48;
	
	private final Paint backgroundPaint = new Paint();
	private final Paint progressPaint = new Paint();
	private int progress = 0;
	private int max = 100;
	
	public VerticalProgressBar(@NonNull Context context) {
		this(context, null);
	}
	
	public VerticalProgressBar(@NonNull Context context,
	                           @Nullable AttributeSet attrs) {
		this(context, attrs, 0);
	}
	
	public VerticalProgressBar(@NonNull Context context,
	                           @Nullable AttributeSet attrs,
	                           int defStyleAttr) {
		super(context, attrs, defStyleAttr);
		
		backgroundPaint.setColor(ContextCompat.getColor(context,
			R.color.transparent_darker));
		backgroundPaint.setStyle(Paint.Style.FILL);
		backgroundPaint.setAntiAlias(true);
		
		progressPaint.setColor(ContextCompat.getColor(context,
			R.color.transparent_white));
		progressPaint.setStyle(Paint.Style.FILL);
		progressPaint.setAntiAlias(true);
	}
	
	public void setProgress(final int value) {
		progress = Math.max(0, Math.min(value, max));
		invalidate();
	}
	
	public void setMax(final int value) {
		max = value;
		invalidate();
	}
	
	@Override
	protected void onMeasure(int widthMeasureSpec,
	                         int heightMeasureSpec) {
		int desiredWidth = dpToPx(TOUCH_WIDTH_DP);
		int desiredHeight = dpToPx(200);
		
		int width = resolveSize(desiredWidth, widthMeasureSpec);
		int height = resolveSize(desiredHeight, heightMeasureSpec);
		
		setMeasuredDimension(width, height);
	}
	
	@Override
	protected void onDraw(@NonNull Canvas canvas) {
		super.onDraw(canvas);
		
		final float trackWidth = Math.min(getWidth(),
			dpToPx(TRACK_WIDTH_DP));
		
		final float left = (getWidth() - trackWidth) / 2f;
		final float right = left + trackWidth;
		final float radius = trackWidth / 2f;
		
		canvas.drawRoundRect(left, 0f, right, getHeight(),
			radius, radius, backgroundPaint);
		
		float progressHeight = 0f;
		if (max > 0) {
			progressHeight = (getHeight() * progress) / (float) max;
		}
		
		canvas.drawRoundRect(left, getHeight() - progressHeight, right,
			getHeight(), radius, radius, progressPaint);
	}
	
	private int dpToPx(int dp) {
		Resources displayResources = Resources.getSystem();
		return (int) (dp * displayResources.getDisplayMetrics().density);
	}
}