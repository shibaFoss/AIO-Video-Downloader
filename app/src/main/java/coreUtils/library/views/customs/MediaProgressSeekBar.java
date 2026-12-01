package coreUtils.library.views.customs;

import android.content.Context;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.res.ResourcesCompat;

import com.nextgen.R;

/**
 * The bar that shows where the media is, and lets the viewer choose a place.
 *
 * <p>It draws on the GPU. The thumb was once given a blur with
 * {@code setShadowLayer}, which needs a software layer to have any effect on a
 * shape, and a software layer means the whole bar is drawn on the CPU — four times
 * a second while the media plays, sixty times a second while it is dragged. The
 * depth is a ring and a halo drawn as circles instead, which costs nothing and
 * survives hardware acceleration.
 *
 * <p>It is also used as an indicator by the scrub HUD. {@link #setInteractive(boolean)}
 * says whether it listens to the finger; an indicator that eats the drag that is
 * showing it would be worse than no indicator.
 */
public class MediaProgressSeekBar extends View {

  private static final float PRESSED_THUMB_SCALE = 1.35f;

  private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

  private boolean isDragging = false;
  private boolean interactive = true;
  private float dragOffsetX = 0f;

  private final RectF trackRect = new RectF();
  private final RectF bufferRect = new RectF();
  private final RectF progressRect = new RectF();

  private float progress = 0f;
  private float bufferProgress = 0f;

  private float trackHeight;
  private float thumbRadius;
  private float thumbPadding;

  private int trackColor;
  private int bufferColor;
  private int progressColor;
  private int thumbColor;

  private OnProgressChangedListener listener;

  public MediaProgressSeekBar(Context context) {
    super(context);
    init(null);
  }

  public MediaProgressSeekBar(@NonNull Context context,
                              @Nullable AttributeSet attrs) {
    super(context, attrs);
    init(attrs);
  }

  public MediaProgressSeekBar(@NonNull Context context,
                              @Nullable AttributeSet attrs,
                              int defStyleAttr) {
    super(context, attrs, defStyleAttr);
    init(attrs);
  }

  private void init(@Nullable AttributeSet attrs) {
    trackHeight = dp(6);
    thumbRadius = dp(9);
    thumbPadding = dp(8);

    Resources resources = getResources();
    trackColor = ResourcesCompat.getColor(resources, R.color.color_primary, null);
    bufferColor = ResourcesCompat.getColor(
      resources, R.color.color_secondary_variant, null);
    progressColor = Color.WHITE;
    thumbColor = Color.WHITE;

    if (attrs != null) {
      try (TypedArray ta = getContext()
          .obtainStyledAttributes(attrs, R.styleable.MediaProgressSeekBar)) {
        int trackHeightAttr = R.styleable.MediaProgressSeekBar_vsb_trackHeight;
        int thumbSizeAttr = R.styleable.MediaProgressSeekBar_vsb_thumbSize;
        int thumbPaddingAttr = R.styleable.MediaProgressSeekBar_vsb_thumbPadding;
        int trackColorAttr = R.styleable.MediaProgressSeekBar_vsb_trackColor;
        int bufferColorAttr = R.styleable.MediaProgressSeekBar_vsb_bufferColor;
        int progressColorAttr = R.styleable.MediaProgressSeekBar_vsb_progressColor;
        int thumbColorAttr = R.styleable.MediaProgressSeekBar_vsb_thumbColor;

        trackHeight = ta.getDimension(trackHeightAttr, trackHeight);
        float thumbSize = ta.getDimension(thumbSizeAttr, dp(18));
        thumbRadius = thumbSize / 2f;
        thumbPadding = ta.getDimension(thumbPaddingAttr, thumbPadding);
        trackColor = ta.getColor(trackColorAttr, trackColor);
        bufferColor = ta.getColor(bufferColorAttr, bufferColor);
        progressColor = ta.getColor(progressColorAttr, progressColor);
        thumbColor = ta.getColor(thumbColorAttr, thumbColor);
      }
    }
  }

  @Override
  protected void onMeasure(int widthMeasureSpec,
                           int heightMeasureSpec) {
    // No floor: the bar lives in a 35 dp row and a bar that is taller than its row
    // puts its own touch area outside the layout it was given. Wrap to the thumb.
    int desiredHeight = (int) Math.ceil(thumbRadius * 2f + dp(8));
    int width = MeasureSpec.getSize(widthMeasureSpec);
    int height = resolveSize(desiredHeight, heightMeasureSpec);
    setMeasuredDimension(width, height);
  }

  @Override
  protected void onDraw(@NonNull Canvas canvas) {
    super.onDraw(canvas);

    float centerY = getHeight() / 2f;
    float startX = thumbRadius + thumbPadding;
    float endX = getWidth() - thumbRadius - thumbPadding;
    if (endX <= startX) return;
    float radius = trackHeight / 2f;

    trackRect.set(startX, centerY - trackHeight / 2f,
        endX, centerY + trackHeight / 2f);

    trackPaint.setColor(trackColor);
    canvas.drawRoundRect(trackRect, radius, radius, trackPaint);

    if (bufferProgress > 0f) {
      trackPaint.setColor(bufferColor);
      bufferRect.set(trackRect.left, trackRect.top,
          trackRect.left + (trackRect.width() * bufferProgress),
          trackRect.bottom);
      canvas.drawRoundRect(bufferRect, radius, radius, trackPaint);
    }

    if (progress > 0f) {
      trackPaint.setColor(progressColor);
      progressRect.set(trackRect.left, trackRect.top,
          trackRect.left + (trackRect.width() * progress),
          trackRect.bottom);
      canvas.drawRoundRect(progressRect, radius, radius, trackPaint);
    }

    float thumbX = startX + ((endX - startX) * progress);
    float drawnRadius = thumbRadius;
    if (isDragging) {
      // The finger is on the bar, so the thumb says so: a ring and a halo, both
      // circles, both free on the GPU.
      drawnRadius = thumbRadius * PRESSED_THUMB_SCALE;
      thumbPaint.setColor(0x33000000);
      canvas.drawCircle(thumbX, centerY, drawnRadius * 1.5f, thumbPaint);
    }
    thumbPaint.setColor(thumbColor);
    canvas.drawCircle(thumbX, centerY, drawnRadius, thumbPaint);
  }

  /**
   * Whether the bar listens to the finger. An indicator does not.
   */
  public void setInteractive(boolean value) {
    interactive = value;
    if (!value) isDragging = false;
  }

  @Override
  public boolean onTouchEvent(MotionEvent event) {
    if (!interactive) return false;

    float startX = thumbRadius + thumbPadding;
    float endX = getWidth() - thumbRadius - thumbPadding;
    float thumbX = startX + ((endX - startX) * progress);

    switch (event.getActionMasked()) {

      case MotionEvent.ACTION_DOWN: {
        float dx = Math.abs(event.getX() - thumbX);
        if (dx <= thumbRadius * 2f) {
          // The finger is on the thumb, so the bar follows the finger exactly.
          isDragging = true;
          dragOffsetX = event.getX() - thumbX;
        } else {
          // The finger is on the track, so the bar jumps to it and then follows
          // the finger from there. Without the drag being started here the jump
          // happens and the drag does not, and the bar sits still under a finger
          // that is plainly moving.
          isDragging = true;
          dragOffsetX = 0f;
          updateProgressFromTouch(event.getX());
          if (listener != null) {
            listener.onProgressChanged(progress);
          }
        }
        getParent().requestDisallowInterceptTouchEvent(true);
        invalidate();
        return true;
      }

      case MotionEvent.ACTION_MOVE: {
        if (!isDragging) {
          return true;
        }

        float x = event.getX() - dragOffsetX;
        updateProgressFromTouch(x);

        if (listener != null) {
          listener.onProgressChanged(progress);
        }

        return true;
      }

      case MotionEvent.ACTION_UP:
      case MotionEvent.ACTION_CANCEL: {
        isDragging = false;
        getParent().requestDisallowInterceptTouchEvent(false);
        invalidate();
        performClick();
        return true;
      }
    }

    return super.onTouchEvent(event);
  }

  @Override
  public boolean performClick() {
    return super.performClick();
  }

  private void updateProgressFromTouch(float posX) {
    float startX = thumbRadius + thumbPadding;
    float endX = getWidth() - thumbRadius - thumbPadding;
    if (endX <= startX) return;

    posX = Math.max(startX, Math.min(endX, posX));
    progress = (posX - startX) / (endX - startX);

    invalidate();
  }

  public void setProgress(float progress) {
    this.progress = Math.max(0f, Math.min(1f, progress));
    invalidate();
  }

  public float getProgress() {
    return progress;
  }

  public void setBufferProgress(float bufferProgress) {
    this.bufferProgress = Math.max(0f, Math.min(1f, bufferProgress));
    invalidate();
  }

  public float getBufferProgress() {
    return bufferProgress;
  }

  public void setOnProgressChangedListener(OnProgressChangedListener listener) {
    this.listener = listener;
  }

  public interface OnProgressChangedListener {
    void onProgressChanged(float progress);
  }

  private float dp(float value) {
    return value * getResources().getDisplayMetrics().density;
  }
}
