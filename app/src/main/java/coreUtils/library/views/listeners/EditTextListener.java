package coreUtils.library.views.listeners;

import android.text.Editable;
import android.text.TextWatcher;

/**
 * Abstract adapter class for {@link TextWatcher} that simplifies text change
 * handling for EditText views. This class provides empty default implementations
 * for {@link #beforeTextChanged(CharSequence, int, int, int)} and
 * {@link #onTextChanged(CharSequence, int, int, int)}, allowing subclasses to
 * override only the methods they need.
 *
 * <p>The primary method {@link #afterTextChanged(Editable)} is left abstract,
 * forcing subclasses to implement the most commonly used callback for reacting
 * to text changes after the user has finished typing.
 *
 * <p>Subclasses must implement {@link #afterTextChanged(Editable)} to handle
 * text updates, and may optionally override the other lifecycle methods if
 * needed for more fine-grained control.
 *
 * @see TextWatcher
 * @see android.widget.EditText
 */
public abstract class EditTextListener implements TextWatcher {

  /**
   * Called after the text in the EditText has changed. Subclasses must
   * implement this method to respond to text updates, such as validation,
   * formatting, or live search.
   *
   * @param editable The Editable object containing the new text content.
   */
  @Override
  public abstract void afterTextChanged(Editable editable);

  /**
   * Called before the text in the EditText is changed. Default implementation
   * does nothing. Subclasses may override to capture the text state before
   * changes occur.
   *
   * @param charSequence The current text before the change.
   * @param start        The starting index of the replaced text.
   * @param count        The number of characters being replaced.
   * @param after        The length of the new text that will be inserted.
   */
  @Override
  public void beforeTextChanged(CharSequence charSequence, int start, int count, int after) {}

  /**
   * Called during the text change operation. Default implementation does
   * nothing. Subclasses may override to react to text changes as they occur.
   *
   * @param charSequence The text as it changes.
   * @param start        The starting index of the changed text.
   * @param before       The number of characters replaced.
   * @param count        The number of characters added.
   */
  @Override
  public void onTextChanged(CharSequence charSequence, int start, int before, int count) {}
}