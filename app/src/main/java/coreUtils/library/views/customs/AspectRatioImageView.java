package coreUtils.library.views.customs;

import android.content.Context;
import android.util.AttributeSet;

import com.google.android.material.imageview.ShapeableImageView;

/**
 * A {@link ShapeableImageView} that constrains its height to a fixed multiple
 * of its measured width. The width-to-height {@link #aspectRatio} is applied
 * during {@link #onMeasure(int, int)}, so the view always maintains
 * proportional dimensions regardless of the incoming measure specs. Useful for
 * thumbnails, banners, and media cards that must keep a consistent shape
 * across screen sizes.
 *
 * <p><strong>Usage:</strong>
 * Set the ratio programmatically via {@link #setAspectRatio(float)}, which
 * triggers a re-layout. A ratio of 1.0 produces a square; greater than 1.0
 * produces a wider-than-tall view; less than 1.0 produces a taller-than-wide
 * view.
 *
 * @see ShapeableImageView
 * @see #onMeasure(int, int)
 * @see #setAspectRatio(float)
 */
public class AspectRatioImageView extends ShapeableImageView {

  private float aspectRatio = 1.5f;

  /**
   * Creates a new aspect-ratio image view from code. Delegates to the
   * superclass constructor; the aspect ratio is expected to be set afterward
   * via {@link #setAspectRatio(float)}.
   *
   * @param context The context the view is running in.
   */
  public AspectRatioImageView(Context context) {
    super(context);
  }

  /**
   * Creates a new aspect-ratio image view from an XML layout. Delegates to the
   * superclass constructor; the aspect ratio is expected to be set afterward
   * via {@link #setAspectRatio(float)}.
   *
   * @param context The context the view is running in.
   * @param attrs   The attributes supplied by the XML tag.
   */
  public AspectRatioImageView(Context context, AttributeSet attrs) {
    super(context, attrs);
  }

  /**
   * Creates a new aspect-ratio image view from an XML layout with an explicit
   * default style. Delegates to the superclass constructor; the aspect ratio is
   * expected to be set afterward via {@link #setAspectRatio(float)}.
   *
   * @param context  The context the view is running in.
   * @param attrs    The attributes supplied by the XML tag.
   * @param defStyle Default style resource applied to the view.
   */
  public AspectRatioImageView(Context context, AttributeSet attrs, int defStyle) {
    super(context, attrs, defStyle);
  }

  /**
   * Sets the width-to-height ratio used by {@link #onMeasure(int, int)} and
   * requests a new layout pass so the view re-measures immediately. A ratio of
   * 1.0 yields a square; values greater than 1.0 produce a wider-than-tall
   * shape, while values below 1.0 produce a taller-than-wide shape.
   *
   * @param ratio The width-to-height ratio to apply.
   */
  public void setAspectRatio(float ratio) {
    this.aspectRatio = ratio;
    requestLayout();
  }

  /**
   * Measures this view using a fixed {@link #aspectRatio} applied to the
   * resolved width, guaranteeing a height proportional to the available
   * horizontal space. Under {@link MeasureSpec#EXACTLY} or
   * {@link MeasureSpec#AT_MOST}, the supplied width size is used directly;
   * under {@link MeasureSpec#UNSPECIFIED}, a default width of 120dp is
   * calculated from the display density. The height is then derived as
   * {@code width * aspectRatio} and committed via
   * {@link #setMeasuredDimension(int, int)}.
   *
   * @param widthMeasureSpec  Horizontal measurement requirements from the parent.
   * @param heightMeasureSpec Vertical measurement requirements from the parent;
   *                          ignored, since height is derived from width.
   */
  @Override
  protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
    int widthMode = MeasureSpec.getMode(widthMeasureSpec);
    int widthSize = MeasureSpec.getSize(widthMeasureSpec);

    int width;
    if (widthMode == MeasureSpec.EXACTLY) {
      width = widthSize;
    } else if (widthMode == MeasureSpec.AT_MOST) {
      width = widthSize;
    } else {
      float density = getResources().getDisplayMetrics().density;
      width = Math.round(120 * density);
    }

    int height = Math.round(width * aspectRatio);
    setMeasuredDimension(width, height);
  }
}
