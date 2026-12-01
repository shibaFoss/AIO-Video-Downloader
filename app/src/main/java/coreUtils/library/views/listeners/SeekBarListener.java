package coreUtils.library.views.listeners;

import android.widget.SeekBar;

/**
 * Abstract adapter class for {@link SeekBar.OnSeekBarChangeListener} that
 * simplifies handling of seek bar progress changes. This class provides empty
 * default implementations for {@link #onStartTrackingTouch(SeekBar)} and
 * {@link #onStopTrackingTouch(SeekBar)}, allowing subclasses to override only
 * the methods they need.
 *
 * <p>The {@link #onProgressChanged(SeekBar, int, boolean)} method is bridged
 * to the abstract {@link #onProgressChange(SeekBar, int, boolean)} method,
 * providing a cleaner method name for handling progress updates.
 *
 * <p>Subclasses must implement {@link #onProgressChange(SeekBar, int, boolean)}
 * to handle progress changes, and may optionally override the touch tracking
 * methods if needed.
 *
 * @see SeekBar.OnSeekBarChangeListener
 */
public abstract class SeekBarListener implements SeekBar.OnSeekBarChangeListener {

  /**
   * Called when the progress value of the seek bar changes. Subclasses must
   * implement this method to respond to progress updates.
   *
   * @param seekBar  The SeekBar whose progress has changed.
   * @param progress The new progress value.
   * @param fromUser True if the change was initiated by the user interacting
   *                 with the seek bar.
   */
  public abstract void onProgressChange(SeekBar seekBar, int progress, boolean fromUser);

  /**
   * Called when the user begins touching the seek bar. Default implementation
   * does nothing. Subclasses may override to handle touch start events.
   *
   * @param seekBar The SeekBar being touched.
   */
  @Override
  public void onStartTrackingTouch(SeekBar seekBar) {}

  /**
   * Called when the user stops touching the seek bar. Default implementation
   * does nothing. Subclasses may override to handle touch end events.
   *
   * @param seekBar The SeekBar that was touched.
   */
  @Override
  public void onStopTrackingTouch(SeekBar seekBar) {}

  /**
   * Delegates progress change events to {@link #onProgressChange(SeekBar, int, boolean)}.
   * This method bridges the standard listener interface to the abstract method.
   *
   * @param seekBar  The SeekBar whose progress has changed.
   * @param progress The new progress value.
   * @param fromUser True if the change was initiated by the user.
   */
  @Override
  public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
    onProgressChange(seekBar, progress, fromUser);
  }
}